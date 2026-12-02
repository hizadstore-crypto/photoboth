package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.PinPadDialog
import com.example.ui.screens.BoothCaptureScreen
import com.example.ui.screens.HomeSessionScreen
import com.example.ui.screens.PhotoPreviewScreen
import com.example.ui.screens.QrShareScreen
import com.example.ui.screens.SessionGalleryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SlideshowScreen
import com.example.ui.screens.ThemeManagerScreen

object BoothRoutes {
    const val HOME = "home"
    const val BOOTH = "booth"
    const val PREVIEW = "preview/{photoId}"
    const val QR_SHARE = "qr_share/{photoId}"
    const val GALLERY = "gallery"
    const val SLIDESHOW = "slideshow"
    const val THEMES = "themes"
    const val SETTINGS = "settings"

    fun preview(photoId: Long) = "preview/$photoId"
    fun qrShare(photoId: Long) = "qr_share/$photoId"
}

private data class TopNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val TOP_NAV_ITEMS = listOf(
    TopNavItem(BoothRoutes.HOME, "Beranda", Icons.Default.Home),
    TopNavItem(BoothRoutes.BOOTH, "Booth", Icons.Default.CameraAlt),
    TopNavItem(BoothRoutes.GALLERY, "Galeri", Icons.Default.PhotoLibrary),
    TopNavItem(BoothRoutes.SLIDESHOW, "Tayang", Icons.Default.Slideshow),
    TopNavItem(BoothRoutes.THEMES, "Tema", Icons.Default.Palette),
    TopNavItem(BoothRoutes.SETTINGS, "Admin", Icons.Default.Settings)
)

