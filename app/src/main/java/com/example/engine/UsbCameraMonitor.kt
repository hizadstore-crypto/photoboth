package com.example.engine

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.mtp.MtpConstants
import android.mtp.MtpDevice
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

enum class UsbConnectionMode(val label: String) {
    DISCONNECTED("Terputus"),
    PERMISSION_REQUIRED("Menunggu Izin USB"),
    MASS_STORAGE_UNSUPPORTED("Mode Mass Storage (Salah Mode)"),
    SONY_PC_REMOTE("Sony PC Remote (Live View & PTP Aktif)"),
    MTP_GALLERY("Mode MTP (Hanya Tarik Foto SD — Tanpa Live View)")
}

data class UsbCameraState(
    val isConnected: Boolean = false,
    val hasPermission: Boolean = false,
    val isPcRemoteReady: Boolean = false,
    val isLiveViewActive: Boolean = false,
    val connectionMode: UsbConnectionMode = UsbConnectionMode.DISCONNECTED,
    val deviceName: String = "",
    val vendorName: String = "",
    val detectedUsbCount: Int = 0,
    val handshakeDiagnostic: String = "",
    val liveViewDiagnostic: String = "",
    val statusMessage: String = "Hubungkan Sony A6400 via kabel USB-C OTG (set USB Connection = PC Remote)",
    val pulledCount: Int = 0
)

/**
 * Monitors Sony A6400 / DSLR / mirrorless cameras over USB-C OTG:
 * 1. Tries Sony PC Remote (PTP 0x9201/0x9202 + Live View 0xFFFFC002 + 0xD215/0xFFFFC001) first.
 * 2. Falls back to standard Android MtpDevice when the camera is in MTP mode (no live view).
 * 3. Reports exact handshake & USB diagnostics so the user knows immediately if Sony is still on MTP/Auto.
 */
