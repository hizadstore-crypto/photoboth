package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CameraSource
import com.example.data.model.OperationMode
import com.example.data.model.PhotoFilter
import com.example.ui.BoothUiState
import com.example.ui.components.PinPadDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StudioTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min

@Composable
fun BoothCaptureScreen(
    uiState: BoothUiState,
    onCapturedFile: (File) -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onToggleFrontCamera: () -> Unit,
    onSelectFilter: (PhotoFilter) -> Unit,
    onReconnectCamera: () -> Unit,
    onOpenGallery: () -> Unit,
    onExitToHome: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportPhotoUri(uri)
    }

    var countdownRemaining by remember { mutableIntStateOf(0) }
    var showFlash by remember { mutableStateOf(false) }
    var showExitPinDialog by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraResetTrigger by remember { mutableIntStateOf(0) }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            isPinchToZoomEnabled = true
            isTapToFocusEnabled = true
        }
    }

    fun triggerTabletCapture() {
        if (uiState.isProcessingPhoto || countdownRemaining > 0) return
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        val useCountdown = uiState.settings.operationMode == OperationMode.SELF_SERVICE &&
            uiState.settings.countdownSeconds > 0

        scope.launch {
            if (useCountdown) {
                for (sec in uiState.settings.countdownSeconds downTo 1) {
                    countdownRemaining = sec
                    delay(1000L)
                }
                countdownRemaining = 0
            }

            showFlash = true
            val outDir = File(context.filesDir, "incoming").apply { mkdirs() }
            val photoFile = File(outDir, "CAM_${System.currentTimeMillis()}.jpg")
            val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

            runCatching {
                cameraController.takePicture(
                    outputOptions,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            cameraError = null
                            onCapturedFile(photoFile)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            cameraError = "Gagal mengambil foto: ${exception.localizedMessage ?: "Kamera belum siap"}"
                        }
                    }
                )
            }.onFailure { err ->
                cameraError = "Kamera belum siap: ${err.localizedMessage}"
            }

            delay(180L)
            showFlash = false
        }
    }

    LaunchedEffect(uiState.settings.cameraSource) {
        if (uiState.settings.cameraSource == CameraSource.TABLET_CAMERA && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Hoist the camera stage with movableContentOf so orientation changes never tear down CameraX
    val sharedStageContent = remember {
        movableContentOf<BoothUiState, Boolean, String?, Int> { state, granted, err, resetKey ->
            Box(modifier = Modifier.fillMaxSize()) {
                CameraStageArea(
                    uiState = state,
                    hasCameraPermission = granted,
                    cameraController = cameraController,
                    cameraError = err,
                    resetKey = resetKey,
                    onCameraError = { cameraError = it },
                    onRetryCamera = {
                        cameraError = null
                        cameraResetTrigger++
                    },
                    onRequestCameraPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onReconnectCamera = onReconnectCamera,
                    onImportPhotoClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                BoothTopHud(
                    uiState = state,
                    onBack = {
                        if (state.settings.kioskModeEnabled && state.settings.pinLockEnabled) {
                            showExitPinDialog = true
                        } else {
                            onExitToHome()
                        }
                    },
                    onOpenGallery = onOpenGallery
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 700.dp

        if (isLandscape) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    sharedStageContent(uiState, hasCameraPermission, cameraError, cameraResetTrigger)
                }

                BoothControlsPanel(
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight(),
                    uiState = uiState,
                    isVertical = true,
                    onShutterClick = { triggerTabletCapture() },
                    onToggleFrontCamera = onToggleFrontCamera,
                    onSelectFilter = onSelectFilter,
                    onImportClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    sharedStageContent(uiState, hasCameraPermission, cameraError, cameraResetTrigger)
                }

                BoothControlsPanel(
                    modifier = Modifier.fillMaxWidth(),
                    uiState = uiState,
                    isVertical = false,
                    onShutterClick = { triggerTabletCapture() },
                    onToggleFrontCamera = onToggleFrontCamera,
                    onSelectFilter = onSelectFilter,
                    onImportClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }

        // Countdown Overlay for Self-Service Mode
        AnimatedVisibility(
            visible = countdownRemaining > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$countdownRemaining",
                        fontSize = 132.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditorialGold
                    )
                    Text(
                        text = "SENYUM KE KAMERA!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Shutter Flash Overlay
        AnimatedVisibility(
            visible = showFlash,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }

        // Processing Overlay
        if (uiState.isProcessingPhoto) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = EditorialGold)
                        Text(
                            text = "Memasang Bingkai Tema...",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = uiState.activeTheme?.name.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = EditorialGold
                        )
                    }
                }
            }
        }
    }

    if (showExitPinDialog) {
        PinPadDialog(
            title = "Keluar dari Mode Kiosk",
            expectedPin = uiState.settings.adminPin,
            onDismiss = { showExitPinDialog = false },
            onUnlocked = {
                showExitPinDialog = false
                onExitToHome()
            }
        )
    }
}

