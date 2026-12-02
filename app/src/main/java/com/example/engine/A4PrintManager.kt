package com.example.engine

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.example.data.model.PrintLayout
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Android Print Framework integration tuned for Epson L5290 on ISO A4 sheets.
 * Supports 1, 2, or 4 photos per A4 sheet with optional dashed cut lines (garis potong).
 */
class A4PrintManager(private val appContext: Context) {

    fun isPrintServiceAvailable(): Boolean {
        return appContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager != null
    }

    fun printPhotosA4(
        activity: Activity,
        photoFiles: List<File>,
        layout: PrintLayout,
        showCutLines: Boolean,
        jobName: String = "LensaBooth_A4"
    ): Result<Unit> {
        val validFiles = photoFiles.filter { it.exists() }
        if (validFiles.isEmpty()) {
            return Result.failure(IllegalArgumentException("Berkas foto tidak ditemukan untuk dicetak."))
        }
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return Result.failure(IllegalStateException("Layanan cetak Android tidak tersedia di perangkat ini."))

        return runCatching {
            val adapter = A4PhotoPrintAdapter(
                context = activity,
                photoFiles = validFiles,
                layout = layout,
                showCutLines = showCutLines,
                documentName = "$jobName.pdf"
            )
            val attrs = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            printManager.print(jobName, adapter, attrs)
        }
    }

    private class A4PhotoPrintAdapter(
        private val context: Context,
        private val photoFiles: List<File>,
        private val layout: PrintLayout,
        private val showCutLines: Boolean,
        private val documentName: String
    ) : PrintDocumentAdapter() {

        private var pdfDocument: PrintedPdfDocument? = null
        private var totalPages: Int = 1

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            pdfDocument = PrintedPdfDocument(context, newAttributes)
            val perSheet = layout.photosPerSheet
            totalPages = ((photoFiles.size + perSheet - 1) / perSheet).coerceAtLeast(1)

            val info = PrintDocumentInfo.Builder(documentName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                .setPageCount(totalPages)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            val doc = pdfDocument ?: run {
                callback.onWriteFailed("Dokumen cetak belum siap.")
                return
            }

            try {
                val perSheet = layout.photosPerSheet
                for (pageIndex in 0 until totalPages) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        doc.close()
                        pdfDocument = null
                        return
                    }
                    val page: PdfDocument.Page = doc.startPage(pageIndex)
                    val startIdx = pageIndex * perSheet
                    val endIdx = min(startIdx + perSheet, photoFiles.size)
                    val pageFiles = if (photoFiles.size == 1 && perSheet > 1) {
                        // Repeat single selected photo across all slots when printing 2-up or 4-up from preview/QR
                        List(perSheet) { photoFiles.first() }
                    } else {
                        photoFiles.subList(startIdx, endIdx)
                    }
                    drawA4Page(page.canvas, pageFiles, layout, showCutLines)
                    doc.finishPage(page)
                }

                FileOutputStream(destination.fileDescriptor).use { out ->
                    doc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message ?: "Gagal menulis dokumen cetak A4.")
            } finally {
                doc.close()
                pdfDocument = null
            }
        }

        private fun drawA4Page(
            canvas: Canvas,
            files: List<File>,
            layout: PrintLayout,
            showCutLines: Boolean
        ) {
            canvas.drawColor(Color.WHITE)
            val pageW = canvas.width.toFloat()
            val pageH = canvas.height.toFloat()
            val margin = min(pageW, pageH) * 0.04f
            val gutter = min(pageW, pageH) * 0.025f

            val slots: List<RectF> = when (layout) {
                PrintLayout.ONE_PER_PAGE -> listOf(
                    RectF(margin, margin, pageW - margin, pageH - margin)
                )
                PrintLayout.TWO_PER_PAGE -> {
                    val slotH = (pageH - margin * 2f - gutter) / 2f
                    listOf(
                        RectF(margin, margin, pageW - margin, margin + slotH),
                        RectF(margin, margin + slotH + gutter, pageW - margin, pageH - margin)
                    )
                }
                PrintLayout.FOUR_PER_PAGE -> {
                    val slotW = (pageW - margin * 2f - gutter) / 2f
                    val slotH = (pageH - margin * 2f - gutter) / 2f
                    listOf(
                        RectF(margin, margin, margin + slotW, margin + slotH),
                        RectF(margin + slotW + gutter, margin, pageW - margin, margin + slotH),
                        RectF(margin, margin + slotH + gutter, margin + slotW, pageH - margin),
                        RectF(margin + slotW + gutter, margin + slotH + gutter, pageW - margin, pageH - margin)
                    )
                }
            }

            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            files.forEachIndexed { idx, file ->
                if (idx >= slots.size) return@forEachIndexed
                val slot = slots[idx]
                val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return@forEachIndexed
                drawBitmapFitCenter(canvas, bitmap, slot, imgPaint)
                bitmap.recycle()
            }

            if (showCutLines && layout != PrintLayout.ONE_PER_PAGE) {
                val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.GRAY
                    strokeWidth = 1.2f
                    style = Paint.Style.STROKE
                    pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
                }
                when (layout) {
                    PrintLayout.TWO_PER_PAGE -> {
                        val midY = pageH / 2f
                        canvas.drawLine(margin * 0.5f, midY, pageW - margin * 0.5f, midY, cutPaint)
                    }
                    PrintLayout.FOUR_PER_PAGE -> {
                        val midX = pageW / 2f
                        val midY = pageH / 2f
                        canvas.drawLine(margin * 0.5f, midY, pageW - margin * 0.5f, midY, cutPaint)
                        canvas.drawLine(midX, margin * 0.5f, midX, pageH - margin * 0.5f, cutPaint)
                    }
                    PrintLayout.ONE_PER_PAGE -> Unit
                }
            }
        }

        private fun drawBitmapFitCenter(
            canvas: Canvas,
            bitmap: Bitmap,
            slot: RectF,
            paint: Paint
        ) {
            val scale = min(slot.width() / bitmap.width, slot.height() / bitmap.height)
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val left = slot.left + (slot.width() - drawW) / 2f
            val top = slot.top + (slot.height() - drawH) / 2f
            val dst = RectF(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), dst, paint)
        }
    }
}
