package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CameraSource
import com.example.data.model.OperationMode
import com.example.data.model.PrintLayout
import com.example.data.model.PrintOrientation
import com.example.data.model.PrintPaperSize
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.boothSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lensabooth_settings"
)

data class BoothSettings(
    val cameraSource: CameraSource = CameraSource.TABLET_CAMERA,
    val operationMode: OperationMode = OperationMode.OPERATOR,
    val watchFolderUri: String = "",
    val watchFolderLabel: String = "Folder Internal LensaBooth/Incoming",
    val ftpPort: Int = 2121,
    val ftpUsername: String = "sony",
    val ftpPassword: String = "booth2026",
    val countdownSeconds: Int = 3,
    val previewAutoAdvanceSeconds: Int = 6,
    val qrAutoReturnSeconds: Int = 20,
    val autoPrintEnabled: Boolean = false,
    val printPaperSize: PrintPaperSize = PrintPaperSize.A6,
    val printOrientation: PrintOrientation = PrintOrientation.PORTRAIT,
    val printLayout: PrintLayout = PrintLayout.ONE_PER_PAGE,
    val printCutLines: Boolean = true,
    val uploadOriginalToDrive: Boolean = false,
    val wifiOnlyUpload: Boolean = false,
    val driveRootFolderName: String = "Pameran Fotografi Sekolah",
    val driveAccountEmail: String = "",
    val driveAccountName: String = "",
    val photoRetentionDays: Int = 14,
    val kioskModeEnabled: Boolean = false,
    val pinLockEnabled: Boolean = true,
    val adminPin: String = "1234",
    val retakeArchivesOriginal: Boolean = false,
    val autoCleanLocalAfterUpload: Boolean = false,
    val schoolName: String = "Pameran Fotografi Sekolah 2026",
    val schoolLogoPath: String = "",
    val slideshowIntervalSeconds: Int = 4,
    val slideshowShowQr: Boolean = true,
    val useFrontCamera: Boolean = false,
    val remoteShutterEnabled: Boolean = false,
    val remoteShutterPort: Int = 8088,
    val bluetoothVolumeShutterEnabled: Boolean = true,
    val deletedDefaultThemeIds: Set<String> = emptySet()
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val CAMERA_SOURCE = stringPreferencesKey("camera_source")
        val OPERATION_MODE = stringPreferencesKey("operation_mode")
        val WATCH_FOLDER_URI = stringPreferencesKey("watch_folder_uri")
        val WATCH_FOLDER_LABEL = stringPreferencesKey("watch_folder_label")
        val FTP_PORT = intPreferencesKey("ftp_port")
        val FTP_USERNAME = stringPreferencesKey("ftp_username")
        val FTP_PASSWORD = stringPreferencesKey("ftp_password")
        val COUNTDOWN_SECONDS = intPreferencesKey("countdown_seconds")
        val PREVIEW_AUTO_ADVANCE = intPreferencesKey("preview_auto_advance")
        val QR_AUTO_RETURN = intPreferencesKey("qr_auto_return")
        val AUTO_PRINT = booleanPreferencesKey("auto_print")
        val PRINT_PAPER_SIZE = stringPreferencesKey("print_paper_size")
        val PRINT_ORIENTATION = stringPreferencesKey("print_orientation")
        val PRINT_LAYOUT = stringPreferencesKey("print_layout")
        val PRINT_CUT_LINES = booleanPreferencesKey("print_cut_lines")
        val UPLOAD_ORIGINAL = booleanPreferencesKey("upload_original")
        val WIFI_ONLY_UPLOAD = booleanPreferencesKey("wifi_only_upload")
        val DRIVE_ROOT_FOLDER = stringPreferencesKey("drive_root_folder")
        val DRIVE_EMAIL = stringPreferencesKey("drive_email")
        val DRIVE_NAME = stringPreferencesKey("drive_name")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val KIOSK_MODE = booleanPreferencesKey("kiosk_mode")
        val PIN_LOCK = booleanPreferencesKey("pin_lock")
        val ADMIN_PIN = stringPreferencesKey("admin_pin")
        val RETAKE_ARCHIVE = booleanPreferencesKey("retake_archive")
        val AUTO_CLEAN_LOCAL = booleanPreferencesKey("auto_clean_local")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val SCHOOL_LOGO_PATH = stringPreferencesKey("school_logo_path")
        val SLIDESHOW_INTERVAL = intPreferencesKey("slideshow_interval")
        val SLIDESHOW_SHOW_QR = booleanPreferencesKey("slideshow_show_qr")
        val USE_FRONT_CAMERA = booleanPreferencesKey("use_front_camera")
        val REMOTE_SHUTTER_ENABLED = booleanPreferencesKey("remote_shutter_enabled")
        val REMOTE_SHUTTER_PORT = intPreferencesKey("remote_shutter_port")
        val BLUETOOTH_VOLUME_SHUTTER = booleanPreferencesKey("bluetooth_volume_shutter")
        val DELETED_DEFAULT_THEME_IDS = stringSetPreferencesKey("deleted_default_theme_ids")
    }

    val settingsFlow: Flow<BoothSettings> = context.boothSettingsDataStore.data.map { prefs ->
        BoothSettings(
            cameraSource = runCatching {
                CameraSource.valueOf(prefs[Keys.CAMERA_SOURCE] ?: CameraSource.TABLET_CAMERA.name)
            }.getOrDefault(CameraSource.TABLET_CAMERA),
            operationMode = runCatching {
                OperationMode.valueOf(prefs[Keys.OPERATION_MODE] ?: OperationMode.OPERATOR.name)
            }.getOrDefault(OperationMode.OPERATOR),
            watchFolderUri = prefs[Keys.WATCH_FOLDER_URI] ?: "",
            watchFolderLabel = prefs[Keys.WATCH_FOLDER_LABEL] ?: "Folder Internal LensaBooth/Incoming",
            ftpPort = prefs[Keys.FTP_PORT] ?: 2121,
            ftpUsername = prefs[Keys.FTP_USERNAME] ?: "sony",
            ftpPassword = prefs[Keys.FTP_PASSWORD] ?: "booth2026",
            countdownSeconds = prefs[Keys.COUNTDOWN_SECONDS] ?: 3,
            previewAutoAdvanceSeconds = prefs[Keys.PREVIEW_AUTO_ADVANCE] ?: 6,
            qrAutoReturnSeconds = prefs[Keys.QR_AUTO_RETURN] ?: 20,
            autoPrintEnabled = prefs[Keys.AUTO_PRINT] ?: false,
            printPaperSize = runCatching {
                PrintPaperSize.valueOf(prefs[Keys.PRINT_PAPER_SIZE] ?: PrintPaperSize.A6.name)
            }.getOrDefault(PrintPaperSize.A6),
            printOrientation = runCatching {
                PrintOrientation.valueOf(prefs[Keys.PRINT_ORIENTATION] ?: PrintOrientation.PORTRAIT.name)
            }.getOrDefault(PrintOrientation.PORTRAIT),
            printLayout = runCatching {
                PrintLayout.valueOf(prefs[Keys.PRINT_LAYOUT] ?: PrintLayout.ONE_PER_PAGE.name)
            }.getOrDefault(PrintLayout.ONE_PER_PAGE),
            printCutLines = prefs[Keys.PRINT_CUT_LINES] ?: true,
            uploadOriginalToDrive = prefs[Keys.UPLOAD_ORIGINAL] ?: false,
            wifiOnlyUpload = prefs[Keys.WIFI_ONLY_UPLOAD] ?: false,
            driveRootFolderName = prefs[Keys.DRIVE_ROOT_FOLDER] ?: "Pameran Fotografi Sekolah",
            driveAccountEmail = prefs[Keys.DRIVE_EMAIL] ?: "",
            driveAccountName = prefs[Keys.DRIVE_NAME] ?: "",
            photoRetentionDays = prefs[Keys.RETENTION_DAYS] ?: 14,
            kioskModeEnabled = prefs[Keys.KIOSK_MODE] ?: false,
            pinLockEnabled = prefs[Keys.PIN_LOCK] ?: true,
            adminPin = prefs[Keys.ADMIN_PIN] ?: "1234",
            retakeArchivesOriginal = prefs[Keys.RETAKE_ARCHIVE] ?: false,
            autoCleanLocalAfterUpload = prefs[Keys.AUTO_CLEAN_LOCAL] ?: false,
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "Pameran Fotografi Sekolah 2026",
            schoolLogoPath = prefs[Keys.SCHOOL_LOGO_PATH] ?: "",
            slideshowIntervalSeconds = prefs[Keys.SLIDESHOW_INTERVAL] ?: 4,
            slideshowShowQr = prefs[Keys.SLIDESHOW_SHOW_QR] ?: true,
            useFrontCamera = prefs[Keys.USE_FRONT_CAMERA] ?: false,
            remoteShutterEnabled = prefs[Keys.REMOTE_SHUTTER_ENABLED] ?: false,
            remoteShutterPort = prefs[Keys.REMOTE_SHUTTER_PORT] ?: 8088,
            bluetoothVolumeShutterEnabled = prefs[Keys.BLUETOOTH_VOLUME_SHUTTER] ?: true,
            deletedDefaultThemeIds = prefs[Keys.DELETED_DEFAULT_THEME_IDS] ?: emptySet()
        )
    }

    suspend fun updateSettings(transform: (BoothSettings) -> BoothSettings) {
        context.boothSettingsDataStore.edit { prefs ->
            val current = BoothSettings(
                cameraSource = runCatching {
                    CameraSource.valueOf(prefs[Keys.CAMERA_SOURCE] ?: CameraSource.TABLET_CAMERA.name)
                }.getOrDefault(CameraSource.TABLET_CAMERA),
                operationMode = runCatching {
                    OperationMode.valueOf(prefs[Keys.OPERATION_MODE] ?: OperationMode.OPERATOR.name)
                }.getOrDefault(OperationMode.OPERATOR),
                watchFolderUri = prefs[Keys.WATCH_FOLDER_URI] ?: "",
                watchFolderLabel = prefs[Keys.WATCH_FOLDER_LABEL] ?: "Folder Internal LensaBooth/Incoming",
                ftpPort = prefs[Keys.FTP_PORT] ?: 2121,
                ftpUsername = prefs[Keys.FTP_USERNAME] ?: "sony",
                ftpPassword = prefs[Keys.FTP_PASSWORD] ?: "booth2026",
                countdownSeconds = prefs[Keys.COUNTDOWN_SECONDS] ?: 3,
                previewAutoAdvanceSeconds = prefs[Keys.PREVIEW_AUTO_ADVANCE] ?: 6,
                qrAutoReturnSeconds = prefs[Keys.QR_AUTO_RETURN] ?: 20,
                autoPrintEnabled = prefs[Keys.AUTO_PRINT] ?: false,
                printPaperSize = runCatching {
                    PrintPaperSize.valueOf(prefs[Keys.PRINT_PAPER_SIZE] ?: PrintPaperSize.A6.name)
                }.getOrDefault(PrintPaperSize.A6),
                printOrientation = runCatching {
                    PrintOrientation.valueOf(prefs[Keys.PRINT_ORIENTATION] ?: PrintOrientation.PORTRAIT.name)
                }.getOrDefault(PrintOrientation.PORTRAIT),
                printLayout = runCatching {
                    PrintLayout.valueOf(prefs[Keys.PRINT_LAYOUT] ?: PrintLayout.ONE_PER_PAGE.name)
                }.getOrDefault(PrintLayout.ONE_PER_PAGE),
                printCutLines = prefs[Keys.PRINT_CUT_LINES] ?: true,
                uploadOriginalToDrive = prefs[Keys.UPLOAD_ORIGINAL] ?: false,
                wifiOnlyUpload = prefs[Keys.WIFI_ONLY_UPLOAD] ?: false,
                driveRootFolderName = prefs[Keys.DRIVE_ROOT_FOLDER] ?: "Pameran Fotografi Sekolah",
                driveAccountEmail = prefs[Keys.DRIVE_EMAIL] ?: "",
                driveAccountName = prefs[Keys.DRIVE_NAME] ?: "",
                photoRetentionDays = prefs[Keys.RETENTION_DAYS] ?: 14,
                kioskModeEnabled = prefs[Keys.KIOSK_MODE] ?: false,
                pinLockEnabled = prefs[Keys.PIN_LOCK] ?: true,
                adminPin = prefs[Keys.ADMIN_PIN] ?: "1234",
                retakeArchivesOriginal = prefs[Keys.RETAKE_ARCHIVE] ?: false,
                autoCleanLocalAfterUpload = prefs[Keys.AUTO_CLEAN_LOCAL] ?: false,
                schoolName = prefs[Keys.SCHOOL_NAME] ?: "Pameran Fotografi Sekolah 2026",
                schoolLogoPath = prefs[Keys.SCHOOL_LOGO_PATH] ?: "",
                slideshowIntervalSeconds = prefs[Keys.SLIDESHOW_INTERVAL] ?: 4,
                slideshowShowQr = prefs[Keys.SLIDESHOW_SHOW_QR] ?: true,
                useFrontCamera = prefs[Keys.USE_FRONT_CAMERA] ?: false,
                remoteShutterEnabled = prefs[Keys.REMOTE_SHUTTER_ENABLED] ?: false,
                remoteShutterPort = prefs[Keys.REMOTE_SHUTTER_PORT] ?: 8088,
                bluetoothVolumeShutterEnabled = prefs[Keys.BLUETOOTH_VOLUME_SHUTTER] ?: true,
                deletedDefaultThemeIds = prefs[Keys.DELETED_DEFAULT_THEME_IDS] ?: emptySet()
            )
            val updated = transform(current)
            prefs[Keys.CAMERA_SOURCE] = updated.cameraSource.name
            prefs[Keys.OPERATION_MODE] = updated.operationMode.name
            prefs[Keys.WATCH_FOLDER_URI] = updated.watchFolderUri
            prefs[Keys.WATCH_FOLDER_LABEL] = updated.watchFolderLabel
            prefs[Keys.FTP_PORT] = updated.ftpPort
            prefs[Keys.FTP_USERNAME] = updated.ftpUsername
            prefs[Keys.FTP_PASSWORD] = updated.ftpPassword
            prefs[Keys.COUNTDOWN_SECONDS] = updated.countdownSeconds
            prefs[Keys.PREVIEW_AUTO_ADVANCE] = updated.previewAutoAdvanceSeconds
            prefs[Keys.QR_AUTO_RETURN] = updated.qrAutoReturnSeconds
            prefs[Keys.AUTO_PRINT] = updated.autoPrintEnabled
            prefs[Keys.PRINT_PAPER_SIZE] = updated.printPaperSize.name
            prefs[Keys.PRINT_ORIENTATION] = updated.printOrientation.name
            prefs[Keys.PRINT_LAYOUT] = updated.printLayout.name
            prefs[Keys.PRINT_CUT_LINES] = updated.printCutLines
            prefs[Keys.UPLOAD_ORIGINAL] = updated.uploadOriginalToDrive
            prefs[Keys.WIFI_ONLY_UPLOAD] = updated.wifiOnlyUpload
            prefs[Keys.DRIVE_ROOT_FOLDER] = updated.driveRootFolderName
            prefs[Keys.DRIVE_EMAIL] = updated.driveAccountEmail
            prefs[Keys.DRIVE_NAME] = updated.driveAccountName
            prefs[Keys.RETENTION_DAYS] = updated.photoRetentionDays
            prefs[Keys.KIOSK_MODE] = updated.kioskModeEnabled
            prefs[Keys.PIN_LOCK] = updated.pinLockEnabled
            prefs[Keys.ADMIN_PIN] = updated.adminPin
            prefs[Keys.RETAKE_ARCHIVE] = updated.retakeArchivesOriginal
            prefs[Keys.AUTO_CLEAN_LOCAL] = updated.autoCleanLocalAfterUpload
            prefs[Keys.SCHOOL_NAME] = updated.schoolName
            prefs[Keys.SCHOOL_LOGO_PATH] = updated.schoolLogoPath
            prefs[Keys.SLIDESHOW_INTERVAL] = updated.slideshowIntervalSeconds
            prefs[Keys.SLIDESHOW_SHOW_QR] = updated.slideshowShowQr
            prefs[Keys.USE_FRONT_CAMERA] = updated.useFrontCamera
            prefs[Keys.REMOTE_SHUTTER_ENABLED] = updated.remoteShutterEnabled
            prefs[Keys.REMOTE_SHUTTER_PORT] = updated.remoteShutterPort
            prefs[Keys.BLUETOOTH_VOLUME_SHUTTER] = updated.bluetoothVolumeShutterEnabled
            prefs[Keys.DELETED_DEFAULT_THEME_IDS] = updated.deletedDefaultThemeIds
        }
    }
}
