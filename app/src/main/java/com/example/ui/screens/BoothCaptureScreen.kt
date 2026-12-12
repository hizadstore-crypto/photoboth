package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BurstMode
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SettingsRemote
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.local.BoothThemeEntity
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CameraSource
import com.example.data.model.OperationMode
import com.example.data.model.PhotoFilter
import com.example.data.model.ThemeOrientationFilter
import com.example.ui.BoothUiState
import com.example.ui.components.PinPadDialog
import com.example.ui.components.RemoteShutterDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemePreviewMiniCard
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StudioTeal
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.min

@Composable
fun BoothCaptureScreen(
    uiState: BoothUiState,
    usbLiveViewFrame: Bitmap?,
    remoteTriggerTick: Int,
    onCapturedFile: (File) -> Unit,
    onCapturedMultiPose: (List<File>) -> Unit,
    onClearPendingMultiPose: () -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onToggleFrontCamera: () -> Unit,
    onSelectFilter: (PhotoFilter) -> Unit,
    onSelectTheme: (String) -> Unit,
    onToggleRemoteShutter: (Boolean) -> Unit,
    onToggleBluetoothShutter: (Boolean) -> Unit,
    onRegenerateRemoteToken: () -> Unit,
    onReconnectCamera: () -> Unit,
    onTriggerUsbShutter: () -> Unit,
    onSwitchToTabletCamera: () -> Unit,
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
    var showRemoteDialog by remember { mutableStateOf(false) }
    var showThemeBar by remember { mutableStateOf(true) }
    var showThemePickerDialog by remember { mutableStateOf(false) }
    var boothThemeFilter by remember { mutableStateOf(ThemeOrientationFilter.ALL) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraResetTrigger by remember { mutableIntStateOf(0) }

    // Multi-pose sequence state
    var isCapturingSequence by remember { mutableStateOf(false) }
    var currentPoseNumber by remember { mutableIntStateOf(0) }
    var totalPosesInSequence by remember { mutableIntStateOf(1) }
    var sequenceStatusText by remember { mutableStateOf<String?>(null) }
    var capturedPoseFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var activeCaptureJob by remember { mutableStateOf<Job?>(null) }
    var lastHandledRemoteTick by remember { mutableIntStateOf(remoteTriggerTick) }

    val requiredPoseCount = uiState.activeTheme?.requiredPoseCount ?: 1

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            isPinchToZoomEnabled = true
            isTapToFocusEnabled = true
        }
    }

    fun cancelMultiPoseSequence() {
        activeCaptureJob?.cancel()
        activeCaptureJob = null
        isCapturingSequence = false
        countdownRemaining = 0
        currentPoseNumber = 0
        sequenceStatusText = null
        capturedPoseFiles = emptyList()
    }

    fun triggerTabletCapture() {
        if (uiState.isProcessingPhoto || countdownRemaining > 0 || isCapturingSequence) return
        if (uiState.settings.cameraSource == CameraSource.USB_OTG && uiState.usbState.isPcRemoteReady) {
            val configuredCountdown = uiState.settings.countdownSeconds
            val useCountdown = uiState.settings.operationMode == OperationMode.SELF_SERVICE &&
                configuredCountdown > 0
            activeCaptureJob = scope.launch {
                isCapturingSequence = true
                try {
                    if (useCountdown) {
                        for (sec in configuredCountdown downTo 1) {
                            countdownRemaining = sec
                            delay(1000L)
                        }
                        countdownRemaining = 0
                    }
                    onTriggerUsbShutter()
                } finally {
                    isCapturingSequence = false
                    countdownRemaining = 0
                    activeCaptureJob = null
                }
            }
            return
        }
        if (uiState.settings.cameraSource != CameraSource.TABLET_CAMERA) {
            cameraError = "Kamera USB belum siap untuk rana jarak jauh. Pastikan Sony A6400 di mode PC Remote."
            return
        }
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }

        val targetPoses = (uiState.activeTheme?.requiredPoseCount ?: 1).coerceAtLeast(1)
        val configuredCountdown = uiState.settings.countdownSeconds
        val useCountdownSingle = uiState.settings.operationMode == OperationMode.SELF_SERVICE &&
            configuredCountdown > 0

        activeCaptureJob = scope.launch {
            isCapturingSequence = true
            totalPosesInSequence = targetPoses
            capturedPoseFiles = emptyList()
            sequenceStatusText = null
            cameraError = null
            try {
                val results = mutableListOf<File>()
                for (poseIdx in 1..targetPoses) {
                    currentPoseNumber = poseIdx
                    val countdownSec = if (targetPoses > 1) {
                        if (poseIdx == 1) configuredCountdown.coerceAtLeast(2) else 2
                    } else if (useCountdownSingle) {
                        configuredCountdown
                    } else {
                        0
                    }

                    if (countdownSec > 0) {
                        for (sec in countdownSec downTo 1) {
                            countdownRemaining = sec
                            delay(1000L)
                        }
                        countdownRemaining = 0
                    }

                    showFlash = true
                    val shotResult = captureOneTabletPhoto(context, cameraController)
                    delay(180L)
                    showFlash = false

                    val photoFile = shotResult.getOrElse { err ->
                        cameraError = "Gagal mengambil pose $poseIdx: ${err.localizedMessage ?: "Kamera belum siap"}"
                        return@launch
                    }

                    results.add(photoFile)
                    capturedPoseFiles = results.toList()

                    if (poseIdx < targetPoses) {
                        sequenceStatusText = "Pose $poseIdx/$targetPoses tersimpan! Ganti gaya untuk pose ${poseIdx + 1}..."
                        delay(1100L)
                        sequenceStatusText = null
                    }
                }

                if (targetPoses == 1 && results.size == 1) {
                    onCapturedFile(results.first())
                } else if (results.isNotEmpty()) {
                    onCapturedMultiPose(results)
                }
            } finally {
                isCapturingSequence = false
                countdownRemaining = 0
                currentPoseNumber = 0
                sequenceStatusText = null
                capturedPoseFiles = emptyList()
                activeCaptureJob = null
            }
        }
    }

    LaunchedEffect(remoteTriggerTick) {
        if (remoteTriggerTick > lastHandledRemoteTick) {
            lastHandledRemoteTick = remoteTriggerTick
            triggerTabletCapture()
        }
    }

    LaunchedEffect(uiState.settings.cameraSource) {
        if (uiState.settings.cameraSource == CameraSource.TABLET_CAMERA && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val currentUsbLiveView by rememberUpdatedState(usbLiveViewFrame)

    // Hoist the camera stage with movableContentOf so orientation changes never tear down CameraX
    val sharedStageContent = remember {
        movableContentOf<BoothUiState, Boolean, String?, Int> { state, granted, err, resetKey ->
            Box(modifier = Modifier.fillMaxSize()) {
                CameraStageArea(
                    uiState = state,
                    usbLiveViewFrame = currentUsbLiveView,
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
                    onSwitchToTabletCamera = onSwitchToTabletCamera,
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
                    onOpenThemePicker = { showThemePickerDialog = true },
                    onOpenRemoteDialog = { showRemoteDialog = true },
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        sharedStageContent(uiState, hasCameraPermission, cameraError, cameraResetTrigger)
                    }

                    if (!isCapturingSequence && uiState.themes.isNotEmpty()) {
                        BoothThemePickerStrip(
                            themes = uiState.themes,
                            activeTheme = uiState.activeTheme,
                            selectedFilter = boothThemeFilter,
                            expanded = showThemeBar,
                            enabled = !uiState.isProcessingPhoto,
                            onFilterChange = { boothThemeFilter = it },
                            onToggleExpanded = { showThemeBar = !showThemeBar },
                            onSelectTheme = onSelectTheme,
                            onOpenAllThemesDialog = { showThemePickerDialog = true }
                        )
                    }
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

                if (!isCapturingSequence && uiState.themes.isNotEmpty()) {
                    BoothThemePickerStrip(
                        themes = uiState.themes,
                        activeTheme = uiState.activeTheme,
                        selectedFilter = boothThemeFilter,
                        expanded = showThemeBar,
                        enabled = !uiState.isProcessingPhoto,
                        onFilterChange = { boothThemeFilter = it },
                        onToggleExpanded = { showThemeBar = !showThemeBar },
                        onSelectTheme = onSelectTheme,
                        onOpenAllThemesDialog = { showThemePickerDialog = true }
                    )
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

        // Pending multi-pose buffer bar (for external camera / manual import mode)
        if (uiState.pendingMultiPosePaths.isNotEmpty() && requiredPoseCount > 1 && !isCapturingSequence) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 112.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, EditorialGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BurstMode,
                        contentDescription = null,
                        tint = EditorialGold
                    )
                    Text(
                        text = "Pose ${uiState.pendingMultiPosePaths.size} / $requiredPoseCount siap — ambil foto berikutnya",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    OutlinedButton(
                        onClick = onClearPendingMultiPose,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("booth_reset_multipose_button")
                    ) {
                        Text("Reset")
                    }
                }
            }
        }

        // Countdown & Multi-Pose Live Sequence Overlay
        AnimatedVisibility(
            visible = countdownRemaining > 0 || sequenceStatusText != null,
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
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    if (totalPosesInSequence > 1 && currentPoseNumber > 0) {
                        StatusPill(
                            label = "POSE $currentPoseNumber DARI $totalPosesInSequence",
                            icon = Icons.Default.BurstMode,
                            tint = EditorialGold
                        )
                    }
                    if (countdownRemaining > 0) {
                        Text(
                            text = "$countdownRemaining",
                            fontSize = 132.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditorialGold
                        )
                        Text(
                            text = if (totalPosesInSequence > 1) {
                                "SIAP POSE $currentPoseNumber!"
                            } else {
                                "SENYUM KE KAMERA!"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    } else if (!sequenceStatusText.isNullOrBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = Color.Black.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, EditorialGold)
                        ) {
                            Text(
                                text = sequenceStatusText.orEmpty(),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                            )
                        }
                    }

                    if (capturedPoseFiles.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            capturedPoseFiles.forEachIndexed { idx, f ->
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(2.dp, EditorialGold, RoundedCornerShape(8.dp))
                                ) {
                                    AsyncImage(
                                        model = f,
                                        contentDescription = "Hasil pose ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    if (totalPosesInSequence > 1) {
                        OutlinedButton(
                            onClick = { cancelMultiPoseSequence() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("booth_cancel_multipose_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Batalkan Sesi Pose", color = Color.White)
                        }
                    }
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
                            text = if (requiredPoseCount > 1) {
                                "Menyusun $requiredPoseCount Pose ke Bingkai..."
                            } else {
                                "Memasang Bingkai Tema..."
                            },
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

    if (showRemoteDialog) {
        RemoteShutterDialog(
            remoteShutterEnabled = uiState.settings.remoteShutterEnabled,
            bluetoothShutterEnabled = uiState.settings.bluetoothVolumeShutterEnabled,
            remoteState = uiState.remoteShutterState,
            onToggleRemoteShutter = onToggleRemoteShutter,
            onToggleBluetoothShutter = onToggleBluetoothShutter,
            onRegenerateToken = onRegenerateRemoteToken,
            onDismiss = { showRemoteDialog = false }
        )
    }

    if (showThemePickerDialog) {
        BoothThemePickerDialog(
            themes = uiState.themes,
            activeThemeId = uiState.activeTheme?.id,
            initialFilter = boothThemeFilter,
            onSelectTheme = { themeId ->
                onSelectTheme(themeId)
                showThemePickerDialog = false
            },
            onDismiss = { showThemePickerDialog = false }
        )
    }
}

private suspend fun captureOneTabletPhoto(
    context: android.content.Context,
    cameraController: LifecycleCameraController
): Result<File> = suspendCancellableCoroutine { cont ->
    val outDir = File(context.filesDir, "incoming").apply { mkdirs() }
    val photoFile = File(outDir, "CAM_${System.currentTimeMillis()}.jpg")
    val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
    try {
        cameraController.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (cont.isActive) cont.resume(Result.success(photoFile))
                }

                override fun onError(exception: ImageCaptureException) {
                    if (cont.isActive) cont.resume(Result.failure(exception))
                }
            }
        )
    } catch (e: Exception) {
        if (cont.isActive) cont.resume(Result.failure(e))
    }
}

@Composable
private fun BoothTopHud(
    uiState: BoothUiState,
    onBack: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenRemoteDialog: () -> Unit,
    onOpenGallery: () -> Unit
) {
    val requiredPoses = uiState.activeTheme?.requiredPoseCount ?: 1
    val orientationLabel = uiState.activeTheme?.orientationLabel.orEmpty()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.70f),
                        Color.Black.copy(alpha = 0.25f),
                        Color.Transparent
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Clean circular frosted back/lock button
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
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
            }

            // Center: Clickable active theme, orientation & pose pill
            Surface(
                onClick = onOpenThemePicker,
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.56f),
                border = BorderStroke(1.dp, EditorialGold.copy(alpha = 0.42f)),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = 10.dp)
                    .heightIn(min = 48.dp)
                    .testTag("booth_theme_pill_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Pilih Tema",
                        tint = EditorialGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = uiState.activeTheme?.name.orEmpty().ifBlank { "LensaBooth" },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (orientationLabel.isNotBlank()) {
                        Text(
                            text = orientationLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (requiredPoses > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(EditorialGold.copy(alpha = 0.22f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${requiredPoses} Pose",
                                style = MaterialTheme.typography.labelSmall,
                                color = EditorialGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Right: Clean circular frosted icon actions (Remote + Gallery)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.remoteShutterState.isRunning) StatusEmerald.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.14f)
                    )
                ) {
                    Box {
                        IconButton(
                            onClick = onOpenRemoteDialog,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("booth_remote_shutter_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SettingsRemote,
                                contentDescription = "Rana Jarak Jauh",
                                tint = if (uiState.remoteShutterState.isRunning) StatusEmerald else Color.White
                            )
                        }
                        if (uiState.remoteShutterState.isRunning) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(StatusEmerald)
                            )
                        }
                    }
                }

                if (uiState.settings.operationMode == OperationMode.OPERATOR) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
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
    }
}

