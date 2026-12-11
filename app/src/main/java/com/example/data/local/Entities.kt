package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AspectRatioPreset
import com.example.data.model.FrameStylePreset
import com.example.data.model.LogoPosition
import com.example.data.model.PhotoFilter
import com.example.data.model.PhotoStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * Represents one normalized photo slot box (0f..1f) inside a multi-slot template.
 * Multiple slots can share the same [poseIndex] (for example, mirrored left/right dual photo strips).
 */
data class TemplateSlot(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val poseIndex: Int
) {
    companion object {
        fun encodeList(slots: List<TemplateSlot>): String {
            if (slots.isEmpty()) return ""
            val arr = JSONArray()
            slots.forEach { slot ->
                arr.put(
                    JSONObject().apply {
                        put("l", slot.left.toDouble())
                        put("t", slot.top.toDouble())
                        put("r", slot.right.toDouble())
                        put("b", slot.bottom.toDouble())
                        put("p", slot.poseIndex)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeList(json: String?): List<TemplateSlot> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val l = obj.optDouble("l", 0.0).toFloat().coerceIn(0f, 1f)
                        val t = obj.optDouble("t", 0.0).toFloat().coerceIn(0f, 1f)
                        val r = obj.optDouble("r", 1.0).toFloat().coerceIn(0f, 1f)
                        val b = obj.optDouble("b", 1.0).toFloat().coerceIn(0f, 1f)
                        val p = obj.optInt("p", i).coerceAtLeast(0)
                        if (r > l && b > t) {
                            add(TemplateSlot(l, t, r, b, p))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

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
    val extraOriginalPathsJson: String = "",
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

    val allOriginalPaths: List<String>
        get() {
            val extras = runCatching {
                if (extraOriginalPathsJson.isBlank()) {
                    emptyList()
                } else {
                    val arr = JSONArray(extraOriginalPathsJson)
                    (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
                }
            }.getOrDefault(emptyList())
            return if (extras.isNotEmpty()) extras else listOf(originalPath)
        }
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
    val createdAt: Long = System.currentTimeMillis(),
    val slotsJson: String = "",
    val duplicateDualStrip: Boolean = false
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

    val parsedSlots: List<TemplateSlot>
        get() = TemplateSlot.decodeList(slotsJson)

    val requiredPoseCount: Int
        get() {
            val slots = parsedSlots
            if (slots.isNotEmpty()) {
                return (slots.maxOfOrNull { it.poseIndex } ?: 0) + 1
            }
            return when (presetEnum) {
                FrameStylePreset.STRIP_DUAL_3 -> 3
                FrameStylePreset.COLLAGE_2X2 -> 4
                else -> 1
            }
        }

    val isLandscapeTheme: Boolean
        get() = aspectRatioEnum.isLandscape

    val isPortraitTheme: Boolean
        get() = aspectRatioEnum.isPortrait

    val isSquareTheme: Boolean
        get() = aspectRatioEnum.isSquare

    val orientationLabel: String
        get() = aspectRatioEnum.orientationLabel
}
