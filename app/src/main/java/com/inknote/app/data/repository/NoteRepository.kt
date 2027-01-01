package com.inknote.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import kotlin.math.roundToInt
import com.inknote.app.data.InkNoteDatabase
import com.inknote.app.data.entity.NotePageEntity
import com.inknote.app.data.entity.NotebookEntity
import com.inknote.app.data.serializer.NoteContentSerializer
import com.inknote.app.export.NoteCanvasRenderer
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.AudioRecordingItem
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.util.runCatchingLogged
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Room veritabanı (Defterler & Not Sayfaları) ve sayfa küçük önizleme (thumbnail)
 * yönetimini tek noktadan sunan depo (Repository) sınıfı.
 */
class NoteRepository(private val appContext: Context) {

    private fun db(): InkNoteDatabase = InkNoteDatabase.getInstance(appContext)

    fun observeNotebooks(): Flow<List<NotebookEntity>> = db().notebookDao().observeAllNotebooks()

    fun observeAllNotes(): Flow<List<NotePageEntity>> = db().notePageDao().observeAllNotes()

    fun observeTrashedNotes(): Flow<List<NotePageEntity>> = db().notePageDao().observeTrashedNotes()

    fun observeNotesByNotebook(notebookId: String): Flow<List<NotePageEntity>> =
        db().notePageDao().observeNotesByNotebook(notebookId)

    suspend fun ensureDefaultNotebook(): NotebookEntity = withContext(Dispatchers.IO) {
        val existing = db().notebookDao().getFirstNotebook()
        if (existing != null) return@withContext existing

        val defaultNotebook = NotebookEntity(
            title = "Genel",
            coverColorHex = "#1A3A6E"
        )
        db().notebookDao().upsertNotebook(defaultNotebook)
        defaultNotebook
    }

    suspend fun saveNotebook(notebook: NotebookEntity) = withContext(Dispatchers.IO) {
        db().notebookDao().upsertNotebook(notebook)
    }

    suspend fun deleteNotebook(notebookId: String) = withContext(Dispatchers.IO) {
        db().notebookDao().deleteNotebookById(notebookId)
        ensureDefaultNotebook()
    }

    suspend fun getNoteById(noteId: String): NotePageEntity? = withContext(Dispatchers.IO) {
        val dao = db().notePageDao()
        val direct = runCatchingLogged(TAG, "getNoteById($noteId)") {
            dao.getNoteById(noteId)
        }.getOrNull()
        if (direct != null) {
            return@withContext direct.copy(
                strokesJson = resolveBlob(direct.strokesJson),
                textBlocksJson = resolveBlob(direct.textBlocksJson)
            )
        }

        // 2 MB SQLite CursorWindow sınırını aşan eski büyük notları veri kaybı olmadan
        // 500 KB'lık parçalarla kurtar ve yerel blob dosyasına taşı
        val meta = runCatchingLogged(TAG, "getNoteMetadataById($noteId)") {
            dao.getNoteMetadataById(noteId)
        }.getOrNull() ?: return@withContext null
        val recoveredStrokes = readColumnInChunks(
            totalLen = runCatchingLogged(TAG, "getStrokesJsonLength($noteId)") {
                dao.getStrokesJsonLength(noteId)
            }.getOrNull() ?: 0,
            readChunk = { start, size -> dao.getStrokesJsonChunk(noteId, start, size).orEmpty() }
        ).ifBlank { "[]" }
        val recoveredTextBlocks = readColumnInChunks(
            totalLen = runCatchingLogged(TAG, "getTextBlocksJsonLength($noteId)") {
                dao.getTextBlocksJsonLength(noteId)
            }.getOrNull() ?: 0,
            readChunk = { start, size -> dao.getTextBlocksJsonChunk(noteId, start, size).orEmpty() }
        ).ifBlank { "[]" }

        val strokesRef = offloadIfLarge(noteId, "strokes", recoveredStrokes)
        val textRef = offloadIfLarge(noteId, "textblocks", recoveredTextBlocks)
        if (strokesRef != recoveredStrokes) {
            runCatchingLogged(TAG, "updateStrokesJson($noteId)") { dao.updateStrokesJson(noteId, strokesRef) }
        }
        if (textRef != recoveredTextBlocks) {
            runCatchingLogged(TAG, "updateTextBlocksJson($noteId)") { dao.updateTextBlocksJson(noteId, textRef) }
        }

        meta.copy(
            strokesJson = resolveBlob(recoveredStrokes),
            textBlocksJson = resolveBlob(recoveredTextBlocks)
        )
    }