@Composable
private fun CameraStageArea(
    uiState: BoothUiState,
    usbLiveViewFrame: Bitmap?,
    hasCameraPermission: Boolean,
    cameraController: LifecycleCameraController,
    cameraError: String?,
    resetKey: Int,
    onCameraError: (String?) -> Unit,
    onRetryCamera: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onReconnectCamera: () -> Unit,
    onSwitchToTabletCamera: () -> Unit,
    onImportPhotoClick: () -> Unit
) {
    val quickTabletSwitch = if (!uiState.settings.kioskModeEnabled) onSwitchToTabletCamera else null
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
                latestPhotoPath = uiState.sessionPhotos.firstOrNull()?.processedPath,
                onSwitchToTabletCamera = quickTabletSwitch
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
                latestPhotoPath = uiState.sessionPhotos.firstOrNull()?.processedPath,
                onSwitchToTabletCamera = quickTabletSwitch
            )
        }

        CameraSource.USB_OTG -> {
            if (uiState.usbState.isPcRemoteReady) {
                SonyPcRemoteLiveViewStage(
                    deviceTitle = "${uiState.usbState.vendorName} ${uiState.usbState.deviceName}".trim(),
                    liveViewFrame = usbLiveViewFrame,
                    liveViewDiagnostic = uiState.usbState.liveViewDiagnostic,
                    pulledCount = uiState.usbState.pulledCount,
                    aspectRatioPreset = uiState.activeTheme?.aspectRatioEnum ?: AspectRatioPreset.RATIO_3_2,
                    onReconnectCamera = onReconnectCamera
                )
            } else {
                ExternalCameraStatusCanvas(
                    icon = Icons.Default.Usb,
                    title = if (uiState.usbState.isConnected) {
                        "${uiState.usbState.vendorName} ${uiState.usbState.deviceName}"
                    } else {
                        "Menunggu Kamera USB / OTG"
                    },
                    subtitle = uiState.usbState.statusMessage,
                    details = buildList {
                        add("Mode USB: ${uiState.usbState.connectionMode.label}")
                        add("Perangkat USB terbaca: ${uiState.usbState.detectedUsbCount}")
                        add("Izin USB OTG: ${if (uiState.usbState.hasPermission) "Diizinkan" else "Belum Diizinkan"}")
                        add("Foto ditarik dari kamera: ${uiState.usbState.pulledCount}")
                        if (uiState.usbState.handshakeDiagnostic.isNotBlank()) {
                            add("Diagnostik PTP: ${uiState.usbState.handshakeDiagnostic}")
                        }
                        add("Sony A6400: MENU → Setup → USB Connection → PC Remote")
                    },
                    primaryLabel = "Sambung Ulang / Izin USB",
                    onPrimaryClick = onReconnectCamera,
                    secondaryLabel = "Impor Foto (Cadangan)",
                    onSecondaryClick = onImportPhotoClick,
                    latestPhotoPath = uiState.sessionPhotos.firstOrNull()?.processedPath,
                    onSwitchToTabletCamera = quickTabletSwitch
                )
            }
        }
    }
}

