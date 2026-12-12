package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observeAllSessions(): Flow<List<BoothSessionEntity>>

    @Query("SELECT * FROM sessions WHERE isActive = 1 ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveSession(): Flow<BoothSessionEntity?>

    @Query("SELECT * FROM sessions WHERE isActive = 1 ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSession(): BoothSessionEntity?

    @Query("SELECT * FROM sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): BoothSessionEntity?

    @Query("UPDATE sessions SET isActive = 0")
    suspend fun deactivateAllSessions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: BoothSessionEntity): Long

    @Update
    suspend fun updateSession(session: BoothSessionEntity)

    @Query("UPDATE sessions SET activeThemeId = :themeId WHERE id = :sessionId")
    suspend fun updateActiveTheme(sessionId: Long, themeId: String)

    @Query("UPDATE sessions SET driveFolderId = :folderId WHERE id = :sessionId")
    suspend fun updateDriveFolderId(sessionId: Long, folderId: String)
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos WHERE sessionId = :sessionId AND status != 'ARCHIVED' ORDER BY createdAt DESC")
    fun observePhotosForSession(sessionId: Long): Flow<List<BoothPhotoEntity>>

    @Query("SELECT * FROM photos WHERE status != 'ARCHIVED' ORDER BY createdAt DESC")
    fun observeAllVisiblePhotos(): Flow<List<BoothPhotoEntity>>

    @Query("SELECT * FROM photos WHERE id = :photoId LIMIT 1")
    fun observePhotoById(photoId: Long): Flow<BoothPhotoEntity?>

    @Query("SELECT * FROM photos WHERE id = :photoId LIMIT 1")
    suspend fun getPhotoById(photoId: Long): BoothPhotoEntity?

    @Query("SELECT * FROM photos WHERE status IN ('WAITING_UPLOAD', 'FAILED') ORDER BY createdAt ASC")
    suspend fun getPendingUploadPhotos(): List<BoothPhotoEntity>

    @Query("SELECT * FROM photos WHERE status = 'UPLOADED' AND expiresAt IS NOT NULL AND expiresAt <= :nowMillis")
    suspend fun getExpiredUploadedPhotos(nowMillis: Long): List<BoothPhotoEntity>

    @Query("SELECT * FROM photos WHERE status = 'UPLOADED'")
    suspend fun getAllUploadedPhotos(): List<BoothPhotoEntity>

    @Query("SELECT COALESCE(MAX(sequenceNumber), 0) FROM photos WHERE sessionId = :sessionId")
    suspend fun getMaxSequenceForSession(sessionId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: BoothPhotoEntity): Long

    @Update
    suspend fun updatePhoto(photo: BoothPhotoEntity)

    @Query("UPDATE photos SET status = :status, errorMessage = :errorMessage, retryCount = :retryCount WHERE id = :photoId")
    suspend fun updateUploadProgress(
        photoId: Long,
        status: String,
        errorMessage: String?,
        retryCount: Int
    )

    @Query(
        """
        UPDATE photos
        SET status = 'UPLOADED',
            driveFileId = :driveFileId,
            driveOriginalFileId = :driveOriginalFileId,
            driveShareUrl = :driveShareUrl,
            uploadedAt = :uploadedAt,
            expiresAt = :expiresAt,
            errorMessage = NULL
        WHERE id = :photoId
        """
    )
    suspend fun markUploadSuccess(
        photoId: Long,
        driveFileId: String,
        driveOriginalFileId: String?,
        driveShareUrl: String,
        uploadedAt: Long,
        expiresAt: Long
    )

    @Query("UPDATE photos SET isPrinted = 1 WHERE id = :photoId")
    suspend fun markPrinted(photoId: Long)

    @Query("UPDATE photos SET status = 'WAITING_UPLOAD', errorMessage = NULL WHERE status = 'FAILED'")
    suspend fun resetAllFailedToWaiting()

    @Query("DELETE FROM photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: Long)
}

@Dao
interface ThemeDao {
    @Query("SELECT * FROM themes ORDER BY isCustom DESC, id ASC")
    fun observeAllThemes(): Flow<List<BoothThemeEntity>>

    @Query("SELECT * FROM themes WHERE id = :themeId LIMIT 1")
    suspend fun getThemeById(themeId: String): BoothThemeEntity?

    @Query("SELECT COUNT(*) FROM themes")
    suspend fun getThemeCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTheme(theme: BoothThemeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertThemes(themes: List<BoothThemeEntity>)

    @Update
    suspend fun updateTheme(theme: BoothThemeEntity)

    @Query("SELECT * FROM themes ORDER BY isCustom DESC, id ASC")
    suspend fun getAllThemesOnce(): List<BoothThemeEntity>

    @Query("DELETE FROM themes WHERE id = :themeId AND isCustom = 1")
    suspend fun deleteCustomTheme(themeId: String)

    @Query("DELETE FROM themes WHERE id = :themeId")
    suspend fun deleteThemeById(themeId: String)
}