    suspend fun createNewNote(
        notebookId: String?,
        title: String = "Adsız Not",
        pageFormat: PageFormat = PageFormat.A4_PORTRAIT,
        paperStyle: PaperStyle = PaperStyle.GRID,
        paperTheme: PaperTheme = PaperTheme.CLASSIC_WHITE,
        pageCount: Int = 1,
        layers: List<CanvasLayer> = listOf(CanvasLayer.defaultLayer()),
        backgroundImages: List<PageBackgroundImage> = emptyList(),
        thumbnailPath: String? = null
    ): NotePageEntity = withContext(Dispatchers.IO) {
        val targetNotebookId = notebookId ?: ensureDefaultNotebook().id
        val newNote = NotePageEntity(
            notebookId = targetNotebookId,
            title = title,
            paperStyle = paperStyle.name,
            paperTheme = paperTheme.name,
            lineSpacing = PaperSpacing.MEDIUM.spacingDp.value,
            showMarginLine = true,
            pageFormat = pageFormat.name,
            pageCount = pageCount,
            layersJson = NoteContentSerializer.encodeLayers(layers),
            backgroundImagesJson = NoteContentSerializer.encodeBackgroundImages(backgroundImages),
            thumbnailPath = thumbnailPath
        )
        db().notePageDao().upsertNote(newNote)
        newNote
    }

    suspend fun saveNoteContent(
        noteId: String,
        notebookId: String,
        title: String,
        pageFormat: PageFormat,
        pageCount: Int,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        paperSpacing: PaperSpacing,
        customLineSpacingDp: Float = paperSpacing.spacingDp.value,
        showMarginLine: Boolean,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        layers: List<CanvasLayer>,
        backgroundImages: List<PageBackgroundImage>,
        images: List<NoteImage>,
        shapes: List<NoteShape> = emptyList(),
        stickers: List<NoteSticker> = emptyList(),
        tapes: List<com.inknote.app.model.NoteTape> = emptyList(),
        audioRecordings: List<AudioRecordingItem> = emptyList(),
        audioFilePath: String?,
        recognizedIndexText: String,
        availableFonts: List<AppFontOption>,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float,
        regenerateThumbnail: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val existingThumb = File(File(appContext.filesDir, "thumbnails"), "$noteId.png")
            .takeIf { it.exists() }?.absolutePath
        val thumbnailPath = if (regenerateThumbnail || existingThumb == null) {
            generateThumbnail(
                noteId = noteId,
                pageFormat = pageFormat,
                paperStyle = paperStyle,
                paperTheme = paperTheme,
                paperSpacing = paperSpacing,
                showMarginLine = showMarginLine,
                strokes = strokes,
                textBlocks = textBlocks,
                images = images,
                shapes = shapes,
                stickers = stickers,
                layers = layers,
                backgroundImages = backgroundImages,
                availableFonts = availableFonts,
                sourceCanvasWidth = sourceCanvasWidth,
                sourceCanvasHeight = sourceCanvasHeight,
                sourceDensity = sourceDensity
            )
        } else {
            existingThumb
        }

        val encodedStrokes = NoteContentSerializer.encodeStrokes(strokes)
        val encodedTextBlocks = NoteContentSerializer.encodeTextBlocks(textBlocks)
        val entity = NotePageEntity(
            id = noteId,
            notebookId = notebookId,
            title = title.ifBlank { "Adsız Not" },
            paperStyle = paperStyle.name,
            paperTheme = paperTheme.name,
            lineSpacing = customLineSpacingDp.coerceIn(14f, 64f),
            showMarginLine = showMarginLine,
            pageFormat = pageFormat.name,
            pageCount = pageCount.coerceAtLeast(1),
            strokesJson = offloadIfLarge(noteId, "strokes", encodedStrokes),
            textBlocksJson = offloadIfLarge(noteId, "textblocks", encodedTextBlocks),
            layersJson = NoteContentSerializer.encodeLayers(layers),
            backgroundImagesJson = NoteContentSerializer.encodeBackgroundImages(backgroundImages),
            imagesJson = NoteContentSerializer.encodeImages(images),
            shapesJson = NoteContentSerializer.encodeShapes(shapes),
            stickersJson = NoteContentSerializer.encodeStickers(stickers),
            audioRecordingsJson = NoteContentSerializer.encodeAudioRecordings(audioRecordings),
            tapesJson = NoteContentSerializer.encodeTapes(tapes),
            audioFilePath = audioFilePath,
            recognizedIndexText = recognizedIndexText,
            thumbnailPath = thumbnailPath,
            updatedAt = System.currentTimeMillis()
        )
        db().notePageDao().upsertNote(entity)
    }