@Composable
private fun BoothTopHud(
    uiState: BoothUiState,
    onBack: () -> Unit,
    onOpenGallery: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.56f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("booth_back_button")
            ) {
                Icon(
                    imageVector = if (uiState.settings.kioskModeEnabled) Icons.Default.Lock else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali ke Beranda",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.activeSession?.eventName ?: "Sesi Photobooth",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${uiState.settings.operationMode.label} • ${uiState.activeTheme?.name.orEmpty()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EditorialGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val queueCount = uiState.stats.pending + uiState.stats.failed
            StatusPill(
                label = if (queueCount > 0) "Antre: $queueCount" else "Drive: ${uiState.stats.uploaded}",
                icon = Icons.Default.CloudQueue,
                tint = if (uiState.stats.failed > 0) StatusAmber else StudioTeal,
                onClick = if (uiState.settings.operationMode == OperationMode.OPERATOR) onOpenGallery else null
            )
            if (uiState.settings.operationMode == OperationMode.OPERATOR) {
                IconButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("booth_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = "Galeri Sesi",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraStageArea(
    uiState: BoothUiState,
    hasCameraPermission: Boolean,
    cameraController: LifecycleCameraController,
    cameraError: String?,
    resetKey: Int,
    onCameraError: (String?) -> Unit,
    onRetryCamera: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onReconnectCamera: () -> Unit,
    onImportPhotoClick: () -> Unit
) {
    when (uiState.settings.cameraSource) {
        CameraSource.TABLET_CAMERA -> {
            if (hasCameraPermission) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CameraXLivePreview(
                        useFrontCamera = uiState.settings.useFrontCamera,
                        cameraController = cameraController,
                        resetKey = resetKey,
                        aspectRatioPreset = uiState.activeTheme?.aspectRatioEnum ?: AspectRatioPreset.RATIO_3_2,
                        onError = onCameraError,
                        onRetry = onRetryCamera,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (!cameraError.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cameraError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onRetryCamera,
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Muat Ulang")
                                }
                            }
                        }
                    }
                }
            } else {
                ExternalCameraStatusCanvas(
                    icon = Icons.Default.CameraAlt,
                    title = "Izin Kamera Diperlukan",
                    subtitle = "Berikan izin kamera untuk menampilkan live view Kamera HP/Tablet, atau impor foto dari galeri.",
                    details = listOf("Sumber aktif: Kamera Tablet / HP (CameraX)"),
                    primaryLabel = "Berikan Izin Kamera",
                    onPrimaryClick = onRequestCameraPermission,
                    secondaryLabel = "Impor Foto (Uji Coba)",
                    onSecondaryClick = onImportPhotoClick,
                    latestPhotoPath = uiState.sessionPhotos.firstOrNull()?.processedPath
                )
            }
        }

        CameraSource.WATCH_FOLDER -> {
            ExternalCameraStatusCanvas(
                icon = Icons.Default.FolderOpen,
                title = "Mode Pantau Folder Aktif",
                subtitle = "Setiap foto baru yang masuk ke folder pantauan otomatis diberi frame, tampil di layar, dan masuk antrean Google Drive.",
                details = listOf(
                    "Folder: ${uiState.folderState.watchedPathLabel}",
                    "Status: ${if (uiState.folderState.isWatching) "Memantau Real-time" else "Terhenti"}",
                    "Foto terdeteksi sesi ini: ${uiState.folderState.detectedCount}"
                ),
                primaryLabel = "Impor Foto Manual / Uji",
                onPrimaryClick = onImportPhotoClick,
                secondaryLabel = "Segarkan Pemantau",
                onSecondaryClick = onReconnectCamera,
                latestPhotoPath = uiState.sessionPhotos.firstOrNull()?.processedPath
            )
        }

        CameraSource.WIFI_FTP -> {
            ExternalCameraStatusCanvas(
                icon = Icons.Default.Router,
                title = if (uiState.ftpState.isRunning) {
                    "Server FTP Sony A6400 Aktif"
                } else {
                    "Server FTP Terputus"
                },
                subtitle = "Atur di kamera Sony A6400: MENU → Network → Transfer/Remote → FTP Transfer ke alamat di bawah ini.",
                details = listOf(
                    "Host IP : ${uiState.ftpState.hostIp}   |   Port : ${uiState.ftpState.port}",
                    "User : ${uiState.settings.ftpUsername}   |   Pass : ${uiState.settings.ftpPassword}",
                    "Koneksi aktif: ${uiState.ftpState.activeConnections}   •   Foto diterima: ${uiState.ftpState.receivedFilesCount}",
                    uiState.ftpState.statusMessage
                ),
                primaryLabel = "Sambung Ulang FTP",
                onPrimaryClick = onReconnectCamera,
                secondaryLabel = "Impor Foto (Cadangan)",
                onSecondaryClick = onImportPhotoClick,
                latestPhotoPath = uiState.sessionPhotos.firstOrNull()?.processedPath
            )
        }

        CameraSource.USB_OTG -> {
            ExternalCameraStatusCanvas(
                icon = Icons.Default.Usb,
                title = if (uiState.usbState.isConnected) {
                    "${uiState.usbState.vendorName} ${uiState.usbState.deviceName}"
                } else {
                    "Menunggu Kamera USB / OTG"
                },
                subtitle = uiState.usbState.statusMessage,
                details = listOf(
                    "Status Koneksi: ${if (uiState.usbState.isConnected) "Terhubung" else "Terputus"}",
                    "Izin USB OTG: ${if (uiState.usbState.hasPermission) "Diizinkan" else "Belum Diizinkan"}",
                    "Foto ditarik dari kamera: ${uiState.usbState.pulledCount}"
                ),
                primaryLabel = "Sambung Ulang / Izin USB",
                onPrimaryClick = onReconnectCamera,
                secondaryLabel = "Impor Foto (Cadangan)",
                onSecondaryClick = onImportPhotoClick,
                latestPhotoPath = uiState.sessionPhotos.firstOrNull()?.processedPath
            )
        }
    }
}

