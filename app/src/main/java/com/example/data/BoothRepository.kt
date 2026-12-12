package com.example.data

import android.content.Context
import android.net.Uri
import android.os.StatFs
import com.example.data.local.BoothDatabase
import com.example.data.local.BoothPhotoEntity
import com.example.data.local.BoothSessionEntity
import com.example.data.local.BoothSettings
import com.example.data.local.BoothThemeEntity
import com.example.data.local.DefaultThemes
import com.example.data.local.SecureTokenStorage
import com.example.data.local.SettingsRepository
import com.example.data.model.PhotoFilter
import com.example.data.model.PhotoStatus
import com.example.data.remote.DriveAccountInfo
import com.example.data.remote.GoogleDriveApiClient
import com.example.data.remote.GoogleDriveAuthManager
import com.example.data.worker.DriveUploadWorker
import com.example.engine.PhotoProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BoothRepository(
    private val context: Context,
    private val database: BoothDatabase,
    val settingsRepository: SettingsRepository,
    val tokenStorage: SecureTokenStorage,
    val photoProcessor: PhotoProcessor,
    val driveApiClient: GoogleDriveApiClient,
    val driveAuthManager: GoogleDriveAuthManager
) {
    private val sessionDao = database.sessionDao()
    private val photoDao = database.photoDao()
    private val themeDao = database.themeDao()

    val activeSession: Flow<BoothSessionEntity?> = sessionDao.observeActiveSession()
    val allSessions: Flow<List<BoothSessionEntity>> = sessionDao.observeAllSessions()
    val allThemes: Flow<List<BoothThemeEntity>> = themeDao.observeAllThemes()
    val allVisiblePhotos: Flow<List<BoothPhotoEntity>> = photoDao.observeAllVisiblePhotos()
    val settingsFlow: Flow<BoothSettings> = settingsRepository.settingsFlow

    fun observePhotosForSession(sessionId: Long): Flow<List<BoothPhotoEntity>> =
        photoDao.observePhotosForSession(sessionId)

    fun observePhotoById(photoId: Long): Flow<BoothPhotoEntity?> =
        photoDao.observePhotoById(photoId)

    suspend fun ensureSeeded() {
        val deletedIds = settingsRepository.settingsFlow.first().deletedDefaultThemeIds
        val initialThemes = DefaultThemes.buildInitialThemes()
            .filterNot { it.id in deletedIds }
        // Insert any newly added built-in themes using IGNORE so existing user edits stay untouched
        if (initialThemes.isNotEmpty()) {
            themeDao.insertThemes(initialThemes)
        }
        val active = sessionDao.getActiveSession()
        if (active == null) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val firstThemeId = themeDao.getAllThemesOnce().firstOrNull()?.id ?: "theme_01"
            sessionDao.insertSession(
                BoothSessionEntity(
                    eventName = "Pameran Fotografi Sekolah 2026 - Hari 1",
                    dateLabel = today,
                    activeThemeId = firstThemeId,
                    isActive = true
                )
            )
        }
    }

    suspend fun startNewSession(eventName: String, themeId: String): BoothSessionEntity {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        sessionDao.deactivateAllSessions()
        val cleanName = eventName.trim().ifBlank { "Pameran Fotografi $today" }
        val newId = sessionDao.insertSession(
            BoothSessionEntity(
                eventName = cleanName,
                dateLabel = today,
                activeThemeId = themeId,
                isActive = true
            )
        )
        return sessionDao.getSessionById(newId)!!
    }

    suspend fun setActiveSessionTheme(sessionId: Long, themeId: String) {
        sessionDao.updateActiveTheme(sessionId, themeId)
    }

    suspend fun ingestAndProcessPhoto(
        sourceFile: File,
        session: BoothSessionEntity,
        theme: BoothThemeEntity,
        filterOverride: PhotoFilter? = null
    ): BoothPhotoEntity = ingestAndProcessMultiPosePhotos(
        sourceFiles = listOf(sourceFile),
        session = session,
        theme = theme,
        filterOverride = filterOverride
    )

    suspend fun ingestAndProcessMultiPosePhotos(
        sourceFiles: List<File>,
        session: BoothSessionEntity,
        theme: BoothThemeEntity,
        filterOverride: PhotoFilter? = null
    ): BoothPhotoEntity = withContext(Dispatchers.IO) {
        val nextSeq = photoDao.getMaxSequenceForSession(session.id) + 1
        val savedOriginals = sourceFiles.mapIndexed { idx, src ->
            val dest = if (idx == 0) {
                photoProcessor.createOriginalFile(nextSeq)
            } else {
                val base = photoProcessor.createOriginalFile(nextSeq)
                File(base.parentFile, base.nameWithoutExtension + "_P${idx + 1}.jpg")
            }
            if (src.absolutePath != dest.absolutePath) {
                src.copyTo(dest, overwrite = true)
            }
            dest
        }

        val settings = settingsRepository.settingsFlow.first()
        val effectiveFilter = filterOverride ?: theme.defaultFilterEnum
        val processedFile = photoProcessor.processMultiPosePhotos(
            originalFiles = savedOriginals,
            theme = theme,
            filter = effectiveFilter,
            eventName = session.eventName,
            dateLabel = session.dateLabel,
            sequenceNumber = nextSeq,
            fallbackLogoPath = settings.schoolLogoPath
        )

        val extraJson = if (savedOriginals.size > 1) {
            JSONArray().apply { savedOriginals.forEach { put(it.absolutePath) } }.toString()
        } else {
            ""
        }

        val entity = BoothPhotoEntity(
            sessionId = session.id,
            sequenceNumber = nextSeq,
            originalPath = savedOriginals.first().absolutePath,
            extraOriginalPathsJson = extraJson,
            processedPath = processedFile.absolutePath,
            status = PhotoStatus.PROCESSED.name,
            themeId = theme.id,
            filterName = effectiveFilter.name
        )
        val id = photoDao.insertPhoto(entity)
        entity.copy(id = id)
    }

    suspend fun reprocessPhotoWithFilterOrTheme(
        photo: BoothPhotoEntity,
        session: BoothSessionEntity,
        theme: BoothThemeEntity,
        filter: PhotoFilter
    ): BoothPhotoEntity = withContext(Dispatchers.IO) {
        val settings = settingsRepository.settingsFlow.first()
        val origFiles = photo.allOriginalPaths.map { File(it) }.filter { it.exists() }
            .ifEmpty { listOf(File(photo.originalPath)) }
        val newProcessed = photoProcessor.processMultiPosePhotos(
            originalFiles = origFiles,
            theme = theme,
            filter = filter,
            eventName = session.eventName,
            dateLabel = session.dateLabel,
            sequenceNumber = photo.sequenceNumber,
            fallbackLogoPath = settings.schoolLogoPath
        )
        runCatching { File(photo.processedPath).delete() }
        val updated = photo.copy(
            processedPath = newProcessed.absolutePath,
            themeId = theme.id,
            filterName = filter.name
        )
        photoDao.updatePhoto(updated)
        updated
    }

    suspend fun enqueuePhotoForUpload(photoId: Long) {
        val photo = photoDao.getPhotoById(photoId) ?: return
        if (photo.photoStatus == PhotoStatus.UPLOADED) return
        photoDao.updateUploadProgress(
            photoId = photoId,
            status = PhotoStatus.WAITING_UPLOAD.name,
            errorMessage = null,
            retryCount = photo.retryCount
        )
        val settings = settingsRepository.settingsFlow.first()
        DriveUploadWorker.enqueue(context, settings.wifiOnlyUpload)
    }

    suspend fun retryAllFailedUploads() {
        photoDao.resetAllFailedToWaiting()
        val settings = settingsRepository.settingsFlow.first()
        DriveUploadWorker.enqueue(context, settings.wifiOnlyUpload)
    }

    suspend fun handleRetakePhoto(photoId: Long, archiveInsteadOfDelete: Boolean) = withContext(Dispatchers.IO) {
        val photo = photoDao.getPhotoById(photoId) ?: return@withContext
        if (archiveInsteadOfDelete) {
            photoDao.updateUploadProgress(
                photoId = photoId,
                status = PhotoStatus.ARCHIVED.name,
                errorMessage = "Diulang oleh operator",
                retryCount = photo.retryCount
            )
        } else {
            runCatching { File(photo.originalPath).delete() }
            runCatching { File(photo.processedPath).delete() }
            photoDao.deletePhotoById(photoId)
        }
    }

    suspend fun deletePhoto(photoId: Long) = withContext(Dispatchers.IO) {
        val photo = photoDao.getPhotoById(photoId) ?: return@withContext
        runCatching { File(photo.originalPath).delete() }
        runCatching { File(photo.processedPath).delete() }
        photoDao.deletePhotoById(photoId)
    }

    suspend fun markPhotoPrinted(photoId: Long) {
        photoDao.markPrinted(photoId)
    }

    suspend fun saveCustomTheme(theme: BoothThemeEntity) {
        themeDao.insertTheme(theme)
    }

    suspend fun updateTheme(theme: BoothThemeEntity) {
        themeDao.updateTheme(theme)
    }

    suspend fun deleteCustomTheme(themeId: String) {
        deleteTheme(themeId)
    }

    suspend fun deleteTheme(themeId: String): Result<String> {
        val allThemes = themeDao.getAllThemesOnce()
        val target = allThemes.firstOrNull { it.id == themeId }
            ?: return Result.failure(IllegalStateException("Tema tidak ditemukan."))
        if (allThemes.size <= 1) {
            return Result.failure(IllegalStateException("Minimal harus ada 1 tema aktif yang tersisa."))
        }

        if (!target.isCustom) {
            settingsRepository.updateSettings { current ->
                current.copy(deletedDefaultThemeIds = current.deletedDefaultThemeIds + themeId)
            }
        }
        themeDao.deleteThemeById(themeId)

        if (target.isCustom) {
            target.framePngPath?.takeIf { it.isNotBlank() }?.let { runCatching { File(it).delete() } }
            target.logoPath?.takeIf { it.isNotBlank() }?.let { runCatching { File(it).delete() } }
        }

        val active = sessionDao.getActiveSession()
        if (active != null && active.activeThemeId == themeId) {
            val fallbackId = allThemes.firstOrNull { it.id != themeId }?.id
            if (fallbackId != null) {
                sessionDao.updateActiveTheme(active.id, fallbackId)
            }
        }
        return Result.success(target.name)
    }

    suspend fun restoreDefaultThemes(): Int {
        val currentDeleted = settingsRepository.settingsFlow.first().deletedDefaultThemeIds
        settingsRepository.updateSettings { it.copy(deletedDefaultThemeIds = emptySet()) }
        val defaults = DefaultThemes.buildInitialThemes()
        val existingIds = themeDao.getAllThemesOnce().map { it.id }.toSet()
        val toRestore = defaults.filter { it.id !in existingIds }
        if (toRestore.isNotEmpty()) {
            themeDao.insertThemes(toRestore)
        }
        return currentDeleted.size.coerceAtLeast(toRestore.size)
    }

    suspend fun copyUriToInternalAsset(uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        runCatching {
            val framesDir = File(context.filesDir, "frames").apply { mkdirs() }
            val dest = File(framesDir, "${prefix}_${System.currentTimeMillis()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
            if (dest.exists() && dest.length() > 0L) dest else null
        }.getOrNull()
    }

    suspend fun copyUriToIncomingPhoto(uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "incoming").apply { mkdirs() }
            val dest = File(dir, "IMPORT_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
            if (dest.exists() && dest.length() > 0L) dest else null
        }.getOrNull()
    }

    suspend fun fetchDriveAccountInfo(): Result<DriveAccountInfo> {
        val savedEmail = settingsRepository.settingsFlow.first().driveAccountEmail.takeIf { it.isNotBlank() }
        val token = driveAuthManager.getOrRefreshAccessToken(savedEmail)
            ?: return Result.failure(IllegalStateException("Belum login Google Drive"))
        return runCatching {
            val info = driveApiClient.fetchAccountInfo(token)
            settingsRepository.updateSettings {
                it.copy(
                    driveAccountEmail = info.emailAddress,
                    driveAccountName = info.displayName
                )
            }
            info
        }
    }

    suspend fun cleanUploadedLocalOriginals(): Int = withContext(Dispatchers.IO) {
        var count = 0
        val uploaded = photoDao.getAllUploadedPhotos()
        for (photo in uploaded) {
            val orig = File(photo.originalPath)
            if (orig.exists() && orig.delete()) {
                count++
            }
        }
        count
    }

    suspend fun purgeExpiredDrivePhotosNow(): Int {
        val savedEmail = settingsRepository.settingsFlow.first().driveAccountEmail.takeIf { it.isNotBlank() }
        val token = driveAuthManager.getOrRefreshAccessToken(savedEmail) ?: return 0
        val expired = photoDao.getExpiredUploadedPhotos(System.currentTimeMillis())
        var count = 0
        for (photo in expired) {
            runCatching {
                photo.driveFileId?.let { driveApiClient.deleteFile(token, it) }
                photo.driveOriginalFileId?.let { driveApiClient.deleteFile(token, it) }
                photoDao.updatePhoto(
                    photo.copy(
                        driveFileId = null,
                        driveOriginalFileId = null,
                        driveShareUrl = null,
                        expiresAt = null
                    )
                )
                count++
            }
        }
        return count
    }

    fun getAvailableStorageMb(): Long {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
        }.getOrDefault(1024L)
    }
}
