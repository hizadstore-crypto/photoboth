package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger

/**
 * Low-level USB Picture Transfer Protocol (PTP) client with Sony Alpha PC Remote extensions
 * (ILCE-6400 / A6400, A6300, A7 series).
 *
 * When Sony A6400 is set to MENU -> Setup -> USB Connection -> PC Remote:
 * - Performs OpenSession (0x1002) -> GetDeviceInfo (0x1001) -> GetStorageIDs (0x1004)
 *   -> Sony SDIOConnect (0x9201 phases 1..3) + SDIOGetExtDeviceInfo (0x9202).
 * - Polls Live View frames from virtual handle 0xFFFFC002.
 * - Monitors Sony ObjectInMemory (0xD215 >= 0x8000) & interrupt events (0xC201 / 0x4002)
 *   to pull full-resolution captured JPEGs from handle 0xFFFFC001.
 * - Supports triggering the Sony shutter over USB (0x9207 S1/S2).
 */
class SonyPtpUsbClient(
    private val manager: UsbManager,
    private val device: UsbDevice
) {
    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var bulkOut: UsbEndpoint? = null
    private var bulkIn: UsbEndpoint? = null
    private var intrIn: UsbEndpoint? = null

    private val txId = AtomicInteger(0)
    private var sessionOpened = false
    private var isSonyVendorHandshakeOk = false
    private var skipLiveViewObjectInfo = false
    private var initialPropsSummary = ""
    private var consecutiveLiveViewErrors = 0
    private var lastIoError: String = ""
    var liveViewSupported: Boolean = true
        private set

    var lastHandshakeDetail: String = "Belum diinisialisasi"
        private set

    var lastLiveViewDiagnostic: String = ""
        private set

    val isConnected: Boolean
        get() = connection != null && bulkOut != null && bulkIn != null

    val isSonyPcRemote: Boolean
        get() = isSonyVendorHandshakeOk

    fun openAndHandshake(): Boolean {
        val iface = findStillImageInterface(device) ?: run {
            lastHandshakeDetail = "Interface Still Image (PTP) tidak ditemukan"
            return false
        }
        var outEp: UsbEndpoint? = null
        var inEp: UsbEndpoint? = null
        var intEp: UsbEndpoint? = null

        for (i in 0 until iface.endpointCount) {
            val ep = iface.getEndpoint(i)
            when {
                ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                    ep.direction == UsbConstants.USB_DIR_OUT -> outEp = ep
                ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                    ep.direction == UsbConstants.USB_DIR_IN -> inEp = ep
                ep.type == UsbConstants.USB_ENDPOINT_XFER_INT &&
                    ep.direction == UsbConstants.USB_DIR_IN -> intEp = ep
            }
        }
        if (outEp == null || inEp == null) {
            lastHandshakeDetail = "Endpoint USB Bulk tidak lengkap"
            return false
        }

        val conn = manager.openDevice(device) ?: run {
            lastHandshakeDetail = "UsbManager.openDevice gagal"
            return false
        }
        if (!conn.claimInterface(iface, true)) {
            conn.close()
            lastHandshakeDetail = "Gagal claimInterface USB PTP"
            return false
        }

        connection = conn
        usbInterface = iface
        bulkOut = outEp
        bulkIn = inEp
        intrIn = intEp
        sessionOpened = false
        skipLiveViewObjectInfo = false
        initialPropsSummary = ""
        lastIoError = ""
        liveViewSupported = true
        consecutiveLiveViewErrors = 0

        // Clear any leftover endpoint stalls/ZLPs from previous sessions or system MTP probe
        clearEndpointHalt(conn, outEp)
        clearEndpointHalt(conn, inEp)
        drainBulkIn(conn, inEp)

        // Step 1: Standard PTP OpenSession (0x1002, sessionId = 1, transactionId = 0)
        txId.set(0)
        var openResp = sendPtpCommand(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 2500)

        if (openResp == null) {
            // Stage 1 recovery: clear endpoint halts, attempt CloseSession, drain bulkIn, retry
            clearEndpointHalt(conn, outEp)
            clearEndpointHalt(conn, inEp)
            drainBulkIn(conn, inEp)
            sendPtpCommand(OP_CLOSE_SESSION, intArrayOf(), timeoutMs = 600)
            drainBulkIn(conn, inEp)
            Thread.sleep(160L)
            txId.set(0)
            openResp = sendPtpCommand(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 2500)
        }

        if (openResp == null) {
            // Stage 2 recovery: USB Still Image Class-Specific Reset (0x66) + re-claim interface
            ptpClassReset(conn, iface)
            Thread.sleep(250L)
            runCatching { conn.releaseInterface(iface) }
            Thread.sleep(150L)
            if (conn.claimInterface(iface, true)) {
                clearEndpointHalt(conn, outEp)
                clearEndpointHalt(conn, inEp)
                drainBulkIn(conn, inEp)
                txId.set(0)
                openResp = sendPtpCommand(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 2500)
            }
        }

        if (openResp?.code == RESP_SESSION_ALREADY_OPEN || openResp?.code == RESP_DEVICE_BUSY) {
            sendPtpCommand(OP_CLOSE_SESSION, intArrayOf(), timeoutMs = 1000)
            Thread.sleep(180L)
            txId.set(0)
            openResp = sendPtpCommand(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 2500)
        }

        if (openResp == null || (openResp.code != RESP_OK && openResp.code != RESP_SESSION_ALREADY_OPEN)) {
            lastHandshakeDetail = if (openResp == null) {
                "OpenSession=TIMEOUT/NULL (${lastIoError.ifBlank { "no-detail" }})"
            } else {
                "OpenSession=${hexCode(openResp.code)}"
            }
            close()
            return false
        }
        sessionOpened = true

        // Step 2: Standard PTP device & storage query (matches libgphoto2 Sony init sequence)
        val devInfo = sendPtpCommand(OP_GET_DEVICE_INFO, intArrayOf())
        val storageIds = sendPtpCommand(OP_GET_STORAGE_IDS, intArrayOf())

        // Step 3: Sony SDIO PC Remote handshake (0x9201 / 0x9202)
        if (device.vendorId == VENDOR_SONY) {
            val p1 = sendWithBusyRetry(OP_SONY_SDIO_CONNECT, intArrayOf(1, 0, 0))
            if (p1 == null || (p1.code != RESP_OK && p1.code != RESP_SESSION_ALREADY_OPEN)) {
                lastHandshakeDetail = if (p1?.code == RESP_OPERATION_NOT_SUPPORTED) {
                    "SDIO1=0x2005 (Kamera masih mode MTP/Auto, bukan PC Remote)"
                } else {
                    "Open=${hexCode(openResp.code)} Dev=${hexCode(devInfo?.code)} Stg=${hexCode(storageIds?.code)} SDIO1=${hexCode(p1?.code)}"
                }
                close()
                return false
            }

            val p2 = sendWithBusyRetry(OP_SONY_SDIO_CONNECT, intArrayOf(2, 0, 0))
            if (p2 == null || (p2.code != RESP_OK && p2.code != RESP_SESSION_ALREADY_OPEN)) {
                lastHandshakeDetail = "SDIO1=OK SDIO2=${hexCode(p2?.code)}"
                close()
                return false
            }

            var ext: PtpResponse? = null
            for (attempt in 1..6) {
                ext = sendPtpCommand(OP_SONY_GET_EXT_DEVICE_INFO, intArrayOf(0x012C))
                    ?.takeIf { it.code == RESP_OK }
                    ?: sendPtpCommand(OP_SONY_GET_EXT_DEVICE_INFO, intArrayOf(0x00C8))
                if (ext != null && ext.code == RESP_OK && ext.data.size > 4) {
                    break
                }
                Thread.sleep(150L)
            }

            if (ext == null || ext.code != RESP_OK) {
                lastHandshakeDetail = "SDIO1/2=OK ExtInfo(0x9202)=${hexCode(ext?.code)}"
                close()
                return false
            }

            val p3 = sendWithBusyRetry(OP_SONY_SDIO_CONNECT, intArrayOf(3, 0, 0))
            if (p3 == null || (p3.code != RESP_OK && p3.code != RESP_SESSION_ALREADY_OPEN)) {
                lastHandshakeDetail = "SDIO1/2+Ext=OK SDIO3=${hexCode(p3?.code)}"
                close()
                return false
            }

            isSonyVendorHandshakeOk = true
            lastHandshakeDetail = "PC Remote OK (Ext=${ext.data.size}B)"

            // Warm up Sony property table (0x9209) & read LiveViewStatus (0xD221) without sending 0x1015
            val allProps = sendPtpCommand(OP_SONY_GET_ALL_DEVICE_PROP_INFO, intArrayOf(), timeoutMs = 4000)
            val propsErr = if (allProps == null) "($lastIoError)" else ""
            val lvVal = if (allProps?.code == RESP_OK && allProps.data.size >= 16) {
                extractIntPropFromAllProps(allProps.data, PROP_LIVE_VIEW_STATUS) ?: -1
            } else {
                -1
            }
            initialPropsSummary = "Props=${hexCode(allProps?.code)}$propsErr(${allProps?.data?.size ?: 0}B) LV=$lvVal"
            lastLiveViewDiagnostic = initialPropsSummary
        }

        return isSonyVendorHandshakeOk
    }

    private fun sendWithBusyRetry(opCode: Int, params: IntArray): PtpResponse? {
        var last: PtpResponse? = null
        for (i in 0 until 4) {
            last = sendPtpCommand(opCode, params)
            if (last != null && last.code != RESP_DEVICE_BUSY) {
                return last
            }
            Thread.sleep(150L)
        }
        return last
    }

    /**
     * Fetches one Live View JPEG frame from Sony virtual handle 0xFFFFC002.
     */
    fun pollLiveViewBitmap(): Bitmap? {
        if (!isConnected || !isSonyVendorHandshakeOk || !liveViewSupported) return null

        var infoCode: Int? = null
        var infoErr = ""
        if (!skipLiveViewObjectInfo) {
            val infoResp = sendPtpCommand(OP_GET_OBJECT_INFO, intArrayOf(HANDLE_SONY_LIVEVIEW), timeoutMs = 1500)
            infoCode = infoResp?.code
            if (infoResp == null) {
                infoErr = lastIoError
                // Recover bulk pipe and still try direct GetObject(0xFFFFC002) below
                recoverBulkPipe()
            } else if (infoCode == RESP_DEVICE_BUSY) {
                lastLiveViewDiagnostic = "$initialPropsSummary | Info=0x2019"
                return null
            }
        }

        val objResp = sendPtpCommand(OP_GET_OBJECT, intArrayOf(HANDLE_SONY_LIVEVIEW), timeoutMs = 2500)
        val objCode = objResp?.code
        if (objResp == null || objCode != RESP_OK) {
            val objErr = if (objResp == null) "($lastIoError)" else ""
            val infoLabel = when {
                skipLiveViewObjectInfo -> "SKIP"
                infoCode == null -> "NULL($infoErr)"
                else -> hexCode(infoCode)
            }
            lastLiveViewDiagnostic = "$initialPropsSummary | Info=$infoLabel Obj=${hexCode(objCode)}$objErr"
            if (objResp == null) {
                recoverBulkPipe()
            }
            consecutiveLiveViewErrors++
            return null
        }

        // If GetObject succeeded while GetObjectInfo failed/unsupported, skip GetObjectInfo on subsequent frames
        if (!skipLiveViewObjectInfo && infoCode != RESP_OK) {
            skipLiveViewObjectInfo = true
        }

        val payload = objResp.data
        if (payload.size < 256) {
            lastLiveViewDiagnostic = "$initialPropsSummary | Obj=OK (${payload.size}B)"
            return null
        }

        val soiOffset = findJpegStartOffset(payload)
        if (soiOffset == null) {
            val headHex = payload.take(12).joinToString(" ") { "%02X".format(it) }
            lastLiveViewDiagnostic = "NoJPEG (${payload.size}B): $headHex"
            return null
        }

        val jpegLen = payload.size - soiOffset
        if (jpegLen < 256) return null

        val bmp = runCatching {
            BitmapFactory.decodeByteArray(payload, soiOffset, jpegLen)
        }.getOrNull()

        if (bmp != null) {
            consecutiveLiveViewErrors = 0
            lastLiveViewDiagnostic = "OK ${bmp.width}x${bmp.height}"
        } else {
            lastLiveViewDiagnostic = "DecodeNull (${jpegLen}B SOI=$soiOffset)"
        }
        return bmp
    }

    /**
     * Checks interrupt events and Sony ObjectInMemory (0xD215) to detect and pull
     * a newly captured JPEG photo from the camera RAM buffer (0xFFFFC001).
     */
    fun pollAndDownloadCapturedJpeg(outputDir: File, checkPropertyTable: Boolean = true): File? {
        if (!isConnected || !isSonyVendorHandshakeOk) return null

        var targetHandle: Int? = null

        // 1. Check interrupt endpoint for ObjectAdded / SDIE_ObjectAdded (0xC201 / 0x4002)
        val intEp = intrIn
        val conn = connection
        if (intEp != null && conn != null) {
            val evtBuf = ByteArray(maxOf(intEp.maxPacketSize, 32))
            val evtRead = conn.bulkTransfer(intEp, evtBuf, evtBuf.size, 40)
            if (evtRead >= 12) {
                val bb = ByteBuffer.wrap(evtBuf, 0, evtRead).order(ByteOrder.LITTLE_ENDIAN)
                val type = bb.getShort(4).toInt() and 0xFFFF
                val code = bb.getShort(6).toInt() and 0xFFFF
                if (type == TYPE_EVENT && (code == EVT_SONY_OBJECT_ADDED || code == EVT_PTP_OBJECT_ADDED)) {
                    targetHandle = if (evtRead >= 16) bb.getInt(12) else HANDLE_SONY_RAM_OBJECT
                }
            }
        }

        // 2. Poll Sony ObjectInMemory (0xD215) periodically (>= 0x8000 means buffer is ready)
        if (targetHandle == null && checkPropertyTable) {
            val objInMem = readSonyObjectInMemoryFlag()
            if (objInMem != null && (objInMem and 0x8000) != 0) {
                targetHandle = HANDLE_SONY_RAM_OBJECT
            }
        }

        val handle = targetHandle ?: return null

        // Query ObjectInfo first to check format/filename and clear RAM cleanly
        val infoResp = sendPtpCommand(OP_GET_OBJECT_INFO, intArrayOf(handle), timeoutMs = 4000)
        if (infoResp == null || infoResp.code != RESP_OK || infoResp.data.size < 16) {
            return null
        }

        val infoBb = ByteBuffer.wrap(infoResp.data).order(ByteOrder.LITTLE_ENDIAN)
        val objectFormat = infoBb.getShort(4).toInt() and 0xFFFF
        val fileName = parseObjectInfoFilename(infoResp.data).ifBlank {
            "A6400_${System.currentTimeMillis()}.jpg"
        }

        // Always pull object bytes so the camera releases the RAM buffer
        val objResp = sendPtpCommand(OP_GET_OBJECT, intArrayOf(handle), timeoutMs = 15000)
        if (objResp == null || objResp.code != RESP_OK || objResp.data.size < 1024) {
            return null
        }

        val bytes = objResp.data
        val isJpegMagic = (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8
        val isJpegFormat = objectFormat == FORMAT_EXIF_JPEG ||
            fileName.endsWith(".jpg", ignoreCase = true) ||
            fileName.endsWith(".jpeg", ignoreCase = true)

        if (!isJpegMagic && !isJpegFormat) {
            // Skip RAW (.ARW) in RAW+JPEG mode while keeping buffer drained
            return null
        }

        outputDir.mkdirs()
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(outputDir, "SONY_${System.currentTimeMillis()}_$safeName")
        outFile.writeBytes(bytes)
        return outFile
    }

    /**
     * Triggers Sony A6400 shutter via USB PC Remote (0x9207 S1/S2 press & release).
     */
    suspend fun triggerShutter(): Boolean {
        if (!isConnected || !isSonyVendorHandshakeOk) return false

        val pressBytes = byteArrayOf(0x02, 0x00)
        val releaseBytes = byteArrayOf(0x01, 0x00)

        val s1Down = sendPtpCommand(
            opCode = OP_SONY_SET_CONTROL_DEVICE,
            params = intArrayOf(CTRL_SHUTTER_HALF),
            dataOut = pressBytes
        )
        if (s1Down?.code == RESP_OK) {
            delay(280L)
            val s2Down = sendPtpCommand(
                opCode = OP_SONY_SET_CONTROL_DEVICE,
                params = intArrayOf(CTRL_SHUTTER_FULL),
                dataOut = pressBytes
            )
            delay(160L)
            sendPtpCommand(
                opCode = OP_SONY_SET_CONTROL_DEVICE,
                params = intArrayOf(CTRL_SHUTTER_FULL),
                dataOut = releaseBytes
            )
            delay(50L)
            sendPtpCommand(
                opCode = OP_SONY_SET_CONTROL_DEVICE,
                params = intArrayOf(CTRL_SHUTTER_HALF),
                dataOut = releaseBytes
            )
            if (s2Down?.code == RESP_OK) return true
        }

        val fallback = sendPtpCommand(OP_INITIATE_CAPTURE, intArrayOf(0, 0))
        return fallback?.code == RESP_OK
    }

    private fun findJpegStartOffset(bytes: ByteArray): Int? {
        val searchLimit = minOf(bytes.size - 3, 2048)
        for (i in 0 until searchLimit) {
            if ((bytes[i].toInt() and 0xFF) == 0xFF &&
                (bytes[i + 1].toInt() and 0xFF) == 0xD8 &&
                (bytes[i + 2].toInt() and 0xFF) == 0xFF
            ) {
                return i
            }
        }
        return null
    }

    private fun readSonyObjectInMemoryFlag(): Int? {
        val allProps = sendPtpCommand(OP_SONY_GET_ALL_DEVICE_PROP_INFO, intArrayOf(), timeoutMs = 4000)
        if (allProps != null && allProps.code == RESP_OK && allProps.data.size >= 16) {
            return extractIntPropFromAllProps(allProps.data, PROP_OBJECT_IN_MEMORY)
        }
        return null
    }

    private fun extractIntPropFromAllProps(data: ByteArray, targetProp: Int): Int? {
        if (data.size < 8) return null
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val count = bb.getLong(0).coerceAtMost(512L).toInt()
        var pos = 8
        for (i in 0 until count) {
            if (pos + 6 > data.size) break
            val propCode = bb.getShort(pos).toInt() and 0xFFFF
            val dataType = bb.getShort(pos + 2).toInt() and 0xFFFF
            pos += 6

            val valSize = ptpDataTypeByteSize(dataType, data, pos) ?: break
            pos += valSize
            val currentStart = pos
            val curSize = ptpDataTypeByteSize(dataType, data, pos) ?: break
            pos += curSize

            if (propCode == targetProp && currentStart < data.size) {
                return when {
                    curSize >= 4 && currentStart + 4 <= data.size -> bb.getInt(currentStart)
                    curSize >= 2 && currentStart + 2 <= data.size -> bb.getShort(currentStart).toInt() and 0xFFFF
                    curSize >= 1 && currentStart + 1 <= data.size -> data[currentStart].toInt() and 0xFF
                    else -> null
                }
            }

            if (pos >= data.size) break
            val formFlag = data[pos].toInt() and 0xFF
            pos += 1
            when (formFlag) {
                1 -> {
                    repeat(3) {
                        val s = ptpDataTypeByteSize(dataType, data, pos) ?: return null
                        pos += s
                    }
                }
                2 -> {
                    if (pos + 2 > data.size) return null
                    val enumCount = bb.getShort(pos).toInt() and 0xFFFF
                    pos += 2
                    repeat(enumCount) {
                        val s = ptpDataTypeByteSize(dataType, data, pos) ?: return null
                        pos += s
                    }
                }
            }
        }
        return null
    }

    private fun ptpDataTypeByteSize(dataType: Int, data: ByteArray, pos: Int): Int? {
        return when (dataType) {
            0x0001, 0x0002 -> 1
            0x0003, 0x0004 -> 2
            0x0005, 0x0006 -> 4
            0x0007, 0x0008 -> 8
            0x0009, 0x000A -> 16
            in 0x4001..0x400A -> {
                if (pos + 4 > data.size) return null
                val elemSize = when (dataType and 0x000F) {
                    1, 2 -> 1
                    3, 4 -> 2
                    5, 6 -> 4
                    7, 8 -> 8
                    9, 10 -> 16
                    else -> return null
                }
                val arrCount = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                if (arrCount > 1024L) return null
                4 + (arrCount.toInt() * elemSize)
            }
            0xFFFF -> {
                if (pos >= data.size) return null
                val chars = data[pos].toInt() and 0xFF
                1 + chars * 2
            }
            else -> null
        }
    }

    private fun parseObjectInfoFilename(data: ByteArray): String {
        val offset = 52
        if (data.size <= offset) return ""
        val charCount = data[offset].toInt() and 0xFF
        if (charCount <= 1 || offset + 1 + charCount * 2 > data.size) return ""
        val sb = StringBuilder()
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until charCount - 1) {
            val ch = bb.getShort(offset + 1 + i * 2).toInt() and 0xFFFF
            if (ch != 0) sb.append(ch.toChar())
        }
        return sb.toString()
    }

    @Synchronized
    private fun sendPtpCommand(
        opCode: Int,
        params: IntArray,
        dataOut: ByteArray? = null,
        timeoutMs: Int = 3000
    ): PtpResponse? {
        val conn = connection ?: run {
            lastIoError = "NO_CONN"
            return null
        }
        val outEp = bulkOut ?: run {
            lastIoError = "NO_OUT_EP"
            return null
        }
        val inEp = bulkIn ?: run {
            lastIoError = "NO_IN_EP"
            return null
        }
        lastIoError = ""

        val transaction = txId.getAndIncrement()
        val cmdLen = 12 + params.size * 4
        val cmdBuf = ByteBuffer.allocate(cmdLen).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(cmdLen)
            putShort(TYPE_COMMAND.toShort())
            putShort(opCode.toShort())
            putInt(transaction)
            params.forEach { putInt(it) }
        }.array()

        val cmdWritten = conn.bulkTransfer(outEp, cmdBuf, cmdBuf.size, timeoutMs)
        if (cmdWritten != cmdBuf.size) {
            lastIoError = "OUT_CMD=$cmdWritten/${cmdBuf.size}"
            return null
        }

        if (dataOut != null) {
            val dataLen = 12 + dataOut.size
            val dataBuf = ByteBuffer.allocate(dataLen).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(dataLen)
                putShort(TYPE_DATA.toShort())
                putShort(opCode.toShort())
                putInt(transaction)
                put(dataOut)
            }.array()
            val dataWritten = conn.bulkTransfer(outEp, dataBuf, dataBuf.size, timeoutMs)
            if (dataWritten != dataBuf.size) {
                lastIoError = "OUT_DATA=$dataWritten/${dataBuf.size}"
                return null
            }
        }

        var payloadBytes = ByteArray(0)
        // Android usbfs / bulkTransfer safe max buffer is 16384 bytes across all tablet kernels
        val chunkSize = 16384
        val readBuf = ByteArray(chunkSize)

        while (true) {
            var firstRead: Int
            var zlpCount = 0
            while (true) {
                firstRead = conn.bulkTransfer(inEp, readBuf, readBuf.size, timeoutMs)
                if (firstRead == 0 && zlpCount < 3) {
                    zlpCount++
                    continue
                }
                break
            }
            if (firstRead < 12) {
                lastIoError = "IN_HDR=$firstRead(zlp=$zlpCount)"
                return null
            }

            val headerBb = ByteBuffer.wrap(readBuf, 0, firstRead).order(ByteOrder.LITTLE_ENDIAN)
            val totalLen = headerBb.getInt(0).toLong() and 0xFFFFFFFFL
            val containerType = headerBb.getShort(4).toInt() and 0xFFFF
            val containerCode = headerBb.getShort(6).toInt() and 0xFFFF
            if (totalLen < 12L) {
                lastIoError = "BAD_LEN=$totalLen"
                return null
            }

            val bodyStream = ByteArrayOutputStream()
            val initialPayloadLen = (firstRead - 12).coerceAtLeast(0)
            if (initialPayloadLen > 0) {
                bodyStream.write(readBuf, 12, initialPayloadLen)
            }

            var accumulated = firstRead.toLong()
            if (totalLen == 0xFFFFFFFFL) {
                // Streaming / unknown length PTP container: read until short packet or ZLP
                val maxPkt = inEp.maxPacketSize.coerceAtLeast(64)
                var prevRead = firstRead
                while (prevRead >= chunkSize || (prevRead > 0 && prevRead % maxPkt == 0)) {
                    val more = conn.bulkTransfer(inEp, readBuf, readBuf.size, timeoutMs)
                    if (more < 0) {
                        lastIoError = "IN_STREAM=$more"
                        return null
                    }
                    if (more == 0) break
                    bodyStream.write(readBuf, 0, more)
                    prevRead = more
                }
            } else {
                var zeroMore = 0
                while (accumulated < totalLen) {
                    val more = conn.bulkTransfer(inEp, readBuf, readBuf.size, timeoutMs)
                    if (more < 0) {
                        lastIoError = "IN_MORE=$more($accumulated/$totalLen)"
                        return null
                    }
                    if (more == 0) {
                        if (zeroMore < 2) {
                            zeroMore++
                            continue
                        }
                        break
                    }
                    zeroMore = 0
                    bodyStream.write(readBuf, 0, more)
                    accumulated += more.toLong()
                }
            }

            when (containerType) {
                TYPE_DATA -> payloadBytes = bodyStream.toByteArray()
                TYPE_RESPONSE -> return PtpResponse(code = containerCode, data = payloadBytes)
                else -> {
                    lastIoError = "BAD_TYPE=0x${containerType.toString(16)}"
                    return null
                }
            }
        }
    }

    private fun recoverBulkPipe() {
        val conn = connection ?: return
        bulkOut?.let { clearEndpointHalt(conn, it) }
        bulkIn?.let {
            clearEndpointHalt(conn, it)
            drainBulkIn(conn, it)
        }
    }

    private fun clearEndpointHalt(conn: UsbDeviceConnection, ep: UsbEndpoint) {
        // USB CLEAR_FEATURE (0x01) for ENDPOINT_HALT (0x00), bmRequestType = 0x02 (Standard | Host->Endpoint)
        runCatching {
            conn.controlTransfer(0x02, 0x01, 0x00, ep.address, null, 0, 500)
        }
    }

    private fun drainBulkIn(conn: UsbDeviceConnection, inEp: UsbEndpoint) {
        val drainBuf = ByteArray(16384)
        for (i in 0 until 4) {
            val n = conn.bulkTransfer(inEp, drainBuf, drainBuf.size, 60)
            if (n <= 0) break
        }
    }

    private fun ptpClassReset(conn: UsbDeviceConnection, iface: UsbInterface) {
        // USB Still Image Class-Specific Reset Request (bmRequestType=0x21, bRequest=0x66)
        runCatching {
            conn.controlTransfer(0x21, 0x66, 0, iface.id, null, 0, 1000)
        }
    }

    fun close() {
        val conn = connection
        val iface = usbInterface
        if (conn != null && sessionOpened) {
            runCatching {
                sendPtpCommand(OP_CLOSE_SESSION, intArrayOf(), timeoutMs = 400)
            }
        }
        sessionOpened = false
        if (conn != null && iface != null) {
            runCatching { conn.releaseInterface(iface) }
        }
        runCatching { conn?.close() }
        connection = null
        usbInterface = null
        bulkOut = null
        bulkIn = null
        intrIn = null
        isSonyVendorHandshakeOk = false
    }

    private fun findStillImageInterface(device: UsbDevice): UsbInterface? {
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE) {
                return iface
            }
        }
        if (device.vendorId == VENDOR_SONY && device.interfaceCount > 0) {
            return device.getInterface(0)
        }
        return null
    }

    private fun hexCode(code: Int?): String = if (code == null) "TIMEOUT/NULL" else "0x${code.toString(16).uppercase()}"

    private data class PtpResponse(
        val code: Int,
        val data: ByteArray
    )

    companion object {
        private const val VENDOR_SONY = 0x054C

        private const val TYPE_COMMAND = 1
        private const val TYPE_DATA = 2
        private const val TYPE_RESPONSE = 3
        private const val TYPE_EVENT = 4

        private const val OP_GET_DEVICE_INFO = 0x1001
        private const val OP_OPEN_SESSION = 0x1002
        private const val OP_CLOSE_SESSION = 0x1003
        private const val OP_GET_STORAGE_IDS = 0x1004
        private const val OP_GET_OBJECT_INFO = 0x1008
        private const val OP_GET_OBJECT = 0x1009
        private const val OP_INITIATE_CAPTURE = 0x100E
        private const val OP_GET_DEVICE_PROP_VALUE = 0x1015

        private const val OP_SONY_SDIO_CONNECT = 0x9201
        private const val OP_SONY_GET_EXT_DEVICE_INFO = 0x9202
        private const val OP_SONY_SET_CONTROL_DEVICE = 0x9207
        private const val OP_SONY_GET_ALL_DEVICE_PROP_INFO = 0x9209

        private const val PROP_OBJECT_IN_MEMORY = 0xD215
        private const val PROP_LIVE_VIEW_STATUS = 0xD221
        private const val CTRL_SHUTTER_HALF = 0xD2C1
        private const val CTRL_SHUTTER_FULL = 0xD2C2

        private const val EVT_PTP_OBJECT_ADDED = 0x4002
        private const val EVT_SONY_OBJECT_ADDED = 0xC201

        private const val HANDLE_SONY_RAM_OBJECT = 0xFFFFC001.toInt()
        private const val HANDLE_SONY_LIVEVIEW = 0xFFFFC002.toInt()
        private const val FORMAT_EXIF_JPEG = 0x3801

        private const val RESP_OK = 0x2001
        private const val RESP_OPERATION_NOT_SUPPORTED = 0x2005
        private const val RESP_INVALID_OBJECT_HANDLE = 0x2009
        private const val RESP_DEVICE_BUSY = 0x2019
        private const val RESP_SESSION_ALREADY_OPEN = 0x201E
    }
}
