package com.inknote.app.ui.canvas

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.inknote.app.audio.AudioSyncState
import com.inknote.app.data.preferences.PageTemplateOverride
import com.inknote.app.data.preferences.StylusPressureCurve
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.DrawingTool
import com.inknote.app.model.EraserMode
import com.inknote.app.model.LassoMode
import com.inknote.app.model.LassoShapeMode
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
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
import com.inknote.app.model.StrokePoint
import com.inknote.app.tools.LassoSelection
import com.inknote.app.ui.components.LassoLiveTransform
import com.inknote.app.ui.components.VirtualRulerState

/**
 * R4: Tuvalin sayfa içeriği, katmanlar, ses senkronu, kement seçimi ve okuma yönü durumu.
 * `@Immutable` işaretlemesi Compose derleyicisinin gereksiz recomposition'ları atlamasını sağlar.
 */
@Immutable
data class CanvasContentState(
    val strokes: List<DrawingStroke>,
    val shapes: List<NoteShape>,
    val tapes: List<NoteTape> = emptyList(),
    val layers: List<CanvasLayer>,
    val activeLayerId: String,
    val canDrawOnActiveLayer: Boolean,
    val backgroundImages: List<PageBackgroundImage>,
    val lockedImages: List<NoteImage> = emptyList(),
    val pageFormat: PageFormat,
    val pageCount: Int,
    val pageOverrides: Map<Int, PageTemplateOverride> = emptyMap(),
    val audioState: AudioSyncState,
    val isAudioListenMode: Boolean,
    val lassoSelection: LassoSelection? = null,
    val liveLassoTransform: LassoLiveTransform? = null,
    val rulerState: VirtualRulerState = VirtualRulerState(),
    val isReadingMode: Boolean = false,
    val pageScrollDirection: PageScrollDirection = PageScrollDirection.VERTICAL,
    val currentPageIndex: Int = 0
)

/**
 * R4: Aktif çizim aracı, kalem/silgi/kement/şekil ayarları ve stylus giriş yapılandırması.
 */
@Immutable
data class CanvasToolConfig(
    val activeTool: DrawingTool,
    val penType: PenType,
    val penSettings: PenSettings,
    val shapeSettings: ShapeSettings,
    val activeTapeColor: Color = NoteTape.Palette.first(),
    val activeTapeThicknessPx: Float = 44f,
    val eraserSizePx: Float,
    val eraserPressureSensitive: Boolean = false,
    val eraserMode: EraserMode = EraserMode.PRECISION,
    val lassoMode: LassoMode = LassoMode.FREEHAND,
    val lassoShapeMode: LassoShapeMode? = null,
    val allowFingerDrawing: Boolean,
    val stylusPressureEnabled: Boolean = true,
    val stylusPressureCurve: StylusPressureCurve = StylusPressureCurve.BALANCED,
    val stylusPressureStrength: Float = 1.0f,
    val stylusHoverCursorEnabled: Boolean = true,
    val scribbleToEraseEnabled: Boolean = true,
    val isAutoConvertEnabled: Boolean = false
)

/**
 * R4: Kağıt stili, teması, satır/ızgara aralığı ve kenar boşluğu çizgisi ayarları.
 */
@Immutable
data class CanvasPaperConfig(
    val paperStyle: PaperStyle,
    val paperTheme: PaperTheme,
    val isAppDarkTheme: Boolean = false,
    val paperSpacing: PaperSpacing,
    val customLineSpacingDp: Float = paperSpacing.spacingDp.value,
    val showMarginLine: Boolean
)

/**
 * R4: Tuvalin tüm kullanıcı etkileşim geri çağrıları (stabil callback grubu).
 */
@Immutable
data class CanvasInteractions(
    val onTransformGesture: (centroid: Offset, panChange: Offset, zoomChange: Float) -> Unit,
    val onStrokeStarted: () -> Unit,
    val onStrokeCompleted: (DrawingStroke) -> Unit,
    val onScribbleErase: (List<StrokePoint>) -> Boolean = { false },
    val onShapeCompleted: (NoteShape) -> Unit,
    val onSelectShapeAt: (Offset) -> Boolean,
    val onTapeCompleted: (NoteTape) -> Unit = {},
    val onToggleTapeAt: (Offset) -> Boolean = { false },
    val onRevealLockedImage: (String) -> Unit = {},
    val onEraseSegment: (fromX: Float, fromY: Float, toX: Float, toY: Float, pressure: Float) -> Unit,
    val onEraseFinished: () -> Unit,
    val onEraseByLasso: (List<Offset>) -> Unit = {},
    val onLassoPolygonCompleted: (List<Offset>) -> Unit,
    val onAudioTap: (Offset) -> Unit,
    val onToggleEraserShortcut: () -> Unit,
    val onHorizontalSwipeProgress: (Float) -> Unit = {},
    val onHorizontalSwipeEnd: (commitDelta: Int) -> Unit = {}
)
