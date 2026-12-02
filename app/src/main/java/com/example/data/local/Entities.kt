package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AspectRatioPreset
import com.example.data.model.FrameStylePreset
import com.example.data.model.LogoPosition
import com.example.data.model.PhotoFilter
import com.example.data.model.PhotoStatus

@Entity(tableName = "sessions")
data class BoothSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventName: String,
    val dateLabel: String,
    val startedAt: Long = System.currentTimeMillis(),
    val activeThemeId: String = "theme_01",
    val driveFolderId: String? = null,
    val driveFolderName: String = "",
    val isActive: Boolean = true
)

@Entity(tableName = "photos")
data class BoothPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val sequenceNumber: Int,
    val originalPath: String,
    val processedPath: String,
    val status: String = PhotoStatus.PROCESSED.name,
    val themeId: String,
    val filterName: String = PhotoFilter.NONE.name,
    val driveFileId: String? = null,
    val driveOriginalFileId: String? = null,
    val driveShareUrl: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val uploadedAt: Long? = null,
    val expiresAt: Long? = null,
    val retryCount: Int = 0,
    val isPrinted: Boolean = false
) {
    val photoStatus: PhotoStatus
        get() = runCatching { PhotoStatus.valueOf(status) }.getOrDefault(PhotoStatus.PROCESSED)
}

@Entity(tableName = "themes")
data class BoothThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val stylePreset: String = FrameStylePreset.CLASSIC_GALLERY.name,
    val aspectRatio: String = AspectRatioPreset.RATIO_3_2.name,
    val primaryColorHex: String = "#141821",
    val accentColorHex: String = "#F2B84B",
    val textColorHex: String = "#F7F5F0",
    val titleText: String = "PAMERAN FOTOGRAFI SEKOLAH 2026",
    val subtitleText: String = "EKSTRAKURIKULER FOTOGRAFI • GALERI KARYA",
    val watermarkText: String = "",
    val framePngPath: String? = null,
    val logoPath: String? = null,
    val logoPosition: String = LogoPosition.TOP_LEFT.name,
    val defaultFilter: String = PhotoFilter.NONE.name,
    val isCustom: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val presetEnum: FrameStylePreset
        get() = runCatching { FrameStylePreset.valueOf(stylePreset) }
            .getOrDefault(FrameStylePreset.CLASSIC_GALLERY)

    val aspectRatioEnum: AspectRatioPreset
        get() = runCatching { AspectRatioPreset.valueOf(aspectRatio) }
            .getOrDefault(AspectRatioPreset.RATIO_3_2)

    val logoPositionEnum: LogoPosition
        get() = runCatching { LogoPosition.valueOf(logoPosition) }
            .getOrDefault(LogoPosition.TOP_LEFT)

    val defaultFilterEnum: PhotoFilter
        get() = runCatching { PhotoFilter.valueOf(defaultFilter) }
            .getOrDefault(PhotoFilter.NONE)
}
