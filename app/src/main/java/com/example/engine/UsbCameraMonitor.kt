package com.example.engine

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.mtp.MtpConstants
import android.mtp.MtpDevice
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class UsbCameraState(
    val isConnected: Boolean = false,
    val hasPermission: Boolean = false,
    val deviceName: String = "",
    val vendorName: String = "",
    val statusMessage: String = "Belum ada kamera USB/OTG terdeteksi",
    val pulledCount: Int = 0
)

/**
 * Automatically detects connected Sony A6400 / DSLR / mirrorless cameras over USB-C OTG
 * (PTP/MTP Still Imaging class) and imports newly shot photos automatically when permitted.
 */
class UsbCameraMonitor(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _state = MutableStateFlow(UsbCameraState())
    val state: StateFlow<UsbCameraState> = _state.asStateFlow()

    private var registered = false
    private var pollJob: Job? = null
    private var onNewPhotoCallback: (suspend (File) -> Unit)? = null
    private val seenHandles = HashSet<Int>()

    private val incomingDir: File
        get() = File(context.filesDir, "incoming").apply { mkdirs() }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED,
                ACTION_USB_PERMISSION -> {
                    scanConnectedCameras()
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
                context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(usbReceiver, filter)
            }
            registered = true
        }
        scanConnectedCameras()
    }

    fun stopMonitoring() {
        pollJob?.cancel()
        pollJob = null
        if (registered) {
            runCatching { context.unregisterReceiver(usbReceiver) }
            registered = false
        }
    }

    fun scanConnectedCameras() {
        val manager = usbManager ?: run {
            _state.value = UsbCameraState(statusMessage = "USB Host OTG tidak didukung perangkat ini")
            return
        }

        val cameraDevice = manager.deviceList.values.firstOrNull { isLikelyCamera(it) }
        if (cameraDevice == null) {
            pollJob?.cancel()
            pollJob = null
            _state.value = UsbCameraState(
                isConnected = false,
                statusMessage = "Hubungkan kamera Sony A6400 via kabel USB-C OTG (mode MTP/PC Remote)"
            )
            return
        }

        val vendor = vendorLabel(cameraDevice.vendorId)
        val model = cameraDevice.productName ?: cameraDevice.deviceName
        val permitted = manager.hasPermission(cameraDevice)

        _state.value = _state.value.copy(
            isConnected = true,
            hasPermission = permitted,
            deviceName = model,
            vendorName = vendor,
            statusMessage = if (permitted) {
                "$vendor $model terhubung — memantau foto baru"
            } else {
                "$vendor $model terdeteksi — ketuk Sambung Ulang untuk izin USB"
            }
        )

        if (permitted) {
            startMtpPolling(manager, cameraDevice)
        }
    }

    fun requestUsbPermission() {
        val manager = usbManager ?: return
        val cameraDevice = manager.deviceList.values.firstOrNull { isLikelyCamera(it) } ?: run {
            scanConnectedCameras()
            return
        }
        if (manager.hasPermission(cameraDevice)) {
            scanConnectedCameras()
            return
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val pi = PendingIntent.getBroadcast(
            context,
            0,
            Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
            flags
        )
        manager.requestPermission(cameraDevice, pi)
    }

    private fun startMtpPolling(manager: UsbManager, device: UsbDevice) {
        pollJob?.cancel()
        seenHandles.clear()
        pollJob = scope.launch(Dispatchers.IO) {
            val connection = manager.openDevice(device) ?: return@launch
            val mtp = MtpDevice(device)
            if (!mtp.open(connection)) {
                connection.close()
                _state.value = _state.value.copy(
                    statusMessage = "Kamera terhubung, tetapi mode MTP tidak terbuka. Pastikan USB mode kamera = MTP."
                )
                return@launch
            }

            try {
                // Snapshot existing JPEG object handles first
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
                    statusMessage = "Koneksi USB kamera terputus: ${e.message}"
                )
            } finally {
                runCatching { mtp.close() }
            }
        }
    }

    private fun isLikelyCamera(device: UsbDevice): Boolean {
        if (device.vendorId in KNOWN_CAMERA_VENDORS) return true
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE ||
                iface.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
            ) {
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
        private const val ACTION_USB_PERMISSION = "com.example.lensabooth.USB_PERMISSION"
        private val KNOWN_CAMERA_VENDORS = setOf(0x054C, 0x04A9, 0x04B0, 0x04CB, 0x04DA)
    }
}
