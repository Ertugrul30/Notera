package com.inknote.app.viewmodel.delegate

import com.inknote.app.data.repository.NoteRepository
import com.inknote.app.model.PageFormat
import com.inknote.app.viewmodel.DrawingUiState

/**
 * R5: Çoklu sayfa geçiş koordinatları, küçük önizleme (thumbnail) üretim sıklığı
 * ve otomatik kaydetme kalıcılık akışını kapsülleyen alt yönetici.
 */
class PagePersistenceDelegate(
    private val thumbnailThrottleMs: Long = 15_000L
) {
    private var lastThumbnailGeneratedAtMs: Long = 0L

    fun shouldGenerateThumbnail(forceThumbnail: Boolean, nowMs: Long = System.currentTimeMillis()): Boolean {
        val shouldRender = forceThumbnail || (nowMs - lastThumbnailGeneratedAtMs >= thumbnailThrottleMs)
        if (shouldRender) {
            lastThumbnailGeneratedAtMs = nowMs
        }
        return shouldRender
    }

    fun resetThumbnailClock() {
        lastThumbnailGeneratedAtMs = 0L
    }

    /** Sınırlı sayfa modunda verilen 0-tabanlı sayfa indeksinin dünya Y başlangıcını döndürür. */
    fun pageTopY(pageIndex: Int, pageFormat: PageFormat): Float {
        if (!pageFormat.isBounded) return 0f
        val safeIdx = pageIndex.coerceAtLeast(0)
        return safeIdx * (pageFormat.pageHeight + PageFormat.PAGE_GAP)
    }

    /** Sayfa indeksini `[0, pageCount - 1]` aralığına güvenli biçimde sabitler. */
    fun clampPageIndex(pageIndex: Int, pageCount: Int): Int {
        return pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    }

    suspend fun persistState(
        repository: NoteRepository,
        state: DrawingUiState,
        recognizedIndexText: String,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float,
        forceThumbnail: Boolean
    ): Boolean {
        if (!state.isNoteLoaded || state.noteId.isBlank()) return false
        val shouldRenderThumb = shouldGenerateThumbnail(forceThumbnail)
        repository.saveNoteContent(
            noteId = state.noteId,
            notebookId = state.notebookId,
            title = state.noteTitle,
            pageFormat = state.pageFormat,
            pageCount = state.pageCount,
            paperStyle = state.paperStyle,
            paperTheme = state.paperTheme,
            paperSpacing = state.paperSpacing,
            customLineSpacingDp = state.customLineSpacingDp,
            showMarginLine = state.showMarginLine,
            strokes = state.strokes,
            textBlocks = state.textBlocks,
            layers = state.layers,
            backgroundImages = state.backgroundImages,
            images = state.images,
            shapes = state.shapes,
            stickers = state.stickers,
            tapes = state.tapes,
            audioRecordings = state.audioRecordings,
            audioFilePath = state.audioState.activeAudioFilePath ?: state.audioRecordings.firstOrNull()?.filePath,
            recognizedIndexText = recognizedIndexText,
            availableFonts = state.availableFonts,
            sourceCanvasWidth = sourceCanvasWidth,
            sourceCanvasHeight = sourceCanvasHeight,
            sourceDensity = sourceDensity,
            regenerateThumbnail = shouldRenderThumb
        )
        return true
    }
}