@Composable
fun LensaBoothApp(viewModel: BoothViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var showSettingsPinDialog by remember { mutableStateOf(false) }

    val authConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.handleDriveAuthIntentResult(activity, result.data)
        } else {
            viewModel.handleDriveAuthIntentResult(activity, null)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: BoothRoutes.HOME

    // Keep screen awake during Kiosk mode, Booth shooting, or Slideshow projection (F-53)
    val shouldKeepScreenOn = uiState.settings.kioskModeEnabled ||
        currentRoute == BoothRoutes.BOOTH ||
        currentRoute == BoothRoutes.SLIDESHOW ||
        currentRoute.startsWith("preview") ||
        currentRoute.startsWith("qr_share")

    DisposableEffect(shouldKeepScreenOn) {
        val window = (context as? Activity)?.window
        if (shouldKeepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BoothEvent.OpenPreview -> {
                    navController.navigate(BoothRoutes.preview(event.photoId)) {
                        launchSingleTop = true
                    }
                }
                is BoothEvent.OpenQrShare -> {
                    navController.navigate(BoothRoutes.qrShare(event.photoId)) {
                        popUpTo(BoothRoutes.BOOTH) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                is BoothEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is BoothEvent.LaunchDriveConsent -> {
                    runCatching {
                        val req = IntentSenderRequest.Builder(event.pendingIntent.intentSender).build()
                        authConsentLauncher.launch(req)
                    }.onFailure {
                        snackbarHostState.showSnackbar("Gagal membuka persetujuan Google Drive.")
                    }
                }
                is BoothEvent.LaunchPrint -> {
                    viewModel.executePrintWithActivity(context.findActivity(), event)
                }
            }
        }
    }

    fun navigateTopLevel(route: String) {
        if (route == BoothRoutes.SETTINGS && uiState.settings.pinLockEnabled && currentRoute != BoothRoutes.SETTINGS) {
            showSettingsPinDialog = true
            return
        }
        navController.navigate(route) {
            popUpTo(BoothRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isFullScreenStage = currentRoute == BoothRoutes.BOOTH ||
        currentRoute == BoothRoutes.SLIDESHOW ||
        currentRoute.startsWith("preview") ||
        currentRoute.startsWith("qr_share")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 780.dp && !isFullScreenStage
        val useBottomBar = maxWidth < 780.dp && !isFullScreenStage

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (useBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_NAV_ITEMS.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_NAV_ITEMS.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = BoothRoutes.HOME
                    ) {
                        composable(BoothRoutes.HOME) {
                            HomeSessionScreen(
                                uiState = uiState,
                                onStartSession = { name, themeId ->
                                    viewModel.startSession(name, themeId)
                                    navController.navigate(BoothRoutes.BOOTH)
                                },
                                onContinueBooth = {
                                    navController.navigate(BoothRoutes.BOOTH)
                                },
                                onSelectTheme = viewModel::selectTheme,
                                onSelectMode = viewModel::setOperationMode,
                                onOpenGallery = { navigateTopLevel(BoothRoutes.GALLERY) },
                                onOpenSlideshow = { navController.navigate(BoothRoutes.SLIDESHOW) },
                                onOpenThemes = { navigateTopLevel(BoothRoutes.THEMES) },
                                onOpenSettings = { navigateTopLevel(BoothRoutes.SETTINGS) },
                                onRequestDriveLogin = { viewModel.requestDriveSignIn(activity) }
                            )
                        }

                        composable(BoothRoutes.BOOTH) {
                            BoothCaptureScreen(
                                uiState = uiState,
                                onCapturedFile = viewModel::submitCapturedPhotoFile,
                                onImportPhotoUri = viewModel::importPhotoFromPicker,
                                onToggleFrontCamera = viewModel::toggleFrontCamera,
                                onSelectFilter = viewModel::setSelectedFilter,
                                onReconnectCamera = viewModel::reconnectCameraSource,
                                onOpenGallery = { navigateTopLevel(BoothRoutes.GALLERY) },
                                onExitToHome = {
                                    navController.navigate(BoothRoutes.HOME) {
                                        popUpTo(BoothRoutes.HOME) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(
                            route = BoothRoutes.PREVIEW,
                            arguments = listOf(navArgument("photoId") { type = NavType.LongType })
                        ) { entry ->
                            val photoId = entry.arguments?.getLong("photoId") ?: 0L
                            val photo by viewModel.observePhoto(photoId).collectAsStateWithLifecycle(initialValue = null)
                            PhotoPreviewScreen(
                                photo = photo,
                                uiState = uiState,
                                onApplyFilter = viewModel::applyFilterOnPreview,
                                onApplyTheme = viewModel::applyThemeOnPreview,
                                onRetake = { id ->
                                    viewModel.retakePhoto(id)
                                    navController.popBackStack()
                                },
                                onContinue = viewModel::confirmPhotoAndUpload,
                                onPrint = viewModel::printSinglePhoto
                            )
                        }

                        composable(
                            route = BoothRoutes.QR_SHARE,
                            arguments = listOf(navArgument("photoId") { type = NavType.LongType })
                        ) { entry ->
                            val photoId = entry.arguments?.getLong("photoId") ?: 0L
                            val photo by viewModel.observePhoto(photoId).collectAsStateWithLifecycle(initialValue = null)
                            QrShareScreen(
                                photo = photo,
                                uiState = uiState,
                                onPrint = viewModel::printSinglePhoto,
                                onRetryUpload = viewModel::retrySinglePhotoUpload,
                                onRequestDriveLogin = { viewModel.requestDriveSignIn(activity) },
                                onDoneNextPhoto = {
                                    navController.navigate(BoothRoutes.BOOTH) {
                                        popUpTo(BoothRoutes.BOOTH) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(BoothRoutes.GALLERY) {
                            SessionGalleryScreen(
                                uiState = uiState,
                                onOpenPhotoQr = { photoId ->
                                    navController.navigate(BoothRoutes.qrShare(photoId))
                                },
                                onPrintPhoto = viewModel::printSinglePhoto,
                                onPrintLatestBatch = viewModel::printBatchPhotos,
                                onRetrySingle = viewModel::retrySinglePhotoUpload,
                                onRetryAllFailed = viewModel::retryAllFailedUploads,
                                onDeletePhoto = viewModel::deletePhoto
                            )
                        }

                        composable(BoothRoutes.SLIDESHOW) {
                            SlideshowScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(BoothRoutes.THEMES) {
                            ThemeManagerScreen(
                                uiState = uiState,
                                onSelectTheme = viewModel::selectTheme,
                                onImportSchoolLogo = viewModel::importSchoolLogo,
                                onCreateCustomTheme = viewModel::createCustomThemeFromPng,
                                onDeleteCustomTheme = viewModel::deleteCustomTheme
                            )
                        }

                        composable(BoothRoutes.SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                onUpdateSettings = viewModel::updateSettings,
                                onSelectWatchFolder = viewModel::setWatchFolder,
                                onRequestDriveSignIn = { viewModel.requestDriveSignIn(activity) },
                                onDisconnectDrive = viewModel::disconnectDrive,
                                onReconnectCamera = viewModel::reconnectCameraSource,
                                onCleanLocalOriginals = viewModel::cleanUploadedLocalOriginals,
                                onPurgeExpiredDrive = viewModel::purgeExpiredDrivePhotos
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsPinDialog) {
        PinPadDialog(
            title = "Masukkan PIN Admin",
            expectedPin = uiState.settings.adminPin,
            onDismiss = { showSettingsPinDialog = false },
            onUnlocked = {
                showSettingsPinDialog = false
                navController.navigate(BoothRoutes.SETTINGS) {
                    popUpTo(BoothRoutes.HOME) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
