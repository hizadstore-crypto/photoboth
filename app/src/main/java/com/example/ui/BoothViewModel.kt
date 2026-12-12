package com.example.ui

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.LensaBoothApplication
import com.example.data.BoothRepository
import com.example.data.local.BoothPhotoEntity
import com.example.data.local.BoothSessionEntity
import com.example.data.local.BoothSettings
import com.example.data.local.BoothThemeEntity
import com.example.data.local.TemplateSlot
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CameraSource
import com.example.data.model.FrameStylePreset
import com.example.data.model.LogoPosition
import com.example.data.model.OperationMode
import com.example.data.model.PhotoFilter
import com.example.data.model.PhotoStatus
import com.example.data.model.PrintLayout
import com.example.data.model.PrintOrientation
import com.example.data.model.PrintPaperSize
import com.example.data.remote.DriveAuthOutcome
import com.example.engine.A4PrintManager
import com.example.engine.EmbeddedFtpServer
import com.example.engine.FolderWatcherEngine
import com.example.engine.FolderWatcherState
import com.example.engine.FtpServerState
import com.example.engine.NetworkMonitor
import com.example.engine.NetworkStatus
import com.example.engine.RemoteShutterServer
import com.example.engine.RemoteShutterState
import com.example.engine.RemoteStatusSnapshot
import com.example.engine.UsbCameraMonitor
import com.example.engine.UsbCameraState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class SessionStats(
    val total: Int = 0,
    val uploaded: Int = 0,
    val pending: Int = 0,
    val failed: Int = 0
)

data class BoothUiState(
    val activeSession: BoothSessionEntity? = null,
    val allSessions: List<BoothSessionEntity> = emptyList(),
    val themes: List<BoothThemeEntity> = emptyList(),
    val activeTheme: BoothThemeEntity? = null,
    val sessionPhotos: List<BoothPhotoEntity> = emptyList(),
    val settings: BoothSettings = BoothSettings(),
    val networkStatus: NetworkStatus = NetworkStatus(),
    val ftpState: FtpServerState = FtpServerState(),
    val folderState: FolderWatcherState = FolderWatcherState(),
    val usbState: UsbCameraState = UsbCameraState(),
    val remoteShutterState: RemoteShutterState = RemoteShutterState(),
    val pendingMultiPosePaths: List<String> = emptyList(),
    val stats: SessionStats = SessionStats(),
    val isDriveTokenValid: Boolean = false,
    val driveQuotaSummary: String = "",
    val isDriveQuotaWarning: Boolean = false,
    val availableStorageMb: Long = 1024L,
    val isProcessingPhoto: Boolean = false,
    val lastProcessingMs: Long = 0L,
    val selectedFilter: PhotoFilter = PhotoFilter.NONE,
    val isPrinterAvailable: Boolean = true,
    val appPackageName: String = "",
    val appSigningSha1: String = ""
) {
    val isCameraReady: Boolean
        get() = when (settings.cameraSource) {
            CameraSource.TABLET_CAMERA -> true
            CameraSource.WATCH_FOLDER -> folderState.isWatching
            CameraSource.WIFI_FTP -> ftpState.isRunning
            CameraSource.USB_OTG -> usbState.isConnected && usbState.hasPermission
        }
}

sealed class BoothEvent {
    data class OpenPreview(val photoId: Long) : BoothEvent()
    data class OpenQrShare(val photoId: Long) : BoothEvent()
    data class ShowMessage(val message: String) : BoothEvent()
    data class LaunchDriveConsent(val pendingIntent: PendingIntent) : BoothEvent()
    data class TriggerShutterFromRemote(val sourceLabel: String) : BoothEvent()
    data class LaunchPrint(
        val photoIds: List<Long>,
        val photoFiles: List<File>,
        val paperSize: PrintPaperSize,
        val orientation: PrintOrientation,
        val layout: PrintLayout,
        val showCutLines: Boolean,
        val jobName: String,
        val successMessage: String
    ) : BoothEvent()
}

