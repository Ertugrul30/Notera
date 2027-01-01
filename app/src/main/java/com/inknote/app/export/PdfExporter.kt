package com.inknote.app.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.inknote.app.R
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import java.io.File
import java.io.FileOutputStream

/**
 * Android'in yerel [PdfDocument] motorunu kullanarak tek veya çok sayfalı yüksek çözünürlüklü
 * (A4: 1190×1684 pt, 16:9: 1920×1080 pt) vektörel PDF çıktısı üreten ve [FileProvider]
 * üzerinden paylaşım menüsünü açan sınıf.
 */
object PdfExporter {

    // Standart A4 PDF (72 DPI: 595x842 pt) — hem vektörel keskinlik hem kompakt dosya boyutu!
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val SLIDE_WIDTH = 960
    private const val SLIDE_HEIGHT = 540
    private const val EXPORT_DIR = "exports"

    fun exportToPdf(
        context: Context,
        noteTitle: String,
        pageFormat: PageFormat,
        pageCount: Int,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        paperSpacing: PaperSpacing,
        customLineSpacingDp: Float? = null,
        showMarginLine: Boolean,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        images: List<NoteImage> = emptyList(),
        shapes: List<NoteShape> = emptyList(),
        stickers: List<NoteSticker> = emptyList(),
        tapes: List<NoteTape> = emptyList(),
        layers: List<CanvasLayer>,
        backgroundImages: List<PageBackgroundImage>,
        availableFonts: List<AppFontOption>,
        pageIndices: List<Int>? = null,
        asImagePdf: Boolean = false
    ): Result<File> = runCatching {
        val document = PdfDocument()
        try {
            val totalPages = if (pageFormat.isBounded) pageCount.coerceAtLeast(1) else 1
            val targetIndices = pageIndices
                ?.map { it.coerceIn(0, totalPages - 1) }
                ?.distinct()
                ?.sorted()
                ?.ifEmpty { listOf(0) }
                ?: (0 until totalPages).toList()

            val pdfWidth = if (pageFormat == PageFormat.WIDESCREEN_16_9) SLIDE_WIDTH else A4_WIDTH
            val pdfHeight = if (pageFormat == PageFormat.WIDESCREEN_16_9) SLIDE_HEIGHT else A4_HEIGHT

            targetIndices.forEachIndexed { outNum, pageIdx ->
                val pageInfo = PdfDocument.PageInfo.Builder(pdfWidth, pdfHeight, outNum + 1).create()
                val page = document.startPage(pageInfo)

                if (asImagePdf) {
                    // 1.5x keskin çözünürlükte RGB_565 render -> 10x daha küçük, net görsel PDF
                    val renderW = (pdfWidth * 1.5f).toInt()
                    val renderH = (pdfHeight * 1.5f).toInt()
                    val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.RGB_565)
                    try {
                        val bmpCanvas = Canvas(bmp)
                        NoteCanvasRenderer.renderSinglePage(
                            context = context,
                            canvas = bmpCanvas,
                            targetWidth = renderW,
                            targetHeight = renderH,
                            pageIndex = pageIdx,
                            pageFormat = pageFormat,
                            sourceCanvasWidth = sourceCanvasWidth,
                            sourceCanvasHeight = sourceCanvasHeight,
                            sourceDensity = sourceDensity,
                            paperStyle = paperStyle,
                            paperTheme = paperTheme,
                            paperSpacing = paperSpacing,
                            customLineSpacingDp = customLineSpacingDp,
                            showMarginLine = showMarginLine,
                            strokes = strokes,
                            textBlocks = textBlocks,
                            images = images,
                            shapes = shapes,
                            stickers = stickers,
                            tapes = tapes,
                            layers = layers,
                            backgroundImages = backgroundImages,
                            availableFonts = availableFonts
                        )
                        val jpegOut = java.io.ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 82, jpegOut)
                        val jpegBytes = jpegOut.toByteArray()
                        val compactBmp = android.graphics.BitmapFactory.decodeByteArray(
                            jpegBytes, 0, jpegBytes.size,
                            android.graphics.BitmapFactory.Options().apply {
                                inPreferredConfig = Bitmap.Config.RGB_565
                            }
                        )
                        try {
                            val drawTarget = compactBmp ?: bmp
                            page.canvas.drawBitmap(
                                drawTarget,
                                null,
                                android.graphics.Rect(0, 0, pdfWidth, pdfHeight),
                                android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                            )
                        } finally {
                            if (compactBmp != null && !compactBmp.isRecycled) compactBmp.recycle()
                        }
                    } finally {
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                } else {
                    NoteCanvasRenderer.renderSinglePage(
                        context = context,
                        canvas = page.canvas,
                        targetWidth = pdfWidth,
                        targetHeight = pdfHeight,
                        pageIndex = pageIdx,
                        pageFormat = pageFormat,
                        sourceCanvasWidth = sourceCanvasWidth,
                        sourceCanvasHeight = sourceCanvasHeight,
                        sourceDensity = sourceDensity,
                        paperStyle = paperStyle,
                        paperTheme = paperTheme,
                        paperSpacing = paperSpacing,
                        customLineSpacingDp = customLineSpacingDp,
                        showMarginLine = showMarginLine,
                        strokes = strokes,
                        textBlocks = textBlocks,
                        images = images,
                        shapes = shapes,
                        stickers = stickers,
                        tapes = tapes,
                        layers = layers,
                        backgroundImages = backgroundImages,
                        availableFonts = availableFonts
                    )
                }

                document.finishPage(page)
            }

            val exportDir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
            val safeFileName = sanitizeFileName(noteTitle)
            val suffix = if (asImagePdf) "_gorsel.pdf" else ".pdf"
            val outputFile = File(exportDir, "$safeFileName$suffix")

            FileOutputStream(outputFile).use { stream ->
                document.writeTo(stream)
            }

            outputFile
        } finally {
            document.close()
        }
    }

    fun sharePdfFile(context: Context, pdfFile: File, noteTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, noteTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.pdf_share_chooser)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(chooser)
    }

    /**
     * İlk sayfayı yüksek çözünürlüklü PNG görseli olarak dışa aktarır (isteğe bağlı şeffaf arka plan).
     */
    fun exportToPng(
        context: Context,
        noteTitle: String,
        pageIndex: Int = 0,
        pageFormat: PageFormat,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        paperSpacing: PaperSpacing,
        customLineSpacingDp: Float? = null,
        showMarginLine: Boolean,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        images: List<NoteImage> = emptyList(),
        shapes: List<NoteShape> = emptyList(),
        stickers: List<NoteSticker> = emptyList(),
        tapes: List<NoteTape> = emptyList(),
        layers: List<CanvasLayer>,
        backgroundImages: List<PageBackgroundImage>,
        availableFonts: List<AppFontOption>,
        transparentBackground: Boolean = false
    ): Result<File> = runCatching {
        val outWidth = if (pageFormat == PageFormat.WIDESCREEN_16_9) 1920 else A4_WIDTH
        val outHeight = if (pageFormat == PageFormat.WIDESCREEN_16_9) 1080 else A4_HEIGHT
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            NoteCanvasRenderer.renderSinglePage(
                context = context,
                canvas = canvas,
                targetWidth = outWidth,
                targetHeight = outHeight,
                pageIndex = pageIndex,
                pageFormat = pageFormat,
                sourceCanvasWidth = sourceCanvasWidth,
                sourceCanvasHeight = sourceCanvasHeight,
                sourceDensity = sourceDensity,
                paperStyle = paperStyle,
                paperTheme = paperTheme,
                paperSpacing = paperSpacing,
                customLineSpacingDp = customLineSpacingDp,
                showMarginLine = showMarginLine,
                strokes = strokes,
                textBlocks = textBlocks,
                images = images,
                shapes = shapes,
                stickers = stickers,
                tapes = tapes,
                layers = layers,
                backgroundImages = backgroundImages,
                availableFonts = availableFonts,
                transparentBackground = transparentBackground
            )

            val exportDir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
            val safeFileName = noteTitle
                .replace(Regex("[^a-zA-Z0-9çğıöşüÇĞİÖŞÜ _-]"), "")
                .trim()
                .ifBlank { "Notera" }
                .replace(' ', '_')
            val suffix = if (transparentBackground) "_seffaf.png" else ".png"
            val outputFile = File(exportDir, "$safeFileName$suffix")
            FileOutputStream(outputFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            outputFile
        } finally {
            bitmap.recycle()
        }
    }

    fun shareImageFile(context: Context, imageFile: File, noteTitle: String) {
        shareFile(context, imageFile, "image/png", "PNG Görselini Paylaş", noteTitle)
    }

    /**
     * Seçilen sayfaları tek PNG (1 sayfa ise) veya çoklu sayfa PNG ZIP arşivi olarak dışa aktarır.
     */
    fun exportPagesToImages(
        context: Context,
        fileName: String,
        pageIndices: List<Int>,
        pageFormat: PageFormat,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        paperSpacing: PaperSpacing,
        customLineSpacingDp: Float? = null,
        showMarginLine: Boolean,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        images: List<NoteImage> = emptyList(),
        shapes: List<NoteShape> = emptyList(),
        stickers: List<NoteSticker> = emptyList(),
        tapes: List<NoteTape> = emptyList(),
        layers: List<CanvasLayer>,
        backgroundImages: List<PageBackgroundImage>,
        availableFonts: List<AppFontOption>
    ): Result<File> = runCatching {
        val safeIndices = pageIndices.distinct().sorted().ifEmpty { listOf(0) }
        if (safeIndices.size == 1) {
            return exportToPng(
                context = context,
                noteTitle = fileName,
                pageIndex = safeIndices.first(),
                pageFormat = pageFormat,
                sourceCanvasWidth = sourceCanvasWidth,
                sourceCanvasHeight = sourceCanvasHeight,
                sourceDensity = sourceDensity,
                paperStyle = paperStyle,
                paperTheme = paperTheme,
                paperSpacing = paperSpacing,
                customLineSpacingDp = customLineSpacingDp,
                showMarginLine = showMarginLine,
                strokes = strokes,
                textBlocks = textBlocks,
                images = images,
                shapes = shapes,
                stickers = stickers,
                tapes = tapes,
                layers = layers,
                backgroundImages = backgroundImages,
                availableFonts = availableFonts
            )
        }
        val exportDir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
        val safeName = sanitizeFileName(fileName)
        val zipFile = File(exportDir, "${safeName}_gorseller.zip")
        val outWidth = if (pageFormat == PageFormat.WIDESCREEN_16_9) 1920 else A4_WIDTH
        val outHeight = if (pageFormat == PageFormat.WIDESCREEN_16_9) 1080 else A4_HEIGHT

        java.util.zip.ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            for (idx in safeIndices) {
                val bmp = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(bmp)
                    NoteCanvasRenderer.renderSinglePage(
                        context = context,
                        canvas = canvas,
                        targetWidth = outWidth,
                        targetHeight = outHeight,
                        pageIndex = idx,
                        pageFormat = pageFormat,
                        sourceCanvasWidth = sourceCanvasWidth,
                        sourceCanvasHeight = sourceCanvasHeight,
                        sourceDensity = sourceDensity,
                        paperStyle = paperStyle,
                        paperTheme = paperTheme,
                        paperSpacing = paperSpacing,
                        customLineSpacingDp = customLineSpacingDp,
                        showMarginLine = showMarginLine,
                        strokes = strokes,
                        textBlocks = textBlocks,
                        images = images,
                        shapes = shapes,
                        stickers = stickers,
                        tapes = tapes,
                        layers = layers,
                        backgroundImages = backgroundImages,
                        availableFonts = availableFonts
                    )
                    zos.putNextEntry(java.util.zip.ZipEntry("${safeName}_Sayfa_${idx + 1}.png"))
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, zos)
                    zos.closeEntry()
                } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
        }
        zipFile
    }

    /**
     * Notun tüm çizimlerini, metinlerini, katmanlarını ve kağıt ayarlarını Notera'ya özel `.notera`
     * proje dosyası olarak dışa aktarır.
     */
    fun exportNoteraProject(
        context: Context,
        fileName: String,
        jsonPayload: String
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
        val safeName = sanitizeFileName(fileName)
        val outFile = File(exportDir, "$safeName.notera")
        outFile.writeText(jsonPayload, Charsets.UTF_8)
        outFile
    }

    /**
     * Writes the versioned open note JSON (`.ink.json`) into the app export cache
     * so it can be shared or imported by other tools.
     */
    fun exportOpenNoteJson(
        context: Context,
        fileName: String,
        jsonPayload: String
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
        val safeName = sanitizeFileName(fileName)
        val outFile = File(exportDir, "$safeName${OpenNoteFormat.FILE_EXTENSION}")
        outFile.writeText(jsonPayload, Charsets.UTF_8)
        outFile
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
        subject: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9çğıöşüÇĞİÖŞÜ _-]"), "")
            .trim()
            .ifBlank { "Notera" }
            .replace(' ', '_')
}