class UsbCameraMonitor(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _state = MutableStateFlow(UsbCameraState())
    val state: StateFlow<UsbCameraState> = _state.asStateFlow()

    private val _liveViewFrame = MutableStateFlow<Bitmap?>(null)
    val liveViewFrame: StateFlow<Bitmap?> = _liveViewFrame.asStateFlow()

    private var registered = false
    private var pollJob: Job? = null
    private var watchJob: Job? = null
    private val connectionMutex = Mutex()
    private var activeSonyClient: SonyPtpUsbClient? = null
    private var activeDeviceId: Int? = null
    private var lastAutoPromptedDeviceId: Int? = null
    private var onNewPhotoCallback: (suspend (File) -> Unit)? = null
    private val seenHandles = HashSet<Int>()

    private val incomingDir: File
        get() = File(context.filesDir, "incoming").apply { mkdirs() }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    lastAutoPromptedDeviceId = null
                    scanConnectedCameras(autoPromptPermission = true)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    lastAutoPromptedDeviceId = null
                    activeDeviceId = null
                    _liveViewFrame.value = null
                    scanConnectedCameras(autoPromptPermission = false)
                }
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted) {
                        scanConnectedCameras(autoPromptPermission = false)
                    } else {
                        _state.value = _state.value.copy(
                            hasPermission = false,
                            connectionMode = UsbConnectionMode.PERMISSION_REQUIRED,
                            statusMessage = "Izin USB OTG ditolak. Ketuk Sambung Ulang lalu pilih Izinkan."
                        )
                    }
                }
            }
        }
    }

    fun startMonitoring(onNewPhoto: suspend (File) -> Unit) {
        onNewPhotoCallback = onNewPhoto
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(ACTION_USB_PERMISSION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(usbReceiver, filter)
            }
            registered = true
        }
        scanConnectedCameras(autoPromptPermission = true)

        if (watchJob?.isActive != true) {
            watchJob = scope.launch(Dispatchers.IO) {
                while (isActive) {
                    delay(2000L)
                    val manager = usbManager ?: continue
                    val count = manager.deviceList.size
                    val cam = findCameraDevice(manager)
                    if (cam == null && activeDeviceId != null) {
                        activeDeviceId = null
                        lastAutoPromptedDeviceId = null
                        _liveViewFrame.value = null
                        scanConnectedCameras(autoPromptPermission = false)
                    } else if (cam != null && cam.deviceId != activeDeviceId && pollJob?.isActive != true) {
                        scanConnectedCameras(autoPromptPermission = true)
                    } else if (count != _state.value.detectedUsbCount && pollJob?.isActive != true) {
                        scanConnectedCameras(autoPromptPermission = false)
                    }
                }
            }
        }
    }

    fun stopMonitoring() {
        watchJob?.cancel()
        watchJob = null
        pollJob?.cancel()
        pollJob = null
        activeSonyClient?.close()
        activeSonyClient = null
        activeDeviceId = null
        _liveViewFrame.value = null
        if (registered) {
            runCatching { context.unregisterReceiver(usbReceiver) }
            registered = false
        }
    }

    fun scanConnectedCameras(autoPromptPermission: Boolean = false) {
        val manager = usbManager ?: run {
            _state.value = UsbCameraState(
                statusMessage = "USB Host OTG tidak didukung perangkat tablet ini"
            )
            return
        }

        val allDevices = manager.deviceList.values.toList()
        val usbCount = allDevices.size
        val cameraDevice = findCameraDevice(manager)

        if (cameraDevice == null) {
            pollJob?.cancel()
            pollJob = null
            activeSonyClient?.close()
            activeSonyClient = null
            activeDeviceId = null
            _liveViewFrame.value = null

            val otherDeviceHint = if (usbCount > 0) {
                val names = allDevices.joinToString(", ") {
                    it.productName ?: "VID:0x${it.vendorId.toString(16)}"
                }
                "Terdeteksi $usbCount perangkat USB ($names), tapi bukan mode kamera PTP/MTP."
            } else {
                "Port USB kosong (0 perangkat). Cek kabel USB-C OTG data, aktifkan OTG di Setelan tablet, dan nyalakan Sony A6400."
            }
            _state.value = UsbCameraState(
                isConnected = false,
                hasPermission = false,
                isPcRemoteReady = false,
                isLiveViewActive = false,
                connectionMode = UsbConnectionMode.DISCONNECTED,
                detectedUsbCount = usbCount,
                statusMessage = otherDeviceHint
            )
            return
        }

        val vendor = vendorLabel(cameraDevice.vendorId)
        val model = cameraDevice.productName?.takeIf { it.isNotBlank() } ?: cameraDevice.deviceName
        val isMassStorageOnly = isMassStorageWithoutImaging(cameraDevice)

        if (isMassStorageOnly) {
            pollJob?.cancel()
            pollJob = null
            activeSonyClient?.close()
            activeSonyClient = null
            _liveViewFrame.value = null
            _state.value = UsbCameraState(
                isConnected = true,
                hasPermission = manager.hasPermission(cameraDevice),
                isPcRemoteReady = false,
                isLiveViewActive = false,
                connectionMode = UsbConnectionMode.MASS_STORAGE_UNSUPPORTED,
                deviceName = model,
                vendorName = vendor,
                detectedUsbCount = usbCount,
                statusMessage = "$vendor $model terbaca sebagai Mass Storage! Ubah di kamera: MENU → Setup → USB Connection → PC Remote."
            )
            return
        }

        val permitted = manager.hasPermission(cameraDevice)
        if (!permitted) {
            pollJob?.cancel()
            pollJob = null
            activeSonyClient?.close()
            activeSonyClient = null
            _liveViewFrame.value = null
            _state.value = _state.value.copy(
                isConnected = true,
                hasPermission = false,
                isPcRemoteReady = false,
                isLiveViewActive = false,
                connectionMode = UsbConnectionMode.PERMISSION_REQUIRED,
                deviceName = model,
                vendorName = vendor,
                detectedUsbCount = usbCount,
                statusMessage = "$vendor $model terdeteksi — ketuk 'Sambung Ulang / Izin USB' lalu pilih Izinkan."
            )
            if (autoPromptPermission && lastAutoPromptedDeviceId != cameraDevice.deviceId) {
                lastAutoPromptedDeviceId = cameraDevice.deviceId
                issuePermissionDialog(manager, cameraDevice)
            }
            return
        }

        activeDeviceId = cameraDevice.deviceId
        if (pollJob?.isActive == true) {
            return
        }

        _state.value = _state.value.copy(
            isConnected = true,
            hasPermission = true,
            deviceName = model,
            vendorName = vendor,
            detectedUsbCount = usbCount,
            statusMessage = "Menghubungkan $vendor $model..."
        )
        startCameraPolling(manager, cameraDevice, vendor, model)
    }

    fun requestUsbPermission() {
        val manager = usbManager ?: return
        val cameraDevice = findCameraDevice(manager) ?: run {
            scanConnectedCameras(autoPromptPermission = false)
            return
        }
        if (manager.hasPermission(cameraDevice)) {
            scope.launch(Dispatchers.IO) {
                connectionMutex.withLock {
                    pollJob?.cancelAndJoin()
                    pollJob = null
                    activeSonyClient?.close()
                    activeSonyClient = null
                    _liveViewFrame.value = null
                }
                scanConnectedCameras(autoPromptPermission = false)
            }
            return
        }
        issuePermissionDialog(manager, cameraDevice)
    }

    suspend fun triggerRemoteShutter(): Boolean {
        val client = activeSonyClient ?: return false
        return client.triggerShutter()
    }

    private fun issuePermissionDialog(manager: UsbManager, device: UsbDevice) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(
            context,
            0,
            Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
            flags
        )
        manager.requestPermission(device, pi)
    }

    private fun startCameraPolling(
        manager: UsbManager,
        device: UsbDevice,
        vendor: String,
        model: String
    ) {
        val prevJob = pollJob
        seenHandles.clear()
        _liveViewFrame.value = null

        pollJob = scope.launch(Dispatchers.IO) {
            if (prevJob != null) {
                prevJob.cancelAndJoin()
                delay(150L)
            }
            var handshakeDiag = ""

            // 1. Try Sony PC Remote PTP first (required for Live View + live shooting on Sony A6400)
            if (device.vendorId == VENDOR_SONY && hasStillImageInterface(device)) {
                val sonyClient = SonyPtpUsbClient(manager, device)
                val pcRemoteOk = sonyClient.openAndHandshake()
                handshakeDiag = sonyClient.lastHandshakeDetail

                if (pcRemoteOk) {
                    activeSonyClient = sonyClient
                    _state.value = _state.value.copy(
                        isConnected = true,
                        hasPermission = true,
                        isPcRemoteReady = true,
                        isLiveViewActive = false,
                        connectionMode = UsbConnectionMode.SONY_PC_REMOTE,
                        deviceName = model,
                        vendorName = vendor,
                        handshakeDiagnostic = handshakeDiag,
                        liveViewDiagnostic = sonyClient.lastLiveViewDiagnostic,
                        statusMessage = "$vendor $model terhubung (PC Remote) — Live View & Shutter aktif!"
                    )
                    try {
                        var tick = 0
                        while (isActive && sonyClient.isConnected) {
                            // Stream Live View frame
                            if (sonyClient.liveViewSupported) {
                                val frame = sonyClient.pollLiveViewBitmap()
                                if (frame != null) {
                                    _liveViewFrame.value = frame
                                    if (!_state.value.isLiveViewActive || _state.value.liveViewDiagnostic != sonyClient.lastLiveViewDiagnostic) {
                                        _state.value = _state.value.copy(
                                            isLiveViewActive = true,
                                            liveViewDiagnostic = sonyClient.lastLiveViewDiagnostic
                                        )
                                    }
                                } else if (_state.value.liveViewDiagnostic != sonyClient.lastLiveViewDiagnostic) {
                                    _state.value = _state.value.copy(
                                        liveViewDiagnostic = sonyClient.lastLiveViewDiagnostic
                                    )
                                }
                            } else if (_state.value.liveViewDiagnostic != sonyClient.lastLiveViewDiagnostic) {
                                _state.value = _state.value.copy(
                                    liveViewDiagnostic = sonyClient.lastLiveViewDiagnostic
                                )
                            }

                            // Check interrupt endpoint every 4th loop, full property table every 12th loop
                            if (tick % 4 == 0) {
                                val newPhoto = sonyClient.pollAndDownloadCapturedJpeg(
                                    outputDir = incomingDir,
                                    checkPropertyTable = (tick % 12 == 0)
                                )
                                if (newPhoto != null && newPhoto.exists() && newPhoto.length() > 1024L) {
                                    _state.value = _state.value.copy(
                                        pulledCount = _state.value.pulledCount + 1,
                                        statusMessage = "Foto baru masuk dari $model: ${newPhoto.name}"
                                    )
                                    onNewPhotoCallback?.invoke(newPhoto)
                                }
                            }
                            tick++
                            delay(55L)
                        }
                    } catch (e: Exception) {
                        _state.value = _state.value.copy(
                            isConnected = false,
                            isPcRemoteReady = false,
                            isLiveViewActive = false,
                            connectionMode = UsbConnectionMode.DISCONNECTED,
                            statusMessage = "Koneksi PC Remote $model terputus: ${e.message}"
                        )
                    } finally {
                        _liveViewFrame.value = null
                        sonyClient.close()
                        if (activeSonyClient === sonyClient) {
                            activeSonyClient = null
                        }
                    }
                    return@launch
                } else {
                    sonyClient.close()
                }
            }

            // 2. Fallback to standard Android MtpDevice (MTP mode does NOT expose Live View on Sony)
            val connection = manager.openDevice(device)
            if (connection == null) {
                _state.value = _state.value.copy(
                    isConnected = false,
                    isPcRemoteReady = false,
                    isLiveViewActive = false,
                    connectionMode = UsbConnectionMode.DISCONNECTED,
                    handshakeDiagnostic = handshakeDiag,
                    statusMessage = "Gagal membuka port USB $vendor $model. Cabut & colok ulang kabel OTG."
                )
                return@launch
            }

            val mtp = MtpDevice(device)
            if (!mtp.open(connection)) {
                connection.close()
                _state.value = _state.value.copy(
                    isPcRemoteReady = false,
                    isLiveViewActive = false,
                    connectionMode = UsbConnectionMode.DISCONNECTED,
                    handshakeDiagnostic = handshakeDiag,
                    statusMessage = "Gagal membuka sesi MTP/PTP pada $vendor $model. Di Sony A6400 atur: MENU → Setup → USB Connection → PC Remote."
                )
                return@launch
            }

            _state.value = _state.value.copy(
                isConnected = true,
                hasPermission = true,
                isPcRemoteReady = false,
                isLiveViewActive = false,
                connectionMode = UsbConnectionMode.MTP_GALLERY,
                deviceName = model,
                vendorName = vendor,
                handshakeDiagnostic = handshakeDiag,
                statusMessage = if (device.vendorId == VENDOR_SONY) {
                    when {
                        handshakeDiag.contains("OpenSession=TIMEOUT/NULL") ->
                            "$vendor $model terhubung ke MTP sementara karena sesi PC Remote USB sempat tertahan. Matikan-nyalakan kamera atau cabut-colok kabel USB lalu ketuk Sambung Ulang."
                        handshakeDiag.contains("0x2005") ->
                            "$vendor $model masih dalam mode MTP (Sony tidak mengirim Live View di mode MTP). Ubah USB Connection di Sony ke PC Remote lalu ketuk Sambung Ulang."
                        else ->
                            "$vendor $model masuk mode MTP sementara ($handshakeDiag). Pastikan USB Connection di Sony = PC Remote lalu ketuk Sambung Ulang."
                    }
                } else {
                    "$vendor $model terhubung (MTP) — memantau foto baru"
                }
            )

            try {
                val storageIds = mtp.storageIds ?: intArrayOf()
                for (sid in storageIds) {
                    val handles = mtp.getObjectHandles(sid, MtpConstants.FORMAT_EXIF_JPEG, 0) ?: continue
                    handles.forEach { seenHandles.add(it) }
                }

                while (isActive) {
                    val currentStorages = mtp.storageIds ?: intArrayOf()
                    for (sid in currentStorages) {
                        val handles = mtp.getObjectHandles(sid, MtpConstants.FORMAT_EXIF_JPEG, 0) ?: continue
                        for (handle in handles) {
                            if (seenHandles.contains(handle)) continue
                            seenHandles.add(handle)
                            val objInfo = mtp.getObjectInfo(handle)
                            val fileName = objInfo?.name ?: "USB_${System.currentTimeMillis()}.jpg"
                            val outFile = File(incomingDir, "USB_${System.currentTimeMillis()}_$fileName")
                            if (mtp.importFile(handle, outFile.absolutePath) && outFile.exists() && outFile.length() > 1024L) {
                                _state.value = _state.value.copy(
                                    pulledCount = _state.value.pulledCount + 1,
                                    statusMessage = "Foto baru ditarik dari USB: $fileName"
                                )
                                onNewPhotoCallback?.invoke(outFile)
                            }
                        }
                    }
                    delay(1500L)
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isConnected = false,
                    isPcRemoteReady = false,
                    isLiveViewActive = false,
                    connectionMode = UsbConnectionMode.DISCONNECTED,
                    statusMessage = "Koneksi USB kamera terputus: ${e.message}"
                )
            } finally {
                runCatching { mtp.close() }
            }
        }
    }

    private fun findCameraDevice(manager: UsbManager): UsbDevice? {
        return manager.deviceList.values.firstOrNull { isLikelyCamera(it) }
    }

    private fun hasStillImageInterface(device: UsbDevice): Boolean {
        for (i in 0 until device.interfaceCount) {
            if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE) {
                return true
            }
        }
        return false
    }

    private fun isMassStorageWithoutImaging(device: UsbDevice): Boolean {
        var hasMassStorage = false
        var hasStillImage = false
        for (i in 0 until device.interfaceCount) {
            when (device.getInterface(i).interfaceClass) {
                UsbConstants.USB_CLASS_MASS_STORAGE -> hasMassStorage = true
                UsbConstants.USB_CLASS_STILL_IMAGE -> hasStillImage = true
            }
        }
        return hasMassStorage && !hasStillImage
    }

    private fun isLikelyCamera(device: UsbDevice): Boolean {
        if (device.vendorId in KNOWN_CAMERA_VENDORS) return true
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE) {
                return true
            }
        }
        return false
    }

    private fun vendorLabel(vendorId: Int): String = when (vendorId) {
        0x054C -> "Sony"
        0x04A9 -> "Canon"
        0x04B0 -> "Nikon"
        0x04CB -> "Fujifilm"
        0x04DA -> "Panasonic"
        else -> "Kamera USB"
    }

    companion object {
        private const val VENDOR_SONY = 0x054C
        private const val ACTION_USB_PERMISSION = "com.example.lensabooth.USB_PERMISSION"
        private val KNOWN_CAMERA_VENDORS = setOf(0x054C, 0x04A9, 0x04B0, 0x04CB, 0x04DA)
    }
}
