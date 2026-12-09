package com.example.engine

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
 * (ILCE-6400 / A6400, A6000, A7 series).
 *
 * When Sony A6400 is set to MENU -> Setup -> USB Connection -> PC Remote:
 * - Standard Android MtpDevice cannot trigger shutter or pull RAM-buffered captures reliably.
 * - This client performs the Sony SDIOConnect (0x9201 / 0x9202) handshake, monitors
 *   Sony ObjectInMemory (0xD215 >= 0x8000) and interrupt events (0xC201 / 0x4002),
 *   pulls captured JPEGs from handle 0xFFFFC001, and supports remote shutter (0x9207).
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
    private var isSonyVendorHandshakeOk = false

    val isConnected: Boolean
        get() = connection != null && bulkOut != null && bulkIn != null

    val isSonyPcRemote: Boolean
        get() = isSonyVendorHandshakeOk

    fun openAndHandshake(): Boolean {
        val iface = findStillImageInterface(device) ?: return false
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
        if (outEp == null || inEp == null) return false

        val conn = manager.openDevice(device) ?: return false
        if (!conn.claimInterface(iface, true)) {
            conn.close()
            return false
        }

        connection = conn
        usbInterface = iface
        bulkOut = outEp
        bulkIn = inEp
        intrIn = intEp
        txId.set(0)

        // Step 1: Standard PTP OpenSession (0x1002, sessionId = 1)
        val openResp = sendPtpCommand(OP_OPEN_SESSION, intArrayOf(1))
        if (openResp == null || (openResp.code != RESP_OK && openResp.code != RESP_SESSION_ALREADY_OPEN)) {
            close()
            return false
        }

        // Step 2: Sony SDIO PC Remote handshake (0x9201 / 0x9202)
        if (device.vendorId == VENDOR_SONY) {
            val p1 = sendPtpCommand(OP_SONY_SDIO_CONNECT, intArrayOf(1, 0, 0))
            val p2 = sendPtpCommand(OP_SONY_SDIO_CONNECT, intArrayOf(2, 0, 0))
            val ext = sendPtpCommand(OP_SONY_GET_EXT_DEVICE_INFO, intArrayOf(0x012C))
                ?.takeIf { it.code == RESP_OK }
                ?: sendPtpCommand(OP_SONY_GET_EXT_DEVICE_INFO, intArrayOf(0x00C8))
            val p3 = sendPtpCommand(OP_SONY_SDIO_CONNECT, intArrayOf(3, 0, 0))

            isSonyVendorHandshakeOk = (p1?.code == RESP_OK || p1?.code == RESP_SESSION_ALREADY_OPEN) &&
                (p2?.code == RESP_OK) &&
                (ext?.code == RESP_OK) &&
                (p3?.code == RESP_OK)

            if (!isSonyVendorHandshakeOk) {
                // Camera is likely Sony in MTP mode rather than PC Remote; release cleanly for MtpDevice fallback
                close()
                return false
            }

            // Warm up Sony property table once
            sendPtpCommand(OP_SONY_GET_ALL_DEVICE_PROP_INFO, intArrayOf())
        }

        return isSonyVendorHandshakeOk
    }

    /**
     * Checks interrupt events and Sony ObjectInMemory (0xD215) to detect and pull
     * a newly captured JPEG photo from the camera RAM buffer (0xFFFFC001).
     */
    fun pollAndDownloadCapturedJpeg(outputDir: File): File? {
        if (!isConnected || !isSonyVendorHandshakeOk) return null

        var targetHandle: Int? = null

        // 1. Check interrupt endpoint for ObjectAdded / SDIE_ObjectAdded (0xC201 / 0x4002)
        val intEp = intrIn
        val conn = connection
        if (intEp != null && conn != null) {
            val evtBuf = ByteArray(maxOf(intEp.maxPacketSize, 32))
            val evtRead = conn.bulkTransfer(intEp, evtBuf, evtBuf.size, 60)
            if (evtRead >= 12) {
                val bb = ByteBuffer.wrap(evtBuf, 0, evtRead).order(ByteOrder.LITTLE_ENDIAN)
                val type = bb.getShort(4).toInt() and 0xFFFF
                val code = bb.getShort(6).toInt() and 0xFFFF
                if (type == TYPE_EVENT && (code == EVT_SONY_OBJECT_ADDED || code == EVT_PTP_OBJECT_ADDED)) {
                    targetHandle = if (evtRead >= 16) bb.getInt(12) else HANDLE_SONY_RAM_OBJECT
                }
            }
        }

        // 2. Poll Sony ObjectInMemory (0xD215) safely (>= 0x8000 means buffer is ready)
        if (targetHandle == null) {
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

        // Half-press S1 (autofocus)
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

        // Fallback to standard PTP InitiateCapture
        val fallback = sendPtpCommand(OP_INITIATE_CAPTURE, intArrayOf(0, 0))
        return fallback?.code == RESP_OK
    }

    private fun readSonyObjectInMemoryFlag(): Int? {
        // Method A: Direct GetDevicePropValue (0x1015) for 0xD215
        val direct = sendPtpCommand(OP_GET_DEVICE_PROP_VALUE, intArrayOf(PROP_OBJECT_IN_MEMORY))
        if (direct != null && direct.code == RESP_OK && direct.data.size >= 2) {
            val bb = ByteBuffer.wrap(direct.data).order(ByteOrder.LITTLE_ENDIAN)
            return if (direct.data.size >= 4) bb.getInt(0) else (bb.getShort(0).toInt() and 0xFFFF)
        }

        // Method B: Parse SDIOGetAllDevicePropInfo (0x9209) property list for 0xD215
        val allProps = sendPtpCommand(OP_SONY_GET_ALL_DEVICE_PROP_INFO, intArrayOf(), timeoutMs = 4000)
        if (allProps != null && allProps.code == RESP_OK && allProps.data.size >= 16) {
            return extractObjectInMemoryFromAllProps(allProps.data)
        }
        return null
    }

    private fun extractObjectInMemoryFromAllProps(data: ByteArray): Int? {
        if (data.size < 8) return null
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val count = bb.getLong(0).coerceAtMost(512L).toInt()
        var pos = 8
        for (i in 0 until count) {
            if (pos + 6 > data.size) break
            val propCode = bb.getShort(pos).toInt() and 0xFFFF
            val dataType = bb.getShort(pos + 2).toInt() and 0xFFFF
            pos += 6 // propCode (2) + dataType (2) + getSet (1) + isEnable (1)

            val valSize = ptpDataTypeByteSize(dataType, data, pos) ?: break
            val defaultStart = pos
            pos += valSize
            val currentStart = pos
            val curSize = ptpDataTypeByteSize(dataType, data, pos) ?: break
            pos += curSize

            if (propCode == PROP_OBJECT_IN_MEMORY && currentStart + 2 <= data.size) {
                return if (curSize >= 4) {
                    bb.getInt(currentStart)
                } else {
                    bb.getShort(currentStart).toInt() and 0xFFFF
                }
            }

            // Skip form flag & form enumeration/range
            if (pos >= data.size) break
            val formFlag = data[pos].toInt() and 0xFF
            pos += 1
            when (formFlag) {
                1 -> { // Range: min, max, step
                    repeat(3) {
                        val s = ptpDataTypeByteSize(dataType, data, pos) ?: return null
                        pos += s
                    }
                }
                2 -> { // Enum: uint16 count + N values
                    if (pos + 2 > data.size) return null
                    val enumCount = bb.getShort(pos).toInt() and 0xFFFF
                    pos += 2
                    repeat(enumCount) {
                        val s = ptpDataTypeByteSize(dataType, data, pos) ?: return null
                        pos += s
                    }
                }
                else -> {
                    // Sony sometimes appends an extra Sony-specific form byte when formFlag == 0
                    if (defaultStart == currentStart) Unit
                }
            }
        }
        return null
    }

    private fun ptpDataTypeByteSize(dataType: Int, data: ByteArray, pos: Int): Int? {
        return when (dataType) {
            0x0001, 0x0002 -> 1 // INT8 / UINT8
            0x0003, 0x0004 -> 2 // INT16 / UINT16
            0x0005, 0x0006 -> 4 // INT32 / UINT32
            0x0007, 0x0008 -> 8 // INT64 / UINT64
            0x0009, 0x000A -> 16 // INT128 / UINT128
            0xFFFF -> { // PTP String: 1 byte numChars + numChars * 2 bytes
                if (pos >= data.size) return null
                val chars = data[pos].toInt() and 0xFF
                1 + chars * 2
            }
            else -> null
        }
    }

    private fun parseObjectInfoFilename(data: ByteArray): String {
        // PTP ObjectInfo puts Filename string at offset 52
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
        val conn = connection ?: return null
        val outEp = bulkOut ?: return null
        val inEp = bulkIn ?: return null

        val transaction = txId.getAndIncrement()
        val cmdLen = 12 + params.size * 4
        val cmdBuf = ByteBuffer.allocate(cmdLen).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(cmdLen)
            putShort(TYPE_COMMAND.toShort())
            putShort(opCode.toShort())
            putInt(transaction)
            params.forEach { putInt(it) }
        }.array()

        if (conn.bulkTransfer(outEp, cmdBuf, cmdBuf.size, timeoutMs) != cmdBuf.size) {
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
            if (conn.bulkTransfer(outEp, dataBuf, dataBuf.size, timeoutMs) != dataBuf.size) {
                return null
            }
        }

        var payloadBytes = ByteArray(0)
        val chunkSize = maxOf(inEp.maxPacketSize, 32768)
        val readBuf = ByteArray(chunkSize)

        while (true) {
            val firstRead = conn.bulkTransfer(inEp, readBuf, readBuf.size, timeoutMs)
            if (firstRead < 12) return null

            val headerBb = ByteBuffer.wrap(readBuf, 0, firstRead).order(ByteOrder.LITTLE_ENDIAN)
            val totalLen = headerBb.getInt(0).toLong() and 0xFFFFFFFFL
            val containerType = headerBb.getShort(4).toInt() and 0xFFFF
            val containerCode = headerBb.getShort(6).toInt() and 0xFFFF

            val bodyStream = ByteArrayOutputStream()
            val initialPayloadLen = (firstRead - 12).coerceAtLeast(0)
            if (initialPayloadLen > 0) {
                bodyStream.write(readBuf, 12, initialPayloadLen)
            }

            var accumulated = firstRead.toLong()
            while (accumulated < totalLen) {
                val more = conn.bulkTransfer(inEp, readBuf, readBuf.size, timeoutMs)
                if (more <= 0) return null
                bodyStream.write(readBuf, 0, more)
                accumulated += more.toLong()
            }

            when (containerType) {
                TYPE_DATA -> {
                    payloadBytes = bodyStream.toByteArray()
                    // Continue loop to read the trailing Response container
                }
                TYPE_RESPONSE -> {
                    return PtpResponse(
                        code = containerCode,
                        data = payloadBytes
                    )
                }
                else -> return null
            }
        }
    }

    fun close() {
        val conn = connection
        val iface = usbInterface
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

        private const val OP_OPEN_SESSION = 0x1002
        private const val OP_GET_OBJECT_INFO = 0x1008
        private const val OP_GET_OBJECT = 0x1009
        private const val OP_INITIATE_CAPTURE = 0x100E
        private const val OP_GET_DEVICE_PROP_VALUE = 0x1015

        private const val OP_SONY_SDIO_CONNECT = 0x9201
        private const val OP_SONY_GET_EXT_DEVICE_INFO = 0x9202
        private const val OP_SONY_SET_CONTROL_DEVICE = 0x9207
        private const val OP_SONY_GET_ALL_DEVICE_PROP_INFO = 0x9209

        private const val PROP_OBJECT_IN_MEMORY = 0xD215
        private const val CTRL_SHUTTER_HALF = 0xD2C1
        private const val CTRL_SHUTTER_FULL = 0xD2C2

        private const val EVT_PTP_OBJECT_ADDED = 0x4002
        private const val EVT_SONY_OBJECT_ADDED = 0xC201

        private const val HANDLE_SONY_RAM_OBJECT = 0xFFFFC001.toInt()
        private const val FORMAT_EXIF_JPEG = 0x3801

        private const val RESP_OK = 0x2001
        private const val RESP_SESSION_ALREADY_OPEN = 0x201E
    }
}
