package com.inknote.app.viewmodel

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.inknote.app.audio.AudioSyncState
import com.inknote.app.data.preferences.GridSnapStrength
import com.inknote.app.data.preferences.NoteStickyNote
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.AudioRecordingItem
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.DrawingTool
import com.inknote.app.model.EraserSettings
import com.inknote.app.model.LassoFilter
import com.inknote.app.model.LassoSettings
import com.inknote.app.model.LassoShapeMode
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.model.PenSettings
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeSettings
import com.inknote.app.model.ToolbarDockPosition
import com.inknote.app.recognition.RecognitionModelState
import com.inknote.app.tools.LassoSelection

/**
 * Editör ekranının tek kaynaklı (Single Source of Truth) değişmez UI durumu.
 */
@Immutable
data class DrawingUiState(
    val noteId: String = "",
    val notebookId: String = "",
    val noteTitle: String = "Adsız Not",
    val isNoteLoaded: Boolean = false,
    val isSaving: Boolean = false,
    val isExportingPdf: Boolean = false,
    val showRenameNoteDialog: Boolean = false,
    val strokes: List<DrawingStroke> = emptyList(),
    val textBlocks: List<ConvertedTextBlock> = emptyList(),
    val images: List<NoteImage> = emptyList(),
    val shapes: List<NoteShape> = emptyList(),
    val stickers: List<NoteSticker> = emptyList(),
    val tapes: List<NoteTape> = emptyList(),
    val activeTapeColor: Color = NoteTape.Palette.first(),
    val activeTapeThicknessPx: Float = 44f,
    val audioRecordings: List<AudioRecordingItem> = emptyList(),
    val layers: List<CanvasLayer> = listOf(CanvasLayer.defaultLayer()),
    val activeLayerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    val backgroundImages: List<PageBackgroundImage> = emptyList(),
    val pageFormat: PageFormat = PageFormat.INFINITE,
    val pageCount: Int = 1,
    val pageOverrides: Map<Int, com.inknote.app.data.preferences.PageTemplateOverride> = emptyMap(),
    val transform: CanvasTransformState = CanvasTransformState(),
    val selectedTextBlockId: String? = null,
    val editingTextBlock: ConvertedTextBlock? = null,
    val selectedImageId: String? = null,
    val selectedShapeId: String? = null,
    val selectedStickerId: String? = null,
    val lassoSelection: LassoSelection? = null,
    val isRecoloringLasso: Boolean = false,
    val isPickingShapeColor: Boolean = false,
    val colorPickerTargetPen: PenType? = null,
    val audioState: AudioSyncState = AudioSyncState(),
    val isAudioListenMode: Boolean = false,
    val activeTool: DrawingTool = DrawingTool.PEN,
    val previousTool: DrawingTool = DrawingTool.PEN,
    val selectedPenType: PenType = PenType.BALLPOINT,
    val penSettingsMap: Map<PenType, PenSettings> = PenSettings.defaultMap(),
    val eraserSettings: EraserSettings = EraserSettings(),
    val eraserHighlighterOnly: Boolean = false,
    val eraserAutoDeselect: Boolean = false,
    val lassoSettings: LassoSettings = LassoSettings(),
    val lassoShapeMode: LassoShapeMode = LassoShapeMode.FREEHAND,
    val lassoFilter: LassoFilter = LassoFilter(),
    val shapeSettings: ShapeSettings = ShapeSettings(),
    val recentCustomColors: List<Color> = emptyList(),
    val paperStyle: PaperStyle = PaperStyle.GRID,
    val paperTheme: PaperTheme = PaperTheme.CLASSIC_WHITE,
    val paperSpacing: PaperSpacing = PaperSpacing.MEDIUM,
    val customLineSpacingDp: Float = PaperSpacing.MEDIUM.spacingDp.value,
    val showMarginLine: Boolean = true,
    /** Varsayılan KAPALI: Parmakla sürükleme sayfayı kaydırır, yalnızca aktif kalem (Stylus) çizer. */
    val allowFingerDrawing: Boolean = false,
    val freePaperMove: Boolean = false,
    val isZoomLocked: Boolean = false,
    val isReadingMode: Boolean = false,
    val stylusButtonShortcut: com.inknote.app.data.preferences.StylusButtonShortcut =
        com.inknote.app.data.preferences.StylusButtonShortcut.ERASER,
    val stylusPressureEnabled: Boolean = true,
    val stylusPressureCurve: com.inknote.app.data.preferences.StylusPressureCurve =
        com.inknote.app.data.preferences.StylusPressureCurve.BALANCED,
    val stylusPressureStrength: Float = 1.0f,
    val stylusHoverCursorEnabled: Boolean = true,
    val scribbleToEraseEnabled: Boolean = true,
    val isAutoConvertEnabled: Boolean = false,
    val gridSnapStrength: GridSnapStrength = GridSnapStrength.STANDARD,
    val useAutoFontSize: Boolean = true,
    val manualFontSizeSp: Float = 26f,
    val isRecognizing: Boolean = false,
    val recognitionModelState: RecognitionModelState = RecognitionModelState.Idle,
    val availableFonts: List<AppFontOption> = AppFontOption.BuiltInFonts,
    val selectedFont: AppFontOption = AppFontOption.BuiltInFonts.first(),
    val statusMessage: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val showClearConfirmDialog: Boolean = false,
    val showPageSettingsSheet: Boolean = false,
    val showLayersSheet: Boolean = false,
    val showColorPickerDialog: Boolean = false,
    val showPageThumbnailsSheet: Boolean = false,
    val showStickerSheet: Boolean = false,
    val showAudioRecordingsSheet: Boolean = false,
    val bookmarkedPages: Set<Int> = emptySet(),
    val stickyNotes: List<NoteStickyNote> = emptyList(),
    val noteTags: List<String> = emptyList(),
    val noteOutlines: List<com.inknote.app.data.preferences.NoteOutlineItem> = emptyList(),
    val toolbarDockPosition: ToolbarDockPosition = ToolbarDockPosition.TOP,
    val toolbarCompactMode: Boolean = false,
    val toolbarPosXFrac: Float = -1f,
    val toolbarPosYFrac: Float = -1f,
    val hiddenToolbarTools: Set<String> = emptySet(),
    val pageScrollDirection: PageScrollDirection = PageScrollDirection.VERTICAL,
    val pageTurnSoundEnabled: Boolean = true
) {
    /** Aktif kalemin kendi ayarları (renk, kalınlık, hassasiyet, opaklık vb.). */
    val activePenSettings: PenSettings
        get() = penSettingsMap[selectedPenType] ?: PenSettings.defaultMap().getValue(selectedPenType)

    val selectedColor: Color
        get() = activePenSettings.color

    val effectiveStrokeWidthPx: Float
        get() = activePenSettings.strokeWidth

    val activeLayer: CanvasLayer?
        get() = layers.firstOrNull { it.id == activeLayerId }

    val canDrawOnActiveLayer: Boolean
        get() = activeLayer?.let { it.isVisible && !it.isLocked } ?: true

    val hasConvertibleStrokes: Boolean
        get() {
            val visibleLayerIds = layers.filter { it.isVisible && !it.isLocked }.mapTo(HashSet()) { it.id }
            return strokes.any { it.penType != PenType.HIGHLIGHTER && it.layerId in visibleLayerIds }
        }

    val hasCanvasContent: Boolean
        get() = strokes.isNotEmpty() || textBlocks.isNotEmpty() || images.isNotEmpty() || shapes.isNotEmpty() || stickers.isNotEmpty()
}