    suspend fun updateRecognizedIndexText(noteId: String, indexText: String) =
        withContext(Dispatchers.IO) {
            db().notePageDao().updateRecognizedIndexText(noteId, indexText)
        }

    suspend fun moveNoteToTrash(noteId: String) = withContext(Dispatchers.IO) {
        db().notePageDao().moveNoteToTrash(noteId, System.currentTimeMillis())
    }

    suspend fun restoreNoteFromTrash(noteId: String) = withContext(Dispatchers.IO) {
        db().notePageDao().restoreNoteFromTrash(noteId)
    }

    suspend fun purgeExpiredTrash(retentionDays: Int) = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - retentionDays.toLong() * 24L * 60L * 60L * 1000L
        val expiredIds = db().notePageDao().getExpiredTrashedNoteIds(cutoff)
        expiredIds.forEach { id -> deleteNote(id) }
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        val allTrashedIds = db().notePageDao().getAllTrashedNoteIds()
        allTrashedIds.forEach { id -> deleteNote(id) }
    }

    suspend fun deleteNote(noteId: String) = withContext(Dispatchers.IO) {
        val existing = getNoteById(noteId)
        if (existing != null) {
            deleteNotePermanently(existing)
        } else {
            deleteNoteBlobs(noteId)
            db().notePageDao().deleteNoteById(noteId)
        }
    }

    private suspend fun deleteNotePermanently(existing: NotePageEntity) {
        existing.thumbnailPath?.let { path -> runCatching { File(path).delete() } }
        existing.audioFilePath?.let { path -> runCatching { File(path).delete() } }
        NoteContentSerializer.decodeAudioRecordings(existing.audioRecordingsJson).forEach { rec ->
            runCatching { File(rec.filePath).delete() }
        }
        NoteContentSerializer.decodeBackgroundImages(existing.backgroundImagesJson).forEach { bg ->
            runCatching { File(bg.imagePath).delete() }
        }
        NoteContentSerializer.decodeImages(existing.imagesJson).forEach { img ->
            runCatching { File(img.filePath).delete() }
        }
        deleteNoteBlobs(existing.id)
        db().notePageDao().deleteNoteById(existing.id)
    }

    private fun blobDir(): File = File(appContext.filesDir, "note_blobs").apply { mkdirs() }

    private fun offloadIfLarge(noteId: String, suffix: String, rawJson: String): String {
        val fileName = "${noteId}_${suffix}.json"
        val target = File(blobDir(), fileName)
        if (rawJson.length <= INLINE_LIMIT_CHARS) {
            runCatching { if (target.exists()) target.delete() }
            return rawJson
        }
        return runCatchingLogged(TAG, "offloadIfLarge($fileName)") {
            val tmp = File(blobDir(), "${fileName}.tmp")
            tmp.writeText(rawJson, Charsets.UTF_8)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                target.writeText(rawJson, Charsets.UTF_8)
                tmp.delete()
            }
            "$BLOB_PREFIX$fileName"
        }.getOrDefault(rawJson)
    }

    private fun resolveBlob(rawValue: String): String {
        if (!rawValue.startsWith(BLOB_PREFIX)) return rawValue
        val fileName = rawValue.removePrefix(BLOB_PREFIX)
        val file = File(blobDir(), fileName)
        return runCatchingLogged(TAG, "resolveBlob($fileName)") {
            if (file.exists()) file.readText(Charsets.UTF_8) else "[]"
        }.getOrDefault("[]")
    }

    private fun deleteNoteBlobs(noteId: String) {
        runCatchingLogged(TAG, "deleteNoteBlobs($noteId)") {
            blobDir().listFiles()?.forEach { f ->
                if (f.name.startsWith("${noteId}_")) f.delete()
            }
        }
    }

    private suspend fun readColumnInChunks(
        totalLen: Int,
        readChunk: suspend (startPos: Int, chunkSize: Int) -> String
    ): String {
        if (totalLen <= 0) return ""
        val sb = StringBuilder(totalLen.coerceAtMost(8 * 1024 * 1024))
        var pos = 1 // SQLite substr() 1-tabanlıdır
        while (pos <= totalLen) {
            val chunk = runCatchingLogged(TAG, "readColumnInChunks(pos=$pos)") {
                readChunk(pos, RECOVERY_CHUNK_CHARS)
            }.getOrNull().orEmpty()
            if (chunk.isEmpty()) break
            sb.append(chunk)
            pos += chunk.length
        }
        return sb.toString()
    }

    suspend fun calculateTotalStorageBytes(): Long = withContext(Dispatchers.IO) {
        var total = 0L
        val dbDir = appContext.getDatabasePath(InkNoteDatabase.DATABASE_NAME).parentFile
        if (dbDir != null && dbDir.exists()) {
            dbDir.listFiles()?.filter { it.isFile && it.name.startsWith(InkNoteDatabase.DATABASE_NAME) }
                ?.forEach { total += it.length() }
        }
        appContext.filesDir.walkTopDown().filter { it.isFile }.forEach { total += it.length() }
        total
    }

    private fun generateThumbnail(
        noteId: String,
        pageFormat: PageFormat,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        paperSpacing: PaperSpacing,
        customLineSpacingDp: Float = paperSpacing.spacingDp.value,
        showMarginLine: Boolean,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        images: List<NoteImage>,
        shapes: List<NoteShape>,
        stickers: List<NoteSticker>,
        layers: List<CanvasLayer>,
        backgroundImages: List<PageBackgroundImage>,
        availableFonts: List<AppFontOption>,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float
    ): String? = runCatchingLogged(TAG, "generateThumbnail($noteId)") {
        val thumbDir = File(appContext.filesDir, "thumbnails").apply { mkdirs() }
        val thumbFile = File(thumbDir, "$noteId.png")

        val page0Bg = backgroundImages.firstOrNull { it.pageIndex == 0 }
        var bgWidth = 0
        var bgHeight = 0
        if (page0Bg != null) {
            val bgFile = File(page0Bg.imagePath)
            if (bgFile.exists()) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(bgFile.absolutePath, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    bgWidth = opts.outWidth
                    bgHeight = opts.outHeight
                }
            }
        }
        val isBgLandscape = bgWidth > 0 && bgHeight > 0 && bgWidth > bgHeight * 1.15f
        val isLandscapeThumb = isBgLandscape || pageFormat == PageFormat.WIDESCREEN_16_9
        val targetWidth = if (isLandscapeThumb) LANDSCAPE_THUMB_WIDTH else THUMB_WIDTH
        val targetHeight = when {
            isBgLandscape -> (LANDSCAPE_THUMB_WIDTH.toFloat() * bgHeight / bgWidth)
                .roundToInt()
                .coerceIn(240, 400)
            pageFormat == PageFormat.WIDESCREEN_16_9 -> LANDSCAPE_THUMB_HEIGHT_16_9
            else -> THUMB_HEIGHT
        }
        val effectivePageFormat = if (isBgLandscape && pageFormat == PageFormat.A4_PORTRAIT) {
            PageFormat.WIDESCREEN_16_9
        } else {
            pageFormat
        }

        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            NoteCanvasRenderer.renderSinglePage(
                context = appContext,
                canvas = canvas,
                targetWidth = targetWidth,
                targetHeight = targetHeight,
                pageIndex = 0,
                pageFormat = effectivePageFormat,
                sourceCanvasWidth = sourceCanvasWidth,
                sourceCanvasHeight = sourceCanvasHeight,
                sourceDensity = sourceDensity,
                paperStyle = paperStyle,
                paperTheme = paperTheme,
                paperSpacing = paperSpacing,
                showMarginLine = showMarginLine,
                strokes = strokes,
                textBlocks = textBlocks,
                images = images,
                shapes = shapes,
                stickers = stickers,
                layers = layers,
                backgroundImages = backgroundImages,
                availableFonts = availableFonts
            )
            FileOutputStream(thumbFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 88, out)
            }
        } finally {
            bitmap.recycle()
        }
        thumbFile.absolutePath
    }.getOrNull()

    companion object {
        private const val TAG = "NoteRepository"
        private const val THUMB_WIDTH = 360
        private const val THUMB_HEIGHT = 480
        private const val LANDSCAPE_THUMB_WIDTH = 480
        private const val LANDSCAPE_THUMB_HEIGHT_16_9 = 270
        private const val BLOB_PREFIX = "@file:"
        private const val INLINE_LIMIT_CHARS = 100_000
        private const val RECOVERY_CHUNK_CHARS = 500_000
    }
}
