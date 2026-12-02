package com.example

import android.app.Application
import com.example.data.BoothRepository
import com.example.data.local.BoothDatabase
import com.example.data.local.SecureTokenStorage
import com.example.data.local.SettingsRepository
import com.example.data.remote.GoogleDriveApiClient
import com.example.data.remote.GoogleDriveAuthManager
import com.example.engine.A4PrintManager
import com.example.engine.EmbeddedFtpServer
import com.example.engine.FolderWatcherEngine
import com.example.engine.NetworkMonitor
import com.example.engine.PhotoProcessor
import com.example.engine.RemoteShutterServer
import com.example.engine.UsbCameraMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LensaBoothApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: BoothDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var tokenStorage: SecureTokenStorage
        private set
    lateinit var photoProcessor: PhotoProcessor
        private set
    lateinit var printManager: A4PrintManager
        private set
    lateinit var driveApiClient: GoogleDriveApiClient
        private set
    lateinit var driveAuthManager: GoogleDriveAuthManager
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set
    lateinit var folderWatcherEngine: FolderWatcherEngine
        private set
    lateinit var ftpServer: EmbeddedFtpServer
        private set
    lateinit var usbCameraMonitor: UsbCameraMonitor
        private set
    lateinit var remoteShutterServer: RemoteShutterServer
        private set
    lateinit var repository: BoothRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = BoothDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        tokenStorage = SecureTokenStorage(this)
        photoProcessor = PhotoProcessor(this)
        printManager = A4PrintManager(this)
        driveApiClient = GoogleDriveApiClient()
        driveAuthManager = GoogleDriveAuthManager(this, tokenStorage)
        networkMonitor = NetworkMonitor(this)
        folderWatcherEngine = FolderWatcherEngine(this, appScope)
        ftpServer = EmbeddedFtpServer(this, appScope)
        usbCameraMonitor = UsbCameraMonitor(this, appScope)
        remoteShutterServer = RemoteShutterServer(this, appScope)
        repository = BoothRepository(
            context = this,
            database = database,
            settingsRepository = settingsRepository,
            tokenStorage = tokenStorage,
            photoProcessor = photoProcessor,
            driveApiClient = driveApiClient,
            driveAuthManager = driveAuthManager
        )
    }
}
