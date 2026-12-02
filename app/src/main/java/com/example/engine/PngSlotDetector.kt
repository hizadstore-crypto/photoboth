package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.local.TemplateSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class PngSlotDetectionResult(
    val slots: List<TemplateSlot>,
    val supportsDualStripMirror: Boolean,
    val imageWidth: Int,
    val imageHeight: Int
)

enum class ManualSlotGridPreset(val label: String) {
    AUTO("Deteksi Otomatis"),
    SINGLE("1 Foto"),
    COLLAGE_2X2("2×2 (4 Pose)"),
    STRIP_1X3("Strip 1×3 (3 Pose)"),
    STRIP_2X3_MIRROR("Strip 2×3 Kembar (3 Pose)"),
    STRIP_2X3_UNIQUE("Strip 2×3 Beda (6 Pose)"),
    STRIP_2X4_MIRROR("Strip 2×4 Kembar (4 Pose)")
}

/**
 * Automatically detects transparent photo cutouts (alpha < 64) in custom PNG photobooth templates,
 * including multi-photo strips, dual mirrored strips (2x3, 2x4), and asymmetric collages.
 */
object PngSlotDetector {

    suspend fun detectSlotsFromUri(
        context: Context,
        uri: Uri,
        dualStripMirror: Boolean
    ): PngSlotDetectionResult = withContext(Dispatchers.Default) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext PngSlotDetectionResult(emptyList(), false, 0, 0)
        detectSlotsFromBytes(rawBytes, dualStripMirror)
    }

    suspend fun detectSlotsFromFile(
        file: File,
        dualStripMirror: Boolean
    ): PngSlotDetectionResult = withContext(Dispatchers.Default) {
        if (!file.exists()) return@withContext PngSlotDetectionResult(emptyList(), false, 0, 0)
        detectSlotsFromBytes(file.readBytes(), dualStripMirror)
    }

    fun applySlotOrdering(
        rawRects: List<TemplateSlot>,
        dualStripMirror: Boolean
    ): Pair<List<TemplateSlot>, Boolean> {
        if (rawRects.isEmpty()) return emptyList<TemplateSlot>() to false

        val leftHalf = rawRects.filter { (it.left + it.right) / 2f < 0.5f }
        val rightHalf = rawRects.filter { (it.left + it.right) / 2f >= 0.5f }
        val isSymmetricDualStrip = leftHalf.size >= 2 &&
            leftHalf.size == rightHalf.size &&
            leftHalf.all { it.right <= 0.56f } &&
            rightHalf.all { it.left >= 0.44f }

        if (isSymmetricDualStrip && dualStripMirror) {
            val leftSorted = leftHalf.sortedBy { it.top }
            val rightSorted = rightHalf.sortedBy { it.top }
            val combined = buildList {
                leftSorted.forEachIndexed { idx, s -> add(s.copy(poseIndex = idx)) }
                rightSorted.forEachIndexed { idx, s -> add(s.copy(poseIndex = idx)) }
            }
            return combined to true
        }

        // Reading order: group into rows by vertical center similarity, then sort left-to-right
        val sortedByTop = rawRects.sortedBy { (it.top + it.bottom) / 2f }
        val rows = mutableListOf<MutableList<TemplateSlot>>()
        for (slot in sortedByTop) {
            val cy = (slot.top + slot.bottom) / 2f
            val h = (slot.bottom - slot.top).coerceAtLeast(0.05f)
            val existingRow = rows.firstOrNull { row ->
                val rowCy = row.map { (it.top + it.bottom) / 2f }.average().toFloat()
                abs(cy - rowCy) < h * 0.45f
            }
            if (existingRow != null) {
                existingRow.add(slot)
            } else {
                rows.add(mutableListOf(slot))
            }
        }
        val ordered = mutableListOf<TemplateSlot>()
        var poseIdx = 0
        for (row in rows) {
            for (slot in row.sortedBy { it.left }) {
                ordered.add(slot.copy(poseIndex = poseIdx++))
            }
        }
        return ordered to isSymmetricDualStrip
    }

    fun buildPresetSlots(preset: ManualSlotGridPreset): List<TemplateSlot> {
        return when (preset) {
            ManualSlotGridPreset.AUTO -> emptyList()
            ManualSlotGridPreset.SINGLE -> listOf(TemplateSlot(0f, 0f, 1f, 1f, 0))
            ManualSlotGridPreset.COLLAGE_2X2 -> listOf(
                TemplateSlot(0.05f, 0.05f, 0.485f, 0.43f, 0),
                TemplateSlot(0.515f, 0.05f, 0.95f, 0.43f, 1),
                TemplateSlot(0.05f, 0.455f, 0.485f, 0.835f, 2),
                TemplateSlot(0.515f, 0.455f, 0.95f, 0.835f, 3)
            )
            ManualSlotGridPreset.STRIP_1X3 -> listOf(
                TemplateSlot(0.08f, 0.04f, 0.92f, 0.30f, 0),
                TemplateSlot(0.08f, 0.32f, 0.92f, 0.58f, 1),
                TemplateSlot(0.08f, 0.60f, 0.92f, 0.86f, 2)
            )
            ManualSlotGridPreset.STRIP_2X3_MIRROR -> buildDualStripSlots(rows = 3, mirror = true)
            ManualSlotGridPreset.STRIP_2X3_UNIQUE -> buildDualStripSlots(rows = 3, mirror = false)
            ManualSlotGridPreset.STRIP_2X4_MIRROR -> buildDualStripSlots(rows = 4, mirror = true)
        }
    }

    private fun buildDualStripSlots(rows: Int, mirror: Boolean): List<TemplateSlot> {
        val topMargin = 0.05f
        val bottomReserved = 0.14f
        val gapY = 0.02f
        val availH = 1f - topMargin - bottomReserved - gapY * (rows - 1)
        val slotH = availH / rows
        val leftCol = 0.045f to 0.475f
        val rightCol = 0.525f to 0.955f

        return buildList {
            for (r in 0 until rows) {
                val top = topMargin + r * (slotH + gapY)
                val bottom = top + slotH
                add(TemplateSlot(leftCol.first, top, leftCol.second, bottom, poseIndex = r))
            }
            for (r in 0 until rows) {
                val top = topMargin + r * (slotH + gapY)
                val bottom = top + slotH
                val pose = if (mirror) r else rows + r
                add(TemplateSlot(rightCol.first, top, rightCol.second, bottom, poseIndex = pose))
            }
        }
    }

    private fun detectSlotsFromBytes(
        bytes: ByteArray,
        dualStripMirror: Boolean
    ): PngSlotDetectionResult {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) {
            return PngSlotDetectionResult(emptyList(), false, 0, 0)
        }

        // Downscale to <= 360px on the longest edge for fast, accurate connected-component detection
        val maxDim = max(origW, origH)
        var sampleSize = 1
        while (maxDim / (sampleSize * 2) >= 240) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: return PngSlotDetectionResult(emptyList(), false, origW, origH)

        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        bmp.recycle()

        val transparent = BooleanArray(w * h) { idx ->
            ((pixels[idx] ushr 24) and 0xFF) < 64
        }
        val visited = BooleanArray(w * h)
        val totalPixels = (w * h).toFloat()
        val rawSlots = mutableListOf<TemplateSlot>()
        val queue = ArrayDeque<Int>(2048)

        val minBoxW = (w * 0.10f).toInt().coerceAtLeast(10)
        val minBoxH = (h * 0.08f).toInt().coerceAtLeast(10)
        val minArea = (totalPixels * 0.015f).toInt().coerceAtLeast(80)

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val startIdx = rowOffset + x
                if (!transparent[startIdx] || visited[startIdx]) continue

                var minX = x
                var maxX = x
                var minY = y
                var maxY = y
                var count = 0
                var touchesLeft = false
                var touchesRight = false
                var touchesTop = false
                var touchesBottom = false

                visited[startIdx] = true
                queue.clear()
                queue.add(startIdx)

                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    val cx = cur % w
                    val cy = cur / w
                    count++
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy
                    if (cx == 0) touchesLeft = true
                    if (cx == w - 1) touchesRight = true
                    if (cy == 0) touchesTop = true
                    if (cy == h - 1) touchesBottom = true

                    if (cx > 0) {
                        val n = cur - 1
                        if (transparent[n] && !visited[n]) {
                            visited[n] = true
                            queue.add(n)
                        }
                    }
                    if (cx + 1 < w) {
                        val n = cur + 1
                        if (transparent[n] && !visited[n]) {
                            visited[n] = true
                            queue.add(n)
                        }
                    }
                    if (cy > 0) {
                        val n = cur - w
                        if (transparent[n] && !visited[n]) {
                            visited[n] = true
                            queue.add(n)
                        }
                    }
                    if (cy + 1 < h) {
                        val n = cur + w
                        if (transparent[n] && !visited[n]) {
                            visited[n] = true
                            queue.add(n)
                        }
                    }
                }

                val boxW = maxX - minX + 1
                val boxH = maxY - minY + 1
                // Skip thin outer transparent margins that wrap all 4 sides of the PNG
                val wrapsAllEdges = touchesLeft && touchesRight && touchesTop && touchesBottom
                val fillRatio = count.toFloat() / (boxW * boxH).toFloat().coerceAtLeast(1f)
                if (!wrapsAllEdges && boxW >= minBoxW && boxH >= minBoxH && count >= minArea && fillRatio >= 0.45f) {
                    // Add 0.4% bleed so photos tuck cleanly behind rounded/ornate PNG edges
                    val bleed = 0.004f
                    val l = max(0f, minX.toFloat() / w - bleed)
                    val t = max(0f, minY.toFloat() / h - bleed)
                    val r = min(1f, (maxX + 1).toFloat() / w + bleed)
                    val b = min(1f, (maxY + 1).toFloat() / h + bleed)
                    rawSlots.add(TemplateSlot(l, t, r, b, poseIndex = rawSlots.size))
                }
            }
        }

        // Limit to max 12 slots to avoid pathological noise
        val capped = rawSlots.take(12)
        val (ordered, supportsMirror) = applySlotOrdering(capped, dualStripMirror)
        return PngSlotDetectionResult(
            slots = ordered,
            supportsDualStripMirror = supportsMirror,
            imageWidth = origW,
            imageHeight = origH
        )
    }
}