class BoothViewModel(
    private val repository: BoothRepository,
    private val printManager: A4PrintManager,
    private val networkMonitor: NetworkMonitor,
    private val folderWatcher: FolderWatcherEngine,
    private val ftpServer: EmbeddedFtpServer,
    private val usbCameraMonitor: UsbCameraMonitor,
    private val remoteShutterServer: RemoteShutterServer
) : ViewModel() {

    private val intakeQueue = Channel<File>(capacity = Channel.UNLIMITED)

    private val _events = MutableSharedFlow<BoothEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<BoothEvent> = _events.asSharedFlow()

    val usbLiveViewFrame: StateFlow<Bitmap?> = usbCameraMonitor.liveViewFrame

    private val _isProcessing = MutableStateFlow(false)
    private val _lastProcessingMs = MutableStateFlow(0L)
    private val _selectedFilter = MutableStateFlow(PhotoFilter.NONE)
    private val _isDriveTokenValid = MutableStateFlow(repository.driveAuthManager.hasValidStoredToken())
    private val _driveQuotaSummary = MutableStateFlow("")
    private val _isDriveQuotaWarning = MutableStateFlow(false)
    private val _storageMb = MutableStateFlow(repository.getAvailableStorageMb())
    private val _pendingMultiPoseFiles = MutableStateFlow<List<File>>(emptyList())
    @Volatile
    private var isOnBoothScreen: Boolean = false
    private var lastRemoteEnabled: Boolean? = null
    private var lastRemotePort: Int? = null
    private val appPackageName: String = repository.driveAuthManager.getPackageName()
    private val appSigningSha1: String = repository.driveAuthManager.getAppSigningSha1()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val sessionPhotosFlow = repository.activeSession.flatMapLatest { session ->
        if (session != null) repository.observePhotosForSession(session.id) else flowOf(emptyList())
    }

    private val coreDataFlow = combine(
        repository.activeSession,
        repository.allSessions,
        repository.allThemes,
        sessionPhotosFlow,
        repository.settingsFlow
    ) { active, sessions, themes, photos, settings ->
        CoreBundle(active, sessions, themes, photos, settings)
    }

    private val hardwareFlow = combine(
        networkMonitor.status,
        ftpServer.state,
        folderWatcher.state,
        usbCameraMonitor.state,
        remoteShutterServer.state
    ) { net, ftp, folder, usb, remote ->
        HardwareBundle(net, ftp, folder, usb, remote)
    }

    private val runtimePart1 = combine(
        _isProcessing,
        _lastProcessingMs,
        _selectedFilter,
        _isDriveTokenValid
    ) { isProcessing, lastMs, filter, driveValid ->
        RuntimePart1(isProcessing, lastMs, filter, driveValid)
    }

    private val runtimePart2 = combine(
        _driveQuotaSummary,
        _isDriveQuotaWarning,
        _storageMb,
        _pendingMultiPoseFiles
    ) { quotaSummary, quotaWarn, storageMb, pendingFiles ->
        RuntimePart2(quotaSummary, quotaWarn, storageMb, pendingFiles.map { it.absolutePath })
    }

    private val runtimeFlow = combine(runtimePart1, runtimePart2) { p1, p2 ->
        RuntimeBundle(
            isProcessing = p1.isProcessing,
            lastMs = p1.lastMs,
            filter = p1.filter,
            driveValid = p1.driveValid,
            quotaSummary = p2.quotaSummary,
            quotaWarn = p2.quotaWarn,
            storageMb = p2.storageMb,
            pendingMultiPosePaths = p2.pendingMultiPosePaths
        )
    }

    val uiState: StateFlow<BoothUiState> = combine(
        coreDataFlow,
        hardwareFlow,
        runtimeFlow
    ) { core, hw, rt ->
        val activeTheme = core.themes.firstOrNull { it.id == core.activeSession?.activeThemeId }
            ?: core.themes.firstOrNull()
        val stats = SessionStats(
            total = core.photos.size,
            uploaded = core.photos.count { it.photoStatus == PhotoStatus.UPLOADED },
            pending = core.photos.count {
                it.photoStatus == PhotoStatus.WAITING_UPLOAD || it.photoStatus == PhotoStatus.UPLOADING
            },
            failed = core.photos.count { it.photoStatus == PhotoStatus.FAILED }
        )
        BoothUiState(
            activeSession = core.activeSession,
            allSessions = core.sessions,
            themes = core.themes,
            activeTheme = activeTheme,
            sessionPhotos = core.photos,
            settings = core.settings,
            networkStatus = hw.net,
            ftpState = hw.ftp,
            folderState = hw.folder,
            usbState = hw.usb,
            remoteShutterState = hw.remote,
            pendingMultiPosePaths = rt.pendingMultiPosePaths,
            stats = stats,
            isDriveTokenValid = rt.driveValid,
            driveQuotaSummary = rt.quotaSummary,
            isDriveQuotaWarning = rt.quotaWarn,
            availableStorageMb = rt.storageMb,
            isProcessingPhoto = rt.isProcessing,
            lastProcessingMs = rt.lastMs,
            selectedFilter = rt.filter,
            isPrinterAvailable = printManager.isPrintServiceAvailable(),
            appPackageName = appPackageName,
            appSigningSha1 = appSigningSha1
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BoothUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            refreshDriveStatus()
        }
        startSequentialIntakeProcessor()
        observeSettingsForIntakeEngines()
    }

    private fun startSequentialIntakeProcessor() {
        viewModelScope.launch {
            for (file in intakeQueue) {
                processSinglePhotoFile(file)
            }
        }
    }

    private fun observeSettingsForIntakeEngines() {
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                when (settings.cameraSource) {
                    CameraSource.TABLET_CAMERA -> {
                        folderWatcher.stopWatching()
                        ftpServer.stop()
                        usbCameraMonitor.stopMonitoring()
                    }
                    CameraSource.WATCH_FOLDER -> {
                        ftpServer.stop()
                        usbCameraMonitor.stopMonitoring()
                        folderWatcher.startWatching(
                            treeUriString = settings.watchFolderUri,
                            label = settings.watchFolderLabel
                        ) { file ->
                            intakeQueue.send(file)
                        }
                    }
                    CameraSource.WIFI_FTP -> {
                        folderWatcher.stopWatching()
                        usbCameraMonitor.stopMonitoring()
                        ftpServer.start(
                            port = settings.ftpPort,
                            username = settings.ftpUsername,
                            password = settings.ftpPassword
                        ) { file ->
                            intakeQueue.send(file)
                        }
                    }
                    CameraSource.USB_OTG -> {
                        folderWatcher.stopWatching()
                        ftpServer.stop()
                        usbCameraMonitor.startMonitoring { file ->
                            intakeQueue.send(file)
                        }
                    }
                }

                // Manage Wi-Fi Remote Shutter server lifecycle
                if (lastRemoteEnabled != settings.remoteShutterEnabled || lastRemotePort != settings.remoteShutterPort) {
                    lastRemoteEnabled = settings.remoteShutterEnabled
                    lastRemotePort = settings.remoteShutterPort
                    if (settings.remoteShutterEnabled) {
                        remoteShutterServer.start(
                            port = settings.remoteShutterPort,
                            statusProvider = {
                                val st = uiState.value
                                RemoteStatusSnapshot(
                                    ready = isOnBoothScreen && !st.isProcessingPhoto,
                                    eventName = st.activeSession?.eventName ?: "LensaBooth",
                                    themeName = st.activeTheme?.name.orEmpty(),
                                    poseCount = st.activeTheme?.requiredPoseCount ?: 1,
                                    totalPhotos = st.stats.total,
                                    isProcessing = st.isProcessingPhoto
                                )
                            },
                            onRemoteTrigger = {
                                _events.emit(BoothEvent.TriggerShutterFromRemote("Wi-Fi Remote"))
                            }
                        )
                    } else {
                        remoteShutterServer.stop()
                    }
                }
            }
        }
    }

    fun setOnBoothScreen(active: Boolean) {
        isOnBoothScreen = active
    }

    fun onHardwareShutterKey(): Boolean {
        val state = uiState.value
        if (!isOnBoothScreen || !state.settings.bluetoothVolumeShutterEnabled) return false
        _events.tryEmit(BoothEvent.TriggerShutterFromRemote("Bluetooth / Tombol Volume"))
        return true
    }

    fun toggleRemoteShutter(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsRepository.updateSettings { it.copy(remoteShutterEnabled = enabled) }
        }
    }

    fun regenerateRemoteShutterToken() {
        remoteShutterServer.regenerateToken()
    }

    fun observePhoto(photoId: Long) = repository.observePhotoById(photoId)

    fun startSession(eventName: String, themeId: String) {
        viewModelScope.launch {
            _pendingMultiPoseFiles.value = emptyList()
            repository.startNewSession(eventName, themeId)
            _storageMb.value = repository.getAvailableStorageMb()
            _events.emit(BoothEvent.ShowMessage("Sesi \"$eventName\" dimulai"))
        }
    }

    fun selectTheme(themeId: String) {
        viewModelScope.launch {
            _pendingMultiPoseFiles.value = emptyList()
            val session = uiState.value.activeSession ?: return@launch
            repository.setActiveSessionTheme(session.id, themeId)
            val theme = uiState.value.themes.firstOrNull { it.id == themeId }
            if (theme != null) {
                _selectedFilter.value = theme.defaultFilterEnum
            }
        }
    }

    fun setOperationMode(mode: OperationMode) {
        viewModelScope.launch {
            repository.settingsRepository.updateSettings { it.copy(operationMode = mode) }
        }
    }

    fun setSelectedFilter(filter: PhotoFilter) {
        _selectedFilter.value = filter
    }

    fun toggleFrontCamera() {
        viewModelScope.launch {
            repository.settingsRepository.updateSettings { it.copy(useFrontCamera = !it.useFrontCamera) }
        }
    }

    fun submitCapturedPhotoFile(file: File) {
        viewModelScope.launch {
            intakeQueue.send(file)
        }
    }

    fun clearPendingMultiPose() {
        _pendingMultiPoseFiles.value = emptyList()
    }

    fun submitMultiPoseFiles(files: List<File>) {
        if (files.isEmpty()) return
        viewModelScope.launch {
            val state = uiState.value
            val session = state.activeSession ?: run {
                repository.ensureSeeded()
                return@launch
            }
            val theme = state.activeTheme ?: return@launch
            _pendingMultiPoseFiles.value = emptyList()
            _isProcessing.value = true
            val start = System.currentTimeMillis()
            try {
                val photo = repository.ingestAndProcessMultiPosePhotos(
                    sourceFiles = files,
                    session = session,
                    theme = theme,
                    filterOverride = _selectedFilter.value
                )
                _lastProcessingMs.value = System.currentTimeMillis() - start
                _storageMb.value = repository.getAvailableStorageMb()
                _events.emit(BoothEvent.OpenPreview(photo.id))
            } catch (e: Exception) {
                _events.emit(BoothEvent.ShowMessage("Gagal memproses foto multi-pose: ${e.localizedMessage}"))
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun importPhotoFromPicker(uri: Uri) {
        viewModelScope.launch {
            val copied = repository.copyUriToIncomingPhoto(uri)
            if (copied != null) {
                intakeQueue.send(copied)
            } else {
                _events.emit(BoothEvent.ShowMessage("Gagal membaca foto yang dipilih."))
            }
        }
    }

    private suspend fun processSinglePhotoFile(file: File) {
        val state = uiState.value
        val session = state.activeSession ?: run {
            repository.ensureSeeded()
            return
        }
        val theme = state.activeTheme ?: return
        val requiredPoses = theme.requiredPoseCount

        if (requiredPoses > 1) {
            val updated = _pendingMultiPoseFiles.value + file
            if (updated.size < requiredPoses) {
                _pendingMultiPoseFiles.value = updated
                _events.emit(
                    BoothEvent.ShowMessage(
                        "Pose ${updated.size} dari $requiredPoses diterima — ambil foto berikutnya!"
                    )
                )
                return
            }
            _pendingMultiPoseFiles.value = emptyList()
            _isProcessing.value = true
            val start = System.currentTimeMillis()
            try {
                val photo = repository.ingestAndProcessMultiPosePhotos(
                    sourceFiles = updated,
                    session = session,
                    theme = theme,
                    filterOverride = _selectedFilter.value
                )
                _lastProcessingMs.value = System.currentTimeMillis() - start
                _storageMb.value = repository.getAvailableStorageMb()
                _events.emit(BoothEvent.OpenPreview(photo.id))
            } catch (e: Exception) {
                _events.emit(BoothEvent.ShowMessage("Gagal memproses kolase: ${e.localizedMessage}"))
            } finally {
                _isProcessing.value = false
            }
            return
        }

        _isProcessing.value = true
        val start = System.currentTimeMillis()
        try {
            val photo = repository.ingestAndProcessPhoto(
                sourceFile = file,
                session = session,
                theme = theme,
                filterOverride = _selectedFilter.value
            )
            _lastProcessingMs.value = System.currentTimeMillis() - start
            _storageMb.value = repository.getAvailableStorageMb()
            _events.emit(BoothEvent.OpenPreview(photo.id))
        } catch (e: Exception) {
            _events.emit(BoothEvent.ShowMessage("Gagal memproses foto: ${e.localizedMessage}"))
        } finally {
            _isProcessing.value = false
        }
    }

    fun applyFilterOnPreview(photo: BoothPhotoEntity, filter: PhotoFilter) {
        viewModelScope.launch {
            val session = uiState.value.activeSession ?: return@launch
            val theme = uiState.value.themes.firstOrNull { it.id == photo.themeId }
                ?: uiState.value.activeTheme ?: return@launch
            _isProcessing.value = true
            try {
                _selectedFilter.value = filter
                repository.reprocessPhotoWithFilterOrTheme(photo, session, theme, filter)
            } catch (e: Exception) {
                _events.emit(BoothEvent.ShowMessage("Gagal menerapkan filter: ${e.localizedMessage}"))
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun applyThemeOnPreview(photo: BoothPhotoEntity, theme: BoothThemeEntity) {
        viewModelScope.launch {
            val session = uiState.value.activeSession ?: return@launch
            _isProcessing.value = true
            try {
                repository.setActiveSessionTheme(session.id, theme.id)
                val filter = runCatching { PhotoFilter.valueOf(photo.filterName) }.getOrDefault(theme.defaultFilterEnum)
                repository.reprocessPhotoWithFilterOrTheme(photo, session, theme, filter)
            } catch (e: Exception) {
                _events.emit(BoothEvent.ShowMessage("Gagal mengganti bingkai: ${e.localizedMessage}"))
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun retakePhoto(photoId: Long) {
        viewModelScope.launch {
            val archive = uiState.value.settings.retakeArchivesOriginal
            repository.handleRetakePhoto(photoId, archive)
        }
    }

    fun confirmPhotoAndUpload(photo: BoothPhotoEntity) {
        viewModelScope.launch {
            repository.enqueuePhotoForUpload(photo.id)
            if (uiState.value.settings.autoPrintEnabled) {
                printSinglePhoto(photo)
            }
            _events.emit(BoothEvent.OpenQrShare(photo.id))
        }
    }

    fun printSinglePhoto(photo: BoothPhotoEntity) {
        val settings = uiState.value.settings
        val file = File(photo.processedPath)
        viewModelScope.launch {
            if (!file.exists()) {
                _events.emit(BoothEvent.ShowMessage("Berkas foto tidak ditemukan untuk dicetak."))
                return@launch
            }
            _events.emit(
                BoothEvent.LaunchPrint(
                    photoIds = listOf(photo.id),
                    photoFiles = listOf(file),
                    paperSize = settings.printPaperSize,
                    orientation = settings.printOrientation,
                    layout = settings.printLayout,
                    showCutLines = settings.printCutLines,
                    jobName = "LensaBooth_${settings.printPaperSize.shortLabel}_Foto_${photo.sequenceNumber}",
                    successMessage = "Dikirim ke cetak ${settings.printPaperSize.shortLabel} ${settings.printOrientation.label} (${settings.printLayout.label})"
                )
            )
        }
    }

    fun printBatchPhotos(photos: List<BoothPhotoEntity>) {
        val settings = uiState.value.settings
        val validPairs = photos.mapNotNull { photo ->
            val file = File(photo.processedPath)
            if (file.exists()) photo.id to file else null
        }
        viewModelScope.launch {
            if (validPairs.isEmpty()) {
                _events.emit(BoothEvent.ShowMessage("Tidak ada berkas foto yang siap dicetak."))
                return@launch
            }
            _events.emit(
                BoothEvent.LaunchPrint(
                    photoIds = validPairs.map { it.first },
                    photoFiles = validPairs.map { it.second },
                    paperSize = settings.printPaperSize,
                    orientation = settings.printOrientation,
                    layout = settings.printLayout,
                    showCutLines = settings.printCutLines,
                    jobName = "LensaBooth_${settings.printPaperSize.shortLabel}_Batch_${validPairs.size}",
                    successMessage = "${validPairs.size} foto dikirim ke cetak ${settings.printPaperSize.shortLabel} ${settings.printOrientation.label}"
                )
            )
        }
    }

    fun executePrintWithActivity(activity: Activity?, event: BoothEvent.LaunchPrint) {
        viewModelScope.launch {
            if (activity == null) {
                _events.emit(BoothEvent.ShowMessage("Cetak gagal: layar aktif tidak ditemukan."))
                return@launch
            }
            val result = printManager.printPhotosA4(
                activity = activity,
                photoFiles = event.photoFiles,
                layout = event.layout,
                showCutLines = event.showCutLines,
                jobName = event.jobName,
                paperSize = event.paperSize,
                orientation = event.orientation
            )
            result.onSuccess {
                event.photoIds.forEach { repository.markPhotoPrinted(it) }
                _events.emit(BoothEvent.ShowMessage(event.successMessage))
            }.onFailure { err ->
                _events.emit(BoothEvent.ShowMessage("Cetak gagal: ${err.localizedMessage}. Foto tetap tersimpan aman."))
            }
        }
    }

    fun retryAllFailedUploads() {
        viewModelScope.launch {
            val savedEmail = uiState.value.settings.driveAccountEmail.takeIf { it.isNotBlank() }
            val token = repository.driveAuthManager.getOrRefreshAccessToken(savedEmail)
            if (token == null) {
                _isDriveTokenValid.value = false
                _events.emit(BoothEvent.ShowMessage("Silakan login Google Drive terlebih dahulu di Pengaturan."))
                return@launch
            }
            _isDriveTokenValid.value = true
            repository.retryAllFailedUploads()
            _events.emit(BoothEvent.ShowMessage("Mengunggah ulang foto yang gagal..."))
        }
    }

    fun retrySinglePhotoUpload(photoId: Long) {
        viewModelScope.launch {
            val savedEmail = uiState.value.settings.driveAccountEmail.takeIf { it.isNotBlank() }
            val token = repository.driveAuthManager.getOrRefreshAccessToken(savedEmail)
            if (token == null) {
                _isDriveTokenValid.value = false
                _events.emit(BoothEvent.ShowMessage("Login Google Drive diperlukan untuk mengunggah."))
                return@launch
            }
            _isDriveTokenValid.value = true
            repository.enqueuePhotoForUpload(photoId)
            _events.emit(BoothEvent.ShowMessage("Foto dimasukkan kembali ke antrean upload"))
        }
    }

    fun deletePhoto(photoId: Long) {
        viewModelScope.launch {
            repository.deletePhoto(photoId)
            _storageMb.value = repository.getAvailableStorageMb()
        }
    }

    fun onUsbIntentReceived() {
        if (uiState.value.settings.cameraSource == CameraSource.USB_OTG) {
            usbCameraMonitor.scanConnectedCameras(autoPromptPermission = true)
        }
    }

    fun triggerUsbCameraShutter() {
        viewModelScope.launch {
            val ok = usbCameraMonitor.triggerRemoteShutter()
            if (!ok) {
                _events.emit(
                    BoothEvent.ShowMessage(
                        "Gagal memicu rana Sony via USB. Pastikan mode Sony = PC Remote (atau tekan tombol shutter di kamera)."
                    )
                )
            }
        }
    }

    fun reconnectCameraSource() {
        val settings = uiState.value.settings
        when (settings.cameraSource) {
            CameraSource.WATCH_FOLDER -> {
                folderWatcher.startWatching(settings.watchFolderUri, settings.watchFolderLabel) { file ->
                    intakeQueue.send(file)
                }
            }
            CameraSource.WIFI_FTP -> {
                ftpServer.start(settings.ftpPort, settings.ftpUsername, settings.ftpPassword) { file ->
                    intakeQueue.send(file)
                }
            }
            CameraSource.USB_OTG -> {
                usbCameraMonitor.requestUsbPermission()
            }
            CameraSource.TABLET_CAMERA -> Unit
        }
        networkMonitor.refresh()
    }

    fun requestDriveSignIn(activity: Activity?) {
        viewModelScope.launch {
            val savedEmail = uiState.value.settings.driveAccountEmail.takeIf { it.isNotBlank() }
            val outcome = if (activity != null) {
                repository.driveAuthManager.requestInteractiveDriveSignIn(activity, savedEmail)
            } else {
                repository.driveAuthManager.requestDriveAuthorization(activity = null, accountEmail = savedEmail)
            }
            when (outcome) {
                is DriveAuthOutcome.Authorized -> {
                    _isDriveTokenValid.value = true
                    refreshDriveStatus()
                    repository.retryAllFailedUploads()
                    _events.emit(BoothEvent.ShowMessage("Google Drive berhasil terhubung!"))
                }
                is DriveAuthOutcome.ResolutionRequired -> {
                    _events.emit(BoothEvent.LaunchDriveConsent(outcome.pendingIntent))
                }
                is DriveAuthOutcome.Error -> {
                    _events.emit(BoothEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    fun handleDriveAuthIntentResult(activity: Activity?, data: Intent?) {
        viewModelScope.launch {
            when (val outcome = repository.driveAuthManager.handleAuthorizationResultIntent(activity, data)) {
                is DriveAuthOutcome.Authorized -> {
                    _isDriveTokenValid.value = true
                    refreshDriveStatus()
                    repository.retryAllFailedUploads()
                    _events.emit(BoothEvent.ShowMessage("Login Google Drive berhasil!"))
                }
                is DriveAuthOutcome.Error -> {
                    _events.emit(BoothEvent.ShowMessage(outcome.message))
                }
                is DriveAuthOutcome.ResolutionRequired -> Unit
            }
        }
    }

    fun disconnectDrive() {
        viewModelScope.launch {
            repository.driveAuthManager.clearAuthorization()
            repository.settingsRepository.updateSettings {
                it.copy(driveAccountEmail = "", driveAccountName = "")
            }
            _isDriveTokenValid.value = false
            _driveQuotaSummary.value = ""
            _isDriveQuotaWarning.value = false
            _events.emit(BoothEvent.ShowMessage("Akun Google Drive diputuskan."))
        }
    }

    fun refreshDriveStatus() {
        viewModelScope.launch {
            val savedEmail = uiState.value.settings.driveAccountEmail.takeIf { it.isNotBlank() }
            val hasStored = repository.driveAuthManager.hasValidStoredToken()
            val token = if (hasStored) {
                repository.driveAuthManager.getStoredTokenOrNull()
            } else if (savedEmail != null) {
                repository.driveAuthManager.getOrRefreshAccessToken(savedEmail)
            } else {
                null
            }
            val valid = !token.isNullOrBlank()
            _isDriveTokenValid.value = valid
            if (valid) {
                repository.fetchDriveAccountInfo().onSuccess { info ->
                    val usedGb = info.usageBytes / (1024.0 * 1024.0 * 1024.0)
                    val limitGb = info.limitBytes / (1024.0 * 1024.0 * 1024.0)
                    _driveQuotaSummary.value = if (info.limitBytes > 0L) {
                        String.format("%.2f GB / %.1f GB terpakai", usedGb, limitGb)
                    } else {
                        "Kuota Drive tidak terbatas"
                    }
                    _isDriveQuotaWarning.value = info.isQuotaNearlyFull
                }
            }
        }
    }

    fun updateSettings(transform: (BoothSettings) -> BoothSettings) {
        viewModelScope.launch {
            repository.settingsRepository.updateSettings(transform)
        }
    }

    fun setWatchFolder(uri: Uri, displayName: String) {
        viewModelScope.launch {
            repository.settingsRepository.updateSettings {
                it.copy(
                    watchFolderUri = uri.toString(),
                    watchFolderLabel = displayName,
                    cameraSource = CameraSource.WATCH_FOLDER
                )
            }
            _events.emit(BoothEvent.ShowMessage("Folder pantau diatur: $displayName"))
        }
    }

    fun importSchoolLogo(uri: Uri) {
        viewModelScope.launch {
            val file = repository.copyUriToInternalAsset(uri, "school_logo")
            if (file != null) {
                repository.settingsRepository.updateSettings { it.copy(schoolLogoPath = file.absolutePath) }
                _events.emit(BoothEvent.ShowMessage("Logo sekolah berhasil diperbarui"))
            } else {
                _events.emit(BoothEvent.ShowMessage("Gagal mengimpor logo sekolah"))
            }
        }
    }

    fun createCustomThemeFromPng(
        name: String,
        titleText: String,
        subtitleText: String,
        watermarkText: String,
        aspectRatio: AspectRatioPreset,
        logoPosition: LogoPosition,
        defaultFilter: PhotoFilter,
        framePngUri: Uri?,
        logoUri: Uri?,
        slots: List<TemplateSlot> = emptyList(),
        duplicateDualStrip: Boolean = false
    ) {
        viewModelScope.launch {
            val frameFile = framePngUri?.let { repository.copyUriToInternalAsset(it, "frame_png") }
            val logoFile = logoUri?.let { repository.copyUriToInternalAsset(it, "theme_logo") }
            val newTheme = BoothThemeEntity(
                id = "custom_${System.currentTimeMillis()}",
                name = name.trim().ifBlank { "Tema Kustom Pameran" },
                category = "Kustom",
                stylePreset = if (frameFile != null) {
                    FrameStylePreset.CUSTOM_PNG.name
                } else {
                    FrameStylePreset.CLASSIC_GALLERY.name
                },
                aspectRatio = aspectRatio.name,
                primaryColorHex = "#12151C",
                accentColorHex = "#F2B84B",
                textColorHex = "#F7F5F0",
                titleText = titleText.trim(),
                subtitleText = subtitleText.trim(),
                watermarkText = watermarkText.trim(),
                framePngPath = frameFile?.absolutePath,
                logoPath = logoFile?.absolutePath,
                logoPosition = logoPosition.name,
                defaultFilter = defaultFilter.name,
                isCustom = true,
                slotsJson = TemplateSlot.encodeList(slots),
                duplicateDualStrip = duplicateDualStrip
            )
            repository.saveCustomTheme(newTheme)
            uiState.value.activeSession?.let { repository.setActiveSessionTheme(it.id, newTheme.id) }
            val poseSuffix = if (newTheme.requiredPoseCount > 1) " (${newTheme.requiredPoseCount} Pose)" else ""
            _events.emit(BoothEvent.ShowMessage("Tema \"${newTheme.name}\"$poseSuffix disimpan & diaktifkan"))
        }
    }

    fun updateThemeDetails(theme: BoothThemeEntity) {
        viewModelScope.launch {
            repository.updateTheme(theme)
            _events.emit(BoothEvent.ShowMessage("Tema \"${theme.name}\" diperbarui"))
        }
    }

    fun deleteTheme(themeId: String) {
        viewModelScope.launch {
            repository.deleteTheme(themeId).onSuccess { deletedName ->
                _events.emit(BoothEvent.ShowMessage("Tema \"$deletedName\" dihapus"))
            }.onFailure { err ->
                _events.emit(BoothEvent.ShowMessage(err.localizedMessage ?: "Gagal menghapus tema."))
            }
        }
    }

    fun restoreDefaultThemes() {
        viewModelScope.launch {
            val count = repository.restoreDefaultThemes()
            _events.emit(
                BoothEvent.ShowMessage(
                    if (count > 0) "$count tema bawaan dipulihkan" else "Semua tema bawaan sudah tersedia"
                )
            )
        }
    }

    fun cleanUploadedLocalOriginals() {
        viewModelScope.launch {
            val removed = repository.cleanUploadedLocalOriginals()
            _storageMb.value = repository.getAvailableStorageMb()
            _events.emit(BoothEvent.ShowMessage("$removed foto asli yang sudah terunggah dibersihkan"))
        }
    }

    fun purgeExpiredDrivePhotos() {
        viewModelScope.launch {
            val removed = repository.purgeExpiredDrivePhotosNow()
            _events.emit(BoothEvent.ShowMessage("$removed foto kedaluwarsa dihapus dari Google Drive"))
        }
    }

    override fun onCleared() {
        super.onCleared()
        folderWatcher.stopWatching()
        ftpServer.stop()
        usbCameraMonitor.stopMonitoring()
        remoteShutterServer.stop()
    }

    private data class CoreBundle(
        val activeSession: BoothSessionEntity?,
        val sessions: List<BoothSessionEntity>,
        val themes: List<BoothThemeEntity>,
        val photos: List<BoothPhotoEntity>,
        val settings: BoothSettings
    )

    private data class HardwareBundle(
        val net: NetworkStatus,
        val ftp: FtpServerState,
        val folder: FolderWatcherState,
        val usb: UsbCameraState,
        val remote: RemoteShutterState
    )

    private data class RuntimePart1(
        val isProcessing: Boolean,
        val lastMs: Long,
        val filter: PhotoFilter,
        val driveValid: Boolean
    )

    private data class RuntimePart2(
        val quotaSummary: String,
        val quotaWarn: Boolean,
        val storageMb: Long,
        val pendingMultiPosePaths: List<String>
    )

    private data class RuntimeBundle(
        val isProcessing: Boolean,
        val lastMs: Long,
        val filter: PhotoFilter,
        val driveValid: Boolean,
        val quotaSummary: String,
        val quotaWarn: Boolean,
        val storageMb: Long,
        val pendingMultiPosePaths: List<String>
    )

    class Factory(private val app: LensaBoothApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BoothViewModel(
                repository = app.repository,
                printManager = app.printManager,
                networkMonitor = app.networkMonitor,
                folderWatcher = app.folderWatcherEngine,
                ftpServer = app.ftpServer,
                usbCameraMonitor = app.usbCameraMonitor,
                remoteShutterServer = app.remoteShutterServer
            ) as T
        }
    }
}
