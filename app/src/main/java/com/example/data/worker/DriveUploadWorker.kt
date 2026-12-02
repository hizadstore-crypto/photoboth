package com.example.data.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.BoothDatabase
import com.example.data.local.SecureTokenStorage
import com.example.data.local.SettingsRepository
import com.example.data.model.PhotoStatus
import com.example.data.remote.DriveApiException
import com.example.data.remote.GoogleDriveApiClient
import com.example.data.remote.GoogleDriveAuthManager
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.concurrent.TimeUnit

class DriveUploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = BoothDatabase.getInstance(applicationContext)
        val photoDao = db.photoDao()
        val sessionDao = db.sessionDao()
        val settings = SettingsRepository(applicationContext).settingsFlow.first()
        val tokenStorage = SecureTokenStorage(applicationContext)
        val authManager = GoogleDriveAuthManager(applicationContext, tokenStorage)
        val driveApi = GoogleDriveApiClient()

        val savedEmail = settings.driveAccountEmail.takeIf { it.isNotBlank() }
        var accessToken = authManager.getOrRefreshAccessToken(savedEmail)
            ?: return Result.failure()

        // 1. Clean up expired Drive photos automatically per retention policy (F-62)
        val now = System.currentTimeMillis()
        val expiredPhotos = photoDao.getExpiredUploadedPhotos(now)
        for (expired in expiredPhotos) {
            runCatching {
                expired.driveFileId?.let { driveApi.deleteFile(accessToken, it) }
                expired.driveOriginalFileId?.let { driveApi.deleteFile(accessToken, it) }
            }
            photoDao.updatePhoto(
                expired.copy(
                    driveFileId = null,
                    driveOriginalFileId = null,
                    driveShareUrl = null,
                    expiresAt = null,
                    errorMessage = "Kedaluwarsa & dibersihkan otomatis dari Drive"
                )
            )
        }

        // 2. Process upload queue sequentially
        val pending = photoDao.getPendingUploadPhotos()
        if (pending.isEmpty()) return Result.success()

        var needsRetry = false
        for (photo in pending) {
            val processedFile = File(photo.processedPath)
            if (!processedFile.exists()) {
                photoDao.updateUploadProgress(
                    photoId = photo.id,
                    status = PhotoStatus.FAILED.name,
                    errorMessage = "Berkas hasil lokal tidak ditemukan",
                    retryCount = photo.retryCount + 1
                )
                continue
            }

            photoDao.updateUploadProgress(
                photoId = photo.id,
                status = PhotoStatus.UPLOADING.name,
                errorMessage = null,
                retryCount = photo.retryCount
            )

            var retriedAuth = false
            while (true) {
                try {
                    val session = sessionDao.getSessionById(photo.sessionId)
                    val folderId = session?.driveFolderId?.takeIf { it.isNotBlank() } ?: run {
                        val createdId = driveApi.ensureSessionFolderHierarchy(
                            accessToken = accessToken,
                            rootFolderName = settings.driveRootFolderName,
                            eventName = session?.eventName ?: settings.schoolName,
                            dateLabel = session?.dateLabel ?: "Pameran"
                        )
                        if (session != null) {
                            sessionDao.updateDriveFolderId(session.id, createdId)
                        }
                        createdId
                    }

                    // Upload processed photo and grant per-file reader link ONLY
                    val uploaded = driveApi.uploadJpegPhoto(
                        accessToken = accessToken,
                        file = processedFile,
                        remoteFileName = processedFile.name,
                        parentFolderId = folderId,
                        makeSingleFilePublicReadable = true
                    )

                    // Optional upload of original unframed photo into private "Foto Asli" subfolder (F-34)
                    var originalDriveId: String? = null
                    if (settings.uploadOriginalToDrive) {
                        val origFile = File(photo.originalPath)
                        if (origFile.exists()) {
                            val origFolderId = driveApi.findOrCreateFolder(accessToken, "Foto Asli", folderId)
                            val origUploaded = driveApi.uploadJpegPhoto(
                                accessToken = accessToken,
                                file = origFile,
                                remoteFileName = origFile.name,
                                parentFolderId = origFolderId,
                                makeSingleFilePublicReadable = false
                            )
                            originalDriveId = origUploaded.fileId
                        }
                    }

                    val uploadedAt = System.currentTimeMillis()
                    val retentionMs = settings.photoRetentionDays.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
                    photoDao.markUploadSuccess(
                        photoId = photo.id,
                        driveFileId = uploaded.fileId,
                        driveOriginalFileId = originalDriveId,
                        driveShareUrl = uploaded.shareUrl,
                        uploadedAt = uploadedAt,
                        expiresAt = uploadedAt + retentionMs
                    )

                    if (settings.autoCleanLocalAfterUpload) {
                        runCatching { File(photo.originalPath).delete() }
                    }
                    break
                } catch (e: DriveApiException.TokenExpired) {
                    if (!retriedAuth) {
                        val refreshed = authManager.refreshTokenSilently(savedEmail)
                        if (refreshed != null) {
                            accessToken = refreshed
                            retriedAuth = true
                            continue
                        }
                    }
                    tokenStorage.clearToken()
                    photoDao.updateUploadProgress(
                        photoId = photo.id,
                        status = PhotoStatus.FAILED.name,
                        errorMessage = e.message,
                        retryCount = photo.retryCount + 1
                    )
                    return Result.failure()
                } catch (e: DriveApiException.QuotaExceeded) {
                    photoDao.updateUploadProgress(
                        photoId = photo.id,
                        status = PhotoStatus.FAILED.name,
                        errorMessage = e.message,
                        retryCount = photo.retryCount + 1
                    )
                    return Result.failure()
                } catch (e: Exception) {
                    val nextRetry = photo.retryCount + 1
                    val isPermanentFail = nextRetry >= MAX_RETRIES
                    photoDao.updateUploadProgress(
                        photoId = photo.id,
                        status = if (isPermanentFail) PhotoStatus.FAILED.name else PhotoStatus.WAITING_UPLOAD.name,
                        errorMessage = e.localizedMessage ?: "Gagal mengunggah, akan dicoba ulang",
                        retryCount = nextRetry
                    )
                    if (!isPermanentFail) needsRetry = true
                    break
                }
            }
        }

        return if (needsRetry) Result.retry() else Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "lensabooth_drive_upload_queue"
        private const val MAX_RETRIES = 6

        fun enqueue(context: Context, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                )
                .build()

            val request = OneTimeWorkRequestBuilder<DriveUploadWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    15L,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
        }
    }
}
