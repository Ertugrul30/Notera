package com.inknote.app.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inknote.app.audio.AudioSyncManager
import com.inknote.app.data.preferences.GridSnapStrength
import com.inknote.app.data.preferences.NoteStickyNote
import com.inknote.app.data.preferences.SettingsDataStore
import com.inknote.app.data.repository.NoteRepository
import com.inknote.app.data.serializer.NoteContentSerializer
import com.inknote.app.export.OpenNoteFormat
import com.inknote.app.export.PdfExporter
import com.inknote.app.export.SimpleImageManager
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.AudioRecordingItem
import com.inknote.app.model.CanvasAction
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.CustomFontStorage
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.DrawingTool
import com.inknote.app.model.EraserMode
import com.inknote.app.model.EraserSettings
import com.inknote.app.model.IndexedStroke
import com.inknote.app.model.LassoFilter
import com.inknote.app.model.LassoSettings
import com.inknote.app.model.LassoShapeMode
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.model.PenColorOption
import com.inknote.app.model.PenSettings
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeSettings
import com.inknote.app.model.StickerType
import com.inknote.app.model.StrokeHitTester
import com.inknote.app.model.StrokePoint
import com.inknote.app.model.ToolbarDockPosition
import com.inknote.app.recognition.HandwritingRecognitionManager
import com.inknote.app.tools.LassoTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Editör ekranının tüm çizim, her kaleme özel ayar hafızası, akıllı şekil, kement (Lasso),
 * ses kaydı senkronizasyonu (Audio Sync), görsel ekleme/serbest kırpma, çoklu sayfa yönetimi,
 * katmanlar, el yazısı -> özel font dönüştürme ve PDF dışa aktarma akışını yöneten ViewModel.
 */
class DrawingViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = NoteRepository(appContext)
    private val recognitionManager = HandwritingRecognitionManager()
    private val audioManager = AudioSyncManager(appContext, viewModelScope)
    private val settingsStore = SettingsDataStore(appContext)

    private val _uiState = MutableStateFlow(DrawingUiState())
    val uiState: StateFlow<DrawingUiState> = _uiState.asStateFlow()

    /**
     * Pan & Pinch-to-Zoom dönüşümlerini tüm EditorScreen / FloatingEditorToolbar ağacını
     * yeniden compose etmeden (0 recomposition) doğrudan Canvas çizim fazına ileten izole akış.
     */
    private val _liveTransform = MutableStateFlow(CanvasTransformState())
    val transformFlow: StateFlow<CanvasTransformState> = _liveTransform.asStateFlow()

    private val undoStack = ArrayDeque<CanvasAction>()
    private val redoStack = ArrayDeque<CanvasAction>()
    private val pendingErasedStrokes = mutableListOf<IndexedStroke>()
    private val pendingErasedTextBlocks = mutableListOf<ConvertedTextBlock>()
    private val pendingErasedShapes = mutableListOf<NoteShape>()
    private val pendingErasedStickers = mutableListOf<NoteSticker>()
    private val pendingErasedImages = mutableListOf<NoteImage>()
    private var eraseGestureOriginalIndices: Map<String, Int>? = null
    private val pendingAutoConvertStrokeIds = linkedSetOf<String>()
    /** Hold-to-Shape ile geometrik şekle dönüştürülen veya metin dönüşümünden hariç tutulan vuruş kimlikleri. */
    private val excludedFromAutoConvertStrokeIds = hashSetOf<String>()

    private var autoConvertJob: Job? = null
    private var manualConvertJob: Job? = null
    private var attachedPaneKey: String? = null

    fun attachPaneKey(key: String) {
        attachedPaneKey = key
    }
    private var autoSaveJob: Job? = null
    private var backgroundIndexJob: Job? = null

    private var currentRecognizedIndexText: String = ""
    private var currentScreenDensity: Float = 2.5f
    private var currentCanvasWidthPx: Float = 1080f
    private var currentCanvasHeightPx: Float = 1528f
    private var hasInitializedViewportFit = false
    private var customFontsLoaded = false

    init {
        viewModelScope.launch {
            recognitionManager.modelState.collect { modelState ->
                _uiState.update { it.copy(recognitionModelState = modelState) }
            }
        }
        viewModelScope.launch {
            audioManager.state.collect { audioState ->
                _uiState.update { it.copy(audioState = audioState) }
            }
        }
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { appSettings ->
                latestAppSettings = appSettings
                _uiState.update { state ->
                    val nid = state.noteId
                    val bm = if (nid.isNotBlank()) appSettings.noteBookmarks[nid].orEmpty() else emptySet()
                    val stickies = if (nid.isNotBlank()) appSettings.noteStickyNotes[nid].orEmpty() else emptyList()
                    val tags = if (nid.isNotBlank()) appSettings.noteTags[nid].orEmpty() else emptyList()
                    val outlines = if (nid.isNotBlank()) appSettings.noteOutlines[nid].orEmpty() else emptyList()
                    val overrides = if (nid.isNotBlank()) appSettings.notePageOverrides[nid].orEmpty() else emptyMap()
                    val resolvedAllowFinger = state.notebookId
                        ?.takeIf { it.isNotBlank() }
                        ?.let { appSettings.notebookFingerDrawingOverrides[it] }
                        ?: appSettings.allowFingerDrawing
                    state.copy(
                        allowFingerDrawing = resolvedAllowFinger,
                        stylusButtonShortcut = appSettings.stylusButtonShortcut,
                        stylusPressureEnabled = appSettings.stylusPressureEnabled,
                        stylusPressureCurve = appSettings.stylusPressureCurve,
                        stylusPressureStrength = appSettings.stylusPressureStrength,
                        stylusHoverCursorEnabled = appSettings.stylusHoverCursorEnabled,
                        scribbleToEraseEnabled = appSettings.scribbleToEraseEnabled,
                        gridSnapStrength = appSettings.gridSnapStrength,
                        bookmarkedPages = bm,
                        stickyNotes = stickies,
                        noteTags = tags,
                        noteOutlines = outlines,
                        pageOverrides = overrides,
                        toolbarDockPosition = appSettings.toolbarDockPosition,
                        toolbarCompactMode = appSettings.toolbarCompactMode,
                        toolbarPosXFrac = appSettings.toolbarPosXFrac,
                        toolbarPosYFrac = appSettings.toolbarPosYFrac,
                        hiddenToolbarTools = appSettings.hiddenToolbarTools,
                        pageScrollDirection = appSettings.pageScrollDirection,
                        pageTurnSoundEnabled = appSettings.pageTurnSoundEnabled
                    )
                }
            }
        }
        viewModelScope.launch {
            com.inknote.app.ui.canvas.StylusButtonBus.gestureEvents.collect { gesture ->
                val activePane = com.inknote.app.ui.canvas.StylusButtonBus.activePaneKey
                val isTargetPane = activePane == null || attachedPaneKey == null || activePane == attachedPaneKey
                if (_uiState.value.isNoteLoaded && isTargetPane) {
                    handleStylusGestureEvent(gesture)
                }
            }
        }
        prepareRecognitionModel()
        loadSavedCustomFonts()
    }

    // --- Not Yükleme & 1.5sn Debounce Otomatik Kayıt + Arka Plan El Yazısı İndeksleme ---

    fun loadNote(noteId: String) {
        if (noteId.isBlank() || (_uiState.value.isNoteLoaded && _uiState.value.noteId == noteId)) {
            return
        }

        _uiState.update { it.copy(isNoteLoaded = false) }
        viewModelScope.launch {
            val entity = repository.getNoteById(noteId)
            if (entity == null) {
                val created = repository.createNewNote(null)
                applyLoadedNote(
                    noteId = created.id,
                    notebookId = created.notebookId,
                    title = created.title,
                    pageFormat = PageFormat.INFINITE,
                    pageCount = 1,
                    paperStyle = PaperStyle.BLANK,
                    paperTheme = PaperTheme.WARM_CREAM,
                    paperSpacing = PaperSpacing.MEDIUM,
                    showMarginLine = true,
                    strokes = emptyList(),
                    textBlocks = emptyList(),
                    images = emptyList(),
                    shapes = emptyList(),
                    stickers = emptyList(),
                    audioRecordings = emptyList(),
                    layers = listOf(CanvasLayer.defaultLayer()),
                    backgroundImages = emptyList(),
                    audioFilePath = null,
                    recognizedIndexText = ""
                )
                return@launch
            }

            val strokes = withContext(Dispatchers.Default) { NoteContentSerializer.decodeStrokes(entity.strokesJson) }
            val textBlocks = withContext(Dispatchers.Default) { NoteContentSerializer.decodeTextBlocks(entity.textBlocksJson) }
            val images = withContext(Dispatchers.Default) { NoteContentSerializer.decodeImages(entity.imagesJson) }
            val shapes = withContext(Dispatchers.Default) { NoteContentSerializer.decodeShapes(entity.shapesJson) }
            val stickers = withContext(Dispatchers.Default) { NoteContentSerializer.decodeStickers(entity.stickersJson) }
            val tapes = withContext(Dispatchers.Default) { NoteContentSerializer.decodeTapes(entity.tapesJson) }
            val decodedRecordings = withContext(Dispatchers.Default) {
                NoteContentSerializer.decodeAudioRecordings(entity.audioRecordingsJson)
            }
            val audioRecordings = if (decodedRecordings.isEmpty() && !entity.audioFilePath.isNullOrBlank() && File(entity.audioFilePath).exists()) {
                listOf(
                    AudioRecordingItem(
                        title = "Ses Kaydı 1",
                        filePath = entity.audioFilePath,
                        createdAt = entity.updatedAt,
                        durationMs = 0L
                    )
                )
            } else {
                decodedRecordings
            }
            val layers = withContext(Dispatchers.Default) { NoteContentSerializer.decodeLayers(entity.layersJson) }
            val bgImages = withContext(Dispatchers.Default) { NoteContentSerializer.decodeBackgroundImages(entity.backgroundImagesJson) }
            val pageFormat = runCatching { PageFormat.valueOf(entity.pageFormat) }.getOrDefault(PageFormat.INFINITE)
            val paperStyle = runCatching { PaperStyle.valueOf(entity.paperStyle) }.getOrDefault(PaperStyle.BLANK)
            val paperTheme = runCatching { PaperTheme.valueOf(entity.paperTheme) }.getOrDefault(PaperTheme.WARM_CREAM)
            val paperSpacing = PaperSpacing.entries.minByOrNull { abs(it.spacingDp.value - entity.lineSpacing) }
                ?: PaperSpacing.MEDIUM

            applyLoadedNote(
                noteId = entity.id,
                notebookId = entity.notebookId,
                title = entity.title,
                pageFormat = pageFormat,
                pageCount = entity.pageCount.coerceAtLeast(1),
                paperStyle = paperStyle,
                paperTheme = paperTheme,
                paperSpacing = paperSpacing,
                customLineSpacingDp = entity.lineSpacing.coerceIn(14f, 64f),
                showMarginLine = entity.showMarginLine,
                strokes = strokes,
                textBlocks = textBlocks,
                images = images,
                shapes = shapes,
                stickers = stickers,
                tapes = tapes,
                audioRecordings = audioRecordings,
                layers = layers,
                backgroundImages = bgImages,
                audioFilePath = entity.audioFilePath ?: audioRecordings.firstOrNull()?.filePath,
                recognizedIndexText = entity.recognizedIndexText
            )
        }
    }

    private var latestAppSettings = com.inknote.app.data.preferences.AppSettings()

    private fun applyLoadedNote(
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
        images: List<NoteImage>,
        shapes: List<NoteShape>,
        stickers: List<NoteSticker>,
        tapes: List<com.inknote.app.model.NoteTape> = emptyList(),
        audioRecordings: List<AudioRecordingItem>,
        layers: List<CanvasLayer>,
        backgroundImages: List<PageBackgroundImage>,
        audioFilePath: String?,
        recognizedIndexText: String
    ) {
        undoStack.clear()
        redoStack.clear()
        pendingAutoConvertStrokeIds.clear()
        excludedFromAutoConvertStrokeIds.clear()
        autoConvertJob?.cancel()
        manualConvertJob?.cancel()
        autoSaveJob?.cancel()
        backgroundIndexJob?.cancel()
        hasInitializedViewportFit = false
        currentRecognizedIndexText = recognizedIndexText
        audioManager.setLoadedAudioFile(audioFilePath)

        val normalizedLayers = layers.ifEmpty { listOf(CanvasLayer.defaultLayer()) }
        val defaultActiveLayer = normalizedLayers
            .sortedByDescending { it.orderIndex }
            .firstOrNull { !it.isLocked && it.isVisible }
            ?: normalizedLayers.last()

        val initialTransform = if (pageFormat.isBounded && currentCanvasWidthPx > 0f) {
            hasInitializedViewportFit = true
            CanvasTransformState.fitPageToViewport(
                pageFormat = pageFormat,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity,
                density = currentScreenDensity
            )
        } else {
            CanvasTransformState()
        }

        _liveTransform.value = initialTransform
        _uiState.update { state ->
            val adaptedMap = adaptPenColorsForTheme(state.penSettingsMap, paperTheme.isDark)
            val resolvedAllowFinger = notebookId
                ?.takeIf { it.isNotBlank() }
                ?.let { latestAppSettings.notebookFingerDrawingOverrides[it] }
                ?: latestAppSettings.allowFingerDrawing
            state.copy(
                noteId = noteId,
                notebookId = notebookId,
                noteTitle = title,
                isNoteLoaded = true,
                allowFingerDrawing = resolvedAllowFinger,
                stylusButtonShortcut = latestAppSettings.stylusButtonShortcut,
                gridSnapStrength = latestAppSettings.gridSnapStrength,
                pageFormat = pageFormat,
                pageCount = pageCount,
                strokes = strokes,
                textBlocks = textBlocks,
                images = images,
                shapes = shapes,
                stickers = stickers,
                tapes = tapes,
                audioRecordings = audioRecordings,
                layers = normalizedLayers,
                activeLayerId = defaultActiveLayer.id,
                backgroundImages = backgroundImages,
                transform = initialTransform,
                paperStyle = paperStyle,
                paperTheme = paperTheme,
                paperSpacing = paperSpacing,
                customLineSpacingDp = customLineSpacingDp,
                showMarginLine = showMarginLine,
                bookmarkedPages = latestAppSettings.noteBookmarks[noteId].orEmpty(),
                stickyNotes = latestAppSettings.noteStickyNotes[noteId].orEmpty(),
                noteTags = latestAppSettings.noteTags[noteId].orEmpty(),
                noteOutlines = latestAppSettings.noteOutlines[noteId].orEmpty(),
                pageOverrides = latestAppSettings.notePageOverrides[noteId].orEmpty(),
                penSettingsMap = adaptedMap,
                selectedTextBlockId = null,
                editingTextBlock = null,
                selectedImageId = null,
                selectedShapeId = null,
                selectedStickerId = null,
                lassoSelection = null,
                isRecognizing = false,
                canUndo = false,
                canRedo = false
            )
        }
    }

    private fun adaptPenColorsForTheme(
        map: Map<PenType, PenSettings>,
        isDark: Boolean
    ): Map<PenType, PenSettings> {
        return map.mapValues { (penType, settings) ->
            if (penType == PenType.HIGHLIGHTER || penType == PenType.LASER) return@mapValues settings
            val newColor = when {
                isDark && settings.color == PenColorOption.BLACK.color -> PenColorOption.WHITE.color
                !isDark && settings.color == PenColorOption.WHITE.color -> PenColorOption.BLACK.color
                else -> settings.color
            }
            settings.copy(color = newColor)
        }
    }

    private var lastThumbnailGeneratedAtMs: Long = 0L

    private fun scheduleAutoSave() {
        val state = _uiState.value
        if (!state.isNoteLoaded || state.noteId.isBlank()) return

        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            persistCurrentState(forceThumbnail = false)
            scheduleBackgroundHandwritingIndex()
        }
    }

    fun flushSaveAndNavigateBack(onSaved: () -> Unit) {
        autoSaveJob?.cancel()
        audioManager.stopPlayback()
        if (_uiState.value.audioState.isRecording) {
            stopRecordingAndAppend()
        }
        viewModelScope.launch {
            persistCurrentState(forceThumbnail = true)
            onSaved()
        }
    }

    private suspend fun persistCurrentState(forceThumbnail: Boolean = false) {
        val state = _uiState.value
        if (!state.isNoteLoaded || state.noteId.isBlank()) return

        val nowMs = System.currentTimeMillis()
        val shouldRenderThumb = forceThumbnail || (nowMs - lastThumbnailGeneratedAtMs >= 15_000L)
        if (shouldRenderThumb) {
            lastThumbnailGeneratedAtMs = nowMs
        }

        _uiState.update { it.copy(isSaving = true) }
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
            recognizedIndexText = currentRecognizedIndexText,
            availableFonts = state.availableFonts,
            sourceCanvasWidth = currentCanvasWidthPx,
            sourceCanvasHeight = currentCanvasHeightPx,
            sourceDensity = currentScreenDensity,
            regenerateThumbnail = shouldRenderThumb
        )
        _uiState.update { it.copy(isSaving = false) }
    }

    private fun scheduleBackgroundHandwritingIndex() {
        val state = _uiState.value
        val noteId = state.noteId
        val writingStrokes = state.strokes.filter { it.penType != PenType.HIGHLIGHTER }
        if (noteId.isBlank() || writingStrokes.isEmpty()) return

        backgroundIndexJob?.cancel()
        backgroundIndexJob = viewModelScope.launch(Dispatchers.Default) {
            delay(3_500L)
            recognitionManager.recognizeStrokes(writingStrokes).onSuccess { recognized ->
                if (recognized.isNotBlank() && recognized != currentRecognizedIndexText) {
                    currentRecognizedIndexText = recognized
                    repository.updateRecognizedIndexText(noteId, recognized)
                }
            }
        }
    }

    // --- Her Kaleme Özel Ayar Güncelleme ---

    fun updatePenSettings(penType: PenType, transform: (PenSettings) -> PenSettings) {
        _uiState.update { state ->
            val current = state.penSettingsMap[penType] ?: PenSettings.defaultMap().getValue(penType)
            state.copy(
                penSettingsMap = state.penSettingsMap + (penType to transform(current)),
                selectedPenType = penType,
                activeTool = DrawingTool.PEN
            )
        }
    }

    fun openColorPickerForPen(penType: PenType) {
        _uiState.update {
            it.copy(
                isRecoloringLasso = false,
                isPickingShapeColor = false,
                colorPickerTargetPen = penType,
                showColorPickerDialog = true
            )
        }
    }

    fun openColorPickerForShape() {
        _uiState.update {
            it.copy(
                isRecoloringLasso = false,
                isPickingShapeColor = true,
                colorPickerTargetPen = null,
                showColorPickerDialog = true
            )
        }
    }

    fun openLassoColorPicker() {
        _uiState.update {
            it.copy(
                isRecoloringLasso = true,
                isPickingShapeColor = false,
                colorPickerTargetPen = null,
                showColorPickerDialog = true
            )
        }
    }

    fun dismissColorPicker() {
        _uiState.update {
            it.copy(
                isRecoloringLasso = false,
                isPickingShapeColor = false,
                colorPickerTargetPen = null,
                showColorPickerDialog = false
            )
        }
    }

    fun confirmCustomColor(color: Color) {
        val state = _uiState.value
        val updatedRecents = (listOf(color) + state.recentCustomColors.filterNot { it == color }).take(8)
        if (state.isPickingShapeColor) {
            _uiState.update {
                it.copy(
                    shapeSettings = it.shapeSettings.copy(color = color),
                    recentCustomColors = updatedRecents,
                    isPickingShapeColor = false,
                    showColorPickerDialog = false
                )
            }
        } else if (state.isRecoloringLasso && state.lassoSelection != null) {
            val sel = state.lassoSelection
            _uiState.update { s ->
                s.copy(
                    strokes = s.strokes.map { if (it.id in sel.strokeIds) it.copy(color = color) else it },
                    textBlocks = s.textBlocks.map { if (it.id in sel.textBlockIds) it.copy(color = color) else it },
                    shapes = s.shapes.map { if (it.id in sel.shapeIds) it.copy(color = color) else it },
                    tapes = s.tapes.map { if (it.id in sel.tapeIds) it.copy(color = color) else it },
                    recentCustomColors = updatedRecents,
                    isRecoloringLasso = false,
                    showColorPickerDialog = false
                )
            }
            scheduleAutoSave()
        } else {
            val targetPen = state.colorPickerTargetPen ?: state.selectedPenType
            val current = state.penSettingsMap[targetPen] ?: PenSettings.defaultMap().getValue(targetPen)
            _uiState.update {
                it.copy(
                    penSettingsMap = it.penSettingsMap + (targetPen to current.copy(color = color)),
                    recentCustomColors = updatedRecents,
                    selectedPenType = targetPen,
                    activeTool = DrawingTool.PEN,
                    colorPickerTargetPen = null,
                    showColorPickerDialog = false
                )
            }
        }
    }

    // --- Font & Dönüşüm Ayarları ---

    fun setAutoFontSize(enabled: Boolean) {
        _uiState.update { it.copy(useAutoFontSize = enabled) }
    }

    fun setManualFontSize(sizeSp: Float) {
        _uiState.update { it.copy(useAutoFontSize = false, manualFontSizeSp = sizeSp.coerceIn(14f, 48f)) }
    }

    /**
     * El yazısı metne dönüştürülürken çizgili/kareli kağıt satırlarına yapışma yoğunluğunu
     * (Zayıf / Standart / Güçlü) günceller ve kalıcı olarak kaydeder.
     */
    fun setGridSnapStrength(strength: GridSnapStrength) {
        _uiState.update { it.copy(gridSnapStrength = strength) }
        viewModelScope.launch {
            settingsStore.setGridSnapStrength(strength)
        }
    }

    fun toggleAllowFingerDrawing() {
        val state = _uiState.value
        val nextValue = !state.allowFingerDrawing
        val targetNotebookId = state.notebookId.orEmpty()
        _uiState.update {
            it.copy(
                allowFingerDrawing = nextValue,
                statusMessage = if (nextValue) {
                    "Bu defter için parmakla çizim açıldı"
                } else {
                    "Bu defter için parmakla çizim kapatıldı"
                }
            )
        }
        viewModelScope.launch {
            settingsStore.setNotebookFingerDrawing(targetNotebookId, nextValue)
        }
    }

    // --- Ses Kaydı & Yazı Senkronizasyonu (Audio Sync) ---

    private fun stopRecordingAndAppend() {
        val (savedPath, durationMs) = audioManager.stopRecording()
        if (!savedPath.isNullOrBlank()) {
            _uiState.update { state ->
                val nextIndex = state.audioRecordings.size + 1
                val item = AudioRecordingItem(
                    title = "Ses Kaydı $nextIndex",
                    filePath = savedPath,
                    createdAt = System.currentTimeMillis(),
                    durationMs = durationMs
                )
                state.copy(
                    audioRecordings = listOf(item) + state.audioRecordings,
                    statusMessage = "Ses kaydı kaydedildi."
                )
            }
        }
    }

    fun toggleAudioRecording() {
        val state = _uiState.value
        if (state.audioState.isRecording) {
            stopRecordingAndAppend()
            scheduleAutoSave()
        } else {
            audioManager.startRecording(state.noteId.ifBlank { "note" })
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isAudioListenMode = false,
                            statusMessage = "Ses kaydı başladı — yazılarınız sesle senkronize ediliyor."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = err.localizedMessage ?: "Ses kaydı başlatılamadı.") }
                }
        }
    }

    fun openAudioRecordingsSheet() {
        _uiState.update { it.copy(showAudioRecordingsSheet = true) }
    }

    fun dismissAudioRecordingsSheet() {
        _uiState.update { it.copy(showAudioRecordingsSheet = false) }
    }

    fun togglePlayRecording(recording: AudioRecordingItem) {
        audioManager.togglePlayback(recording.filePath)
    }

    fun seekAudioTo(positionMs: Long) {
        audioManager.seekTo(positionMs)
    }

    fun cycleAudioSpeed() {
        audioManager.cyclePlaybackSpeed()
    }

    fun renameAudioRecording(id: String, newTitle: String) {
        val clean = newTitle.trim().ifBlank { return }
        _uiState.update { state ->
            state.copy(
                audioRecordings = state.audioRecordings.map {
                    if (it.id == id) it.copy(title = clean) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun deleteAudioRecording(id: String) {
        val target = _uiState.value.audioRecordings.firstOrNull { it.id == id } ?: return
        if (_uiState.value.audioState.activeAudioFilePath == target.filePath) {
            audioManager.stopPlayback()
        }
        runCatching { File(target.filePath).delete() }
        _uiState.update { state ->
            val remaining = state.audioRecordings.filterNot { it.id == id }
            state.copy(
                audioRecordings = remaining,
                isAudioListenMode = if (remaining.isEmpty()) false else state.isAudioListenMode
            )
        }
        val nextPath = _uiState.value.audioRecordings.firstOrNull()?.filePath
        audioManager.setLoadedAudioFile(nextPath)
        scheduleAutoSave()
    }

    fun toggleAudioListenMode() {
        val state = _uiState.value
        val audioPath = state.audioState.activeAudioFilePath ?: state.audioRecordings.firstOrNull()?.filePath
        if (audioPath == null) {
            _uiState.update { it.copy(statusMessage = "Önce mikrofon ile ses kaydı alın.") }
            return
        }
        val nextListen = !state.isAudioListenMode
        if (!nextListen && state.audioState.isPlaying) {
            audioManager.stopPlayback()
        } else if (nextListen && !state.audioState.isPlaying) {
            audioManager.playFrom(audioPath, 0L)
        }
        _uiState.update {
            it.copy(
                isAudioListenMode = nextListen,
                selectedImageId = if (nextListen) null else it.selectedImageId,
                selectedStickerId = if (nextListen) null else it.selectedStickerId,
                selectedTextBlockId = if (nextListen) null else it.selectedTextBlockId,
                selectedShapeId = if (nextListen) null else it.selectedShapeId,
                lassoSelection = if (nextListen) null else it.lassoSelection,
                statusMessage = if (nextListen) "Dinleme modu: Herhangi bir yazıya dokunarak o ana atlayın." else null
            )
        }
    }

    fun seekAudioByCanvasTap(worldPos: Offset) {
        val state = _uiState.value
        val hitStroke = state.strokes.lastOrNull { stroke ->
            stroke.audioTimestampMs != null &&
                stroke.audioFilePath != null &&
                StrokeHitTester.intersects(stroke, worldPos.x, worldPos.y, worldPos.x, worldPos.y, 36f / _liveTransform.value.scale)
        }
        if (hitStroke?.audioTimestampMs != null && hitStroke.audioFilePath != null) {
            audioManager.playFrom(hitStroke.audioFilePath, hitStroke.audioTimestampMs)
            return
        }
        val hitBlock = state.textBlocks.lastOrNull { b ->
            b.audioTimestampMs != null &&
                b.audioFilePath != null &&
                worldPos.x in (b.x - 16f)..(b.x + 420f) &&
                worldPos.y in (b.y - 16f)..(b.y + b.fontSize * 3.5f)
        }
        if (hitBlock?.audioTimestampMs != null && hitBlock.audioFilePath != null) {
            audioManager.playFrom(hitBlock.audioFilePath, hitBlock.audioTimestampMs)
        }
    }

    fun seekAudioToBlock(block: ConvertedTextBlock) {
        val ts = block.audioTimestampMs ?: return
        val path = block.audioFilePath ?: _uiState.value.audioState.activeAudioFilePath ?: return
        audioManager.playFrom(path, ts)
    }

    // --- Kement (Lasso) Seçim ve Toplu İşlemler ---

    fun toggleReadingMode() {
        _uiState.update { state ->
            val next = !state.isReadingMode
            state.copy(
                isReadingMode = next,
                lassoSelection = null,
                selectedTextBlockId = null,
                selectedImageId = null,
                selectedShapeId = null,
                selectedStickerId = null,
                statusMessage = if (next) "Okuma modu açık — çizim kilitlendi" else "Düzenleme modu aktif"
            )
        }
    }

    fun updateLassoSettings(transform: (LassoSettings) -> LassoSettings) {
        _uiState.update { state ->
            val next = transform(state.lassoSettings)
            state.copy(
                lassoSettings = next,
                lassoShapeMode = next.mode.toShapeMode(),
                lassoFilter = next.toLassoFilter(),
                activeTool = DrawingTool.LASSO,
                previousTool = DrawingTool.LASSO
            )
        }
    }

    fun setLassoShapeMode(mode: LassoShapeMode) {
        _uiState.update { state ->
            state.copy(
                lassoShapeMode = mode,
                lassoSettings = state.lassoSettings.copy(mode = mode.toLassoMode()),
                activeTool = DrawingTool.LASSO,
                previousTool = DrawingTool.LASSO
            )
        }
    }

    fun updateLassoFilter(transform: (LassoFilter) -> LassoFilter) {
        _uiState.update { state ->
            val next = transform(state.lassoFilter)
            state.copy(
                lassoFilter = next,
                lassoSettings = state.lassoSettings.copy(
                    includeHandwriting = next.includeHandwriting,
                    includeHighlighter = next.includeHighlighter,
                    includeText = next.includeText,
                    includeImages = next.includeImages,
                    includeTapes = next.includeTapes,
                    includeShapes = next.includeShapes,
                    includeStickers = next.includeStickers
                )
            )
        }
    }

    fun selectByLassoPolygon(polygon: List<Offset>) {
        val state = _uiState.value
        val selection = LassoTool.selectItemsInPolygon(
            polygon = polygon,
            strokes = state.strokes,
            textBlocks = state.textBlocks,
            images = state.images,
            shapes = state.shapes,
            stickers = state.stickers,
            tapes = state.tapes,
            layers = state.layers,
            settings = state.lassoSettings,
            filter = state.lassoFilter
        )
        _uiState.update {
            it.copy(
                lassoSelection = selection,
                selectedTextBlockId = if (selection != null) null else it.selectedTextBlockId,
                selectedImageId = if (selection != null) null else it.selectedImageId,
                selectedShapeId = if (selection != null) null else it.selectedShapeId,
                selectedStickerId = if (selection != null) null else it.selectedStickerId,
                statusMessage = if (selection == null) "Seçili alanda öğe bulunamadı." else null
            )
        }
    }

    fun clearLassoSelection() {
        _uiState.update { it.copy(lassoSelection = null, isRecoloringLasso = false) }
    }

    fun moveLassoSelection(deltaWorldX: Float, deltaWorldY: Float) {
        val sel = _uiState.value.lassoSelection ?: return
        val cur = _uiState.value
        // Sınırlı sayfa modunda seçilen grubun kağıt dışına çıkmasını engelle
        val (dx, dy) = if (cur.pageFormat.isBounded) {
            val totalH = cur.pageCount.coerceAtLeast(1) * cur.pageFormat.pageHeight +
                (cur.pageCount.coerceAtLeast(1) - 1) * PageFormat.PAGE_GAP
            val clampedDx = deltaWorldX.coerceIn(-sel.bounds.left, cur.pageFormat.pageWidth - sel.bounds.right)
            val clampedDy = deltaWorldY.coerceIn(-sel.bounds.top, totalH - sel.bounds.bottom)
            clampedDx to clampedDy
        } else deltaWorldX to deltaWorldY

        _uiState.update { state ->
            state.copy(
                strokes = state.strokes.map { s ->
                    if (s.id in sel.strokeIds) {
                        s.copy(points = s.points.map { p -> p.copy(x = p.x + dx, y = p.y + dy) })
                    } else s
                },
                textBlocks = state.textBlocks.map { b ->
                    if (b.id in sel.textBlockIds) b.copy(x = b.x + dx, y = b.y + dy) else b
                },
                images = state.images.map { img ->
                    if (img.id in sel.imageIds) img.copy(centerX = img.centerX + dx, centerY = img.centerY + dy) else img
                },
                shapes = state.shapes.map { sh ->
                    if (sh.id in sel.shapeIds) {
                        sh.copy(startX = sh.startX + dx, startY = sh.startY + dy, endX = sh.endX + dx, endY = sh.endY + dy)
                    } else sh
                },
                stickers = state.stickers.map { st ->
                    if (st.id in sel.stickerIds) st.copy(centerX = st.centerX + dx, centerY = st.centerY + dy) else st
                },
                tapes = state.tapes.map { tp ->
                    if (tp.id in sel.tapeIds) {
                        tp.copy(startX = tp.startX + dx, startY = tp.startY + dy, endX = tp.endX + dx, endY = tp.endY + dy)
                    } else tp
                },
                lassoSelection = sel.copy(bounds = sel.bounds.translate(dx, dy))
            )
        }
        scheduleAutoSave()
    }

    fun resizeLassoSelectionBounds(
        newCenterX: Float,
        newCenterY: Float,
        newWidth: Float,
        newHeight: Float
    ) {
        val sel = _uiState.value.lassoSelection ?: return
        val oldW = sel.bounds.width.coerceAtLeast(20f)
        val oldH = sel.bounds.height.coerceAtLeast(20f)
        val safeW = newWidth.coerceIn(48f, 4000f)
        val safeH = newHeight.coerceIn(48f, 4000f)
        val oldCx = sel.bounds.center.x
        val oldCy = sel.bounds.center.y
        val sx = safeW / oldW
        val sy = safeH / oldH
        val avgS = (sx + sy) * 0.5f

        _uiState.update { state ->
            state.copy(
                strokes = state.strokes.map { s ->
                    if (s.id in sel.strokeIds) {
                        s.copy(
                            points = s.points.map { p ->
                                p.copy(
                                    x = newCenterX + (p.x - oldCx) * sx,
                                    y = newCenterY + (p.y - oldCy) * sy
                                )
                            }
                        )
                    } else s
                },
                textBlocks = state.textBlocks.map { b ->
                    if (b.id in sel.textBlockIds) {
                        b.copy(
                            x = newCenterX + (b.x - oldCx) * sx,
                            y = newCenterY + (b.y - oldCy) * sy,
                            fontSize = (b.fontSize * avgS).coerceIn(12f, 96f),
                            boxWidth = if (b.boxWidth > 0f) (b.boxWidth * sx).coerceIn(80f, 1600f) else 0f
                        )
                    } else b
                },
                images = state.images.map { img ->
                    if (img.id in sel.imageIds) {
                        img.copy(
                            centerX = newCenterX + (img.centerX - oldCx) * sx,
                            centerY = newCenterY + (img.centerY - oldCy) * sy,
                            width = (img.width * sx).coerceIn(60f, 3000f),
                            height = (img.height * sy).coerceIn(60f, 3000f)
                        )
                    } else img
                },
                shapes = state.shapes.map { sh ->
                    if (sh.id in sel.shapeIds) {
                        sh.copy(
                            startX = newCenterX + (sh.startX - oldCx) * sx,
                            startY = newCenterY + (sh.startY - oldCy) * sy,
                            endX = newCenterX + (sh.endX - oldCx) * sx,
                            endY = newCenterY + (sh.endY - oldCy) * sy
                        )
                    } else sh
                },
                stickers = state.stickers.map { st ->
                    if (st.id in sel.stickerIds) {
                        st.copy(
                            centerX = newCenterX + (st.centerX - oldCx) * sx,
                            centerY = newCenterY + (st.centerY - oldCy) * sy,
                            width = (st.width * sx).coerceIn(40f, 1600f),
                            height = (st.height * sy).coerceIn(40f, 1600f)
                        )
                    } else st
                },
                tapes = state.tapes.map { tp ->
                    if (tp.id in sel.tapeIds) {
                        tp.copy(
                            startX = newCenterX + (tp.startX - oldCx) * sx,
                            startY = newCenterY + (tp.startY - oldCy) * sy,
                            endX = newCenterX + (tp.endX - oldCx) * sx,
                            endY = newCenterY + (tp.endY - oldCy) * sy,
                            thicknessPx = (tp.thicknessPx * avgS).coerceIn(22f, 96f)
                        )
                    } else tp
                },
                lassoSelection = sel.copy(
                    bounds = Rect(
                        left = newCenterX - safeW * 0.5f,
                        top = newCenterY - safeH * 0.5f,
                        right = newCenterX + safeW * 0.5f,
                        bottom = newCenterY + safeH * 0.5f
                    )
                )
            )
        }
        scheduleAutoSave()
    }

    fun rotateLassoSelection(newRotationDegrees: Float) {
        val sel = _uiState.value.lassoSelection ?: return
        val deltaDeg = newRotationDegrees - sel.rotationDegrees
        if (abs(deltaDeg) < 0.01f) return
        val rad = Math.toRadians(deltaDeg.toDouble())
        val cosA = kotlin.math.cos(rad).toFloat()
        val sinA = kotlin.math.sin(rad).toFloat()
        val cx = sel.bounds.center.x
        val cy = sel.bounds.center.y

        _uiState.update { state ->
            state.copy(
                strokes = state.strokes.map { s ->
                    if (s.id in sel.strokeIds) {
                        s.copy(
                            points = s.points.map { p ->
                                val dx = p.x - cx
                                val dy = p.y - cy
                                p.copy(
                                    x = cx + dx * cosA - dy * sinA,
                                    y = cy + dx * sinA + dy * cosA
                                )
                            }
                        )
                    } else s
                },
                textBlocks = state.textBlocks.map { b ->
                    if (b.id in sel.textBlockIds) {
                        val dx = b.x - cx
                        val dy = b.y - cy
                        b.copy(
                            x = cx + dx * cosA - dy * sinA,
                            y = cy + dx * sinA + dy * cosA,
                            rotationDegrees = b.rotationDegrees + deltaDeg
                        )
                    } else b
                },
                images = state.images.map { img ->
                    if (img.id in sel.imageIds) {
                        val dx = img.centerX - cx
                        val dy = img.centerY - cy
                        img.copy(
                            centerX = cx + dx * cosA - dy * sinA,
                            centerY = cy + dx * sinA + dy * cosA,
                            rotationDegrees = img.rotationDegrees + deltaDeg
                        )
                    } else img
                },
                shapes = state.shapes.map { sh ->
                    if (sh.id in sel.shapeIds) {
                        val d1x = sh.startX - cx
                        val d1y = sh.startY - cy
                        val d2x = sh.endX - cx
                        val d2y = sh.endY - cy
                        sh.copy(
                            startX = cx + d1x * cosA - d1y * sinA,
                            startY = cy + d1x * sinA + d1y * cosA,
                            endX = cx + d2x * cosA - d2y * sinA,
                            endY = cy + d2x * sinA + d2y * cosA
                        )
                    } else sh
                },
                stickers = state.stickers.map { st ->
                    if (st.id in sel.stickerIds) {
                        val dx = st.centerX - cx
                        val dy = st.centerY - cy
                        st.copy(
                            centerX = cx + dx * cosA - dy * sinA,
                            centerY = cy + dx * sinA + dy * cosA,
                            rotationDegrees = st.rotationDegrees + deltaDeg
                        )
                    } else st
                },
                tapes = state.tapes.map { tp ->
                    if (tp.id in sel.tapeIds) {
                        val d1x = tp.startX - cx
                        val d1y = tp.startY - cy
                        val d2x = tp.endX - cx
                        val d2y = tp.endY - cy
                        tp.copy(
                            startX = cx + d1x * cosA - d1y * sinA,
                            startY = cy + d1x * sinA + d1y * cosA,
                            endX = cx + d2x * cosA - d2y * sinA,
                            endY = cy + d2x * sinA + d2y * cosA
                        )
                    } else tp
                },
                lassoSelection = sel.copy(rotationDegrees = newRotationDegrees)
            )
        }
        scheduleAutoSave()
    }

    fun deleteLassoSelection() {
        val sel = _uiState.value.lassoSelection ?: return
        _uiState.update { state ->
            state.copy(
                strokes = state.strokes.filterNot { it.id in sel.strokeIds },
                textBlocks = state.textBlocks.filterNot { it.id in sel.textBlockIds },
                images = state.images.filterNot { it.id in sel.imageIds },
                shapes = state.shapes.filterNot { it.id in sel.shapeIds },
                stickers = state.stickers.filterNot { it.id in sel.stickerIds },
                tapes = state.tapes.filterNot { it.id in sel.tapeIds },
                selectedTextBlockId = state.selectedTextBlockId?.takeUnless { it in sel.textBlockIds },
                selectedImageId = state.selectedImageId?.takeUnless { it in sel.imageIds },
                selectedShapeId = state.selectedShapeId?.takeUnless { it in sel.shapeIds },
                selectedStickerId = state.selectedStickerId?.takeUnless { it in sel.stickerIds },
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun quickRecolorLasso(color: Color) {
        val sel = _uiState.value.lassoSelection ?: return
        _uiState.update { state ->
            state.copy(
                strokes = state.strokes.map { s -> if (s.id in sel.strokeIds) s.copy(color = color) else s },
                textBlocks = state.textBlocks.map { b -> if (b.id in sel.textBlockIds) b.copy(color = color) else b },
                shapes = state.shapes.map { sh -> if (sh.id in sel.shapeIds) sh.copy(color = color) else sh },
                tapes = state.tapes.map { tp -> if (tp.id in sel.tapeIds) tp.copy(color = color) else tp }
            )
        }
        scheduleAutoSave()
    }

    fun adjustLassoStrokeWidth(deltaPx: Float) {
        val sel = _uiState.value.lassoSelection ?: return
        if (sel.strokeIds.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                strokes = state.strokes.map { s ->
                    if (s.id in sel.strokeIds) {
                        s.copy(strokeWidth = (s.strokeWidth + deltaPx).coerceIn(2f, 56f))
                    } else s
                }
            )
        }
        scheduleAutoSave()
    }

    fun duplicateLassoSelection() {
        val sel = _uiState.value.lassoSelection ?: return
        val offset = 38f
        val newStrokeIds = linkedSetOf<String>()
        val newTextIds = linkedSetOf<String>()
        val newImageIds = linkedSetOf<String>()
        val newShapeIds = linkedSetOf<String>()
        val newStickerIds = linkedSetOf<String>()
        val newTapeIds = linkedSetOf<String>()
        _uiState.update { state ->
            val clonedStrokes = state.strokes.filter { it.id in sel.strokeIds }.map { s ->
                val nid = UUID.randomUUID().toString()
                newStrokeIds.add(nid)
                s.copy(
                    id = nid,
                    points = s.points.map { p -> p.copy(x = p.x + offset, y = p.y + offset) }
                )
            }
            val clonedTexts = state.textBlocks.filter { it.id in sel.textBlockIds }.map { b ->
                val nid = UUID.randomUUID().toString()
                newTextIds.add(nid)
                b.copy(id = nid, x = b.x + offset, y = b.y + offset)
            }
            val clonedImages = state.images.filter { it.id in sel.imageIds }.map { img ->
                val nid = UUID.randomUUID().toString()
                newImageIds.add(nid)
                img.copy(id = nid, centerX = img.centerX + offset, centerY = img.centerY + offset)
            }
            val clonedShapes = state.shapes.filter { it.id in sel.shapeIds }.map { sh ->
                val nid = UUID.randomUUID().toString()
                newShapeIds.add(nid)
                sh.copy(
                    id = nid,
                    startX = sh.startX + offset,
                    startY = sh.startY + offset,
                    endX = sh.endX + offset,
                    endY = sh.endY + offset
                )
            }
            val clonedStickers = state.stickers.filter { it.id in sel.stickerIds }.map { st ->
                val nid = UUID.randomUUID().toString()
                newStickerIds.add(nid)
                st.copy(id = nid, centerX = st.centerX + offset, centerY = st.centerY + offset)
            }
            val clonedTapes = state.tapes.filter { it.id in sel.tapeIds }.map { tp ->
                val nid = UUID.randomUUID().toString()
                newTapeIds.add(nid)
                tp.copy(
                    id = nid,
                    startX = tp.startX + offset,
                    startY = tp.startY + offset,
                    endX = tp.endX + offset,
                    endY = tp.endY + offset
                )
            }
            state.copy(
                strokes = state.strokes + clonedStrokes,
                textBlocks = state.textBlocks + clonedTexts,
                images = state.images + clonedImages,
                shapes = state.shapes + clonedShapes,
                stickers = state.stickers + clonedStickers,
                tapes = state.tapes + clonedTapes,
                lassoSelection = sel.copy(
                    strokeIds = newStrokeIds,
                    textBlockIds = newTextIds,
                    imageIds = newImageIds,
                    shapeIds = newShapeIds,
                    stickerIds = newStickerIds,
                    tapeIds = newTapeIds,
                    bounds = sel.bounds.translate(offset, offset)
                ),
                statusMessage = "Seçim çoğaltıldı."
            )
        }
        scheduleAutoSave()
    }

    fun convertLassoSelectionToText() {
        val sel = _uiState.value.lassoSelection ?: return
        val targetStrokes = _uiState.value.strokes.filter {
            it.id in sel.strokeIds && it.penType != PenType.HIGHLIGHTER
        }
        if (targetStrokes.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Seçili alanda dönüştürülecek el yazısı yok.") }
            return
        }
        _uiState.update { it.copy(lassoSelection = null) }
        manualConvertJob?.cancel()
        manualConvertJob = viewModelScope.launch { convertStrokesToText(targetStrokes) }
    }

    // --- Fotoğraf Ekleme, Taşıma, Boyutlandırma ve Döndürme (SimpleImageManager) ---

    fun insertImageFromUri(uri: Uri) {
        if (!_uiState.value.canDrawOnActiveLayer) {
            _uiState.update { it.copy(statusMessage = "Aktif katman kilitli veya gizli.") }
            return
        }
        viewModelScope.launch {
            val result = SimpleImageManager.savePickedImage(appContext, uri)
            result.onSuccess { saved ->
                val state = _uiState.value
                val liveTf = _liveTransform.value
                val viewportCenterWorld = liveTf.screenToWorld(
                    Offset(currentCanvasWidthPx * 0.5f, currentCanvasHeightPx * 0.5f)
                )
                val targetMaxDim = (minOf(currentCanvasWidthPx, currentCanvasHeightPx) * 0.45f / liveTf.scale)
                    .coerceIn(220f, 540f)
                val aspect = saved.pixelWidth.toFloat() / saved.pixelHeight.coerceAtLeast(1).toFloat()
                val (initW, initH) = if (aspect >= 1f) {
                    targetMaxDim to (targetMaxDim / aspect)
                } else {
                    (targetMaxDim * aspect) to targetMaxDim
                }

                val item = NoteImage(
                    filePath = saved.filePath,
                    centerX = viewportCenterWorld.x,
                    centerY = viewportCenterWorld.y,
                    width = initW.coerceAtLeast(80f),
                    height = initH.coerceAtLeast(80f),
                    rotationDegrees = 0f,
                    layerId = state.activeLayerId
                )
                _uiState.update {
                    it.copy(
                        images = it.images + item,
                        selectedImageId = item.id,
                        selectedTextBlockId = null,
                        lassoSelection = null
                    )
                }
                scheduleAutoSave()
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.localizedMessage ?: "Fotoğraf eklenemedi.") }
            }
        }
    }

    fun selectImage(imageId: String?) {
        _uiState.update {
            it.copy(
                selectedImageId = imageId,
                selectedTextBlockId = if (imageId != null) null else it.selectedTextBlockId,
                selectedShapeId = if (imageId != null) null else it.selectedShapeId,
                selectedStickerId = if (imageId != null) null else it.selectedStickerId,
                lassoSelection = if (imageId != null) null else it.lassoSelection
            )
        }
    }

    fun moveImage(imageId: String, newCenterX: Float, newCenterY: Float) {
        _uiState.update { state ->
            state.copy(
                images = state.images.map {
                    if (it.id == imageId) it.copy(centerX = newCenterX, centerY = newCenterY) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun resizeImage(imageId: String, newWidth: Float, newHeight: Float) {
        _uiState.update { state ->
            state.copy(
                images = state.images.map {
                    if (it.id == imageId) {
                        it.copy(
                            width = newWidth.coerceAtLeast(60f),
                            height = newHeight.coerceAtLeast(60f)
                        )
                    } else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun edgeResizeImage(imageId: String, newCenterX: Float, newCenterY: Float, newWidth: Float, newHeight: Float) {
        _uiState.update { state ->
            state.copy(
                images = state.images.map {
                    if (it.id == imageId) {
                        it.copy(
                            centerX = newCenterX,
                            centerY = newCenterY,
                            width = newWidth.coerceAtLeast(60f),
                            height = newHeight.coerceAtLeast(60f)
                        )
                    } else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun rotateImage(imageId: String, newRotationDegrees: Float) {
        val normalized = ((newRotationDegrees % 360f) + 360f) % 360f
        _uiState.update { state ->
            state.copy(
                images = state.images.map {
                    if (it.id == imageId) it.copy(rotationDegrees = normalized) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun cropSelectedImage(
        leftFrac: Float,
        topFrac: Float,
        rightFrac: Float,
        bottomFrac: Float,
        rotationDegrees: Int = 0
    ) {
        val state = _uiState.value
        val imgId = state.selectedImageId ?: return
        val target = state.images.firstOrNull { it.id == imgId } ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val boundsOpts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(target.filePath, boundsOpts)
                    var sample = 1
                    while ((boundsOpts.outWidth / sample) > 2400 || (boundsOpts.outHeight / sample) > 2400) {
                        sample *= 2
                    }
                    val raw = android.graphics.BitmapFactory.decodeFile(
                        target.filePath,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    ) ?: error("Görsel okunamadı.")

                    val src = if (rotationDegrees % 360 != 0) {
                        val m = android.graphics.Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                        val rot = android.graphics.Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                        if (rot !== raw && !raw.isRecycled) raw.recycle()
                        rot
                    } else raw

                    val l = (src.width * leftFrac.coerceIn(0f, 0.92f)).toInt().coerceIn(0, (src.width - 16).coerceAtLeast(0))
                    val t = (src.height * topFrac.coerceIn(0f, 0.92f)).toInt().coerceIn(0, (src.height - 16).coerceAtLeast(0))
                    val r = (src.width * rightFrac.coerceIn(leftFrac + 0.05f, 1f)).toInt().coerceIn(l + 16, src.width)
                    val b = (src.height * bottomFrac.coerceIn(topFrac + 0.05f, 1f)).toInt().coerceIn(t + 16, src.height)
                    val cw = (r - l).coerceAtLeast(16).coerceAtMost(src.width - l)
                    val ch = (b - t).coerceAtLeast(16).coerceAtMost(src.height - t)
                    val cropped = android.graphics.Bitmap.createBitmap(src, l, t, cw, ch)
                    val dir = File(appContext.filesDir, "note_images").apply { mkdirs() }
                    val outFile = File(dir, "crop_${System.currentTimeMillis()}.png")
                    java.io.FileOutputStream(outFile).use { out ->
                        cropped.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out)
                    }
                    if (!src.isRecycled) src.recycle()
                    if (!cropped.isRecycled) cropped.recycle()
                    Triple(outFile.absolutePath, cw.toFloat(), ch.toFloat())
                }
            }
            result.onSuccess { (newPath, cw, ch) ->
                val aspect = (cw / ch.coerceAtLeast(1f)).coerceIn(0.2f, 5f)
                val newW = (target.width * (rightFrac - leftFrac).coerceIn(0.15f, 1f)).coerceIn(80f, 1400f)
                val newH = (newW / aspect).coerceIn(80f, 1400f)
                _uiState.update { st ->
                    st.copy(
                        images = st.images.map {
                            if (it.id == imgId) it.copy(filePath = newPath, width = newW, height = newH) else it
                        },
                        statusMessage = "Fotoğraf kırpıldı"
                    )
                }
                scheduleAutoSave()
            }.onFailure {
                _uiState.update { it.copy(statusMessage = "Fotoğraf kırpılamadı.") }
            }
        }
    }

    fun toggleLockImage(imageId: String) {
        var nowLocked = false
        _uiState.update { state ->
            state.copy(
                images = state.images.map { img ->
                    if (img.id == imageId) {
                        nowLocked = !img.isLocked
                        img.copy(
                            isLocked = nowLocked,
                            lockedAtTimestampMs = if (nowLocked) System.currentTimeMillis() else 0L
                        )
                    } else img
                },
                selectedImageId = if (nowLocked && state.selectedImageId == imageId) null else state.selectedImageId,
                statusMessage = if (nowLocked) {
                    "Fotoğraf kilitlendi • Artık üzerine doğrudan çizebilirsin"
                } else {
                    "Fotoğraf kilidi açıldı"
                }
            )
        }
        scheduleAutoSave()
    }

    fun deleteImage(imageId: String) {
        val target = _uiState.value.images.firstOrNull { it.id == imageId }
        _uiState.update { state ->
            state.copy(
                images = state.images.filterNot { it.id == imageId },
                selectedImageId = if (state.selectedImageId == imageId) null else state.selectedImageId
            )
        }
        target?.let { SimpleImageManager.deleteFileQuietly(it.filePath) }
        scheduleAutoSave()
    }

    // --- Vektörel Şekil Aracı (NoteShape) ---

    fun updateShapeSettings(transform: (ShapeSettings) -> ShapeSettings) {
        _uiState.update { state ->
            state.copy(
                shapeSettings = transform(state.shapeSettings),
                activeTool = DrawingTool.SHAPE
            )
        }
    }

    fun addShape(shape: NoteShape) {
        if (!_uiState.value.canDrawOnActiveLayer) {
            _uiState.update { it.copy(statusMessage = "Aktif katman kilitli veya gizli.") }
            return
        }
        val stamped = shape.copy(layerId = _uiState.value.activeLayerId)
        excludePendingStrokesOverlappingShape(stamped)
        _uiState.update {
            it.copy(
                shapes = it.shapes + stamped,
                selectedShapeId = stamped.id,
                selectedImageId = null,
                selectedStickerId = null,
                selectedTextBlockId = null
            )
        }
        scheduleAutoSave()
    }

    /**
     * Hold-to-Shape ile bir el çizimi vektörel [NoteShape] nesnesine dönüştürüldüğünde çağrılır.
     * Dönüştürülen kaynak vuruşu bekleyen otomatik metin dönüşümü tamponundan çıkarır ve
     * el yazısı güzelleştirme zamanlayıcısının şekli anlamsız metne çevirmesini engeller.
     */
    fun onHoldToShapeCompleted(shape: NoteShape, sourceStrokeId: String? = null) {
        if (!_uiState.value.canDrawOnActiveLayer) {
            _uiState.update { it.copy(statusMessage = "Aktif katman kilitli veya gizli.") }
            return
        }
        if (!sourceStrokeId.isNullOrBlank()) {
            excludeStrokeFromAutoConvert(sourceStrokeId)
        }
        val stamped = shape.copy(layerId = _uiState.value.activeLayerId)
        excludePendingStrokesOverlappingShape(stamped)
        _uiState.update { state ->
            state.copy(
                strokes = if (!sourceStrokeId.isNullOrBlank()) {
                    state.strokes.filterNot { it.id == sourceStrokeId }
                } else {
                    state.strokes
                },
                shapes = state.shapes + stamped,
                selectedShapeId = stamped.id,
                selectedImageId = null,
                selectedStickerId = null,
                selectedTextBlockId = null
            )
        }
        scheduleAutoSave()
    }

    /**
     * Belirtilen vuruşu (ör. Hold-to-Shape ile şekle dönüştürülmüş vuruş) bekleyen otomatik
     * metin dönüşümünden ve toplu güzelleştirmeden hariç tutar.
     */
    fun excludeStrokeFromAutoConvert(strokeId: String) {
        excludedFromAutoConvertStrokeIds.add(strokeId)
        pendingAutoConvertStrokeIds.remove(strokeId)
        if (pendingAutoConvertStrokeIds.isEmpty()) {
            autoConvertJob?.cancel()
        }
    }

    private fun excludePendingStrokesOverlappingShape(shape: NoteShape) {
        if (pendingAutoConvertStrokeIds.isEmpty()) return
        val sLeft = minOf(shape.startX, shape.endX) - shape.strokeWidth
        val sTop = minOf(shape.startY, shape.endY) - shape.strokeWidth
        val sRight = maxOf(shape.startX, shape.endX) + shape.strokeWidth
        val sBottom = maxOf(shape.startY, shape.endY) + shape.strokeWidth
        val currentStrokes = _uiState.value.strokes
        val overlappingIds = currentStrokes
            .filter { stroke ->
                stroke.id in pendingAutoConvertStrokeIds &&
                    stroke.bounds.left <= sRight &&
                    stroke.bounds.right >= sLeft &&
                    stroke.bounds.top <= sBottom &&
                    stroke.bounds.bottom >= sTop
            }
            .map { it.id }
        for (id in overlappingIds) {
            pendingAutoConvertStrokeIds.remove(id)
            excludedFromAutoConvertStrokeIds.add(id)
        }
        if (pendingAutoConvertStrokeIds.isEmpty()) {
            autoConvertJob?.cancel()
        }
    }

    fun selectShape(shapeId: String?) {
        _uiState.update {
            it.copy(
                selectedShapeId = shapeId,
                selectedImageId = if (shapeId != null) null else it.selectedImageId,
                selectedStickerId = if (shapeId != null) null else it.selectedStickerId,
                selectedTextBlockId = if (shapeId != null) null else it.selectedTextBlockId,
                lassoSelection = if (shapeId != null) null else it.lassoSelection
            )
        }
    }

    fun selectShapeAt(worldPos: Offset): Boolean {
        val state = _uiState.value
        val visibleEditableLayerIds = state.layers
            .filter { it.isVisible && !it.isLocked }
            .mapTo(HashSet()) { it.id }
        val pad = (22f / _liveTransform.value.scale).coerceIn(10f, 36f)
        val hit = state.shapes.lastOrNull { s ->
            s.layerId in visibleEditableLayerIds &&
                worldPos.x in (s.left - pad)..(s.right + pad) &&
                worldPos.y in (s.top - pad)..(s.bottom + pad)
        }
        if (hit != null) {
            selectShape(hit.id)
            return true
        }
        return false
    }

    fun moveShape(shapeId: String, deltaWorldX: Float, deltaWorldY: Float) {
        _uiState.update { state ->
            state.copy(
                shapes = state.shapes.map {
                    if (it.id == shapeId) {
                        it.copy(
                            startX = it.startX + deltaWorldX,
                            startY = it.startY + deltaWorldY,
                            endX = it.endX + deltaWorldX,
                            endY = it.endY + deltaWorldY
                        )
                    } else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun resizeShapeBounds(shapeId: String, newStartX: Float, newStartY: Float, newEndX: Float, newEndY: Float) {
        _uiState.update { state ->
            state.copy(
                shapes = state.shapes.map {
                    if (it.id == shapeId) {
                        it.copy(
                            startX = newStartX,
                            startY = newStartY,
                            endX = newEndX,
                            endY = newEndY
                        )
                    } else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun resizeShapeByCenterAndSize(shapeId: String, centerX: Float, centerY: Float, newWidth: Float, newHeight: Float) {
        val w = newWidth.coerceAtLeast(60f)
        val h = newHeight.coerceAtLeast(60f)
        _uiState.update { state ->
            state.copy(
                shapes = state.shapes.map { s ->
                    if (s.id == shapeId) {
                        val signX = if (s.endX >= s.startX) 1f else -1f
                        val signY = if (s.endY >= s.startY) 1f else -1f
                        s.copy(
                            startX = centerX - signX * w * 0.5f,
                            endX = centerX + signX * w * 0.5f,
                            startY = centerY - signY * h * 0.5f,
                            endY = centerY + signY * h * 0.5f
                        )
                    } else s
                }
            )
        }
        scheduleAutoSave()
    }

    fun rotateShape(shapeId: String, newRotationDegrees: Float) {
        val normalized = ((newRotationDegrees % 360f) + 360f) % 360f
        _uiState.update { state ->
            state.copy(
                shapes = state.shapes.map {
                    if (it.id == shapeId) it.copy(rotationDegrees = normalized) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun deleteShape(shapeId: String) {
        _uiState.update { state ->
            state.copy(
                shapes = state.shapes.filterNot { it.id == shapeId },
                selectedShapeId = if (state.selectedShapeId == shapeId) null else state.selectedShapeId
            )
        }
        scheduleAutoSave()
    }

    // --- Vektörel Çıkartmalar (NoteSticker) ---

    fun openStickerSheet() {
        _uiState.update { it.copy(showStickerSheet = true) }
    }

    fun dismissStickerSheet() {
        _uiState.update { it.copy(showStickerSheet = false) }
    }

    fun addSticker(type: StickerType, color: Color = type.defaultColor) {
        val state = _uiState.value
        if (!state.canDrawOnActiveLayer) {
            _uiState.update { it.copy(statusMessage = "Aktif katman kilitli veya gizli.", showStickerSheet = false) }
            return
        }
        val liveTf = _liveTransform.value
        val centerWorld = liveTf.screenToWorld(
            Offset(currentCanvasWidthPx * 0.5f, currentCanvasHeightPx * 0.5f)
        )
        val scaleFactor = (1f / liveTf.scale).coerceIn(0.4f, 2.0f)
        val baseW = 150f
        val baseH = 150f
        val sticker = NoteSticker(
            type = type,
            centerX = centerWorld.x,
            centerY = centerWorld.y,
            width = (baseW * scaleFactor).coerceIn(72f, 420f),
            height = (baseH * scaleFactor).coerceIn(48f, 320f),
            rotationDegrees = 0f,
            color = color,
            layerId = state.activeLayerId
        )
        undoStack.addLast(CanvasAction.AddSticker(sticker))
        redoStack.clear()
        _uiState.update {
            it.copy(
                stickers = it.stickers + sticker,
                selectedStickerId = sticker.id,
                selectedImageId = null,
                selectedShapeId = null,
                selectedTextBlockId = null,
                showStickerSheet = false,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    fun addCustomSticker(filePath: String) {
        val state = _uiState.value
        if (!state.canDrawOnActiveLayer) {
            _uiState.update { it.copy(statusMessage = "Aktif katman kilitli veya gizli.", showStickerSheet = false) }
            return
        }
        val liveTf = _liveTransform.value
        val centerWorld = liveTf.screenToWorld(
            Offset(currentCanvasWidthPx * 0.5f, currentCanvasHeightPx * 0.5f)
        )
        val scaleFactor = (1f / liveTf.scale).coerceIn(0.4f, 2.0f)
        val size = (180f * scaleFactor).coerceIn(80f, 380f)
        val sticker = NoteSticker(
            type = StickerType.STAR,
            centerX = centerWorld.x,
            centerY = centerWorld.y,
            width = size,
            height = size,
            rotationDegrees = 0f,
            customImagePath = filePath,
            layerId = state.activeLayerId
        )
        undoStack.addLast(CanvasAction.AddSticker(sticker))
        redoStack.clear()
        _uiState.update {
            it.copy(
                stickers = it.stickers + sticker,
                selectedStickerId = sticker.id,
                selectedImageId = null,
                selectedShapeId = null,
                selectedTextBlockId = null,
                showStickerSheet = false,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    fun duplicateSticker(stickerId: String) {
        val state = _uiState.value
        val src = state.stickers.firstOrNull { it.id == stickerId } ?: return
        val copy = src.copy(
            id = java.util.UUID.randomUUID().toString(),
            centerX = src.centerX + 36f,
            centerY = src.centerY + 36f
        )
        undoStack.addLast(CanvasAction.AddSticker(copy))
        redoStack.clear()
        _uiState.update {
            it.copy(
                stickers = it.stickers + copy,
                selectedStickerId = copy.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    fun selectSticker(stickerId: String?) {
        _uiState.update {
            it.copy(
                selectedStickerId = stickerId,
                selectedImageId = if (stickerId != null) null else it.selectedImageId,
                selectedShapeId = if (stickerId != null) null else it.selectedShapeId,
                selectedTextBlockId = if (stickerId != null) null else it.selectedTextBlockId,
                lassoSelection = if (stickerId != null) null else it.lassoSelection
            )
        }
    }

    fun moveSticker(stickerId: String, newCenterX: Float, newCenterY: Float) {
        _uiState.update { state ->
            state.copy(
                stickers = state.stickers.map {
                    if (it.id == stickerId) it.copy(centerX = newCenterX, centerY = newCenterY) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun resizeSticker(stickerId: String, newWidth: Float, newHeight: Float) {
        _uiState.update { state ->
            state.copy(
                stickers = state.stickers.map {
                    if (it.id == stickerId) {
                        it.copy(
                            width = newWidth.coerceAtLeast(60f),
                            height = newHeight.coerceAtLeast(60f)
                        )
                    } else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun edgeResizeSticker(stickerId: String, newCenterX: Float, newCenterY: Float, newWidth: Float, newHeight: Float) {
        _uiState.update { state ->
            state.copy(
                stickers = state.stickers.map {
                    if (it.id == stickerId) {
                        it.copy(
                            centerX = newCenterX,
                            centerY = newCenterY,
                            width = newWidth.coerceAtLeast(60f),
                            height = newHeight.coerceAtLeast(60f)
                        )
                    } else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun rotateSticker(stickerId: String, newRotationDegrees: Float) {
        val normalized = ((newRotationDegrees % 360f) + 360f) % 360f
        _uiState.update { state ->
            state.copy(
                stickers = state.stickers.map {
                    if (it.id == stickerId) it.copy(rotationDegrees = normalized) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun deleteSticker(stickerId: String) {
        val curList = _uiState.value.stickers
        val idx = curList.indexOfFirst { it.id == stickerId }
        if (idx < 0) return
        val removed = curList[idx]
        undoStack.addLast(CanvasAction.DeleteSticker(index = idx, sticker = removed))
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                stickers = state.stickers.filterNot { it.id == stickerId },
                selectedStickerId = if (state.selectedStickerId == stickerId) null else state.selectedStickerId,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                statusMessage = "Çıkartma silindi (Geri Al ile döndürebilirsin)"
            )
        }
        scheduleAutoSave()
    }

    // --- Gelişmiş Silgi Ayarları (M9: Akıllı Silgi) ---

    private fun resolvePreviousTool(
        currentTool: DrawingTool,
        currentPrevious: DrawingTool,
        nextTool: DrawingTool
    ): DrawingTool = when {
        nextTool != DrawingTool.ERASER -> nextTool
        currentTool != DrawingTool.ERASER -> currentTool
        else -> currentPrevious
    }

    fun updateEraserSettings(transform: (EraserSettings) -> EraserSettings) {
        _uiState.update { state ->
            val next = transform(state.eraserSettings)
            state.copy(
                eraserSettings = next,
                eraserHighlighterOnly = next.highlighterOnly,
                eraserAutoDeselect = next.autoDeselect,
                activeTool = DrawingTool.ERASER,
                previousTool = resolvePreviousTool(state.activeTool, state.previousTool, DrawingTool.ERASER)
            )
        }
    }

    fun setEraserMode(mode: EraserMode) {
        _uiState.update { state ->
            state.copy(
                eraserSettings = state.eraserSettings.copy(mode = mode),
                activeTool = DrawingTool.ERASER,
                previousTool = resolvePreviousTool(state.activeTool, state.previousTool, DrawingTool.ERASER)
            )
        }
    }

    fun setEraserHighlighterOnly(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                eraserSettings = state.eraserSettings.copy(highlighterOnly = enabled),
                eraserHighlighterOnly = enabled
            )
        }
    }

    fun setEraserAutoDeselect(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                eraserSettings = state.eraserSettings.copy(autoDeselect = enabled),
                eraserAutoDeselect = enabled
            )
        }
    }

    // --- Çoklu Sayfa Yönetimi ---

    fun openPageThumbnailsSheet() { _uiState.update { it.copy(showPageThumbnailsSheet = true) } }
    fun dismissPageThumbnailsSheet() { _uiState.update { it.copy(showPageThumbnailsSheet = false) } }

    fun jumpToPage(pageIndex: Int) {
        val state = _uiState.value
        if (!state.pageFormat.isBounded) return
        val pageTop = pageIndex * (state.pageFormat.pageHeight + PageFormat.PAGE_GAP)
        val topInset = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity
        val curTf = _liveTransform.value
        val nextTf = curTf
            .copy(offsetY = topInset - pageTop * curTf.scale)
            .clampToDocumentBounds(
                pageFormat = state.pageFormat,
                pageCount = state.pageCount,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = topInset,
                density = currentScreenDensity
            )
        _liveTransform.value = nextTf
        _uiState.update {
            it.copy(
                transform = nextTf,
                showPageThumbnailsSheet = false
            )
        }
    }

    fun duplicatePage(pageIndex: Int) {
        val state = _uiState.value
        if (!state.pageFormat.isBounded) return
        val stride = state.pageFormat.pageHeight + PageFormat.PAGE_GAP
        val srcTop = pageIndex * stride
        val srcBottom = srcTop + state.pageFormat.pageHeight
        val insertIndex = pageIndex + 1

        val shiftedStrokes = state.strokes.map { s ->
            if (s.bounds.center.y >= insertIndex * stride) shiftStrokeY(s, stride) else s
        }
        val shiftedTexts = state.textBlocks.map { b ->
            if (b.y >= insertIndex * stride) b.copy(y = b.y + stride) else b
        }
        val shiftedImages = state.images.map { img ->
            if (img.centerY >= insertIndex * stride) img.copy(centerY = img.centerY + stride) else img
        }
        val shiftedShapes = state.shapes.map { sh ->
            if (sh.centerY >= insertIndex * stride) sh.copy(startY = sh.startY + stride, endY = sh.endY + stride) else sh
        }
        val shiftedStickers = state.stickers.map { st ->
            if (st.centerY >= insertIndex * stride) st.copy(centerY = st.centerY + stride) else st
        }
        val shiftedTapes = state.tapes.map { tp ->
            val tpCy = (tp.startY + tp.endY) * 0.5f
            if (tpCy >= insertIndex * stride) tp.copy(startY = tp.startY + stride, endY = tp.endY + stride) else tp
        }
        val clonedStrokes = state.strokes
            .filter { it.bounds.center.y in srcTop..srcBottom }
            .map { shiftStrokeY(it.copy(id = UUID.randomUUID().toString()), stride) }
        val clonedTexts = state.textBlocks
            .filter { it.y in srcTop..srcBottom }
            .map { it.copy(id = UUID.randomUUID().toString(), y = it.y + stride) }
        val clonedImages = state.images
            .filter { it.centerY in srcTop..srcBottom }
            .map { it.copy(id = UUID.randomUUID().toString(), centerY = it.centerY + stride) }
        val clonedShapes = state.shapes
            .filter { it.centerY in srcTop..srcBottom }
            .map { it.copy(id = UUID.randomUUID().toString(), startY = it.startY + stride, endY = it.endY + stride) }
        val clonedStickers = state.stickers
            .filter { it.centerY in srcTop..srcBottom }
            .map { it.copy(id = UUID.randomUUID().toString(), centerY = it.centerY + stride) }
        val clonedTapes = state.tapes
            .filter { ((it.startY + it.endY) * 0.5f) in srcTop..srcBottom }
            .map { it.copy(id = UUID.randomUUID().toString(), startY = it.startY + stride, endY = it.endY + stride) }
        val updatedBgImages = state.backgroundImages.flatMap { bg ->
            when {
                bg.pageIndex < pageIndex -> listOf(bg)
                bg.pageIndex == pageIndex -> listOf(bg, bg.copy(pageIndex = insertIndex))
                else -> listOf(bg.copy(pageIndex = bg.pageIndex + 1))
            }
        }

        _uiState.update {
            it.copy(
                pageCount = it.pageCount + 1,
                strokes = shiftedStrokes + clonedStrokes,
                textBlocks = shiftedTexts + clonedTexts,
                images = shiftedImages + clonedImages,
                shapes = shiftedShapes + clonedShapes,
                stickers = shiftedStickers + clonedStickers,
                tapes = shiftedTapes + clonedTapes,
                backgroundImages = updatedBgImages,
                selectedImageId = null,
                selectedStickerId = null,
                selectedTextBlockId = null,
                selectedShapeId = null,
                lassoSelection = null,
                statusMessage = "Sayfa ${pageIndex + 1} kopyalandı."
            )
        }
        scheduleAutoSave()
    }

    fun deletePage(pageIndex: Int) {
        val state = _uiState.value
        if (!state.pageFormat.isBounded || state.pageCount <= 1) return
        val stride = state.pageFormat.pageHeight + PageFormat.PAGE_GAP
        val delTop = pageIndex * stride
        val delBottom = delTop + state.pageFormat.pageHeight

        _uiState.update {
            it.copy(
                pageCount = (it.pageCount - 1).coerceAtLeast(1),
                strokes = state.strokes.mapNotNull { s ->
                    val cy = s.bounds.center.y
                    when {
                        cy in delTop..delBottom -> null
                        cy > delBottom -> shiftStrokeY(s, -stride)
                        else -> s
                    }
                },
                textBlocks = state.textBlocks.mapNotNull { b ->
                    when {
                        b.y in delTop..delBottom -> null
                        b.y > delBottom -> b.copy(y = b.y - stride)
                        else -> b
                    }
                },
                images = state.images.mapNotNull { img ->
                    when {
                        img.centerY in delTop..delBottom -> null
                        img.centerY > delBottom -> img.copy(centerY = img.centerY - stride)
                        else -> img
                    }
                },
                shapes = state.shapes.mapNotNull { sh ->
                    when {
                        sh.centerY in delTop..delBottom -> null
                        sh.centerY > delBottom -> sh.copy(startY = sh.startY - stride, endY = sh.endY - stride)
                        else -> sh
                    }
                },
                stickers = state.stickers.mapNotNull { st ->
                    when {
                        st.centerY in delTop..delBottom -> null
                        st.centerY > delBottom -> st.copy(centerY = st.centerY - stride)
                        else -> st
                    }
                },
                tapes = state.tapes.mapNotNull { tp ->
                    val tpCy = (tp.startY + tp.endY) * 0.5f
                    when {
                        tpCy in delTop..delBottom -> null
                        tpCy > delBottom -> tp.copy(startY = tp.startY - stride, endY = tp.endY - stride)
                        else -> tp
                    }
                },
                backgroundImages = state.backgroundImages.mapNotNull { bg ->
                    when {
                        bg.pageIndex == pageIndex -> null
                        bg.pageIndex > pageIndex -> bg.copy(pageIndex = bg.pageIndex - 1)
                        else -> bg
                    }
                },
                selectedImageId = null,
                selectedStickerId = null,
                selectedTextBlockId = null,
                selectedShapeId = null,
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun swapPages(indexA: Int, indexB: Int) {
        val state = _uiState.value
        if (!state.pageFormat.isBounded || indexA == indexB) return
        if (indexA !in 0 until state.pageCount || indexB !in 0 until state.pageCount) return
        val stride = state.pageFormat.pageHeight + PageFormat.PAGE_GAP
        val deltaAB = (indexB - indexA) * stride

        fun mapY(y: Float): Float {
            val page = (y / stride).toInt().coerceIn(0, state.pageCount - 1)
            return when (page) {
                indexA -> y + deltaAB
                indexB -> y - deltaAB
                else -> y
            }
        }

        fun deltaForY(y: Float): Float {
            val page = (y / stride).toInt().coerceIn(0, state.pageCount - 1)
            return when (page) {
                indexA -> deltaAB
                indexB -> -deltaAB
                else -> 0f
            }
        }

        _uiState.update { s ->
            s.copy(
                strokes = s.strokes.map { st ->
                    val d = deltaForY(st.bounds.center.y)
                    if (d != 0f) shiftStrokeY(st, d) else st
                },
                textBlocks = s.textBlocks.map { it.copy(y = mapY(it.y)) },
                images = s.images.map { it.copy(centerY = mapY(it.centerY)) },
                shapes = s.shapes.map { sh ->
                    val d = deltaForY(sh.centerY)
                    if (d != 0f) sh.copy(startY = sh.startY + d, endY = sh.endY + d) else sh
                },
                stickers = s.stickers.map { it.copy(centerY = mapY(it.centerY)) },
                tapes = s.tapes.map { tp ->
                    val d = deltaForY((tp.startY + tp.endY) * 0.5f)
                    if (d != 0f) tp.copy(startY = tp.startY + d, endY = tp.endY + d) else tp
                },
                backgroundImages = s.backgroundImages.map { bg ->
                    when (bg.pageIndex) {
                        indexA -> bg.copy(pageIndex = indexB)
                        indexB -> bg.copy(pageIndex = indexA)
                        else -> bg
                    }
                },
                selectedImageId = null,
                selectedStickerId = null,
                selectedTextBlockId = null,
                selectedShapeId = null,
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    private fun shiftStrokeY(stroke: DrawingStroke, deltaY: Float): DrawingStroke =
        stroke.copy(points = stroke.points.map { it.copy(y = it.y + deltaY) })

    private fun handleStylusGestureEvent(gesture: com.inknote.app.ui.canvas.StylusGestureEvent) {
        val actions = latestAppSettings.stylusSlotActions
        fun pickAction(vararg slots: com.inknote.app.data.preferences.StylusFunctionSlot): com.inknote.app.data.preferences.StylusAction {
            for (slot in slots) {
                val a = actions[slot.name] ?: slot.defaultAction
                if (a != com.inknote.app.data.preferences.StylusAction.NONE) return a
            }
            return com.inknote.app.data.preferences.StylusAction.NONE
        }

        val resolvedAction = when (gesture) {
            com.inknote.app.ui.canvas.StylusGestureEvent.PRIMARY_CLICK -> pickAction(
                com.inknote.app.data.preferences.StylusFunctionSlot.REDMI_PRIMARY,
                com.inknote.app.data.preferences.StylusFunctionSlot.XIAOMI_FOCUS_PRIMARY,
                com.inknote.app.data.preferences.StylusFunctionSlot.SPEN_SINGLE
            )
            com.inknote.app.ui.canvas.StylusGestureEvent.SECONDARY_CLICK -> pickAction(
                com.inknote.app.data.preferences.StylusFunctionSlot.REDMI_SECONDARY,
                com.inknote.app.data.preferences.StylusFunctionSlot.XIAOMI_FOCUS_SECONDARY
            )
            com.inknote.app.ui.canvas.StylusGestureEvent.LONG_PRESS -> pickAction(
                com.inknote.app.data.preferences.StylusFunctionSlot.SPEN_LONG_PRESS
            )
            com.inknote.app.ui.canvas.StylusGestureEvent.DOUBLE_TAP -> pickAction(
                com.inknote.app.data.preferences.StylusFunctionSlot.DOUBLE_TAP
            )
            com.inknote.app.ui.canvas.StylusGestureEvent.SLIDE_UP,
            com.inknote.app.ui.canvas.StylusGestureEvent.SLIDE_DOWN -> pickAction(
                com.inknote.app.data.preferences.StylusFunctionSlot.XIAOMI_FOCUS_SLIDE
            )
        }

        when (resolvedAction) {
            com.inknote.app.data.preferences.StylusAction.NONE -> Unit
            com.inknote.app.data.preferences.StylusAction.TOGGLE_ERASER -> {
                _uiState.update { state ->
                    val returnTool = state.previousTool.takeIf { it != DrawingTool.ERASER } ?: DrawingTool.PEN
                    val nextTool = if (state.activeTool == DrawingTool.ERASER) returnTool else DrawingTool.ERASER
                    state.copy(
                        activeTool = nextTool,
                        previousTool = resolvePreviousTool(state.activeTool, state.previousTool, nextTool),
                        isAudioListenMode = false,
                        lassoSelection = null,
                        selectedImageId = null,
                        selectedStickerId = null,
                        selectedTextBlockId = null,
                        selectedShapeId = null,
                        statusMessage = if (nextTool == DrawingTool.ERASER) "Kalem: Silgi aktif" else "Kalem: ${state.selectedPenType.label} aktif"
                    )
                }
            }
            com.inknote.app.data.preferences.StylusAction.UNDO -> {
                undo()
                _uiState.update { it.copy(statusMessage = "Kalem kısayolu: Geri alındı") }
            }
            com.inknote.app.data.preferences.StylusAction.REDO -> {
                redo()
                _uiState.update { it.copy(statusMessage = "Kalem kısayolu: Yinelendi") }
            }
            com.inknote.app.data.preferences.StylusAction.LASSO -> {
                _uiState.update { state ->
                    val nextTool = if (state.activeTool == DrawingTool.LASSO) DrawingTool.PEN else DrawingTool.LASSO
                    state.copy(
                        activeTool = nextTool,
                        isAudioListenMode = false,
                        lassoSelection = null,
                        selectedImageId = null,
                        selectedStickerId = null,
                        selectedTextBlockId = null,
                        selectedShapeId = null,
                        statusMessage = if (nextTool == DrawingTool.LASSO) "Kalem: Kement seçim aktif" else "Kalem: ${state.selectedPenType.label} aktif"
                    )
                }
            }
            com.inknote.app.data.preferences.StylusAction.HIGHLIGHTER -> {
                selectPenType(PenType.HIGHLIGHTER)
                _uiState.update { it.copy(statusMessage = "Kalem: Fosforlu Kalem aktif") }
            }
            com.inknote.app.data.preferences.StylusAction.LASER -> {
                selectPenType(PenType.LASER)
                _uiState.update { it.copy(statusMessage = "Kalem: Lazer İşaretçi aktif") }
            }
            com.inknote.app.data.preferences.StylusAction.NEXT_COLOR -> {
                val palette = listOf(
                    Color(0xFF0F172A), Color(0xFF1D4ED8), Color(0xFFDC2626),
                    Color(0xFF16A34A), Color(0xFF7C3AED), Color(0xFFEA580C)
                )
                _uiState.update { state ->
                    val curr = state.activePenSettings.color
                    val idx = palette.indexOfFirst { it == curr }
                    val nextColor = palette[(idx + 1) % palette.size]
                    val updatedMap = state.penSettingsMap.toMutableMap()
                    updatedMap[state.selectedPenType] = state.activePenSettings.copy(color = nextColor)
                    state.copy(
                        penSettingsMap = updatedMap,
                        statusMessage = "Kalem: Sonraki renk seçildi"
                    )
                }
            }
        }
    }

    fun toggleEraserShortcut() {
        when (_uiState.value.stylusButtonShortcut) {
            com.inknote.app.data.preferences.StylusButtonShortcut.ERASER -> {
                _uiState.update { state ->
                    val returnTool = state.previousTool.takeIf { it != DrawingTool.ERASER } ?: DrawingTool.PEN
                    val nextTool = if (state.activeTool == DrawingTool.ERASER) returnTool else DrawingTool.ERASER
                    state.copy(
                        activeTool = nextTool,
                        previousTool = resolvePreviousTool(state.activeTool, state.previousTool, nextTool),
                        isAudioListenMode = false,
                        lassoSelection = null,
                        selectedImageId = null,
                        selectedStickerId = null,
                        selectedTextBlockId = null,
                        selectedShapeId = null,
                        statusMessage = if (nextTool == DrawingTool.ERASER) "Silgi aktif" else "${state.selectedPenType.label} aktif"
                    )
                }
            }
            com.inknote.app.data.preferences.StylusButtonShortcut.UNDO -> {
                undo()
                _uiState.update { it.copy(statusMessage = "Kalem kısayolu: Geri alındı") }
            }
            com.inknote.app.data.preferences.StylusButtonShortcut.LASSO -> {
                _uiState.update { state ->
                    val nextTool = if (state.activeTool == DrawingTool.LASSO) DrawingTool.PEN else DrawingTool.LASSO
                    state.copy(
                        activeTool = nextTool,
                        isAudioListenMode = false,
                        lassoSelection = null,
                        selectedImageId = null,
                        selectedStickerId = null,
                        selectedTextBlockId = null,
                        selectedShapeId = null,
                        statusMessage = if (nextTool == DrawingTool.LASSO) "Kement seçim aktif" else "${state.selectedPenType.label} aktif"
                    )
                }
            }
        }
    }

    // --- Yakınlaştırma & Sayfa Formatı (Samsung Notes Sınır & Ortalama Kilidi) ---

    fun toggleFreePaperMove() {
        val state = _uiState.value
        val next = !state.freePaperMove
        val curTf = _liveTransform.value
        val adjustedTransform = if (!next && state.pageFormat.isBounded) {
            curTf.clampToDocumentBounds(
                pageFormat = state.pageFormat,
                pageCount = state.pageCount,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity,
                density = currentScreenDensity,
                freePaperMove = false
            )
        } else curTf
        _liveTransform.value = adjustedTransform
        _uiState.update { s ->
            s.copy(
                freePaperMove = next,
                transform = adjustedTransform,
                statusMessage = if (next) "Kağıdı Serbestçe Taşı açıldı" else "Kağıt hizalama kilidi açıldı"
            )
        }
    }

    fun onTransformGesture(centroid: Offset, panChange: Offset, zoomChange: Float) {
        val state = _uiState.value
        val effectiveZoom = if (state.isZoomLocked) 1f else zoomChange
        _liveTransform.value = _liveTransform.value.applyGesture(
            centroid = centroid,
            panChange = panChange,
            zoomChange = effectiveZoom,
            pageFormat = state.pageFormat,
            pageCount = state.pageCount,
            viewportWidth = currentCanvasWidthPx,
            viewportHeight = currentCanvasHeightPx,
            topInsetPx = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity,
            density = currentScreenDensity,
            freePaperMove = state.freePaperMove
        )
    }

    fun toggleZoomLock() {
        _uiState.update { state ->
            val next = !state.isZoomLocked
            state.copy(
                isZoomLocked = next,
                statusMessage = if (next) "Yakınlaştırma kilitlendi (kaydırma açık)" else "Yakınlaştırma kilidi açıldı"
            )
        }
    }

    fun setZoomPercent(percent: Int) {
        val state = _uiState.value
        val targetScale = (percent / 100f).coerceIn(CanvasTransformState.MIN_SCALE, CanvasTransformState.MAX_SCALE)
        val cur = _liveTransform.value
        val center = Offset(currentCanvasWidthPx * 0.5f, currentCanvasHeightPx * 0.5f)
        val zoomRatio = targetScale / cur.scale.coerceAtLeast(0.05f)
        val nextTf = cur.applyGesture(
            centroid = center,
            panChange = Offset.Zero,
            zoomChange = zoomRatio,
            pageFormat = state.pageFormat,
            pageCount = state.pageCount,
            viewportWidth = currentCanvasWidthPx,
            viewportHeight = currentCanvasHeightPx,
            topInsetPx = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity,
            density = currentScreenDensity,
            freePaperMove = state.freePaperMove
        )
        _liveTransform.value = nextTf
        _uiState.update { it.copy(transform = nextTf) }
    }

    fun fitWholePage() {
        val state = _uiState.value
        val topInset = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity
        val fitState = if (state.pageFormat.isBounded && currentCanvasWidthPx > 0f && currentCanvasHeightPx > 0f) {
            val fitScale = CanvasTransformState.computeFitScale(
                pageFormat = state.pageFormat,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = topInset,
                density = currentScreenDensity
            )
            val centeredX = (currentCanvasWidthPx - state.pageFormat.pageWidth * fitScale) * 0.5f
            CanvasTransformState(scale = fitScale, offsetX = centeredX, offsetY = topInset)
        } else CanvasTransformState()
        _liveTransform.value = fitState
        _uiState.update { it.copy(transform = fitState) }
    }

    fun resetZoom() {
        val state = _uiState.value
        val resetState = if (state.pageFormat.isBounded) {
            CanvasTransformState.fitPageToViewport(
                pageFormat = state.pageFormat,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity,
                density = currentScreenDensity
            )
        } else CanvasTransformState()
        _liveTransform.value = resetState
        _uiState.update { s -> s.copy(transform = resetState) }
    }

    fun selectPageFormat(format: PageFormat) {
        val newTransform = if (format.isBounded) {
            CanvasTransformState.fitPageToViewport(
                pageFormat = format,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity,
                density = currentScreenDensity
            )
        } else CanvasTransformState()
        _liveTransform.value = newTransform
        _uiState.update { state ->
            state.copy(pageFormat = format, transform = newTransform)
        }
        scheduleAutoSave()
    }

    fun addPage() {
        _uiState.update { state ->
            if (!state.pageFormat.isBounded) return@update state
            state.copy(pageCount = state.pageCount + 1, statusMessage = "Sayfa ${state.pageCount + 1} eklendi.")
        }
        scheduleAutoSave()
    }

    fun addPageWithTemplate(style: PaperStyle, theme: PaperTheme) {
        val state = _uiState.value
        if (!state.pageFormat.isBounded) return
        val newIdx = state.pageCount
        val overrideObj = com.inknote.app.data.preferences.PageTemplateOverride(style.name, theme.name)
        val noteId = state.noteId
        _uiState.update { st ->
            st.copy(
                pageCount = st.pageCount + 1,
                pageOverrides = st.pageOverrides + (newIdx to overrideObj),
                statusMessage = "Sayfa ${newIdx + 1} (${style.label} • ${theme.label}) eklendi."
            )
        }
        if (noteId.isNotBlank()) {
            viewModelScope.launch {
                settingsStore.setNotePageOverride(noteId, newIdx, style, theme)
            }
        }
        jumpToPage(newIdx)
        scheduleAutoSave()
    }

    // --- Katman Sistemi (Layers) ---

    fun openLayersSheet() { _uiState.update { it.copy(showLayersSheet = true) } }
    fun dismissLayersSheet() { _uiState.update { it.copy(showLayersSheet = false) } }

    fun addLayer() {
        _uiState.update { state ->
            val nextOrder = (state.layers.maxOfOrNull { it.orderIndex } ?: 0) + 1
            val userLayerCount = state.layers.count { !it.isDocumentBackground } + 1
            val newLayer = CanvasLayer(name = "Katman $userLayerCount", orderIndex = nextOrder)
            state.copy(layers = state.layers + newLayer, activeLayerId = newLayer.id)
        }
        scheduleAutoSave()
    }

    fun selectActiveLayer(layerId: String) { _uiState.update { it.copy(activeLayerId = layerId) } }

    fun toggleLayerVisibility(layerId: String) {
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map { if (it.id == layerId) it.copy(isVisible = !it.isVisible) else it },
                selectedImageId = null,
                selectedStickerId = null,
                selectedTextBlockId = null,
                selectedShapeId = null,
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun toggleLayerLock(layerId: String) {
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map { if (it.id == layerId) it.copy(isLocked = !it.isLocked) else it },
                selectedImageId = null,
                selectedStickerId = null,
                selectedTextBlockId = null,
                selectedShapeId = null,
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun updateLayerOpacity(layerId: String, opacity: Float) {
        val clamped = opacity.coerceIn(0.1f, 1.0f)
        _uiState.update { state ->
            state.copy(layers = state.layers.map { if (it.id == layerId) it.copy(opacity = clamped) else it })
        }
        scheduleAutoSave()
    }

    fun moveLayerUp(layerId: String) { reorderLayer(layerId, moveUp = true) }
    fun moveLayerDown(layerId: String) { reorderLayer(layerId, moveUp = false) }

    private fun reorderLayer(layerId: String, moveUp: Boolean) {
        _uiState.update { state ->
            val sorted = state.layers.sortedBy { it.orderIndex }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == layerId }
            if (idx < 0) return@update state
            val targetIdx = if (moveUp) idx + 1 else idx - 1
            if (targetIdx !in sorted.indices) return@update state
            val temp = sorted[idx]
            sorted[idx] = sorted[targetIdx]
            sorted[targetIdx] = temp
            state.copy(layers = sorted.mapIndexed { i, layer -> layer.copy(orderIndex = i) })
        }
        scheduleAutoSave()
    }

    fun deleteLayer(layerId: String) {
        _uiState.update { state ->
            val target = state.layers.firstOrNull { it.id == layerId } ?: return@update state
            if (target.isLocked) return@update state
            val nonBgLayers = state.layers.filter { !it.isDocumentBackground }
            if (!target.isDocumentBackground && nonBgLayers.size <= 1) return@update state

            val remainingLayers = state.layers.filterNot { it.id == layerId }
            val nextActiveId = if (state.activeLayerId == layerId) {
                remainingLayers.sortedByDescending { it.orderIndex }
                    .firstOrNull { !it.isLocked }?.id ?: remainingLayers.last().id
            } else state.activeLayerId

            state.copy(
                layers = remainingLayers,
                activeLayerId = nextActiveId,
                strokes = state.strokes.filterNot { it.layerId == layerId },
                textBlocks = state.textBlocks.filterNot { it.layerId == layerId },
                images = state.images.filterNot { it.layerId == layerId },
                shapes = state.shapes.filterNot { it.layerId == layerId },
                stickers = state.stickers.filterNot { it.layerId == layerId }
            )
        }
        scheduleAutoSave()
    }

    // --- Not Başlığı & PDF ---

    fun openRenameNoteDialog() { _uiState.update { it.copy(showRenameNoteDialog = true) } }
    fun dismissRenameNoteDialog() { _uiState.update { it.copy(showRenameNoteDialog = false) } }

    fun updateNoteTitle(newTitle: String) {
        val clean = newTitle.trim().ifBlank { "Adsız Not" }
        _uiState.update { it.copy(noteTitle = clean, showRenameNoteDialog = false) }
        scheduleAutoSave()
    }

    fun togglePageBookmark(pageIndex: Int) {
        val noteId = _uiState.value.noteId
        if (noteId.isBlank()) return
        viewModelScope.launch {
            settingsStore.togglePageBookmark(noteId, pageIndex)
        }
    }

    fun jumpToWorldPoint(worldX: Float, worldY: Float) {
        val topInset = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity
        val state = _uiState.value
        val curTf = _liveTransform.value
        val targetOffsetX = currentCanvasWidthPx * 0.5f - worldX * curTf.scale
        val targetOffsetY = currentCanvasHeightPx * 0.38f - worldY * curTf.scale
        val nextTf = curTf
            .copy(offsetX = targetOffsetX, offsetY = targetOffsetY)
            .clampToDocumentBounds(
                pageFormat = state.pageFormat,
                pageCount = state.pageCount,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = topInset,
                density = currentScreenDensity
            )
        _liveTransform.value = nextTf
        _uiState.update { s -> s.copy(transform = nextTf) }
    }

    // --- Yapışkan Notlar (Sticky Notes) & Etiketler (#Tags) ---

    fun addStickyNote(): NoteStickyNote? {
        val state = _uiState.value
        val noteId = state.noteId
        if (noteId.isBlank()) return null
        val centerWorld = _liveTransform.value.screenToWorld(
            Offset(currentCanvasWidthPx * 0.42f, currentCanvasHeightPx * 0.36f)
        )
        val colorHex = NoteStickyNote.PaletteHexes[state.stickyNotes.size % NoteStickyNote.PaletteHexes.size]
        val created = NoteStickyNote(
            text = "",
            x = centerWorld.x,
            y = centerWorld.y,
            colorHex = colorHex,
            isCollapsed = false
        )
        val updated = state.stickyNotes + created
        _uiState.update { it.copy(stickyNotes = updated) }
        viewModelScope.launch { settingsStore.setNoteStickyNotes(noteId, updated) }
        return created
    }

    fun moveStickyNote(id: String, deltaWorldX: Float, deltaWorldY: Float) {
        val state = _uiState.value
        val updated = state.stickyNotes.map { n ->
            if (n.id == id) n.copy(x = n.x + deltaWorldX, y = n.y + deltaWorldY) else n
        }
        _uiState.update { it.copy(stickyNotes = updated) }
    }

    fun persistStickyNotes() {
        val state = _uiState.value
        val noteId = state.noteId
        if (noteId.isBlank()) return
        val snapshot = state.stickyNotes
        viewModelScope.launch { settingsStore.setNoteStickyNotes(noteId, snapshot) }
    }

    fun updateStickyNote(id: String, text: String, colorHex: String) {
        val state = _uiState.value
        val noteId = state.noteId
        if (noteId.isBlank()) return
        val updated = state.stickyNotes.map { n ->
            if (n.id == id) n.copy(text = text, colorHex = colorHex) else n
        }
        _uiState.update { it.copy(stickyNotes = updated) }
        viewModelScope.launch { settingsStore.setNoteStickyNotes(noteId, updated) }
    }

    fun toggleStickyNoteCollapsed(id: String) {
        val state = _uiState.value
        val noteId = state.noteId
        if (noteId.isBlank()) return
        val updated = state.stickyNotes.map { n ->
            if (n.id == id) n.copy(isCollapsed = !n.isCollapsed) else n
        }
        _uiState.update { it.copy(stickyNotes = updated) }
        viewModelScope.launch { settingsStore.setNoteStickyNotes(noteId, updated) }
    }

    fun cycleStickyNoteColor(id: String) {
        val state = _uiState.value
        val noteId = state.noteId
        if (noteId.isBlank()) return
        val palette = NoteStickyNote.PaletteHexes
        val updated = state.stickyNotes.map { n ->
            if (n.id == id) {
                val idx = palette.indexOfFirst { it.equals(n.colorHex, ignoreCase = true) }
                val nextHex = palette[(idx + 1) % palette.size]
                n.copy(colorHex = nextHex)
            } else n
        }
        _uiState.update { it.copy(stickyNotes = updated) }
        viewModelScope.launch { settingsStore.setNoteStickyNotes(noteId, updated) }
    }

    fun deleteStickyNote(id: String) {
        val state = _uiState.value
        val noteId = state.noteId
        if (noteId.isBlank()) return
        val updated = state.stickyNotes.filterNot { it.id == id }
        _uiState.update { it.copy(stickyNotes = updated) }
        viewModelScope.launch { settingsStore.setNoteStickyNotes(noteId, updated) }
    }

    fun addNoteTag(rawTag: String) {
        val state = _uiState.value
        val noteId = state.noteId
        val clean = rawTag.trim().removePrefix("#").lowercase()
        if (noteId.isBlank() || clean.isBlank()) return
        val updated = (state.noteTags + clean).distinct()
        _uiState.update { it.copy(noteTags = updated) }
        viewModelScope.launch { settingsStore.setNoteTags(noteId, updated) }
    }

    fun removeNoteTag(tag: String) {
        val state = _uiState.value
        val noteId = state.noteId
        if (noteId.isBlank()) return
        val updated = state.noteTags.filterNot { it == tag }
        _uiState.update { it.copy(noteTags = updated) }
        viewModelScope.launch { settingsStore.setNoteTags(noteId, updated) }
    }

    // --- 4 Kenarlı Araç Çubuğu Konumu & Sayfa Kaydırma Yönü ---

    fun toggleToolbarItemVisibility(itemKey: String) {
        val current = _uiState.value.hiddenToolbarTools
        val updated = if (itemKey in current) current - itemKey else current + itemKey
        _uiState.update { it.copy(hiddenToolbarTools = updated) }
        viewModelScope.launch { settingsStore.setHiddenToolbarTools(updated) }
    }

    fun setToolbarDockPosition(position: ToolbarDockPosition) {
        _uiState.update { it.copy(toolbarDockPosition = position) }
        viewModelScope.launch { settingsStore.setToolbarDockPosition(position) }
    }

    fun toggleToolbarCompactMode() {
        val next = !_uiState.value.toolbarCompactMode
        _uiState.update { it.copy(toolbarCompactMode = next) }
        viewModelScope.launch { settingsStore.setToolbarCompactMode(next) }
    }

    fun setToolbarFreePosition(xFrac: Float, yFrac: Float) {
        val cx = xFrac.coerceIn(0f, 1f)
        val cy = yFrac.coerceIn(0f, 1f)
        _uiState.update { it.copy(toolbarPosXFrac = cx, toolbarPosYFrac = cy) }
        viewModelScope.launch { settingsStore.setToolbarPositionFractions(cx, cy) }
    }

    fun setPageScrollDirection(direction: PageScrollDirection) {
        _uiState.update { it.copy(pageScrollDirection = direction) }
        viewModelScope.launch { settingsStore.setPageScrollDirection(direction) }
    }

    fun scrubToPageFraction(fraction: Float) {
        val state = _uiState.value
        if (!state.pageFormat.isBounded || state.pageCount <= 1) return
        val clamped = fraction.coerceIn(0f, 1f)
        val stride = state.pageFormat.pageHeight + PageFormat.PAGE_GAP
        val maxPageTop = (state.pageCount - 1) * stride
        val targetWorldY = clamped * maxPageTop
        val topInset = (if (state.toolbarDockPosition == ToolbarDockPosition.TOP) FLOATING_TOOLBAR_INSET_DP else 16f) * currentScreenDensity
        val curTf = _liveTransform.value
        _liveTransform.value = curTf
            .copy(offsetY = topInset - targetWorldY * curTf.scale)
            .clampToDocumentBounds(
                pageFormat = state.pageFormat,
                pageCount = state.pageCount,
                viewportWidth = currentCanvasWidthPx,
                viewportHeight = currentCanvasHeightPx,
                topInsetPx = topInset,
                density = currentScreenDensity
            )
    }

    fun exportAndSharePng(activityContext: Context, transparentBackground: Boolean) {
        val state = _uiState.value
        if (state.isExportingPdf) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingPdf = true) }
            val result = withContext(Dispatchers.IO) {
                PdfExporter.exportToPng(
                    context = appContext,
                    noteTitle = state.noteTitle,
                    pageIndex = 0,
                    pageFormat = state.pageFormat,
                    sourceCanvasWidth = currentCanvasWidthPx,
                    sourceCanvasHeight = currentCanvasHeightPx,
                    sourceDensity = currentScreenDensity,
                    paperStyle = state.paperStyle,
                    paperTheme = state.paperTheme,
                    paperSpacing = state.paperSpacing,
                    customLineSpacingDp = state.customLineSpacingDp,
                    showMarginLine = state.showMarginLine,
                    strokes = state.strokes,
                    textBlocks = state.textBlocks,
                    images = state.images,
                    shapes = state.shapes,
                    stickers = state.stickers,
                    tapes = state.tapes,
                    layers = state.layers,
                    backgroundImages = state.backgroundImages,
                    availableFonts = state.availableFonts,
                    transparentBackground = transparentBackground
                )
            }
            _uiState.update { it.copy(isExportingPdf = false) }
            result.onSuccess { pngFile ->
                PdfExporter.shareImageFile(activityContext, pngFile, state.noteTitle)
            }.onFailure { error ->
                _uiState.update { it.copy(statusMessage = error.localizedMessage ?: "PNG oluşturulamadı.") }
            }
        }
    }

    fun exportAndSharePdf(activityContext: Context) {
        val state = _uiState.value
        if (state.isExportingPdf) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingPdf = true) }
            val result = withContext(Dispatchers.IO) {
                PdfExporter.exportToPdf(
                    context = appContext,
                    noteTitle = state.noteTitle,
                    pageFormat = state.pageFormat,
                    pageCount = state.pageCount,
                    sourceCanvasWidth = currentCanvasWidthPx,
                    sourceCanvasHeight = currentCanvasHeightPx,
                    sourceDensity = currentScreenDensity,
                    paperStyle = state.paperStyle,
                    paperTheme = state.paperTheme,
                    paperSpacing = state.paperSpacing,
                    customLineSpacingDp = state.customLineSpacingDp,
                    showMarginLine = state.showMarginLine,
                    strokes = state.strokes,
                    textBlocks = state.textBlocks,
                    images = state.images,
                    shapes = state.shapes,
                    stickers = state.stickers,
                    tapes = state.tapes,
                    layers = state.layers,
                    backgroundImages = state.backgroundImages,
                    availableFonts = state.availableFonts
                )
            }
            _uiState.update { it.copy(isExportingPdf = false) }
            result.onSuccess { pdfFile ->
                PdfExporter.sharePdfFile(activityContext, pdfFile, state.noteTitle)
            }.onFailure { error ->
                _uiState.update { it.copy(statusMessage = error.localizedMessage ?: "PDF oluşturulamadı.") }
            }
        }
    }

    fun exportNoteAdvanced(
        activityContext: Context,
        config: com.inknote.app.ui.components.ExportNoteConfig
    ) {
        val state = _uiState.value
        if (state.isExportingPdf) return
        val totalPages = if (state.pageFormat.isBounded) state.pageCount.coerceAtLeast(1) else 1
        val pageIndices = if (config.allPages || totalPages <= 1) {
            (0 until totalPages).toList()
        } else {
            val s = (config.startPage - 1).coerceIn(0, totalPages - 1)
            val e = (config.endPage - 1).coerceIn(s, totalPages - 1)
            (s..e).toList()
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isExportingPdf = true) }
            val result = withContext(Dispatchers.IO) {
                when (config.format) {
                    com.inknote.app.ui.components.NoteExportFormat.STANDARD_PDF -> PdfExporter.exportToPdf(
                        context = appContext,
                        noteTitle = config.fileName,
                        pageFormat = state.pageFormat,
                        pageCount = state.pageCount,
                        sourceCanvasWidth = currentCanvasWidthPx,
                        sourceCanvasHeight = currentCanvasHeightPx,
                        sourceDensity = currentScreenDensity,
                        paperStyle = state.paperStyle,
                        paperTheme = state.paperTheme,
                        paperSpacing = state.paperSpacing,
                        customLineSpacingDp = state.customLineSpacingDp,
                        showMarginLine = state.showMarginLine,
                        strokes = state.strokes,
                        textBlocks = state.textBlocks,
                        images = state.images,
                        shapes = state.shapes,
                        stickers = state.stickers,
                        tapes = state.tapes,
                        layers = state.layers,
                        backgroundImages = state.backgroundImages,
                        availableFonts = state.availableFonts,
                        pageIndices = pageIndices,
                        asImagePdf = false
                    )
                    com.inknote.app.ui.components.NoteExportFormat.IMAGE_PDF -> PdfExporter.exportToPdf(
                        context = appContext,
                        noteTitle = config.fileName,
                        pageFormat = state.pageFormat,
                        pageCount = state.pageCount,
                        sourceCanvasWidth = currentCanvasWidthPx,
                        sourceCanvasHeight = currentCanvasHeightPx,
                        sourceDensity = currentScreenDensity,
                        paperStyle = state.paperStyle,
                        paperTheme = state.paperTheme,
                        paperSpacing = state.paperSpacing,
                        customLineSpacingDp = state.customLineSpacingDp,
                        showMarginLine = state.showMarginLine,
                        strokes = state.strokes,
                        textBlocks = state.textBlocks,
                        images = state.images,
                        shapes = state.shapes,
                        stickers = state.stickers,
                        tapes = state.tapes,
                        layers = state.layers,
                        backgroundImages = state.backgroundImages,
                        availableFonts = state.availableFonts,
                        pageIndices = pageIndices,
                        asImagePdf = true
                    )
                    com.inknote.app.ui.components.NoteExportFormat.IMAGES -> PdfExporter.exportPagesToImages(
                        context = appContext,
                        fileName = config.fileName,
                        pageIndices = pageIndices,
                        pageFormat = state.pageFormat,
                        sourceCanvasWidth = currentCanvasWidthPx,
                        sourceCanvasHeight = currentCanvasHeightPx,
                        sourceDensity = currentScreenDensity,
                        paperStyle = state.paperStyle,
                        paperTheme = state.paperTheme,
                        paperSpacing = state.paperSpacing,
                        customLineSpacingDp = state.customLineSpacingDp,
                        showMarginLine = state.showMarginLine,
                        strokes = state.strokes,
                        textBlocks = state.textBlocks,
                        images = state.images,
                        shapes = state.shapes,
                        stickers = state.stickers,
                        tapes = state.tapes,
                        layers = state.layers,
                        backgroundImages = state.backgroundImages,
                        availableFonts = state.availableFonts
                    )
                    com.inknote.app.ui.components.NoteExportFormat.NOTERA_PROJECT -> {
                        val payload = org.json.JSONObject().apply {
                            put("format", "notera_project_v1")
                            put("title", config.fileName)
                            put("pageFormat", state.pageFormat.name)
                            put("pageCount", state.pageCount)
                            put("paperStyle", state.paperStyle.name)
                            put("paperTheme", state.paperTheme.name)
                            put("strokesJson", NoteContentSerializer.encodeStrokes(state.strokes))
                            put("textBlocksJson", NoteContentSerializer.encodeTextBlocks(state.textBlocks))
                            put("layersJson", NoteContentSerializer.encodeLayers(state.layers))
                            put("shapesJson", NoteContentSerializer.encodeShapes(state.shapes))
                            put("stickersJson", NoteContentSerializer.encodeStickers(state.stickers))
                        }.toString(2)
                        PdfExporter.exportNoteraProject(appContext, config.fileName, payload)
                    }
                    com.inknote.app.ui.components.NoteExportFormat.OPEN_NOTE_JSON -> {
                        val payload = OpenNoteFormat.encodeJson(
                            title = config.fileName,
                            pageFormat = state.pageFormat,
                            pageCount = state.pageCount,
                            paperStyle = state.paperStyle,
                            paperTheme = state.paperTheme,
                            paperSpacing = state.paperSpacing,
                            customLineSpacingDp = state.customLineSpacingDp,
                            showMarginLine = state.showMarginLine,
                            sourceCanvasWidth = currentCanvasWidthPx,
                            sourceCanvasHeight = currentCanvasHeightPx,
                            sourceDensity = currentScreenDensity,
                            layers = state.layers,
                            strokes = state.strokes,
                            textBlocks = state.textBlocks,
                            images = state.images,
                            shapes = state.shapes,
                            stickers = state.stickers,
                            tapes = state.tapes,
                            backgroundImages = state.backgroundImages,
                            audioRecordings = state.audioRecordings,
                            audioFilePath = state.audioState.activeAudioFilePath
                                ?: state.audioRecordings.firstOrNull()?.filePath
                        )
                        PdfExporter.exportOpenNoteJson(appContext, config.fileName, payload)
                    }
                }
            }
            _uiState.update { it.copy(isExportingPdf = false) }
            result.onSuccess { outFile ->
                val mime = when (config.format) {
                    com.inknote.app.ui.components.NoteExportFormat.STANDARD_PDF,
                    com.inknote.app.ui.components.NoteExportFormat.IMAGE_PDF -> "application/pdf"
                    com.inknote.app.ui.components.NoteExportFormat.IMAGES ->
                        if (outFile.extension.equals("zip", ignoreCase = true)) "application/zip" else "image/png"
                    com.inknote.app.ui.components.NoteExportFormat.NOTERA_PROJECT -> "application/octet-stream"
                    com.inknote.app.ui.components.NoteExportFormat.OPEN_NOTE_JSON -> OpenNoteFormat.MIME_TYPE
                }
                PdfExporter.shareFile(
                    context = activityContext,
                    file = outFile,
                    mimeType = mime,
                    chooserTitle = "${config.format.title} Paylaş",
                    subject = config.fileName
                )
            }.onFailure { error ->
                _uiState.update { it.copy(statusMessage = error.localizedMessage ?: "Dışa aktarma başarısız.") }
            }
        }
    }

    // --- Ekran Metrikleri & Font Yönetimi ---

    fun updateCanvasMetrics(density: Float, widthPx: Float, heightPx: Float) {
        val widthChanged = widthPx > 0f && abs(widthPx - currentCanvasWidthPx) > 4f
        if (density > 0f) currentScreenDensity = density
        if (widthPx > 0f) currentCanvasWidthPx = widthPx
        if (heightPx > 0f) currentCanvasHeightPx = heightPx

        val state = _uiState.value
        val topInset = FLOATING_TOOLBAR_INSET_DP * currentScreenDensity
        if (state.isNoteLoaded && state.pageFormat.isBounded && widthPx > 0f) {
            if (!hasInitializedViewportFit) {
                hasInitializedViewportFit = true
                val fitTf = CanvasTransformState.fitPageToViewport(
                    pageFormat = state.pageFormat,
                    viewportWidth = widthPx,
                    viewportHeight = heightPx,
                    topInsetPx = topInset,
                    density = currentScreenDensity
                )
                _liveTransform.value = fitTf
                _uiState.update { it.copy(transform = fitTf) }
            } else if (widthChanged) {
                // Ekran döndürüldüğünde veya Bölünmüş Ekran açıldığında sayfayı yeni genişliğe ortala
                val fitTf = CanvasTransformState.fitPageToViewport(
                    pageFormat = state.pageFormat,
                    viewportWidth = widthPx,
                    viewportHeight = heightPx,
                    topInsetPx = topInset,
                    density = currentScreenDensity
                )
                _liveTransform.value = fitTf
                _uiState.update { it.copy(transform = fitTf) }
            }
        }
    }

    fun prepareRecognitionModel() {
        viewModelScope.launch { recognitionManager.ensureModelReady() }
    }

    private fun loadSavedCustomFonts() {
        if (customFontsLoaded) return
        customFontsLoaded = true
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { CustomFontStorage.loadSavedCustomFonts(appContext) }
            if (saved.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(availableFonts = (AppFontOption.BuiltInFonts + saved).distinctBy { it.name })
                }
            }
        }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { CustomFontStorage.importFontFromUri(appContext, uri) }
            result.onSuccess { newFont ->
                _uiState.update { state ->
                    val updatedList = (state.availableFonts.filterNot { it.name == newFont.name }) + newFont
                    state.copy(
                        availableFonts = updatedList,
                        selectedFont = newFont,
                        statusMessage = "\"${newFont.displayName}\" fontu eklendi."
                    )
                }
            }.onFailure { error ->
                _uiState.update { it.copy(statusMessage = error.localizedMessage ?: "Font yüklenemedi.") }
            }
        }
    }

    fun selectFont(font: AppFontOption) { _uiState.update { it.copy(selectedFont = font) } }
    fun clearStatusMessage() { _uiState.update { it.copy(statusMessage = null) } }

    // --- Çizim ve ML Kit El Yazısı Dönüştürme ---

    fun onStrokeStarted() {
        autoConvertJob?.cancel()
        val s = _uiState.value
        if (s.selectedTextBlockId != null || s.selectedImageId != null || s.selectedShapeId != null || s.selectedStickerId != null || s.lassoSelection != null) {
            _uiState.update {
                it.copy(
                    selectedTextBlockId = null,
                    selectedImageId = null,
                    selectedShapeId = null,
                    selectedStickerId = null,
                    lassoSelection = null
                )
            }
        }
        if (!_uiState.value.canDrawOnActiveLayer) {
            _uiState.update {
                it.copy(statusMessage = "Aktif katman kilitli veya gizli. Katmanlar panelinden açık bir katman seçin.")
            }
        }
    }

    /**
     * Karala + Kısa Beklet (Scribble & Hold — 250ms):
     * Karalama hareketi düzenlenebilir katmandaki en az 1 çizgiyle kesişiyorsa onları tek adımda
     * (Geri Al destekli) siler ve `true` döndürür; boş alandaysa hiçbir şey yapmadan `false` döndürür.
     */
    fun eraseByScribble(scribblePoints: List<StrokePoint>): Boolean {
        val state = _uiState.value
        if (!state.scribbleToEraseEnabled || state.strokes.isEmpty() || scribblePoints.isEmpty()) return false
        val editableLayerIds = state.layers
            .filter { it.isVisible && !it.isLocked }
            .mapTo(HashSet()) { it.id }
        val hitIds = com.inknote.app.tools.ScribbleEraseDetector.findIntersectingStrokeIds(
            scribblePoints = scribblePoints,
            candidateStrokes = state.strokes,
            editableLayerIds = editableLayerIds,
            padPx = (14f / _liveTransform.value.scale).coerceIn(10f, 28f)
        )
        if (hitIds.isEmpty()) return false

        val removed = state.strokes.mapIndexedNotNull { idx, s ->
            if (s.id in hitIds) IndexedStroke(index = idx, stroke = s) else null
        }
        pendingAutoConvertStrokeIds.removeAll(hitIds)
        excludedFromAutoConvertStrokeIds.removeAll(hitIds)
        if (pendingAutoConvertStrokeIds.isEmpty()) {
            autoConvertJob?.cancel()
        }
        undoStack.addLast(CanvasAction.EraseStrokes(removed))
        redoStack.clear()
        _uiState.update { s ->
            s.copy(
                strokes = s.strokes.filterNot { it.id in hitIds },
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                statusMessage = "${removed.size} çizgi karalama ile silindi"
            )
        }
        scheduleAutoSave()
        return true
    }

    fun onStrokeCompleted(stroke: DrawingStroke) {
        if (stroke.points.isEmpty() || stroke.penType == PenType.LASER || !_uiState.value.canDrawOnActiveLayer) return

        val state = _uiState.value
        val audio = state.audioState
        val penSettings = state.activePenSettings
        val stampedStroke = stroke.copy(
            layerId = state.activeLayerId,
            audioTimestampMs = if (audio.isRecording) audio.recordingElapsedMs else null,
            audioFilePath = if (audio.isRecording) audio.activeAudioFilePath else null,
            opacity = if (stroke.penType == PenType.HIGHLIGHTER || stroke.penType == PenType.WATERCOLOR) penSettings.highlighterAlpha else 1f,
            isRoundCap = if (stroke.penType == PenType.HIGHLIGHTER) penSettings.highlighterRoundCap else true,
            pressureSensitivity = penSettings.pressureSensitivity,
            textureDensity = penSettings.textureDensity,
            taperFactor = penSettings.fluidTaper,
            dashStyle = penSettings.dashStyle,
            dashGapFactor = penSettings.dashGapFactor
        )

        undoStack.addLast(CanvasAction.AddStroke(stampedStroke))
        redoStack.clear()

        _uiState.update { s ->
            s.copy(
                strokes = s.strokes + stampedStroke,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()

        if (_uiState.value.isAutoConvertEnabled && stampedStroke.penType != PenType.HIGHLIGHTER) {
            val isHoldToShapeStroke = stampedStroke.id in excludedFromAutoConvertStrokeIds ||
                isSnappedGeometricShapeStroke(stampedStroke)
            if (isHoldToShapeStroke) {
                excludedFromAutoConvertStrokeIds.add(stampedStroke.id)
                pendingAutoConvertStrokeIds.remove(stampedStroke.id)
            } else {
                pendingAutoConvertStrokeIds.add(stampedStroke.id)
                scheduleAutoConvert()
            }
        }
    }

    /**
     * `ShapeRecognizer.recognizeAndSnap` (Hold-to-Shape) tarafından üretilen sentetik
     * geometrik şekil vuruşlarını (doğru, ok, daire/elips, üçgen, dikdörtgen) tanır.
     * Bu vuruşlar tüm noktalarda sabit basınç ve sabit 6ms veya 8ms zaman adımı taşır;
     * gerçek el yazısı hiçbir zaman bu imzayı üretmez.
     */
    private fun isSnappedGeometricShapeStroke(stroke: DrawingStroke): Boolean {
        val pts = stroke.points
        if (pts.size < 6) return false
        val firstPressure = pts.first().pressure
        val firstDelta = pts[1].timestamp - pts[0].timestamp
        if (firstDelta != 6L && firstDelta != 8L) return false
        for (i in 1 until pts.size) {
            if (pts[i].pressure != firstPressure) return false
            if (pts[i].timestamp - pts[i - 1].timestamp != firstDelta) return false
        }
        return true
    }

    fun toggleAutoConvertMode() {
        val nextEnabled = !_uiState.value.isAutoConvertEnabled
        if (!nextEnabled) {
            autoConvertJob?.cancel()
            pendingAutoConvertStrokeIds.clear()
        } else {
            prepareRecognitionModel()
        }
        _uiState.update { it.copy(isAutoConvertEnabled = nextEnabled) }
    }

    private fun scheduleAutoConvert() {
        autoConvertJob?.cancel()
        val debounceMs = (latestAppSettings.autoConvertDelaySec * 1000f)
            .toLong()
            .coerceIn(800L, 2500L)
        autoConvertJob = viewModelScope.launch {
            delay(debounceMs)
            val idsToConvert = pendingAutoConvertStrokeIds.toSet()
            pendingAutoConvertStrokeIds.clear()
            if (idsToConvert.isNotEmpty()) {
                val unlockedLayerIds = _uiState.value.layers
                    .filter { it.isVisible && !it.isLocked }
                    .mapTo(HashSet()) { it.id }
                val targetStrokes = _uiState.value.strokes.filter {
                    it.id in idsToConvert &&
                        it.id !in excludedFromAutoConvertStrokeIds &&
                        it.penType != PenType.HIGHLIGHTER &&
                        it.layerId in unlockedLayerIds
                }
                if (targetStrokes.isNotEmpty()) {
                    convertStrokesToText(targetStrokes)
                }
            }
        }
    }

    fun convertAllHandwritingNow() {
        autoConvertJob?.cancel()
        pendingAutoConvertStrokeIds.clear()

        val unlockedLayerIds = _uiState.value.layers
            .filter { it.isVisible && !it.isLocked }
            .mapTo(HashSet()) { it.id }
        val writingStrokes = _uiState.value.strokes.filter {
            it.id !in excludedFromAutoConvertStrokeIds &&
                !isSnappedGeometricShapeStroke(it) &&
                it.penType != PenType.HIGHLIGHTER &&
                it.layerId in unlockedLayerIds
        }
        if (writingStrokes.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Dönüştürülecek el yazısı bulunamadı.") }
            return
        }

        manualConvertJob?.cancel()
        manualConvertJob = viewModelScope.launch { convertStrokesToText(writingStrokes) }
    }

    private suspend fun convertStrokesToText(targetStrokes: List<DrawingStroke>) {
        if (targetStrokes.isEmpty() || _uiState.value.isRecognizing) return

        _uiState.update { it.copy(isRecognizing = true, statusMessage = null) }
        try {
        val result = recognitionManager.recognizeStrokes(targetStrokes)

        result.onSuccess { recognizedText ->
            val currentState = _uiState.value
            val targetIds = targetStrokes.mapTo(HashSet()) { it.id }
            val indexedRemoved = mutableListOf<IndexedStroke>()
            val remainingStrokes = ArrayList<DrawingStroke>(currentState.strokes.size)

            currentState.strokes.forEachIndexed { index, stroke ->
                if (stroke.id in targetIds) {
                    indexedRemoved.add(IndexedStroke(index = index, stroke = stroke))
                } else {
                    remainingStrokes.add(stroke)
                }
            }

            if (indexedRemoved.isEmpty()) {
                _uiState.update { it.copy(isRecognizing = false) }
                return
            }

            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            val strokeHeights = ArrayList<Float>(indexedRemoved.size)
            for (item in indexedRemoved) {
                val b = item.stroke.bounds
                if (b.left < minX) minX = b.left
                if (b.top < minY) minY = b.top
                if (b.bottom > maxY) maxY = b.bottom
                val h = b.height
                if (h > 4f) strokeHeights.add(h)
            }

            val boxHeightPx = (maxY - minY).coerceAtLeast(28f)
            val lineCount = recognizedText.count { it == '\n' } + 1
            val medianStrokeH = if (strokeHeights.isNotEmpty()) {
                strokeHeights.sorted()[strokeHeights.size / 2]
            } else {
                boxHeightPx / lineCount
            }
            // Uzun kuyruklu harflerin (g, y, l) puntoyu şişirmemesi için medyan yükseklik ile dengele
            val effectiveLinePx = ((boxHeightPx / lineCount) * 0.55f + medianStrokeH * 0.45f).coerceAtLeast(22f)
            val perLineHeightDp = effectiveLinePx / currentScreenDensity
            val computedFontSizeSp = if (currentState.useAutoFontSize) {
                (perLineHeightDp * 0.68f).coerceIn(16f, 48f)
            } else {
                currentState.manualFontSizeSp
            }

            // Taban çizgisi (baseline) hizalaması: el yazısının oturduğu satıra tam oturt
            val renderedLineHWorld = computedFontSizeSp * currentScreenDensity * 1.20f
            val totalTextHWorld = renderedLineHWorld * lineCount
            val padOffsetY = 2f * currentScreenDensity
            var finalFontSizeSp = computedFontSizeSp
            var alignedY = (maxY - totalTextHWorld * 0.90f - padOffsetY).coerceAtLeast(minY - padOffsetY)

            // Aynı satırda yakında başka bir fontlu metin bloğu varsa birebir aynı satıra ve puntoya oturt
            val sameLineNeighbor = currentState.textBlocks.lastOrNull { existing ->
                existing.layerId == indexedRemoved.first().stroke.layerId &&
                    abs(existing.y - alignedY) <= renderedLineHWorld * 0.85f &&
                    minX >= existing.x - 40f &&
                    minX <= existing.x + 650f
            }
            if (sameLineNeighbor != null) {
                alignedY = sameLineNeighbor.y
                if (currentState.useAutoFontSize) {
                    finalFontSizeSp = sameLineNeighbor.fontSize
                }
            } else {
                // Çizgili, Kareli veya Noktalı kağıtta seçili Yapışma Yoğunluğuna (Zayıf / Standart / Güçlü) göre hizala
                val spacingWorldPx = currentState.customLineSpacingDp * currentScreenDensity
                val supportsLineSnap = currentState.paperStyle == PaperStyle.LINED ||
                    currentState.paperStyle == PaperStyle.GRID ||
                    currentState.paperStyle == PaperStyle.DOTTED ||
                    currentState.paperStyle == PaperStyle.CORNELL ||
                    currentState.paperStyle == PaperStyle.CORNELL_GRID ||
                    currentState.paperStyle == PaperStyle.ENGINEERING_GRID
                if (supportsLineSnap && spacingWorldPx > 8f) {
                    val targetBaselineY = maxY
                    val nearestLineY = kotlin.math.round(targetBaselineY / spacingWorldPx) * spacingWorldPx
                    val distToLine = abs(targetBaselineY - nearestLineY)

                    when (currentState.gridSnapStrength) {
                        GridSnapStrength.WEAK -> {
                            // Zayıf: Satır aralığının %30'u içindeyse tabanı %60 oranında yumuşakça yaklaştır
                            if (distToLine <= spacingWorldPx * 0.30f) {
                                val snappedY = nearestLineY - totalTextHWorld * 0.86f - padOffsetY
                                alignedY = alignedY + (snappedY - alignedY) * 0.60f
                            }
                        }
                        GridSnapStrength.STANDARD -> {
                            // Standart: Satır aralığının %55'i içindeyse en yakın satır çizgisine oturt
                            if (distToLine <= spacingWorldPx * 0.55f) {
                                alignedY = nearestLineY - totalTextHWorld * 0.86f - padOffsetY
                            }
                        }
                        GridSnapStrength.STRONG -> {
                            // Güçlü: En yakın satır çizgisine kesin kilitle ve otomatik puntoyu satır aralığına eşitle
                            if (currentState.useAutoFontSize) {
                                finalFontSizeSp = (currentState.customLineSpacingDp * 0.62f).coerceIn(14f, 48f)
                            }
                            val snappedLineHWorld = finalFontSizeSp * currentScreenDensity * 1.20f
                            val snappedTotalHWorld = snappedLineHWorld * lineCount
                            alignedY = nearestLineY - snappedTotalHWorld * 0.86f - padOffsetY
                        }
                    }
                }
            }

            val dominantStroke = indexedRemoved.first().stroke
            val rawX = (minX - 4f * currentScreenDensity).coerceAtLeast(0f)
            val (clampedX, clampedBoxWidth) = clampTextBlockHorizontalBounds(
                x = rawX,
                boxWidth = 0f,
                pageFormat = currentState.pageFormat,
                minWidth = ConvertedTextBlock.MIN_INITIAL_BOX_WIDTH_PX
            )

            val textBlock = ConvertedTextBlock(
                text = recognizedText,
                x = clampedX,
                y = alignedY.coerceAtLeast(0f),
                fontSize = finalFontSizeSp,
                fontFamilyName = currentState.selectedFont.name,
                color = dominantStroke.color,
                boxWidth = clampedBoxWidth,
                layerId = dominantStroke.layerId,
                audioTimestampMs = dominantStroke.audioTimestampMs,
                audioFilePath = dominantStroke.audioFilePath
            )

            undoStack.addLast(CanvasAction.ConvertToText(indexedRemoved, textBlock))
            redoStack.clear()

            _uiState.update { state ->
                state.copy(
                    strokes = remainingStrokes,
                    textBlocks = state.textBlocks + textBlock,
                    isRecognizing = false,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = false
                )
            }
            scheduleAutoSave()
        }.onFailure { error ->
            if (error !is kotlinx.coroutines.CancellationException) {
                _uiState.update {
                    it.copy(
                        isRecognizing = false,
                        statusMessage = error.localizedMessage ?: "El yazısı tanınamadı."
                    )
                }
            }
        }
        } finally {
            _uiState.update { if (it.isRecognizing) it.copy(isRecognizing = false) else it }
        }
    }

    // --- Metin Bloğu Etkileşimleri ---

    /**
     * Sınırlı sayfa modlarında (A4, 16:9) metin bloğunun yatay konumunu ve sarma genişliğini
     * sayfa kenar boşlukları içinde tutar; sınırsız tuvalde makul üst sınırı uygular.
     */
    private fun clampTextBlockHorizontalBounds(
        x: Float,
        boxWidth: Float,
        pageFormat: PageFormat,
        minWidth: Float = ConvertedTextBlock.MIN_BOX_WIDTH_PX
    ): Pair<Float, Float> {
        val margin = ConvertedTextBlock.PAGE_MARGIN_PX
        if (!pageFormat.isBounded || pageFormat.pageWidth <= 0f) {
            val clampedW = if (boxWidth > 0f) {
                boxWidth.coerceIn(minWidth, ConvertedTextBlock.MAX_BOX_WIDTH_PX)
            } else {
                0f
            }
            return x to clampedW
        }
        val pageW = pageFormat.pageWidth
        val safeMinW = minWidth.coerceAtMost((pageW - margin * 2f).coerceAtLeast(48f))
        val maxX = (pageW - margin - safeMinW).coerceAtLeast(margin)
        val clampedX = x.coerceIn(margin, maxX)
        val maxAvailableWidth = (pageW - clampedX - margin).coerceAtLeast(safeMinW)
        val clampedW = if (boxWidth > 0f) {
            boxWidth.coerceIn(safeMinW, maxAvailableWidth)
        } else {
            maxAvailableWidth
        }
        return clampedX to clampedW
    }

    fun selectTextBlock(blockId: String?) {
        _uiState.update {
            it.copy(
                selectedTextBlockId = blockId,
                selectedImageId = if (blockId != null) null else it.selectedImageId,
                selectedShapeId = if (blockId != null) null else it.selectedShapeId,
                selectedStickerId = if (blockId != null) null else it.selectedStickerId,
                lassoSelection = if (blockId != null) null else it.lassoSelection
            )
        }
    }

    fun openTextBlockEditor(block: ConvertedTextBlock) {
        val layer = _uiState.value.layers.firstOrNull { it.id == block.layerId }
        if (layer?.isLocked == true) {
            _uiState.update { it.copy(statusMessage = "Bu metnin bulunduğu katman kilitli.") }
            return
        }
        _uiState.update { it.copy(selectedTextBlockId = block.id, editingTextBlock = block) }
    }

    fun dismissTextBlockEditor() { _uiState.update { it.copy(editingTextBlock = null) } }

    fun saveEditedTextBlock(blockId: String, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) {
            deleteTextBlock(blockId)
            return
        }
        val existing = _uiState.value.textBlocks.firstOrNull { it.id == blockId } ?: return
        if (existing.text == trimmed) {
            _uiState.update { it.copy(editingTextBlock = null) }
            return
        }
        undoStack.addLast(CanvasAction.EditTextBlock(blockId, existing.text, trimmed))
        redoStack.clear()
        _uiState.update { state ->
            val (clampedX, clampedBoxW) = clampTextBlockHorizontalBounds(
                x = existing.x,
                boxWidth = existing.boxWidth,
                pageFormat = state.pageFormat
            )
            state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == blockId) it.copy(text = trimmed, x = clampedX, boxWidth = clampedBoxW) else it
                },
                editingTextBlock = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    fun moveTextBlock(blockId: String, newX: Float, newY: Float) {
        val stateNow = _uiState.value
        val existing = stateNow.textBlocks.firstOrNull { it.id == blockId } ?: return
        val layer = stateNow.layers.firstOrNull { it.id == existing.layerId }
        if (layer?.isLocked == true) return
        val (clampedX, clampedBoxW) = clampTextBlockHorizontalBounds(
            x = newX,
            boxWidth = existing.boxWidth,
            pageFormat = stateNow.pageFormat
        )
        val clampedY = if (stateNow.pageFormat.isBounded) newY.coerceAtLeast(0f) else newY
        if (abs(existing.x - clampedX) < 1f && abs(existing.y - clampedY) < 1f && abs(existing.boxWidth - clampedBoxW) < 1f) return

        undoStack.addLast(CanvasAction.MoveTextBlock(blockId, existing.x, existing.y, clampedX, clampedY))
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == blockId) it.copy(x = clampedX, y = clampedY, boxWidth = clampedBoxW) else it
                },
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    fun adjustTextBlockFontSize(blockId: String, deltaSp: Float) {
        val existing = _uiState.value.textBlocks.firstOrNull { it.id == blockId } ?: return
        val layer = _uiState.value.layers.firstOrNull { it.id == existing.layerId }
        if (layer?.isLocked == true) return

        val nextSize = (existing.fontSize + deltaSp).coerceIn(
            ConvertedTextBlock.MIN_FONT_SIZE_SP,
            ConvertedTextBlock.MAX_FONT_SIZE_SP
        )
        if (nextSize == existing.fontSize) return

        _uiState.update { state ->
            state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == blockId) it.copy(fontSize = nextSize) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun transformTextBlock(
        blockId: String,
        newX: Float,
        newY: Float,
        newFontSize: Float,
        newBoxWidth: Float
    ) {
        val existing = _uiState.value.textBlocks.firstOrNull { it.id == blockId } ?: return
        val layer = _uiState.value.layers.firstOrNull { it.id == existing.layerId }
        if (layer?.isLocked == true) return

        _uiState.update { state ->
            val (clampedX, clampedBoxW) = clampTextBlockHorizontalBounds(
                x = newX,
                boxWidth = newBoxWidth,
                pageFormat = state.pageFormat
            )
            state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == blockId) {
                        it.copy(
                            x = clampedX,
                            y = if (state.pageFormat.isBounded) newY.coerceAtLeast(0f) else newY,
                            fontSize = newFontSize.coerceIn(
                                ConvertedTextBlock.MIN_FONT_SIZE_SP,
                                ConvertedTextBlock.MAX_FONT_SIZE_SP
                            ),
                            boxWidth = clampedBoxW
                        )
                    } else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun rotateTextBlock(blockId: String, newRotationDegrees: Float) {
        val existing = _uiState.value.textBlocks.firstOrNull { it.id == blockId } ?: return
        val layer = _uiState.value.layers.firstOrNull { it.id == existing.layerId }
        if (layer?.isLocked == true) return

        val normalized = ((newRotationDegrees % 360f) + 360f) % 360f
        _uiState.update { state ->
            state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == blockId) it.copy(rotationDegrees = normalized) else it
                }
            )
        }
        scheduleAutoSave()
    }

    fun deleteTextBlock(blockId: String) {
        val index = _uiState.value.textBlocks.indexOfFirst { it.id == blockId }
        if (index < 0) return
        val block = _uiState.value.textBlocks[index]
        val layer = _uiState.value.layers.firstOrNull { it.id == block.layerId }
        if (layer?.isLocked == true) return

        undoStack.addLast(CanvasAction.DeleteTextBlock(index, block))
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                textBlocks = state.textBlocks.filterNot { it.id == blockId },
                selectedTextBlockId = if (state.selectedTextBlockId == blockId) null else state.selectedTextBlockId,
                editingTextBlock = if (state.editingTextBlock?.id == blockId) null else state.editingTextBlock,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    // --- Evrensel Silgi (Vuruş, Metin, Şekil, Çıkartma, Fotoğraf — Kilitli Katman Korumalı) ---

    private var didPrecisionEraseThisGesture = false
    private var precisionEraseBeforeStrokes: List<DrawingStroke>? = null
    private var precisionEraseBeforeTextBlocks: List<ConvertedTextBlock>? = null

    fun eraseAlongSegment(fromX: Float, fromY: Float, toX: Float, toY: Float, pressure: Float = 0.5f) {
        val state = _uiState.value
        val editableLayerIds = state.layers
            .filter { it.isVisible && !it.isLocked }
            .mapTo(HashSet()) { it.id }
        val eraserCfg = state.eraserSettings
        val pressureScale = if (eraserCfg.pressureSensitive) {
            (0.35f + pressure.coerceIn(0.05f, 1f) * 1.95f)
        } else 1f
        val eraserWorldRadius = ((eraserCfg.sizePx * pressureScale) / _liveTransform.value.scale).coerceIn(6f, 220f)

        // Çalışma Bantları (Tape) silme — "Yalnızca Vurgu Kalemi İzlerini Sil" açıkken bantlar korunur
        if (!eraserCfg.highlighterOnly && state.tapes.isNotEmpty()) {
            val hitTape = state.tapes.lastOrNull { t ->
                t.layerId in editableLayerIds &&
                    (t.hitTest(fromX, fromY, eraserWorldRadius * 0.5f) || t.hitTest(toX, toY, eraserWorldRadius * 0.5f))
            }
            if (hitTape != null) {
                undoStack.addLast(CanvasAction.DeleteTape(hitTape))
                redoStack.clear()
                _uiState.update { s ->
                    s.copy(
                        tapes = s.tapes.filterNot { it.id == hitTape.id },
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = false
                    )
                }
                scheduleAutoSave()
            }
        }

        // 1. El yazısı vuruşları (DrawingStroke)
        val currentStrokes = state.strokes
        val remainingStrokes = ArrayList<DrawingStroke>(currentStrokes.size)
        var erasedStrokesAny = false

        if (currentStrokes.isNotEmpty()) {
            val originalIndices = eraseGestureOriginalIndices ?: currentStrokes
                .mapIndexed { index, stroke -> stroke.id to index }
                .toMap()
                .also { eraseGestureOriginalIndices = it }

            currentStrokes.forEach { stroke ->
                val eligibleByLayer = stroke.layerId in editableLayerIds
                val eligibleByType = !eraserCfg.highlighterOnly || stroke.penType == PenType.HIGHLIGHTER

                if (eligibleByLayer && eligibleByType &&
                    StrokeHitTester.intersects(stroke, fromX, fromY, toX, toY, eraserWorldRadius)
                ) {
                    erasedStrokesAny = true
                    pendingAutoConvertStrokeIds.remove(stroke.id)
                    if (eraserCfg.mode == EraserMode.STROKE) {
                        val originalIndex = originalIndices[stroke.id] ?: 0
                        pendingErasedStrokes.add(IndexedStroke(originalIndex, stroke))
                    } else {
                        if (precisionEraseBeforeStrokes == null) {
                            precisionEraseBeforeStrokes = currentStrokes
                        }
                        didPrecisionEraseThisGesture = true
                        val hitRadius = eraserWorldRadius + stroke.strokeWidth * 0.45f
                        val chunks = splitStrokePointsBySegment(stroke.points, fromX, fromY, toX, toY, hitRadius)
                        for (chunk in chunks) {
                            remainingStrokes.add(stroke.copy(id = UUID.randomUUID().toString(), points = chunk))
                        }
                    }
                } else {
                    remainingStrokes.add(stroke)
                }
            }
        }

        // Eğer "Sadece Fosforluyu Sil" açıksa metin/şekil/sticker/fotoğraf silinmesin
        if (eraserCfg.highlighterOnly) {
            if (erasedStrokesAny) {
                _uiState.update { it.copy(strokes = remainingStrokes) }
            }
            return
        }

        // 2. Fonta çevrilmiş metinler (ConvertedTextBlock):
        // - Kısmi Silgi (PRECISION): Gerçek hayattaki silgi gibi yalnızca silginin değdiği pikselleri temizler!
        // - Vuruş Silgisi (STROKE): Tüm metin bloğunu tek hamlede kaldırır.
        val remainingTexts = ArrayList<ConvertedTextBlock>(state.textBlocks.size)
        var erasedTextsAny = false
        for (block in state.textBlocks) {
            val approxW = if (block.boxWidth > 0f) {
                block.boxWidth
            } else {
                (block.text.length * block.fontSize * 0.72f * currentScreenDensity).coerceIn(80f, 960f)
            }
            val lines = block.text.split('\n')
            val lineCount = lines.size.coerceAtLeast(1)
            val lineH = (block.fontSize * 1.55f * currentScreenDensity).coerceAtLeast(36f)
            val approxH = (lineCount * lineH).coerceAtLeast(48f)
            val blockCx = block.x + approxW * 0.5f
            val blockCy = block.y + approxH * 0.5f
            if (block.layerId in editableLayerIds &&
                segmentHitsRotatedRect(
                    fromX, fromY, toX, toY,
                    centerX = blockCx,
                    centerY = blockCy,
                    width = approxW,
                    height = approxH,
                    rotationDegrees = block.rotationDegrees,
                    radius = eraserWorldRadius
                )
            ) {
                if (eraserCfg.mode == EraserMode.STROKE) {
                    pendingErasedTextBlocks.add(block)
                    erasedTextsAny = true
                } else {
                    if (precisionEraseBeforeTextBlocks == null) {
                        precisionEraseBeforeTextBlocks = state.textBlocks
                    }
                    didPrecisionEraseThisGesture = true
                    // Dünya koordinatlarını metin bloğunun yerel koordinat sistemine çevir
                    val (localFromX, localFromY) = if (kotlin.math.abs(block.rotationDegrees) > 0.1f) {
                        val rad = Math.toRadians(-block.rotationDegrees.toDouble())
                        val cosA = kotlin.math.cos(rad).toFloat()
                        val sinA = kotlin.math.sin(rad).toFloat()
                        val dx = fromX - blockCx
                        val dy = fromY - blockCy
                        (dx * cosA - dy * sinA + approxW * 0.5f) to (dx * sinA + dy * cosA + approxH * 0.5f)
                    } else {
                        (fromX - block.x) to (fromY - block.y)
                    }
                    val (localToX, localToY) = if (kotlin.math.abs(block.rotationDegrees) > 0.1f) {
                        val rad = Math.toRadians(-block.rotationDegrees.toDouble())
                        val cosA = kotlin.math.cos(rad).toFloat()
                        val sinA = kotlin.math.sin(rad).toFloat()
                        val dx = toX - blockCx
                        val dy = toY - blockCy
                        (dx * cosA - dy * sinA + approxW * 0.5f) to (dx * sinA + dy * cosA + approxH * 0.5f)
                    } else {
                        (toX - block.x) to (toY - block.y)
                    }
                    val textEraseRadius = (eraserWorldRadius * 0.35f).coerceIn(3f, 22f)
                    val newSeg = com.inknote.app.model.TextEraseSegment(
                        fromX = localFromX,
                        fromY = localFromY,
                        toX = localToX,
                        toY = localToY,
                        radius = textEraseRadius
                    )
                    remainingTexts.add(block.copy(erasedSegments = block.erasedSegments + newSeg))
                    erasedTextsAny = true
                }
            } else {
                remainingTexts.add(block)
            }
        }

        // 3. Şekiller (NoteShape)
        val remainingShapes = ArrayList<NoteShape>(state.shapes.size)
        var erasedShapesAny = false
        for (shape in state.shapes) {
            if (shape.layerId in editableLayerIds &&
                segmentHitsRotatedRect(
                    fromX, fromY, toX, toY,
                    centerX = shape.centerX,
                    centerY = shape.centerY,
                    width = shape.width.coerceAtLeast(24f),
                    height = shape.height.coerceAtLeast(24f),
                    rotationDegrees = shape.rotationDegrees,
                    radius = eraserWorldRadius
                )
            ) {
                pendingErasedShapes.add(shape)
                erasedShapesAny = true
            } else {
                remainingShapes.add(shape)
            }
        }

        // 4. Çıkartmalar (NoteSticker)
        val remainingStickers = ArrayList<NoteSticker>(state.stickers.size)
        var erasedStickersAny = false
        for (sticker in state.stickers) {
            if (sticker.layerId in editableLayerIds &&
                segmentHitsRotatedRect(
                    fromX, fromY, toX, toY,
                    centerX = sticker.centerX,
                    centerY = sticker.centerY,
                    width = sticker.width,
                    height = sticker.height,
                    rotationDegrees = sticker.rotationDegrees,
                    radius = eraserWorldRadius
                )
            ) {
                pendingErasedStickers.add(sticker)
                erasedStickersAny = true
            } else {
                remainingStickers.add(sticker)
            }
        }

        // 5. Fotoğraflar (NoteImage)
        val remainingImages = ArrayList<NoteImage>(state.images.size)
        var erasedImagesAny = false
        for (img in state.images) {
            if (img.layerId in editableLayerIds &&
                segmentHitsRotatedRect(
                    fromX, fromY, toX, toY,
                    centerX = img.centerX,
                    centerY = img.centerY,
                    width = img.width,
                    height = img.height,
                    rotationDegrees = img.rotationDegrees,
                    radius = eraserWorldRadius
                )
            ) {
                pendingErasedImages.add(img)
                erasedImagesAny = true
            } else {
                remainingImages.add(img)
            }
        }

        if (erasedStrokesAny || erasedTextsAny || erasedShapesAny || erasedStickersAny || erasedImagesAny) {
            _uiState.update { s ->
                s.copy(
                    strokes = if (erasedStrokesAny) remainingStrokes else s.strokes,
                    textBlocks = if (erasedTextsAny) remainingTexts else s.textBlocks,
                    shapes = if (erasedShapesAny) remainingShapes else s.shapes,
                    stickers = if (erasedStickersAny) remainingStickers else s.stickers,
                    images = if (erasedImagesAny) remainingImages else s.images,
                    selectedTextBlockId = if (erasedTextsAny && remainingTexts.none { it.id == s.selectedTextBlockId }) null else s.selectedTextBlockId,
                    selectedShapeId = if (erasedShapesAny && remainingShapes.none { it.id == s.selectedShapeId }) null else s.selectedShapeId,
                    selectedStickerId = if (erasedStickersAny && remainingStickers.none { it.id == s.selectedStickerId }) null else s.selectedStickerId,
                    selectedImageId = if (erasedImagesAny && remainingImages.none { it.id == s.selectedImageId }) null else s.selectedImageId
                )
            }
        }
    }

    /**
     * Silgi segmentinin (from -> to, yarıçap = radius) herhangi bir açıda döndürülmüş
     * bir dikdörtgenle (centerX, centerY, width, height, rotationDegrees) çarpışıp çarpışmadığını test eder.
     */
    private fun segmentHitsRotatedRect(
        ax: Float, ay: Float,
        bx: Float, by: Float,
        centerX: Float, centerY: Float,
        width: Float, height: Float,
        rotationDegrees: Float,
        radius: Float
    ): Boolean {
        val negRad = Math.toRadians(-rotationDegrees.toDouble())
        val cosN = cos(negRad).toFloat()
        val sinN = sin(negRad).toFloat()

        val halfW = width * 0.5f + radius
        val halfH = height * 0.5f + radius

        // Segmentin başlangıç, orta ve bitiş noktalarını nesnenin yerel eksenine çevir
        val samples = arrayOf(
            ax to ay,
            (ax + bx) * 0.5f to (ay + by) * 0.5f,
            bx to by
        )
        for ((px, py) in samples) {
            val dx = px - centerX
            val dy = py - centerY
            val localX = dx * cosN - dy * sinN
            val localY = dx * sinN + dy * cosN
            if (abs(localX) <= halfW && abs(localY) <= halfH) {
                return true
            }
        }
        return false
    }

    private fun splitStrokePointsBySegment(
        points: List<StrokePoint>,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        radius: Float
    ): List<List<StrokePoint>> {
        if (points.isEmpty()) return emptyList()
        // Seyrek noktalı (düz/hızlı) çizgilerde bile yalnızca silginin değdiği kısmı kesmek için alt örnekleme
        val maxStep = (radius * 0.45f).coerceIn(3f, 14f)
        val densePoints = ArrayList<StrokePoint>(points.size * 2)
        densePoints.add(points.first())
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val dist = kotlin.math.hypot(curr.x - prev.x, curr.y - prev.y)
            if (dist > maxStep) {
                val steps = (dist / maxStep).toInt().coerceIn(2, 48)
                for (s in 1 until steps) {
                    val t = s.toFloat() / steps.toFloat()
                    densePoints.add(
                        StrokePoint(
                            x = prev.x + (curr.x - prev.x) * t,
                            y = prev.y + (curr.y - prev.y) * t,
                            timestamp = prev.timestamp + ((curr.timestamp - prev.timestamp) * t).toLong(),
                            pressure = prev.pressure + (curr.pressure - prev.pressure) * t
                        )
                    )
                }
            }
            densePoints.add(curr)
        }

        val result = mutableListOf<List<StrokePoint>>()
        var current = mutableListOf<StrokePoint>()
        val radiusSq = radius * radius

        for (p in densePoints) {
            if (pointToSegmentDistSq(p.x, p.y, ax, ay, bx, by) <= radiusSq) {
                if (current.size >= 2) {
                    result.add(current)
                }
                current = mutableListOf()
            } else {
                current.add(p)
            }
        }
        if (current.size >= 2) {
            result.add(current)
        }
        return result
    }

    private fun pointToSegmentDistSq(
        px: Float, py: Float,
        ax: Float, ay: Float,
        bx: Float, by: Float
    ): Float {
        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-4f) {
            val ex = px - ax
            val ey = py - ay
            return ex * ex + ey * ey
        }
        val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = ax + t * dx
        val projY = ay + t * dy
        val ex = px - projX
        val ey = py - projY
        return ex * ex + ey * ey
    }

    fun onEraseGestureFinished() {
        eraseGestureOriginalIndices = null
        val hadPrecision = didPrecisionEraseThisGesture
        val beforePrecision = precisionEraseBeforeStrokes
        val beforePrecisionTexts = precisionEraseBeforeTextBlocks
        didPrecisionEraseThisGesture = false
        precisionEraseBeforeStrokes = null
        precisionEraseBeforeTextBlocks = null

        val hasAnyUndoable = pendingErasedStrokes.isNotEmpty() ||
            pendingErasedTextBlocks.isNotEmpty() ||
            pendingErasedShapes.isNotEmpty() ||
            pendingErasedStickers.isNotEmpty() ||
            pendingErasedImages.isNotEmpty()

        val shouldAutoReturnToPrevious = (_uiState.value.eraserSettings.autoDeselect || _uiState.value.eraserAutoDeselect) &&
            _uiState.value.activeTool == DrawingTool.ERASER
        val returnTool = _uiState.value.previousTool.takeIf { it != DrawingTool.ERASER } ?: DrawingTool.PEN

        if (hadPrecision && (beforePrecision != null || beforePrecisionTexts != null)) {
            undoStack.addLast(
                CanvasAction.PrecisionErase(
                    beforeStrokes = beforePrecision ?: _uiState.value.strokes,
                    afterStrokes = _uiState.value.strokes,
                    beforeTextBlocks = beforePrecisionTexts,
                    afterTextBlocks = if (beforePrecisionTexts != null) _uiState.value.textBlocks else null
                )
            )
            redoStack.clear()
        }

        if (hasAnyUndoable) {
            undoStack.addLast(
                CanvasAction.EraseUniversal(
                    removedStrokes = pendingErasedStrokes.toList(),
                    removedTextBlocks = pendingErasedTextBlocks.toList(),
                    removedShapes = pendingErasedShapes.toList(),
                    removedStickers = pendingErasedStickers.toList(),
                    removedImages = pendingErasedImages.toList()
                )
            )
            pendingErasedStrokes.clear()
            pendingErasedTextBlocks.clear()
            pendingErasedShapes.clear()
            pendingErasedStickers.clear()
            pendingErasedImages.clear()
            redoStack.clear()
            _uiState.update {
                it.copy(
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = false,
                    activeTool = if (shouldAutoReturnToPrevious) returnTool else it.activeTool
                )
            }
            scheduleAutoSave()
        } else {
            _uiState.update {
                it.copy(
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = if (hadPrecision) false else it.canRedo,
                    activeTool = if (shouldAutoReturnToPrevious) returnTool else it.activeTool
                )
            }
            if (hadPrecision) {
                scheduleAutoSave()
            }
        }
    }

    /**
     * Kement Silgisi (`EraserMode.LASSO`): Çizilen kapalı kement alanı içindeki veya kenarıyla
     * kesişen tüm düzenlenebilir katman vuruşlarını tek bir Undo adımı (`CanvasAction.EraseStrokes`)
     * olarak siler. `eraserHighlighterOnly` açıkken yalnızca `PenType.HIGHLIGHTER` vuruşlarını siler.
     */
    fun eraseByLasso(polygonPoints: List<Offset>) {
        val state = _uiState.value
        val shouldAutoReturnToPrevious = (state.eraserSettings.autoDeselect || state.eraserAutoDeselect) &&
            state.activeTool == DrawingTool.ERASER
        val returnTool = state.previousTool.takeIf { it != DrawingTool.ERASER } ?: DrawingTool.PEN

        if (polygonPoints.size < 3) {
            if (shouldAutoReturnToPrevious) {
                _uiState.update { it.copy(activeTool = returnTool) }
            }
            return
        }

        val highlighterOnly = state.eraserSettings.highlighterOnly || state.eraserHighlighterOnly
        val hitStrokeIds = LassoTool.findStrokeIdsInPolygon(
            polygon = polygonPoints,
            strokes = state.strokes,
            layers = state.layers,
            highlighterOnly = highlighterOnly
        )

        if (hitStrokeIds.isEmpty()) {
            if (shouldAutoReturnToPrevious) {
                _uiState.update { it.copy(activeTool = returnTool) }
            }
            return
        }

        val removedIndexed = ArrayList<IndexedStroke>(hitStrokeIds.size)
        val remainingStrokes = ArrayList<DrawingStroke>(state.strokes.size)
        state.strokes.forEachIndexed { index, stroke ->
            if (stroke.id in hitStrokeIds) {
                removedIndexed.add(IndexedStroke(index = index, stroke = stroke))
                pendingAutoConvertStrokeIds.remove(stroke.id)
            } else {
                remainingStrokes.add(stroke)
            }
        }

        undoStack.addLast(CanvasAction.EraseStrokes(removedStrokes = removedIndexed))
        redoStack.clear()
        _uiState.update { s ->
            s.copy(
                strokes = remainingStrokes,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                activeTool = if (shouldAutoReturnToPrevious) returnTool else s.activeTool
            )
        }
        scheduleAutoSave()
    }

    // --- Undo & Redo ---

    fun undo() {
        autoConvertJob?.cancel()
        manualConvertJob?.cancel()
        pendingAutoConvertStrokeIds.clear()
        val action = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(action)

        _uiState.update { state ->
            when (action) {
                is CanvasAction.AddStroke -> state.copy(
                    strokes = state.strokes.filterNot { it.id == action.stroke.id },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.EraseStrokes -> state.copy(
                    strokes = restoreIndexedStrokes(state.strokes, action.removedStrokes),
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.EraseUniversal -> state.copy(
                    strokes = restoreIndexedStrokes(state.strokes, action.removedStrokes),
                    textBlocks = state.textBlocks + action.removedTextBlocks,
                    shapes = state.shapes + action.removedShapes,
                    stickers = state.stickers + action.removedStickers,
                    images = state.images + action.removedImages,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.ConvertToText -> state.copy(
                    strokes = restoreIndexedStrokes(state.strokes, action.removedStrokes),
                    textBlocks = state.textBlocks.filterNot { it.id == action.addedBlock.id },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.EditTextBlock -> state.copy(
                    textBlocks = state.textBlocks.map {
                        if (it.id == action.blockId) it.copy(text = action.previousText) else it
                    },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.MoveTextBlock -> state.copy(
                    textBlocks = state.textBlocks.map {
                        if (it.id == action.blockId) it.copy(x = action.previousX, y = action.previousY) else it
                    },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.DeleteTextBlock -> {
                    val mutable = state.textBlocks.toMutableList()
                    mutable.add(action.index.coerceIn(0, mutable.size), action.block)
                    state.copy(
                        textBlocks = mutable.toList(),
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty()
                    )
                }
                is CanvasAction.AddSticker -> state.copy(
                    stickers = state.stickers.filterNot { it.id == action.sticker.id },
                    selectedStickerId = if (state.selectedStickerId == action.sticker.id) null else state.selectedStickerId,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.DeleteSticker -> {
                    val mutable = state.stickers.toMutableList()
                    mutable.add(action.index.coerceIn(0, mutable.size), action.sticker)
                    state.copy(
                        stickers = mutable.toList(),
                        selectedStickerId = action.sticker.id,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty()
                    )
                }
                is CanvasAction.AddTape -> state.copy(
                    tapes = state.tapes.filterNot { it.id == action.tape.id },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.DeleteTape -> state.copy(
                    tapes = state.tapes + action.tape,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.PrecisionErase -> state.copy(
                    strokes = action.beforeStrokes,
                    textBlocks = action.beforeTextBlocks ?: state.textBlocks,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.ClearCanvas -> state.copy(
                    strokes = action.previousStrokes,
                    textBlocks = action.previousTextBlocks,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            }
        }
        scheduleAutoSave()
    }

    fun redo() {
        autoConvertJob?.cancel()
        manualConvertJob?.cancel()
        pendingAutoConvertStrokeIds.clear()
        val action = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(action)

        _uiState.update { state ->
            when (action) {
                is CanvasAction.AddStroke -> state.copy(
                    strokes = state.strokes + action.stroke,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.EraseStrokes -> {
                    val ids = action.removedStrokes.mapTo(HashSet()) { it.stroke.id }
                    state.copy(
                        strokes = state.strokes.filterNot { it.id in ids },
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty()
                    )
                }
                is CanvasAction.EraseUniversal -> {
                    val strokeIds = action.removedStrokes.mapTo(HashSet()) { it.stroke.id }
                    val textIds = action.removedTextBlocks.mapTo(HashSet()) { it.id }
                    val shapeIds = action.removedShapes.mapTo(HashSet()) { it.id }
                    val stickerIds = action.removedStickers.mapTo(HashSet()) { it.id }
                    val imageIds = action.removedImages.mapTo(HashSet()) { it.id }
                    state.copy(
                        strokes = state.strokes.filterNot { it.id in strokeIds },
                        textBlocks = state.textBlocks.filterNot { it.id in textIds },
                        shapes = state.shapes.filterNot { it.id in shapeIds },
                        stickers = state.stickers.filterNot { it.id in stickerIds },
                        images = state.images.filterNot { it.id in imageIds },
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty()
                    )
                }
                is CanvasAction.ConvertToText -> {
                    val ids = action.removedStrokes.mapTo(HashSet()) { it.stroke.id }
                    state.copy(
                        strokes = state.strokes.filterNot { it.id in ids },
                        textBlocks = state.textBlocks + action.addedBlock,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty()
                    )
                }
                is CanvasAction.EditTextBlock -> state.copy(
                    textBlocks = state.textBlocks.map {
                        if (it.id == action.blockId) it.copy(text = action.newText) else it
                    },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.MoveTextBlock -> state.copy(
                    textBlocks = state.textBlocks.map {
                        if (it.id == action.blockId) it.copy(x = action.newX, y = action.newY) else it
                    },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.DeleteTextBlock -> state.copy(
                    textBlocks = state.textBlocks.filterNot { it.id == action.block.id },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.AddSticker -> state.copy(
                    stickers = state.stickers + action.sticker,
                    selectedStickerId = action.sticker.id,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.DeleteSticker -> state.copy(
                    stickers = state.stickers.filterNot { it.id == action.sticker.id },
                    selectedStickerId = if (state.selectedStickerId == action.sticker.id) null else state.selectedStickerId,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.AddTape -> state.copy(
                    tapes = state.tapes + action.tape,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.DeleteTape -> state.copy(
                    tapes = state.tapes.filterNot { it.id == action.tape.id },
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.PrecisionErase -> state.copy(
                    strokes = action.afterStrokes,
                    textBlocks = action.afterTextBlocks ?: state.textBlocks,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
                is CanvasAction.ClearCanvas -> state.copy(
                    strokes = emptyList(),
                    textBlocks = emptyList(),
                    selectedTextBlockId = null,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            }
        }
        scheduleAutoSave()
    }

    private fun restoreIndexedStrokes(
        currentStrokes: List<DrawingStroke>,
        removedStrokes: List<IndexedStroke>
    ): List<DrawingStroke> {
        val mutable = currentStrokes.toMutableList()
        removedStrokes.sortedBy { it.index }.forEach { indexed ->
            mutable.add(indexed.index.coerceIn(0, mutable.size), indexed.stroke)
        }
        return mutable.toList()
    }

    // --- Araç ve Kağıt Ayarları ---

    // --- Çalışma Bandı (Tape / Ezber Kapatma Şeridi) & Akıllı İçerik Gece Efekti ---

    fun addTape(tape: com.inknote.app.model.NoteTape) {
        if (!_uiState.value.canDrawOnActiveLayer) return
        val stamped = tape.copy(layerId = _uiState.value.activeLayerId)
        undoStack.addLast(CanvasAction.AddTape(stamped))
        redoStack.clear()
        _uiState.update {
            it.copy(
                tapes = it.tapes + stamped,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    fun toggleTapeAt(worldPos: Offset): Boolean {
        val state = _uiState.value
        val visibleLayerIds = state.layers.filter { it.isVisible }.mapTo(HashSet()) { it.id }
        val hit = state.tapes.lastOrNull { t ->
            t.layerId in visibleLayerIds && t.hitTest(worldPos.x, worldPos.y, extraPadPx = 10f / _liveTransform.value.scale)
        } ?: return false
        _uiState.update { s ->
            s.copy(
                tapes = s.tapes.map { if (it.id == hit.id) it.copy(isRevealed = !it.isRevealed) else it }
            )
        }
        scheduleAutoSave()
        return true
    }

    fun revealOrHideAllTapes(reveal: Boolean) {
        _uiState.update { s ->
            s.copy(
                tapes = s.tapes.map { it.copy(isRevealed = reveal) },
                statusMessage = if (reveal) "Tüm çalışma bantları açıldı" else "Tüm çalışma bantları kapatıldı"
            )
        }
        scheduleAutoSave()
    }

    fun setTapeColor(color: Color) {
        _uiState.update { it.copy(activeTapeColor = color, activeTool = DrawingTool.TAPE) }
    }

    fun setTapeThickness(thicknessPx: Float) {
        _uiState.update { it.copy(activeTapeThicknessPx = thicknessPx.coerceIn(22f, 96f), activeTool = DrawingTool.TAPE) }
    }

    // --- Anahat (Outline / İçindekiler) & OCR Metin Bloğu Ekleme ---

    fun addOutlineItem(pageIndex: Int, title: String) {
        val state = _uiState.value
        val nid = state.noteId
        if (nid.isBlank() || title.isBlank()) return
        val item = com.inknote.app.data.preferences.NoteOutlineItem(
            pageIndex = pageIndex.coerceAtLeast(0),
            title = title.trim()
        )
        val updated = state.noteOutlines + item
        _uiState.update { it.copy(noteOutlines = updated, statusMessage = "Anahat başlığı eklendi") }
        viewModelScope.launch { settingsStore.setNoteOutlines(nid, updated) }
    }

    fun deleteOutlineItem(itemId: String) {
        val state = _uiState.value
        val nid = state.noteId
        if (nid.isBlank()) return
        val updated = state.noteOutlines.filterNot { it.id == itemId }
        _uiState.update { it.copy(noteOutlines = updated) }
        viewModelScope.launch { settingsStore.setNoteOutlines(nid, updated) }
    }

    fun insertOcrTextBlock(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val state = _uiState.value
        val centerWorld = _liveTransform.value.screenToWorld(
            Offset(currentCanvasWidthPx * 0.35f, currentCanvasHeightPx * 0.35f)
        )
        val (clampedX, clampedBoxW) = clampTextBlockHorizontalBounds(
            x = centerWorld.x,
            boxWidth = 0f,
            pageFormat = state.pageFormat,
            minWidth = ConvertedTextBlock.MIN_INITIAL_BOX_WIDTH_PX
        )
        val block = ConvertedTextBlock(
            text = clean,
            x = clampedX,
            y = centerWorld.y.coerceAtLeast(0f),
            color = if (state.paperTheme.isDark) Color.White else Color(0xFF1A1D24),
            fontSize = 24f,
            fontFamilyName = state.selectedFont.name,
            boxWidth = clampedBoxW,
            layerId = state.activeLayerId
        )
        _uiState.update {
            it.copy(
                textBlocks = it.textBlocks + block,
                selectedTextBlockId = block.id,
                statusMessage = "OCR metni nota eklendi"
            )
        }
        scheduleAutoSave()
    }

    fun selectTool(tool: DrawingTool) {
        _uiState.update {
            it.copy(
                activeTool = tool,
                previousTool = resolvePreviousTool(it.activeTool, it.previousTool, tool),
                isAudioListenMode = false,
                lassoSelection = if (tool == DrawingTool.LASSO) it.lassoSelection else null,
                selectedTextBlockId = null,
                selectedImageId = null,
                selectedShapeId = null,
                selectedStickerId = null
            )
        }
    }

    fun selectPenType(penType: PenType) {
        _uiState.update {
            it.copy(
                selectedPenType = penType,
                activeTool = DrawingTool.PEN,
                previousTool = DrawingTool.PEN,
                isAudioListenMode = false,
                lassoSelection = null,
                selectedTextBlockId = null,
                selectedImageId = null,
                selectedShapeId = null,
                selectedStickerId = null
            )
        }
    }

    fun selectPaperStyle(style: PaperStyle) { _uiState.update { it.copy(paperStyle = style) }; scheduleAutoSave() }

    fun selectPaperTheme(theme: PaperTheme) {
        _uiState.update { state ->
            state.copy(
                paperTheme = theme,
                penSettingsMap = adaptPenColorsForTheme(state.penSettingsMap, theme.isDark)
            )
        }
        scheduleAutoSave()
    }

    fun selectPaperSpacing(spacing: PaperSpacing) {
        _uiState.update { it.copy(paperSpacing = spacing, customLineSpacingDp = spacing.spacingDp.value) }
        scheduleAutoSave()
    }

    fun setCustomLineSpacingDp(spacingDp: Float) {
        val clamped = spacingDp.coerceIn(14f, 64f)
        val nearest = PaperSpacing.entries.minByOrNull { abs(it.spacingDp.value - clamped) } ?: PaperSpacing.MEDIUM
        _uiState.update { it.copy(paperSpacing = nearest, customLineSpacingDp = clamped) }
        scheduleAutoSave()
    }
    fun toggleMarginLine() { _uiState.update { it.copy(showMarginLine = !it.showMarginLine) }; scheduleAutoSave() }
    fun openPageSettings() { _uiState.update { it.copy(showPageSettingsSheet = true) } }
    fun dismissPageSettings() { _uiState.update { it.copy(showPageSettingsSheet = false) } }

    fun requestClearCanvas() {
        if (!_uiState.value.hasCanvasContent) return
        _uiState.update { it.copy(showClearConfirmDialog = true) }
    }

    fun dismissClearDialog() { _uiState.update { it.copy(showClearConfirmDialog = false) } }

    fun confirmClearCanvas() {
        autoConvertJob?.cancel()
        pendingAutoConvertStrokeIds.clear()
        excludedFromAutoConvertStrokeIds.clear()
        val state = _uiState.value
        if (state.strokes.isNotEmpty() || state.textBlocks.isNotEmpty()) {
            undoStack.addLast(CanvasAction.ClearCanvas(state.strokes, state.textBlocks))
            redoStack.clear()
        }
        _uiState.update {
            it.copy(
                strokes = emptyList(),
                textBlocks = emptyList(),
                images = emptyList(),
                shapes = emptyList(),
                stickers = emptyList(),
                lassoSelection = null,
                selectedTextBlockId = null,
                selectedImageId = null,
                selectedShapeId = null,
                selectedStickerId = null,
                editingTextBlock = null,
                showClearConfirmDialog = false,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleAutoSave()
    }

    override fun onCleared() {
        super.onCleared()
        autoConvertJob?.cancel()
        autoSaveJob?.cancel()
        backgroundIndexJob?.cancel()
        recognitionManager.close()
        audioManager.release()
    }

    companion object {
        private const val AUTO_CONVERT_DEBOUNCE_MS = 1200L
        private const val AUTO_SAVE_DEBOUNCE_MS = 1500L
        private const val FLOATING_TOOLBAR_INSET_DP = 76f
    }
}
