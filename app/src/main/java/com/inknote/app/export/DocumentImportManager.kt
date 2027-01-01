package com.inknote.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.inknote.app.data.entity.NotePageEntity
import com.inknote.app.data.repository.NoteRepository
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min

/**
 * PDF, DOCX, XLSX ve PPTX belgelerini yerel uygulama dizinine kopyalayan,
 * yüksek çözünürlüklü sayfa arka planlarına dönüştüren ve kilitli "Belge Arka Planı"
 * katmanıyla yeni bir not sayfası olarak veritabanına kaydeden yönetici sınıf.
 *
 * - PDF: Android yerel [PdfRenderer] ile her sayfa render edilir.
 * - DOCX / PPTX / XLSX: Harici ağır kütüphane gerektirmeden [ZipInputStream] + [XmlPullParser]
 *   ile OOXML içeriği ayrıştırılıp temiz A4 / 16:9 sayfalara çizilir.
 */
object DocumentImportManager {

    private const val A4_W = 1190
    private const val A4_H = 1684
    private const val SLIDE_W = 1920
    private const val SLIDE_H = 1080

    val SUPPORTED_MIME_TYPES = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/json"
    )

    suspend fun importDocument(
        context: Context,
        uri: Uri,
        notebookId: String?,
        repository: NoteRepository
    ): Result<NotePageEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val displayName = queryDisplayName(appContext, uri) ?: "Belge_${System.currentTimeMillis()}"
            val mimeType = appContext.contentResolver.getType(uri).orEmpty()
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "İçe Aktarılan Belge" }

            if (ext == "json" || mimeType.contains("json", ignoreCase = true)) {
                return@runCatching importOpenNote(appContext, uri, displayName, notebookId, repository)
            }

            // 1. Orijinal belgeyi uygulama içi yerel klasöre kopyala
            val docsDir = File(appContext.filesDir, "imported_docs").apply { mkdirs() }
            val importId = UUID.randomUUID().toString()
            val localFile = File(docsDir, "${importId}.${ext.ifBlank { "bin" }}")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(localFile).use { output -> input.copyTo(output) }
            } ?: error("Seçilen dosya okunamadı.")

            val bgDir = File(appContext.filesDir, "page_backgrounds").apply { mkdirs() }

            // 2. Belge türüne göre sayfa görsellerini üret
            val importResult = when {
                mimeType == "application/pdf" || ext == "pdf" -> {
                    renderPdfPages(localFile, bgDir, importId)
                }
                mimeType.contains("wordprocessingml") || ext == "docx" -> {
                    renderDocxPages(localFile, bgDir, importId)
                }
                mimeType.contains("presentationml") || ext == "pptx" -> {
                    renderPptxSlides(localFile, bgDir, importId)
                }
                mimeType.contains("spreadsheetml") || ext == "xlsx" -> {
                    renderXlsxSheets(localFile, bgDir, importId)
                }
                else -> error("Desteklenmeyen dosya formatı. PDF, DOCX, XLSX veya PPTX seçin.")
            }

            require(importResult.backgroundImages.isNotEmpty()) {
                "Belgeden sayfa oluşturulamadı."
            }

            // 3. Kilitli "Belge Arka Planı" + aktif "Notlarım" katmanlarıyla not oluştur
            val layers = listOf(
                CanvasLayer.documentBackgroundLayer(),
                CanvasLayer(
                    id = CanvasLayer.DEFAULT_LAYER_ID,
                    name = "Notlarım",
                    isVisible = true,
                    opacity = 1.0f,
                    isLocked = false,
                    orderIndex = 1,
                    isDocumentBackground = false
                )
            )

            repository.createNewNote(
                notebookId = notebookId,
                title = cleanTitle,
                pageFormat = importResult.pageFormat,
                paperStyle = PaperStyle.BLANK,
                paperTheme = PaperTheme.CLASSIC_WHITE,
                pageCount = importResult.backgroundImages.size,
                layers = layers,
                backgroundImages = importResult.backgroundImages,
                thumbnailPath = importResult.backgroundImages.first().imagePath
            )
        }
    }

    private data class RenderedDocument(
        val pageFormat: PageFormat,
        val backgroundImages: List<PageBackgroundImage>
    )

    private suspend fun importOpenNote(
        context: Context,
        uri: Uri,
        displayName: String,
        notebookId: String?,
        repository: NoteRepository
    ): NotePageEntity {
        val raw = context.contentResolver.openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Seçilen dosya okunamadı.")
        val data = OpenNoteFormat.importDocument(raw).getOrElse { failure ->
            throw IllegalArgumentException(failure.message ?: "Açık not dosyası okunamadı.", failure)
        }
        val fallbackTitle = displayName
            .removeSuffix(OpenNoteFormat.FILE_EXTENSION)
            .removeSuffix(".json")
            .ifBlank { "İçe Aktarılan Not" }
        val title = data.title.ifBlank { fallbackTitle }
        val created = repository.createNewNote(
            notebookId = notebookId,
            title = title,
            pageFormat = data.pageFormat,
            paperStyle = data.paperStyle,
            paperTheme = data.paperTheme,
            pageCount = data.pageCount,
            layers = data.layers,
            backgroundImages = data.backgroundImages
        )
        repository.saveNoteContent(
            noteId = created.id,
            notebookId = created.notebookId,
            title = title,
            pageFormat = data.pageFormat,
            pageCount = data.pageCount,
            paperStyle = data.paperStyle,
            paperTheme = data.paperTheme,
            paperSpacing = data.paperSpacing,
            customLineSpacingDp = data.customLineSpacingDp,
            showMarginLine = data.showMarginLine,
            strokes = data.strokes,
            textBlocks = data.textBlocks,
            layers = data.layers,
            backgroundImages = data.backgroundImages,
            images = data.images,
            shapes = data.shapes,
            stickers = data.stickers,
            tapes = data.tapes,
            audioRecordings = data.audioRecordings,
            audioFilePath = data.audioFilePath,
            recognizedIndexText = data.textBlocks.joinToString(" ") { it.text },
            availableFonts = AppFontOption.BuiltInFonts,
            sourceCanvasWidth = data.sourceCanvasWidth,
            sourceCanvasHeight = data.sourceCanvasHeight,
            sourceDensity = data.sourceDensity,
            regenerateThumbnail = true
        )
        return repository.getNoteById(created.id) ?: created
    }

    // --- 1. PDF İçe Aktarma (Android PdfRenderer) ---

    private fun renderPdfPages(pdfFile: File, bgDir: File, importId: String): RenderedDocument {
        val images = mutableListOf<PageBackgroundImage>()
        var detectedFormat = PageFormat.A4_PORTRAIT

        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount
                var reusableBitmap: Bitmap? = null
                try {
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            if (i == 0 && page.width > page.height) {
                                detectedFormat = PageFormat.WIDESCREEN_16_9
                            }
                            val targetW = if (detectedFormat == PageFormat.WIDESCREEN_16_9) SLIDE_W else A4_W
                            val targetH = if (detectedFormat == PageFormat.WIDESCREEN_16_9) SLIDE_H else A4_H

                            val bitmap = reusableBitmap?.takeIf { !it.isRecycled && it.width == targetW && it.height == targetH }
                                ?: Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).also {
                                    reusableBitmap?.recycle()
                                    reusableBitmap = it
                                }

                            bitmap.eraseColor(Color.WHITE)
                            val scale = min(
                                targetW.toFloat() / page.width.toFloat(),
                                targetH.toFloat() / page.height.toFloat()
                            )
                            val drawW = (page.width * scale).toInt()
                            val drawH = (page.height * scale).toInt()
                            val left = (targetW - drawW) / 2
                            val top = (targetH - drawH) / 2

                            val matrix = android.graphics.Matrix().apply {
                                postScale(scale, scale)
                                postTranslate(left.toFloat(), top.toFloat())
                            }
                            page.render(
                                bitmap,
                                Rect(left, top, left + drawW, top + drawH),
                                matrix,
                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                            )

                            val outFile = File(bgDir, "${importId}_page_$i.jpg")
                            FileOutputStream(outFile).use { out ->
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                            }
                            images.add(PageBackgroundImage(pageIndex = i, imagePath = outFile.absolutePath))
                        }
                    }
                } finally {
                    reusableBitmap?.recycle()
                }
            }
        }
        return RenderedDocument(detectedFormat, images)
    }

    // --- 2. DOCX İçe Aktarma (OOXML word/document.xml) ---

    private data class DocxElement(
        val text: String,
        val isHeading: Boolean = false,
        val tableRows: List<List<String>>? = null
    )

    private fun renderDocxPages(docxFile: File, bgDir: File, importId: String): RenderedDocument {
        val entries = readZipEntries(docxFile)
        val docXml = entries["word/document.xml"]
            ?: error("DOCX içinde word/document.xml bulunamadı.")
        val elements = parseDocxElements(docXml)

        val images = mutableListOf<PageBackgroundImage>()
        val marginX = 96f
        val marginTop = 104f
        val marginBottom = 96f
        val contentWidth = (A4_W - marginX * 2).toInt()

        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A233A")
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#222222")
            textSize = 28f
            typeface = Typeface.SANS_SERIF
        }
        val tableBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B0B7C3")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val tableTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#222222")
            textSize = 23f
            typeface = Typeface.SANS_SERIF
        }

        var pageIndex = 0
        var bitmap = Bitmap.createBitmap(A4_W, A4_H, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        var canvas = Canvas(bitmap)
        var cursorY = marginTop

        fun finishCurrentPage() {
            val outFile = File(bgDir, "${importId}_page_$pageIndex.png")
            FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 92, it) }
            images.add(PageBackgroundImage(pageIndex, outFile.absolutePath))
            bitmap.recycle()
            pageIndex++
        }

        fun ensureSpace(neededHeight: Float): Boolean {
            if (cursorY + neededHeight > A4_H - marginBottom && cursorY > marginTop) {
                finishCurrentPage()
                bitmap = Bitmap.createBitmap(A4_W, A4_H, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.WHITE)
                }
                canvas = Canvas(bitmap)
                cursorY = marginTop
            }
            return true
        }

        val items = if (elements.isEmpty()) listOf(DocxElement("(Boş belge)")) else elements
        for (el in items) {

            if (el.tableRows != null && el.tableRows.isNotEmpty()) {
                val maxCols = el.tableRows.maxOf { it.size }.coerceAtLeast(1)
                val colW = contentWidth.toFloat() / maxCols
                for (row in el.tableRows) {
                    val rowHeight = 52f
                    if (!ensureSpace(rowHeight)) break
                    for (c in 0 until maxCols) {
                        val left = marginX + c * colW
                        canvas.drawRect(left, cursorY, left + colW, cursorY + rowHeight, tableBorderPaint)
                        val cellText = row.getOrNull(c).orEmpty()
                        canvas.save()
                        canvas.clipRect(left + 8f, cursorY + 4f, left + colW - 8f, cursorY + rowHeight - 4f)
                        canvas.drawText(cellText, left + 10f, cursorY + 34f, tableTextPaint)
                        canvas.restore()
                    }
                    cursorY += rowHeight
                }
                cursorY += 20f
            } else if (el.text.isNotBlank()) {
                val paint = if (el.isHeading) headingPaint else bodyPaint
                val layout = StaticLayout.Builder
                    .obtain(el.text, 0, el.text.length, paint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(8f, 1.15f)
                    .build()

                val needed = layout.height + if (el.isHeading) 26f else 18f
                if (!ensureSpace(needed)) break

                canvas.save()
                canvas.translate(marginX, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += needed
            }
        }

        if (!bitmap.isRecycled) {
            finishCurrentPage()
        }

        return RenderedDocument(PageFormat.A4_PORTRAIT, images)
    }

    private fun parseDocxElements(xmlBytes: ByteArray): List<DocxElement> {
        val result = mutableListOf<DocxElement>()
        val parser = newXmlParser(xmlBytes)

        var inTable = false
        var currentTableRows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        var currentCellText = StringBuilder()
        var inParagraph = false
        var isHeading = false
        var currentParaText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "tbl" -> {
                            inTable = true
                            currentTableRows = mutableListOf()
                        }
                        "tr" -> if (inTable) currentRow = mutableListOf()
                        "tc" -> if (inTable) currentCellText = StringBuilder()
                        "p" -> if (!inTable) {
                            inParagraph = true
                            isHeading = false
                            currentParaText = StringBuilder()
                        }
                        "pStyle" -> if (inParagraph) {
                            val styleVal = parser.getAttributeValue(null, "val")
                                ?: (0 until parser.attributeCount).firstNotNullOfOrNull { idx ->
                                    if (parser.getAttributeName(idx).endsWith("val")) parser.getAttributeValue(idx) else null
                                }.orEmpty()
                            if (styleVal.contains("Heading", ignoreCase = true) ||
                                styleVal.contains("Title", ignoreCase = true)
                            ) {
                                isHeading = true
                            }
                        }
                        "t" -> {
                            val text = parser.nextText()
                            if (inTable) {
                                if (currentCellText.isNotEmpty()) currentCellText.append(' ')
                                currentCellText.append(text)
                            } else if (inParagraph) {
                                currentParaText.append(text)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "p" -> if (!inTable && inParagraph) {
                            val text = currentParaText.toString().trim()
                            if (text.isNotEmpty()) {
                                result.add(DocxElement(text = text, isHeading = isHeading))
                            }
                            inParagraph = false
                        }
                        "tc" -> if (inTable) {
                            currentRow.add(currentCellText.toString().trim())
                        }
                        "tr" -> if (inTable) {
                            currentTableRows.add(currentRow)
                        }
                        "tbl" -> if (inTable) {
                            if (currentTableRows.isNotEmpty()) {
                                result.add(DocxElement(text = "", tableRows = currentTableRows))
                            }
                            inTable = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    // --- 3. PPTX İçe Aktarma (16:9 Slaytlar) ---

    private fun renderPptxSlides(pptxFile: File, bgDir: File, importId: String): RenderedDocument {
        val entries = readZipEntries(pptxFile)
        val slideKeys = entries.keys
            .filter { Regex("^ppt/slides/slide\\d+\\.xml$").matches(it) }
            .sortedBy { key ->
                Regex("\\d+").find(key)?.value?.toIntOrNull() ?: Int.MAX_VALUE
            }

        val images = mutableListOf<PageBackgroundImage>()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A3A6E")
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#23272F")
            textSize = 34f
            typeface = Typeface.SANS_SERIF
        }
        val accentPaint = Paint().apply {
            color = Color.parseColor("#1A3A6E")
            style = Paint.Style.FILL
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7D8590")
            textSize = 24f
        }

        slideKeys.forEachIndexed { slideIndex, slideKey ->
            val xml = entries[slideKey] ?: return@forEachIndexed
            val paragraphs = parsePptxParagraphs(xml)
            val embeddedImage = findFirstSlideImage(entries, slideKey)

            val bitmap = Bitmap.createBitmap(SLIDE_W, SLIDE_H, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.WHITE)
                val canvas = Canvas(bitmap)

                // Üst şık sunum şeridi
                canvas.drawRect(0f, 0f, SLIDE_W.toFloat(), 14f, accentPaint)

                val marginX = 96f
                var cursorY = 80f
                val textWidth = if (embeddedImage != null) (SLIDE_W * 0.54f).toInt() else (SLIDE_W - 192)

                if (paragraphs.isNotEmpty()) {
                    val titleText = paragraphs.first()
                    val titleLayout = StaticLayout.Builder
                        .obtain(titleText, 0, titleText.length, titlePaint, textWidth)
                        .build()
                    canvas.save()
                    canvas.translate(marginX, cursorY)
                    titleLayout.draw(canvas)
                    canvas.restore()
                    cursorY += titleLayout.height + 36f

                    for (i in 1 until paragraphs.size) {
                        val bullet = "•  ${paragraphs[i]}"
                        val bodyLayout = StaticLayout.Builder
                            .obtain(bullet, 0, bullet.length, bodyPaint, textWidth)
                            .setLineSpacing(8f, 1.15f)
                            .build()
                        if (cursorY + bodyLayout.height > SLIDE_H - 72f) break
                        canvas.save()
                        canvas.translate(marginX + 12f, cursorY)
                        bodyLayout.draw(canvas)
                        canvas.restore()
                        cursorY += bodyLayout.height + 22f
                    }
                }

                // Slaytta gömülü görsel varsa sağ tarafa orantılı yerleştir
                embeddedImage?.let { imgBitmap ->
                    try {
                        val maxW = SLIDE_W * 0.36f
                        val maxH = SLIDE_H * 0.72f
                        val s = min(maxW / imgBitmap.width, maxH / imgBitmap.height)
                        val dw = imgBitmap.width * s
                        val dh = imgBitmap.height * s
                        val left = SLIDE_W - 84f - dw
                        val top = (SLIDE_H - dh) * 0.5f
                        canvas.drawBitmap(
                            imgBitmap,
                            null,
                            RectF(left, top, left + dw, top + dh),
                            Paint(Paint.FILTER_BITMAP_FLAG)
                        )
                    } finally {
                        imgBitmap.recycle()
                    }
                }

                canvas.drawText(
                    "Slayt ${slideIndex + 1} / ${slideKeys.size}",
                    SLIDE_W - 220f,
                    SLIDE_H - 36f,
                    footerPaint
                )

                val outFile = File(bgDir, "${importId}_slide_$slideIndex.png")
                FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 92, it) }
                images.add(PageBackgroundImage(slideIndex, outFile.absolutePath))
            } finally {
                bitmap.recycle()
            }
        }

        return RenderedDocument(PageFormat.WIDESCREEN_16_9, images)
    }

    private fun parsePptxParagraphs(xmlBytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = newXmlParser(xmlBytes)
        var currentPara = StringBuilder()
        var inPara = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "p" -> {
                            inPara = true
                            currentPara = StringBuilder()
                        }
                        "t" -> if (inPara) {
                            currentPara.append(parser.nextText())
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "p" && inPara) {
                        val text = currentPara.toString().trim()
                        if (text.isNotEmpty()) result.add(text)
                        inPara = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun findFirstSlideImage(entries: Map<String, ByteArray>, slideKey: String): Bitmap? {
        val slideName = slideKey.substringAfterLast('/')
        val relsBytes = entries["ppt/slides/_rels/$slideName.rels"] ?: return null
        val parser = newXmlParser(relsBytes)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "Relationship") {
                val target = parser.getAttributeValue(null, "Target").orEmpty()
                if (target.contains("media/")) {
                    val mediaName = target.substringAfter("media/")
                    val imgBytes = entries["ppt/media/$mediaName"]
                    if (imgBytes != null) {
                        return runCatching {
                            BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
                        }.getOrNull()
                    }
                }
            }
            event = parser.next()
        }
        return null
    }

    // --- 4. XLSX İçe Aktarma (Tablo Izgarası) ---

    private fun renderXlsxSheets(xlsxFile: File, bgDir: File, importId: String): RenderedDocument {
        val entries = readZipEntries(xlsxFile)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetKeys = entries.keys
            .filter { Regex("^xl/worksheets/sheet\\d+\\.xml$").matches(it) }
            .sortedBy { key ->
                Regex("\\d+").find(key)?.value?.toIntOrNull() ?: Int.MAX_VALUE
            }

        val images = mutableListOf<PageBackgroundImage>()

        val headerBgPaint = Paint().apply { color = Color.parseColor("#E8EEF7") }
        val altRowBgPaint = Paint().apply { color = Color.parseColor("#FAFBFD") }
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CFD6E0")
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A3A6E")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#222222")
            textSize = 22f
            typeface = Typeface.SANS_SERIF
        }
        val sheetTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A3A6E")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        sheetKeys.forEachIndexed { sheetIdx, sheetKey ->
            val xml = entries[sheetKey] ?: return@forEachIndexed
            val rows = parseXlsxRows(xml, sharedStrings)

            val bitmap = Bitmap.createBitmap(SLIDE_W, SLIDE_H, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.WHITE)
                val canvas = Canvas(bitmap)

                val marginX = 64f
                val startY = 92f
                canvas.drawText("Çalışma Sayfası ${sheetIdx + 1}", marginX, 56f, sheetTitlePaint)

                val maxCols = max(rows.maxOfOrNull { it.size } ?: 6, 4).coerceAtMost(12)
                val maxRows = max(rows.size, 14).coerceAtMost(22)
                val tableW = SLIDE_W - marginX * 2
                val colW = tableW / maxCols
                val rowH = ((SLIDE_H - startY - 48f) / (maxRows + 1)).coerceIn(34f, 52f)

                // Sütun harf başlıkları (A, B, C...)
                for (c in 0 until maxCols) {
                    val left = marginX + c * colW
                    canvas.drawRect(left, startY, left + colW, startY + rowH, headerBgPaint)
                    canvas.drawRect(left, startY, left + colW, startY + rowH, gridPaint)
                    val colLetter = ('A'.code + c).toChar().toString()
                    canvas.drawText(colLetter, left + 12f, startY + rowH * 0.68f, headerTextPaint)
                }

                // Veri satırları
                for (r in 0 until maxRows) {
                    val top = startY + (r + 1) * rowH
                    val rowData = rows.getOrNull(r)
                    for (c in 0 until maxCols) {
                        val left = marginX + c * colW
                        if (r % 2 == 1) {
                            canvas.drawRect(left, top, left + colW, top + rowH, altRowBgPaint)
                        }
                        canvas.drawRect(left, top, left + colW, top + rowH, gridPaint)
                        val text = rowData?.getOrNull(c).orEmpty()
                        if (text.isNotEmpty()) {
                            canvas.save()
                            canvas.clipRect(left + 6f, top + 2f, left + colW - 6f, top + rowH - 2f)
                            canvas.drawText(text, left + 10f, top + rowH * 0.68f, cellTextPaint)
                            canvas.restore()
                        }
                    }
                }

                val outFile = File(bgDir, "${importId}_sheet_$sheetIdx.png")
                FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 92, it) }
                images.add(PageBackgroundImage(sheetIdx, outFile.absolutePath))
            } finally {
                bitmap.recycle()
            }
        }

        return RenderedDocument(PageFormat.WIDESCREEN_16_9, images)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val parser = newXmlParser(xmlBytes)
        var current = StringBuilder()
        var inSi = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            current = StringBuilder()
                        }
                        "t" -> if (inSi) current.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si" && inSi) {
                        strings.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseXlsxRows(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = newXmlParser(xmlBytes)
        var currentRow = mutableListOf<String>()
        var inRow = false
        var cellType = ""
        var cellColIdx = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            inRow = true
                            currentRow = mutableListOf()
                        }
                        "c" -> if (inRow) {
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            val ref = parser.getAttributeValue(null, "r").orEmpty()
                            cellColIdx = parseColumnIndex(ref)
                            while (currentRow.size <= cellColIdx) currentRow.add("")
                        }
                        "v" -> if (inRow) {
                            val raw = parser.nextText().trim()
                            val value = if (cellType == "s") {
                                raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            } else {
                                raw
                            }
                            if (cellColIdx in currentRow.indices) {
                                currentRow[cellColIdx] = value
                            }
                        }
                        "t" -> if (inRow && cellType == "inlineStr") {
                            val value = parser.nextText().trim()
                            if (cellColIdx in currentRow.indices) {
                                currentRow[cellColIdx] = value
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "row" && inRow) {
                        rows.add(currentRow)
                        inRow = false
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun parseColumnIndex(cellRef: String): Int {
        var idx = 0
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else {
                break
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    // --- Yardımcılar ---

    private fun readZipEntries(file: File): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    map[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    private fun newXmlParser(bytes: ByteArray): XmlPullParser {
        return XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = true
        }.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }
}