@Composable
private fun SonyPcRemoteLiveViewStage(
    deviceTitle: String,
    liveViewFrame: Bitmap?,
    liveViewDiagnostic: String,
    pulledCount: Int,
    aspectRatioPreset: AspectRatioPreset,
    onReconnectCamera: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val targetAspectRatio = aspectRatioPreset.outputWidth.toFloat() / aspectRatioPreset.outputHeight.toFloat()
        if (liveViewFrame != null) {
            val imageBitmap = remember(liveViewFrame) { liveViewFrame.asImageBitmap() }
            // Optical blur across the outer deadzone area outside the active frame
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(18.dp)
            )
            // Sharp live view strictly inside the active frame crop area
            Image(
                bitmap = imageBitmap,
                contentDescription = "Live View $deviceTitle",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(
                        GenericShape { sz, _ ->
                            addRect(calculateViewfinderCropRect(sz.width, sz.height, targetAspectRatio))
                        }
                    )
            )
            ViewfinderCropGuide(
                aspectRatio = targetAspectRatio,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(color = EditorialGold)
                Text(
                    text = "Menyiapkan Live View $deviceTitle...",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Pastikan layar kamera Sony tidak berada di dalam MENU (harus di tampilan potret normal). Anda sudah bisa memotret dari tombol kamera atau tombol kanan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (liveViewDiagnostic.isNotBlank()) {
                    Text(
                        text = "Diagnostik Live View: $liveViewDiagnostic",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioTeal,
                        textAlign = TextAlign.Center
                    )
                }
                OutlinedButton(onClick = onReconnectCamera) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Segarkan Koneksi USB")
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.65f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(StatusEmerald)
                )
                Text(
                    text = "$deviceTitle • PC Remote • $pulledCount foto masuk",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
    latestPhotoPath: String?,
    onSwitchToTabletCamera: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E121A))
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 76.dp, bottom = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(EditorialGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = EditorialGold,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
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
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("external_camera_primary_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EditorialGold,
                                contentColor = EditorialGoldDeep
                            )
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = primaryLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("external_camera_secondary_btn")
                        ) {
                            Text(
                                text = secondaryLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onSwitchToTabletCamera != null) {
                        TextButton(
                            onClick = onSwitchToTabletCamera,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("external_camera_switch_tablet_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = EditorialGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pakai Kamera Tablet Sekarang",
                                color = EditorialGold
                            )
                        }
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

private fun calculateViewfinderCropRect(
    canvasWidth: Float,
    canvasHeight: Float,
    aspectRatio: Float
): Rect {
    val margin = min(canvasWidth, canvasHeight) * 0.06f
    val availW = (canvasWidth - margin * 2f).coerceAtLeast(1f)
    val availH = (canvasHeight - margin * 2f).coerceAtLeast(1f)

    val frameW: Float
    val frameH: Float
    if (availW / availH > aspectRatio) {
        frameH = availH
        frameW = frameH * aspectRatio
    } else {
        frameW = availW
        frameH = frameW / aspectRatio
    }

    val left = (canvasWidth - frameW) / 2f
    val top = (canvasHeight - frameH) / 2f
    return Rect(left, top, left + frameW, top + frameH)
}

@Composable
private fun ViewfinderCropGuide(
    aspectRatio: Float,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val deadzoneTextLayout = remember(textMeasurer) {
        textMeasurer.measure(
            text = "DEADZONE",
            style = TextStyle(
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        )
    }

    Canvas(modifier = modifier) {
        val cropRect = calculateViewfinderCropRect(size.width, size.height, aspectRatio)
        val left = cropRect.left
        val top = cropRect.top
        val right = cropRect.right
        val bottom = cropRect.bottom
        val frameW = cropRect.width
        val frameH = cropRect.height

        // 1. Deadzone frosted dark mask + diagonal hatch lines outside the active crop frame
        clipRect(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            clipOp = ClipOp.Difference
        ) {
            drawRect(
                color = Color.Black.copy(alpha = 0.60f),
                topLeft = Offset.Zero,
                size = size
            )

            val step = 12.dp.toPx()
            val hatchStroke = 1.2.dp.toPx()
            val hatchColor = Color.White.copy(alpha = 0.16f)
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = hatchColor,
                    start = Offset(x, 0f),
                    end = Offset(x + size.height, size.height),
                    strokeWidth = hatchStroke
                )
                x += step
            }
        }

        // Draw crisp DEADZONE pill indicator in the largest unobscured deadzone margin
        val pillPadH = 8.dp.toPx()
        val pillPadV = 4.dp.toPx()
        val pillW = deadzoneTextLayout.size.width + pillPadH * 2f
        val pillH = deadzoneTextLayout.size.height + pillPadV * 2f
        val sideRoom = left
        val bottomRoom = size.height - bottom
        val pillPos: Offset? = when {
            sideRoom >= pillW + 12.dp.toPx() -> {
                Offset(
                    x = (sideRoom - pillW) / 2f,
                    y = (size.height - pillH) / 2f
                )
            }
            bottomRoom >= pillH + 12.dp.toPx() -> {
                Offset(
                    x = left.coerceAtLeast(12.dp.toPx()),
                    y = bottom + 6.dp.toPx()
                )
            }
            else -> null
        }
        if (pillPos != null) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.72f),
                topLeft = pillPos,
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.45f),
                topLeft = pillPos,
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
            drawText(
                textLayoutResult = deadzoneTextLayout,
                topLeft = Offset(pillPos.x + pillPadH, pillPos.y + pillPadV)
            )
        }

        // 2. Bold pure white frame border with subtle dark outer halo for maximum contrast
        val borderShadowStroke = 6.dp.toPx()
        val boldWhiteStroke = 3.5.dp.toPx()
        drawRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            style = Stroke(width = borderShadowStroke)
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            style = Stroke(width = boldWhiteStroke)
        )

        // Extra-bold pure white corner brackets
        val corner = min(frameW, frameH) * 0.08f
        val cornerHaloStroke = 8.5.dp.toPx()
        val cornerWhiteStroke = 6.dp.toPx()
        val haloColor = Color.Black.copy(alpha = 0.45f)

        val cornerSegments = listOf(
            Offset(left, top) to Offset(left + corner, top),
            Offset(left, top) to Offset(left, top + corner),
            Offset(right - corner, top) to Offset(right, top),
            Offset(right, top) to Offset(right, top + corner),
            Offset(left, bottom - corner) to Offset(left, bottom),
            Offset(left, bottom) to Offset(left + corner, bottom),
            Offset(right - corner, bottom) to Offset(right, bottom),
            Offset(right, bottom - corner) to Offset(right, bottom)
        )
        cornerSegments.forEach { (start, end) ->
            drawLine(haloColor, start, end, cornerHaloStroke, cap = StrokeCap.Square)
        }
        cornerSegments.forEach { (start, end) ->
            drawLine(Color.White, start, end, cornerWhiteStroke, cap = StrokeCap.Square)
        }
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
    val isUsbPcRemote = uiState.settings.cameraSource == CameraSource.USB_OTG && uiState.usbState.isPcRemoteReady
    val showShutter = isTabletCam || isUsbPcRemote
    val requiredPoses = uiState.activeTheme?.requiredPoseCount ?: 1

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.background
    ) {
        if (isVertical) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val minPanelHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minPanelHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!isSelfService) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PhotoFilter.entries.forEach { filter ->
                                MinimalFilterPill(
                                    label = filter.label,
                                    selected = uiState.selectedFilter == filter,
                                    onClick = { onSelectFilter(filter) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (showShutter) {
                        ShutterCircleButton(
                            poseCount = requiredPoses,
                            enabled = !uiState.isProcessingPhoto,
                            onClick = onShutterClick
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CameraActionIconButton(
                            icon = Icons.Default.AddPhotoAlternate,
                            label = "Impor",
                            onClick = onImportClick,
                            testTag = "booth_import_photo_button"
                        )
                        if (isTabletCam) {
                            CameraActionIconButton(
                                icon = Icons.Default.Cameraswitch,
                                label = "Putar",
                                onClick = onToggleFrontCamera,
                                testTag = "booth_flip_camera_button"
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isSelfService) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        items(PhotoFilter.entries) { filter ->
                            MinimalFilterPill(
                                label = filter.label,
                                selected = uiState.selectedFilter == filter,
                                onClick = { onSelectFilter(filter) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CameraActionIconButton(
                        icon = Icons.Default.AddPhotoAlternate,
                        label = "Impor",
                        onClick = onImportClick,
                        testTag = "booth_import_photo_button"
                    )

                    if (showShutter) {
                        ShutterCircleButton(
                            poseCount = requiredPoses,
                            enabled = !uiState.isProcessingPhoto,
                            onClick = onShutterClick
                        )
                    }
                    if (isTabletCam) {
                        CameraActionIconButton(
                            icon = Icons.Default.Cameraswitch,
                            label = "Putar",
                            onClick = onToggleFrontCamera,
                            testTag = "booth_flip_camera_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) EditorialGold.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CameraActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .size(52.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShutterCircleButton(
    poseCount: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(CircleShape)
            .border(3.5.dp, Color.White, CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(if (enabled) EditorialGold else Color.Gray)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("booth_shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        if (poseCount > 1) {
            Text(
                text = "${poseCount}x",
                style = MaterialTheme.typography.titleLarge,
                color = EditorialGoldDeep,
                fontWeight = FontWeight.ExtraBold
            )
        } else {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = "Potret Sekarang",
                tint = EditorialGoldDeep,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun BoothThemePickerStrip(
    themes: List<BoothThemeEntity>,
    activeTheme: BoothThemeEntity?,
    selectedFilter: ThemeOrientationFilter,
    expanded: Boolean,
    enabled: Boolean,
    onFilterChange: (ThemeOrientationFilter) -> Unit,
    onToggleExpanded: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onOpenAllThemesDialog: () -> Unit
) {
    val filteredThemes = remember(themes, selectedFilter) {
        when (selectedFilter) {
            ThemeOrientationFilter.ALL -> themes
            ThemeOrientationFilter.LANDSCAPE -> themes.filter { it.isLandscapeTheme }
            ThemeOrientationFilter.PORTRAIT -> themes.filter { it.isPortraitTheme }
            ThemeOrientationFilter.SQUARE -> themes.filter { it.isSquareTheme }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        if (!expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = enabled, onClick = onToggleExpanded)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("booth_theme_strip_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = EditorialGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tema: ${activeTheme?.name ?: "Pilih Tema"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (activeTheme != null) {
                        Text(
                            text = "• ${activeTheme.orientationLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EditorialGold
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Pilih Tema",
                        style = MaterialTheme.typography.labelMedium,
                        color = EditorialGold
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Tampilkan Daftar Tema",
                        tint = EditorialGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThemeOrientationFilter.entries.forEach { filterOption ->
                            val count = when (filterOption) {
                                ThemeOrientationFilter.ALL -> themes.size
                                ThemeOrientationFilter.LANDSCAPE -> themes.count { it.isLandscapeTheme }
                                ThemeOrientationFilter.PORTRAIT -> themes.count { it.isPortraitTheme }
                                ThemeOrientationFilter.SQUARE -> themes.count { it.isSquareTheme }
                            }
                            val isSelected = selectedFilter == filterOption
                            Surface(
                                onClick = { onFilterChange(filterOption) },
                                enabled = enabled,
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) {
                                    EditorialGold.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("booth_theme_filter_${filterOption.name.lowercase()}")
                            ) {
                                Text(
                                    text = "${filterOption.label} ($count)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenAllThemesDialog,
                        enabled = enabled,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("booth_theme_grid_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GridView,
                            contentDescription = "Lihat Semua Tema",
                            tint = EditorialGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("booth_theme_strip_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Sembunyikan Daftar Tema",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    items(filteredThemes, key = { it.id }) { theme ->
                        BoothInlineThemeCard(
                            theme = theme,
                            isSelected = theme.id == activeTheme?.id,
                            enabled = enabled,
                            onClick = { onSelectTheme(theme.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoothInlineThemeCard(
    theme: BoothThemeEntity,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val bgColor = remember(theme.primaryColorHex) {
        runCatching { Color(theme.primaryColorHex.toColorInt()) }.getOrDefault(Color(0xFF141821))
    }
    val accentColor = remember(theme.accentColorHex) {
        runCatching { Color(theme.accentColorHex.toColorInt()) }.getOrDefault(EditorialGold)
    }
    val pngFile = remember(theme.framePngPath) {
        theme.framePngPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) EditorialGold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .heightIn(min = 52.dp)
            .widthIn(min = 140.dp, max = 186.dp)
            .testTag("booth_theme_item_${theme.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val thumbW = when {
                theme.isLandscapeTheme -> 34.dp
                theme.isPortraitTheme -> 24.dp
                else -> 28.dp
            }
            val thumbH = when {
                theme.isLandscapeTheme -> 24.dp
                theme.isPortraitTheme -> 34.dp
                else -> 28.dp
            }
            Box(
                modifier = Modifier
                    .size(width = thumbW, height = thumbH)
                    .clip(RoundedCornerShape(5.dp))
                    .background(bgColor)
                    .border(1.dp, accentColor, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (pngFile != null) {
                    AsyncImage(
                        model = pngFile,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.62f)
                            .border(1.dp, accentColor.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
                            .background(accentColor.copy(alpha = 0.25f))
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) EditorialGold else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val poseTag = if (theme.requiredPoseCount > 1) " • ${theme.requiredPoseCount} Pose" else ""
                Text(
                    text = "${theme.orientationLabel}$poseTag",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BoothThemePickerDialog(
    themes: List<BoothThemeEntity>,
    activeThemeId: String?,
    initialFilter: ThemeOrientationFilter,
    onSelectTheme: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf(initialFilter) }
    val landscapeThemes = remember(themes) { themes.filter { it.isLandscapeTheme } }
    val portraitThemes = remember(themes) { themes.filter { it.isPortraitTheme } }
    val squareThemes = remember(themes) { themes.filter { it.isSquareTheme } }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .heightIn(max = 640.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pilih Tema Bingkai",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Dikelompokkan berdasarkan orientasi Landscape & Portrait",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup pemilih tema",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeOrientationFilter.entries.forEach { opt ->
                        val count = when (opt) {
                            ThemeOrientationFilter.ALL -> themes.size
                            ThemeOrientationFilter.LANDSCAPE -> landscapeThemes.size
                            ThemeOrientationFilter.PORTRAIT -> portraitThemes.size
                            ThemeOrientationFilter.SQUARE -> squareThemes.size
                        }
                        FilterChip(
                            selected = filter == opt,
                            onClick = { filter = opt },
                            label = { Text("${opt.label} ($count)") },
                            modifier = Modifier.testTag("booth_dialog_filter_${opt.name.lowercase()}")
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    when (filter) {
                        ThemeOrientationFilter.ALL -> {
                            if (landscapeThemes.isNotEmpty()) {
                                item(key = "dlg_hdr_landscape", span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        text = "Tema Landscape (${landscapeThemes.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EditorialGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                gridItems(landscapeThemes, key = { it.id }) { theme ->
                                    ThemePreviewMiniCard(
                                        theme = theme,
                                        isSelected = theme.id == activeThemeId,
                                        onClick = { onSelectTheme(theme.id) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            if (portraitThemes.isNotEmpty()) {
                                item(key = "dlg_hdr_portrait", span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        text = "Tema Portrait (${portraitThemes.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EditorialGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                gridItems(portraitThemes, key = { it.id }) { theme ->
                                    ThemePreviewMiniCard(
                                        theme = theme,
                                        isSelected = theme.id == activeThemeId,
                                        onClick = { onSelectTheme(theme.id) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            if (squareThemes.isNotEmpty()) {
                                item(key = "dlg_hdr_square", span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        text = "Tema Persegi 1:1 (${squareThemes.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EditorialGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                gridItems(squareThemes, key = { it.id }) { theme ->
                                    ThemePreviewMiniCard(
                                        theme = theme,
                                        isSelected = theme.id == activeThemeId,
                                        onClick = { onSelectTheme(theme.id) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        ThemeOrientationFilter.LANDSCAPE -> {
                            gridItems(landscapeThemes, key = { it.id }) { theme ->
                                ThemePreviewMiniCard(
                                    theme = theme,
                                    isSelected = theme.id == activeThemeId,
                                    onClick = { onSelectTheme(theme.id) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        ThemeOrientationFilter.PORTRAIT -> {
                            gridItems(portraitThemes, key = { it.id }) { theme ->
                                ThemePreviewMiniCard(
                                    theme = theme,
                                    isSelected = theme.id == activeThemeId,
                                    onClick = { onSelectTheme(theme.id) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        ThemeOrientationFilter.SQUARE -> {
                            gridItems(squareThemes, key = { it.id }) { theme ->
                                ThemePreviewMiniCard(
                                    theme = theme,
                                    isSelected = theme.id == activeThemeId,
                                    onClick = { onSelectTheme(theme.id) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