@Composable
private fun ExternalCameraStatusCanvas(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    details: List<String>,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String,
    onSecondaryClick: () -> Unit,
    latestPhotoPath: String?
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E121A)),
        contentAlignment = Alignment.Center
    ) {
        if (!latestPhotoPath.isNullOrBlank() && File(latestPhotoPath).exists()) {
            AsyncImage(
                model = File(latestPhotoPath),
                contentDescription = "Foto terakhir sesi",
                contentScale = ContentScale.Crop,
                alpha = 0.20f,
                modifier = Modifier.fillMaxSize()
            )
        }

        Card(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 72.dp)
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(EditorialGold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = EditorialGold,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        details.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioTeal
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPrimaryClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("external_camera_primary_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditorialGold,
                            contentColor = EditorialGoldDeep
                        )
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(primaryLabel)
                    }
                    OutlinedButton(
                        onClick = onSecondaryClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("external_camera_secondary_btn")
                    ) {
                        Text(secondaryLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraXLivePreview(
    useFrontCamera: Boolean,
    cameraController: LifecycleCameraController,
    resetKey: Int,
    aspectRatioPreset: AspectRatioPreset,
    onError: (String?) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStreaming by remember { mutableStateOf(false) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            // COMPATIBLE (TextureView) composites reliably inside Jetpack Compose without black holes or orientation glitches
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    // Observe PreviewView stream state so we show a clean loading indicator until frames render
    DisposableEffect(previewView) {
        val observer = Observer<PreviewView.StreamState> { state ->
            isStreaming = state == PreviewView.StreamState.STREAMING
        }
        previewView.previewStreamState.observeForever(observer)
        onDispose {
            previewView.previewStreamState.removeObserver(observer)
        }
    }

    // Bind LifecycleCameraController to lifecycle and attach to PreviewView
    DisposableEffect(lifecycleOwner, cameraController, resetKey) {
        val executor = ContextCompat.getMainExecutor(context)
        try {
            previewView.controller = cameraController
            cameraController.bindToLifecycle(lifecycleOwner)
            cameraController.initializationFuture.addListener({
                runCatching {
                    val preferred = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val chosen = when {
                        cameraController.hasCamera(preferred) -> preferred
                        cameraController.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                        cameraController.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> null
                    }
                    if (chosen != null) {
                        cameraController.cameraSelector = chosen
                        onError(null)
                    } else {
                        onError("Tidak ada sensor kamera yang tersedia di perangkat ini.")
                    }
                }.onFailure { err ->
                    onError("Gagal menginisialisasi kamera: ${err.localizedMessage}")
                }
            }, executor)
        } catch (e: Exception) {
            onError("Gagal membuka kamera: ${e.localizedMessage}")
        }

        onDispose {
            runCatching {
                previewView.controller = null
                cameraController.unbind()
            }
        }
    }

    // Switch front/back lens smoothly without rebinding lifecycle
    LaunchedEffect(useFrontCamera, cameraController) {
        val executor = ContextCompat.getMainExecutor(context)
        cameraController.initializationFuture.addListener({
            runCatching {
                val target = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                if (cameraController.hasCamera(target)) {
                    cameraController.cameraSelector = target
                    onError(null)
                }
            }.onFailure { err ->
                onError("Gagal mengganti lensa kamera: ${err.localizedMessage}")
            }
        }, executor)
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { previewView },
            update = { view ->
                if (view.controller != cameraController) {
                    view.controller = cameraController
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle golden viewfinder crop frame matching active theme aspect ratio (3:2, 4:5, or 1:1)
        if (isStreaming) {
            ViewfinderCropGuide(
                aspectRatio = aspectRatioPreset.outputWidth.toFloat() / aspectRatioPreset.outputHeight.toFloat(),
                modifier = Modifier.fillMaxSize()
            )
        }

        // Loading indicator while camera sensor warms up
        if (!isStreaming) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = EditorialGold)
                Text(
                    text = "Menyiapkan Kamera...",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                OutlinedButton(onClick = onRetry) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Segarkan Kamera")
                }
            }
        }
    }
}

@Composable
private fun ViewfinderCropGuide(
    aspectRatio: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val margin = min(size.width, size.height) * 0.06f
        val availW = (size.width - margin * 2f).coerceAtLeast(1f)
        val availH = (size.height - margin * 2f).coerceAtLeast(1f)

        val frameW: Float
        val frameH: Float
        if (availW / availH > aspectRatio) {
            frameH = availH
            frameW = frameH * aspectRatio
        } else {
            frameW = availW
            frameH = frameW / aspectRatio
        }

        val left = (size.width - frameW) / 2f
        val top = (size.height - frameH) / 2f
        val right = left + frameW
        val bottom = top + frameH

        // Subtle frame outline
        drawRect(
            color = Color.White.copy(alpha = 0.25f),
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            style = Stroke(width = 1.5f)
        )

        // Crisp golden corner brackets
        val corner = min(frameW, frameH) * 0.08f
        val stroke = 4f
        val gold = EditorialGold.copy(alpha = 0.85f)
        // Top-left
        drawLine(gold, Offset(left, top), Offset(left + corner, top), stroke)
        drawLine(gold, Offset(left, top), Offset(left, top + corner), stroke)
        // Top-right
        drawLine(gold, Offset(right - corner, top), Offset(right, top), stroke)
        drawLine(gold, Offset(right, top), Offset(right, top + corner), stroke)
        // Bottom-left
        drawLine(gold, Offset(left, bottom - corner), Offset(left, bottom), stroke)
        drawLine(gold, Offset(left, bottom), Offset(left + corner, bottom), stroke)
        // Bottom-right
        drawLine(gold, Offset(right - corner, bottom), Offset(right, bottom), stroke)
        drawLine(gold, Offset(right, bottom - corner), Offset(right, bottom), stroke)
    }
}

@Composable
private fun BoothControlsPanel(
    modifier: Modifier,
    uiState: BoothUiState,
    isVertical: Boolean,
    onShutterClick: () -> Unit,
    onToggleFrontCamera: () -> Unit,
    onSelectFilter: (PhotoFilter) -> Unit,
    onImportClick: () -> Unit
) {
    val isSelfService = uiState.settings.operationMode == OperationMode.SELF_SERVICE
    val isTabletCam = uiState.settings.cameraSource == CameraSource.TABLET_CAMERA

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface
    ) {
        if (isVertical) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isSelfService) "MODE MANDIRI" else "KONTROL OPERATOR",
                        style = MaterialTheme.typography.labelMedium,
                        color = EditorialGold
                    )
                    if (!isSelfService) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PhotoFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = uiState.selectedFilter == filter,
                                    onClick = { onSelectFilter(filter) },
                                    label = { Text(filter.label) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (isTabletCam) {
                    ShutterCircleButton(
                        label = if (isSelfService) "SENTUH\nPOTRET" else "POTRET",
                        enabled = !uiState.isProcessingPhoto,
                        onClick = onShutterClick
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isTabletCam) {
                        OutlinedButton(
                            onClick = onToggleFrontCamera,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("booth_flip_camera_button")
                        ) {
                            Icon(Icons.Default.Cameraswitch, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Putar Kamera")
                        }
                    }
                    OutlinedButton(
                        onClick = onImportClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("booth_import_photo_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Impor Foto")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isSelfService) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        items(PhotoFilter.entries) { filter ->
                            FilterChip(
                                selected = uiState.selectedFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(filter.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onImportClick,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("booth_import_photo_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Impor Foto")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Impor")
                    }

                    if (isTabletCam) {
                        ShutterCircleButton(
                            label = if (isSelfService) "POTRET" else "",
                            enabled = !uiState.isProcessingPhoto,
                            onClick = onShutterClick
                        )

                        OutlinedButton(
                            onClick = onToggleFrontCamera,
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("booth_flip_camera_button")
                        ) {
                            Icon(Icons.Default.Cameraswitch, contentDescription = "Putar Kamera")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShutterCircleButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(CircleShape)
            .border(4.dp, Color.White, CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(if (enabled) EditorialGold else Color.Gray)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("booth_shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = EditorialGoldDeep,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        } else {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = "Potret Sekarang",
                tint = EditorialGoldDeep,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}
