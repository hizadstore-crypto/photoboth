package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.toColorInt
import androidx.exifinterface.media.ExifInterface
import com.example.data.local.BoothThemeEntity
import com.example.data.local.TemplateSlot
import com.example.data.model.FrameStylePreset
import com.example.data.model.LogoPosition
import com.example.data.model.PhotoFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PhotoProcessor(private val context: Context) {

    private val originalsDir: File
        get() = File(context.filesDir, "originals").apply { mkdirs() }

    private val processedDir: File
        get() = File(context.filesDir, "processed").apply { mkdirs() }

    fun createOriginalFile(sequenceNumber: Int): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val seq = String.format(Locale.US, "%03d", sequenceNumber)
        return File(originalsDir, "IMG_${stamp}_${seq}_ORIG.jpg")
    }

    fun createProcessedFile(sequenceNumber: Int): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val seq = String.format(Locale.US, "%03d", sequenceNumber)
        return File(processedDir, "BOOTH_${stamp}_${seq}.jpg")
    }

    suspend fun processPhoto(
        originalFile: File,
        theme: BoothThemeEntity,
        filter: PhotoFilter,
        eventName: String,
        dateLabel: String,
        sequenceNumber: Int,
        fallbackLogoPath: String
    ): File = processMultiPosePhotos(
        originalFiles = listOf(originalFile),
        theme = theme,
        filter = filter,
        eventName = eventName,
        dateLabel = dateLabel,
        sequenceNumber = sequenceNumber,
        fallbackLogoPath = fallbackLogoPath
    )

    suspend fun processMultiPosePhotos(
        originalFiles: List<File>,
        theme: BoothThemeEntity,
        filter: PhotoFilter,
        eventName: String,
        dateLabel: String,
        sequenceNumber: Int,
        fallbackLogoPath: String
    ): File = withContext(Dispatchers.Default) {
        val validFiles = originalFiles.filter { it.exists() }
        if (validFiles.isEmpty()) {
            throw IllegalStateException("Berkas foto tidak ditemukan.")
        }

        val customOverlayPath = theme.framePngPath?.takeIf { it.isNotBlank() && File(it).exists() }
        val (outW, outH) = resolveOutputDimensions(theme, customOverlayPath)

        val outputBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)

        val bgColor = parseColorSafe(theme.primaryColorHex, Color.parseColor("#12151C"))
        val accentColor = parseColorSafe(theme.accentColorHex, Color.parseColor("#F2B84B"))
        val textColor = parseColorSafe(theme.textColorHex, Color.parseColor("#F7F5F0"))

        val preset = theme.presetEnum
        val customSlots = theme.parsedSlots

        // Background canvas
        canvas.drawColor(bgColor)

        // Decode unique pose bitmaps once so mirrored strips reuse the same decoded bitmap cleanly
        val decodedPoses = mutableMapOf<Int, Bitmap>()
        try {
            val loadPoseBitmap: (Int) -> Bitmap = { poseIdx ->
                val clampedIdx = poseIdx.coerceIn(0, validFiles.lastIndex)
                decodedPoses.getOrPut(clampedIdx) {
                    val f = validFiles[clampedIdx]
                    val dec = decodeSampledBitmap(f.absolutePath, outW, outH)
                        ?: throw IllegalStateException("Gagal membaca berkas foto: ${f.name}")
                    val oriented = applyExifOrientation(dec, f.absolutePath)
                    if (oriented != dec) dec.recycle()
                    oriented
                }
            }

            if (customSlots.isNotEmpty()) {
                for (slot in customSlots) {
                    val dest = RectF(
                        slot.left * outW,
                        slot.top * outH,
                        slot.right * outW,
                        slot.bottom * outH
                    )
                    drawCroppedPhoto(
                        canvas = canvas,
                        source = loadPoseBitmap(slot.poseIndex),
                        dest = dest,
                        filter = filter
                    )
                }
            } else if (preset == FrameStylePreset.STRIP_DUAL_3 || preset == FrameStylePreset.COLLAGE_2X2) {
                val builtInSlots = builtInSlotsForPreset(preset)
                for (slot in builtInSlots) {
                    val dest = RectF(
                        slot.left * outW,
                        slot.top * outH,
                        slot.right * outW,
                        slot.bottom * outH
                    )
                    drawCroppedPhoto(
                        canvas = canvas,
                        source = loadPoseBitmap(slot.poseIndex),
                        dest = dest,
                        filter = filter
                    )
                }
            } else {
                val photoRect = computePhotoRect(preset, outW.toFloat(), outH.toFloat())
                drawCroppedPhoto(
                    canvas = canvas,
                    source = loadPoseBitmap(0),
                    dest = photoRect,
                    filter = filter
                )
            }
        } finally {
            decodedPoses.values.forEach { it.recycle() }
            decodedPoses.clear()
        }

        // Apply custom PNG overlay on top of all photos, or draw procedural exhibition frame
        val customOverlayLoaded = if (customOverlayPath != null) {
            val overlayBmp = BitmapFactory.decodeFile(customOverlayPath)
            if (overlayBmp != null) {
                canvas.drawBitmap(
                    overlayBmp,
                    null,
                    RectF(0f, 0f, outW.toFloat(), outH.toFloat()),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                )
                overlayBmp.recycle()
                true
            } else {
                false
            }
        } else {
            false
        }

        if (!customOverlayLoaded) {
            val photoRect = computePhotoRect(preset, outW.toFloat(), outH.toFloat())
            drawProceduralFrame(
                canvas = canvas,
                preset = preset,
                photoRect = photoRect,
                outW = outW.toFloat(),
                outH = outH.toFloat(),
                bgColor = bgColor,
                accentColor = accentColor,
                textColor = textColor,
                title = theme.titleText.ifBlank { eventName },
                subtitle = theme.subtitleText.ifBlank { dateLabel },
                dateLabel = dateLabel,
                sequenceNumber = sequenceNumber
            )
        } else if (customSlots.size <= 1 && theme.titleText.isNotBlank()) {
            // Only draw automatic caption on single-slot custom PNG; multi-slot PNGs usually carry their own graphic footer
            drawCustomOverlayCaption(
                canvas = canvas,
                outW = outW.toFloat(),
                outH = outH.toFloat(),
                textColor = textColor,
                title = theme.titleText,
                subtitle = "$dateLabel • #${String.format(Locale.US, "%03d", sequenceNumber)}"
            )
        }

        // Draw school logo if available (skip auto-logo overlay on multi-slot custom PNG unless explicitly set per theme)
        val effectiveLogoPath = if (customOverlayLoaded && customSlots.size > 1) {
            theme.logoPath.orEmpty()
        } else {
            theme.logoPath?.takeIf { it.isNotBlank() } ?: fallbackLogoPath
        }
        if (effectiveLogoPath.isNotBlank() && File(effectiveLogoPath).exists()) {
            drawLogo(canvas, effectiveLogoPath, theme.logoPositionEnum, outW.toFloat(), outH.toFloat())
        }

        // Draw optional watermark
        if (theme.watermarkText.isNotBlank()) {
            drawWatermark(canvas, theme.watermarkText, outW.toFloat(), outH.toFloat())
        }

        val outputFile = createProcessedFile(sequenceNumber)
        FileOutputStream(outputFile).use { fos ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        outputBitmap.recycle()
        outputFile
    }

    private fun resolveOutputDimensions(
        theme: BoothThemeEntity,
        customOverlayPath: String?
    ): Pair<Int, Int> {
        if (customOverlayPath != null) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(customOverlayPath, bounds)
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                val maxTarget = 1800f
                val scale = maxTarget / max(bounds.outWidth, bounds.outHeight).toFloat()
                val w = (bounds.outWidth * scale).roundToInt().coerceIn(720, 2000)
                val h = (bounds.outHeight * scale).roundToInt().coerceIn(720, 2000)
                return w to h
            }
        }
        val ratio = theme.aspectRatioEnum
        return ratio.outputWidth to ratio.outputHeight
    }

    private fun builtInSlotsForPreset(preset: FrameStylePreset): List<TemplateSlot> {
        return when (preset) {
            FrameStylePreset.STRIP_DUAL_3 -> PngSlotDetector.buildPresetSlots(ManualSlotGridPreset.STRIP_2X3_MIRROR)
            FrameStylePreset.COLLAGE_2X2 -> PngSlotDetector.buildPresetSlots(ManualSlotGridPreset.COLLAGE_2X2)
            else -> emptyList()
        }
    }

    private fun computePhotoRect(preset: FrameStylePreset, w: Float, h: Float): RectF {
        return when (preset) {
            FrameStylePreset.POLAROID_SCHOOL -> {
                val pad = min(w, h) * 0.055f
                RectF(pad, pad, w - pad, h - (h * 0.21f))
            }
            FrameStylePreset.CLASSIC_GALLERY -> {
                val padX = w * 0.055f
                val padTop = h * 0.06f
                val padBottom = h * 0.16f
                RectF(padX, padTop, w - padX, h - padBottom)
            }
            FrameStylePreset.FILM_35MM -> {
                val padX = w * 0.045f
                val band = h * 0.125f
                RectF(padX, band, w - padX, h - band)
            }
            FrameStylePreset.CINEMATIC_DARK -> {
                val band = h * 0.135f
                RectF(0f, band, w, h - band)
            }
            FrameStylePreset.GOLDEN_FESTIVAL -> {
                val pad = min(w, h) * 0.065f
                RectF(pad, pad, w - pad, h - (h * 0.165f))
            }
            FrameStylePreset.MINIMAL_WHITE -> {
                val pad = min(w, h) * 0.045f
                RectF(pad, pad, w - pad, h - (h * 0.13f))
            }
            FrameStylePreset.EDITORIAL_MAGAZINE -> {
                RectF(0f, 0f, w, h)
            }
            FrameStylePreset.NEON_STUDIO -> {
                val pad = min(w, h) * 0.05f
                RectF(pad, pad, w - pad, h - (h * 0.15f))
            }
            FrameStylePreset.STRIP_DUAL_3,
            FrameStylePreset.COLLAGE_2X2,
            FrameStylePreset.CUSTOM_PNG -> {
                RectF(0f, 0f, w, h)
            }
        }
    }

    private fun drawCroppedPhoto(
        canvas: Canvas,
        source: Bitmap,
        dest: RectF,
        filter: PhotoFilter
    ) {
        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val dstRatio = dest.width() / dest.height()
        val srcRatio = srcW / srcH

        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (srcH * dstRatio).roundToInt()
            val left = ((srcW - cropW) / 2f).roundToInt()
            Rect(left, 0, left + cropW, source.height)
        } else {
            val cropH = (srcW / dstRatio).roundToInt()
            val top = ((srcH - cropH) / 2f).roundToInt()
            Rect(0, top, source.width, top + cropH)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        colorFilterFor(filter)?.let { paint.colorFilter = it }
        canvas.drawBitmap(source, srcRect, dest, paint)
    }

    private fun colorFilterFor(filter: PhotoFilter): ColorMatrixColorFilter? {
        return when (filter) {
            PhotoFilter.NONE -> null
            PhotoFilter.MONOCHROME -> {
                val cm = ColorMatrix().apply { setSaturation(0f) }
                val contrast = ColorMatrix(
                    floatArrayOf(
                        1.12f, 0f, 0f, 0f, -12f,
                        0f, 1.12f, 0f, 0f, -12f,
                        0f, 0f, 1.12f, 0f, -12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(contrast)
                ColorMatrixColorFilter(cm)
            }
            PhotoFilter.WARM -> {
                val cm = ColorMatrix(
                    floatArrayOf(
                        1.08f, 0.04f, 0f, 0f, 8f,
                        0f, 1.02f, 0f, 0f, 2f,
                        0f, 0f, 0.90f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                ColorMatrixColorFilter(cm)
            }
            PhotoFilter.BRIGHT -> {
                val cm = ColorMatrix(
                    floatArrayOf(
                        1.10f, 0f, 0f, 0f, 14f,
                        0f, 1.10f, 0f, 0f, 14f,
                        0f, 0f, 1.10f, 0f, 14f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                ColorMatrixColorFilter(cm)
            }
        }
    }

    private fun drawProceduralFrame(
        canvas: Canvas,
        preset: FrameStylePreset,
        photoRect: RectF,
        outW: Float,
        outH: Float,
        bgColor: Int,
        accentColor: Int,
        textColor: Int,
        title: String,
        subtitle: String,
        dateLabel: String,
        sequenceNumber: Int
    ) {
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = accentColor
            strokeWidth = max(3f, min(outW, outH) * 0.003f)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = min(outW, outH) * 0.036f
            letterSpacing = 0.08f
        }

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = min(outW, outH) * 0.022f
            letterSpacing = 0.10f
        }

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            alpha = 185
            typeface = Typeface.MONOSPACE
            textSize = min(outW, outH) * 0.020f
        }

        val seqTag = "#${String.format(Locale.US, "%03d", sequenceNumber)} • $dateLabel"

        when (preset) {
            FrameStylePreset.CLASSIC_GALLERY -> {
                // Fine inner border around photo
                canvas.drawRect(photoRect, strokePaint)
                val footerCenterY = photoRect.bottom + (outH - photoRect.bottom) * 0.45f
                titlePaint.textAlign = Paint.Align.LEFT
                subtitlePaint.textAlign = Paint.Align.LEFT
                badgePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(title.uppercase(Locale.getDefault()), photoRect.left, footerCenterY, titlePaint)
                canvas.drawText(subtitle, photoRect.left, footerCenterY + subtitlePaint.textSize * 1.45f, subtitlePaint)
                canvas.drawText(seqTag, photoRect.right, footerCenterY + subtitlePaint.textSize * 1.45f, badgePaint)
            }

            FrameStylePreset.POLAROID_SCHOOL -> {
                strokePaint.alpha = 80
                canvas.drawRect(photoRect, strokePaint)
                val footerMidY = photoRect.bottom + (outH - photoRect.bottom) * 0.48f
                titlePaint.textAlign = Paint.Align.CENTER
                subtitlePaint.textAlign = Paint.Align.CENTER
                canvas.drawText(title, outW / 2f, footerMidY, titlePaint)
                canvas.drawText("$subtitle  •  $dateLabel", outW / 2f, footerMidY + subtitlePaint.textSize * 1.6f, subtitlePaint)
            }

            FrameStylePreset.FILM_35MM -> {
                // Sprocket holes top and bottom
                val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#2A2C33")
                    style = Paint.Style.FILL
                }
                val holeCount = 14
                val holeW = outW * 0.036f
                val holeH = outH * 0.044f
                val step = outW / holeCount
                for (i in 0 until holeCount) {
                    val cx = step * i + step * 0.25f
                    canvas.drawRoundRect(
                        RectF(cx, outH * 0.03f, cx + holeW, outH * 0.03f + holeH),
                        8f, 8f, holePaint
                    )
                    canvas.drawRoundRect(
                        RectF(cx, outH - outH * 0.03f - holeH, cx + holeW, outH - outH * 0.03f),
                        8f, 8f, holePaint
                    )
                }
                // Film edge markings
                val filmCodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    typeface = Typeface.MONOSPACE
                    textSize = min(outW, outH) * 0.022f
                }
                canvas.drawText("▶ ${sequenceNumber}A   $title", photoRect.left, photoRect.top - 14f, filmCodePaint)
                filmCodePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("$dateLabel • ISO 400", photoRect.right, photoRect.bottom + filmCodePaint.textSize + 10f, filmCodePaint)
            }

            FrameStylePreset.CINEMATIC_DARK -> {
                // Top and bottom letterbox hairlines
                strokePaint.alpha = 180
                canvas.drawLine(0f, photoRect.top, outW, photoRect.top, strokePaint)
                canvas.drawLine(0f, photoRect.bottom, outW, photoRect.bottom, strokePaint)
                titlePaint.textAlign = Paint.Align.CENTER
                subtitlePaint.textAlign = Paint.Align.CENTER
                canvas.drawText(title.uppercase(Locale.getDefault()), outW / 2f, photoRect.top * 0.62f, titlePaint)
                canvas.drawText("$subtitle   |   $seqTag", outW / 2f, photoRect.bottom + (outH - photoRect.bottom) * 0.58f, subtitlePaint)
            }

            FrameStylePreset.GOLDEN_FESTIVAL -> {
                // Double ornate border
                strokePaint.strokeWidth = max(4f, min(outW, outH) * 0.004f)
                canvas.drawRect(photoRect, strokePaint)
                val outerInset = min(outW, outH) * 0.025f
                strokePaint.strokeWidth = max(2f, min(outW, outH) * 0.002f)
                canvas.drawRect(outerInset, outerInset, outW - outerInset, outH - outerInset, strokePaint)
                // Corner accents
                val cornerLen = min(outW, outH) * 0.045f
                val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    strokeWidth = max(6f, min(outW, outH) * 0.006f)
                    style = Paint.Style.STROKE
                }
                drawCornerBrackets(canvas, outerInset, outerInset, outW - outerInset, outH - outerInset, cornerLen, cornerPaint)

                val footerMidY = photoRect.bottom + (outH - photoRect.bottom) * 0.45f
                titlePaint.textAlign = Paint.Align.CENTER
                subtitlePaint.textAlign = Paint.Align.CENTER
                canvas.drawText(title.uppercase(Locale.getDefault()), outW / 2f, footerMidY, titlePaint)
                canvas.drawText("$subtitle • $seqTag", outW / 2f, footerMidY + subtitlePaint.textSize * 1.45f, subtitlePaint)
            }

            FrameStylePreset.MINIMAL_WHITE -> {
                val footerMidY = photoRect.bottom + (outH - photoRect.bottom) * 0.50f
                titlePaint.textAlign = Paint.Align.LEFT
                titlePaint.textSize = min(outW, outH) * 0.028f
                badgePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(title.uppercase(Locale.getDefault()), photoRect.left, footerMidY, titlePaint)
                canvas.drawText(seqTag, photoRect.right, footerMidY, badgePaint)
            }

            FrameStylePreset.EDITORIAL_MAGAZINE -> {
                // Subtle dark gradient-like top and bottom scrim bands over full-bleed photo
                val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(150, Color.red(bgColor), Color.green(bgColor), Color.blue(bgColor))
                }
                canvas.drawRect(0f, 0f, outW, outH * 0.14f, scrimPaint)
                canvas.drawRect(0f, outH * 0.85f, outW, outH, scrimPaint)

                val mastheadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textSize = min(outW, outH) * 0.056f
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.14f
                }
                canvas.drawText(title.uppercase(Locale.getDefault()), outW / 2f, outH * 0.095f, mastheadPaint)

                val accentBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
                canvas.drawRect(outW * 0.06f, outH * 0.875f, outW * 0.06f + 10f, outH * 0.955f, accentBarPaint)
                titlePaint.textAlign = Paint.Align.LEFT
                titlePaint.textSize = min(outW, outH) * 0.028f
                subtitlePaint.textAlign = Paint.Align.LEFT
                canvas.drawText(subtitle, outW * 0.06f + 26f, outH * 0.91f, titlePaint)
                canvas.drawText(seqTag, outW * 0.06f + 26f, outH * 0.948f, subtitlePaint)
            }

            FrameStylePreset.NEON_STUDIO -> {
                val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    strokeWidth = max(5f, min(outW, outH) * 0.005f)
                    style = Paint.Style.STROKE
                }
                val len = min(outW, outH) * 0.055f
                drawCornerBrackets(canvas, photoRect.left, photoRect.top, photoRect.right, photoRect.bottom, len, bracketPaint)

                // Viewfinder dashed rule
                val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    alpha = 120
                    strokeWidth = 2f
                    pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
                }
                canvas.drawLine(photoRect.left, photoRect.bottom + 18f, photoRect.right, photoRect.bottom + 18f, dashPaint)

                val footerY = photoRect.bottom + (outH - photoRect.bottom) * 0.56f
                titlePaint.textAlign = Paint.Align.LEFT
                badgePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(title.uppercase(Locale.getDefault()), photoRect.left, footerY, titlePaint)
                canvas.drawText("REC ● $seqTag", photoRect.right, footerY, badgePaint)
            }

            FrameStylePreset.STRIP_DUAL_3 -> {
                // Draw subtle borders around every strip slot + center cut line + dual strip footers
                val slots = builtInSlotsForPreset(preset)
                strokePaint.strokeWidth = max(3f, min(outW, outH) * 0.0025f)
                strokePaint.alpha = 180
                for (slot in slots) {
                    canvas.drawRect(
                        slot.left * outW,
                        slot.top * outH,
                        slot.right * outW,
                        slot.bottom * outH,
                        strokePaint
                    )
                }
                val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    alpha = 110
                    strokeWidth = 2f
                    pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
                }
                canvas.drawLine(outW / 2f, outH * 0.02f, outW / 2f, outH * 0.98f, cutPaint)

                titlePaint.textAlign = Paint.Align.CENTER
                titlePaint.textSize = min(outW, outH) * 0.026f
                subtitlePaint.textAlign = Paint.Align.CENTER
                subtitlePaint.textSize = min(outW, outH) * 0.017f
                val footerY = outH * 0.915f
                canvas.drawText(title.uppercase(Locale.getDefault()), outW * 0.25f, footerY, titlePaint)
                canvas.drawText(title.uppercase(Locale.getDefault()), outW * 0.75f, footerY, titlePaint)
                canvas.drawText(dateLabel, outW * 0.25f, footerY + subtitlePaint.textSize * 1.6f, subtitlePaint)
                canvas.drawText(dateLabel, outW * 0.75f, footerY + subtitlePaint.textSize * 1.6f, subtitlePaint)
            }

            FrameStylePreset.COLLAGE_2X2 -> {
                val slots = builtInSlotsForPreset(preset)
                strokePaint.strokeWidth = max(3f, min(outW, outH) * 0.0025f)
                strokePaint.alpha = 160
                for (slot in slots) {
                    canvas.drawRect(
                        slot.left * outW,
                        slot.top * outH,
                        slot.right * outW,
                        slot.bottom * outH,
                        strokePaint
                    )
                }
                titlePaint.textAlign = Paint.Align.CENTER
                titlePaint.textSize = min(outW, outH) * 0.036f
                subtitlePaint.textAlign = Paint.Align.CENTER
                val footerY = outH * 0.905f
                canvas.drawText(title.uppercase(Locale.getDefault()), outW / 2f, footerY, titlePaint)
                canvas.drawText("$subtitle • $seqTag", outW / 2f, footerY + subtitlePaint.textSize * 1.6f, subtitlePaint)
            }

            FrameStylePreset.CUSTOM_PNG -> Unit
        }
    }

    private fun drawCornerBrackets(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        len: Float,
        paint: Paint
    ) {
        // Top-left
        canvas.drawLine(left, top, left + len, top, paint)
        canvas.drawLine(left, top, left, top + len, paint)
        // Top-right
        canvas.drawLine(right - len, top, right, top, paint)
        canvas.drawLine(right, top, right, top + len, paint)
        // Bottom-left
        canvas.drawLine(left, bottom - len, left, bottom, paint)
        canvas.drawLine(left, bottom, left + len, bottom, paint)
        // Bottom-right
        canvas.drawLine(right - len, bottom, right, bottom, paint)
        canvas.drawLine(right, bottom - len, right, bottom, paint)
    }

    private fun drawCustomOverlayCaption(
        canvas: Canvas,
        outW: Float,
        outH: Float,
        textColor: Int,
        title: String,
        subtitle: String
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = min(outW, outH) * 0.026f
            textAlign = Paint.Align.CENTER
            setShadowLayer(6f, 0f, 2f, Color.argb(180, 0, 0, 0))
        }
        canvas.drawText(title, outW / 2f, outH * 0.94f, paint)
        paint.textSize = min(outW, outH) * 0.018f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText(subtitle, outW / 2f, outH * 0.97f, paint)
    }

    private fun drawLogo(
        canvas: Canvas,
        logoPath: String,
        position: LogoPosition,
        outW: Float,
        outH: Float
    ) {
        val logo = BitmapFactory.decodeFile(logoPath) ?: return
        val maxDim = min(outW, outH) * 0.11f
        val scale = min(maxDim / logo.width, maxDim / logo.height)
        val drawW = logo.width * scale
        val drawH = logo.height * scale
        val margin = min(outW, outH) * 0.035f

        val left = when (position) {
            LogoPosition.TOP_LEFT, LogoPosition.BOTTOM_LEFT -> margin
            LogoPosition.TOP_RIGHT, LogoPosition.BOTTOM_RIGHT -> outW - margin - drawW
        }
        val top = when (position) {
            LogoPosition.TOP_LEFT, LogoPosition.TOP_RIGHT -> margin
            LogoPosition.BOTTOM_LEFT, LogoPosition.BOTTOM_RIGHT -> outH - margin - drawH
        }
        val dst = RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(logo, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        logo.recycle()
    }

    private fun drawWatermark(
        canvas: Canvas,
        watermark: String,
        outW: Float,
        outH: Float
    ) {
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 255, 255, 255)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = min(outW, outH) * 0.024f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(watermark, outW - min(outW, outH) * 0.04f, outH * 0.065f, wmPaint)
    }

    private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        var inSampleSize = 1
        if (options.outHeight > reqHeight || options.outWidth > reqWidth) {
            val halfH = options.outHeight / 2
            val halfW = options.outWidth / 2
            while (halfH / inSampleSize >= reqHeight && halfW / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, decodeOptions)
    }

    private fun applyExifOrientation(bitmap: Bitmap, path: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int {
        return runCatching { hex.toColorInt() }.getOrDefault(fallback)
    }
}
