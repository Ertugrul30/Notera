package com.inknote.app.ui.components

import com.inknote.app.ui.components.toolbar.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.inknote.app.model.StrokePoint
import com.inknote.app.ui.canvas.WatercolorTextureEngine
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inknote.app.R
import com.inknote.app.data.preferences.GridSnapStrength
import com.inknote.app.data.preferences.ToolbarDockEdge
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.DashStyle
import com.inknote.app.model.DrawingTool
import com.inknote.app.model.EraserMode
import com.inknote.app.model.EraserSettings
import com.inknote.app.model.HighlighterColorOption
import com.inknote.app.model.LaserColorOption
import com.inknote.app.model.LaserMode
import com.inknote.app.model.NoteShape
import com.inknote.app.model.PenColorOption
import com.inknote.app.model.PenSettings
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeSettings
import com.inknote.app.model.ShapeType
import com.inknote.app.model.ToolbarDockPosition
import com.inknote.app.recognition.RecognitionModelState
import com.inknote.app.ui.canvas.PathBuilder
import com.inknote.app.ui.canvas.ShapeRenderer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * İstenen tam kalem sırası:
 * Dolma Kalem, Tükenmez Kalem, Fosforlu Kalem, Kurşun Kalem, Akışkan Kalem, Çizgi Kalemi, Lazer Kalem.
 */
private val OrderedPenTypes = listOf(
    PenType.FOUNTAIN,
    PenType.BALLPOINT,
    PenType.WATERCOLOR,
    PenType.HIGHLIGHTER,
    PenType.PENCIL,
    PenType.FLUID,
    PenType.DASHED_LINE,
    PenType.LASER
)

/**
 * Üst barın hemen altında, tuval üzerinde ortalanmış, `RoundedCornerShape(24.dp)`
 * gölgeli Yüzen Editör Araç Kapsülü:
 * - **Grup 1:** 7 Kalem Tipi (Ink-Tip Tinting + spring yükselme + `3.dp` renkli alt çizgi + kaleme özel Popover)
 * - **Grup 2:** Evrensel Silgi (Popover), Kement (Lasso), Şekil (Popover), Sticker, Fotoğraf
 * - **Grup 3:** `A→A` (Oto-Font) ve `A` (Font & Dönüşüm Ayarları Menüsü)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingEditorToolbar(
    activeTool: DrawingTool,
    selectedPenType: PenType,
    penSettingsMap: Map<PenType, PenSettings>,
    eraserSettings: EraserSettings,
    lassoSettings: com.inknote.app.model.LassoSettings = com.inknote.app.model.LassoSettings(),
    shapeSettings: ShapeSettings,
    availableFonts: List<AppFontOption>,
    selectedFont: AppFontOption,
    isAutoConvertEnabled: Boolean,
    useAutoFontSize: Boolean,
    manualFontSizeSp: Float,
    isRecognizing: Boolean,
    hasConvertibleStrokes: Boolean,
    recognitionModelState: RecognitionModelState,
    isDarkTheme: Boolean,
    hasCanvasContent: Boolean,
    colors: EditorChromeColors,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectPenType: (PenType) -> Unit,
    onUpdatePenSettings: (PenType, (PenSettings) -> PenSettings) -> Unit,
    onUpdateEraserSettings: ((EraserSettings) -> EraserSettings) -> Unit,
    onUpdateLassoSettings: ((com.inknote.app.model.LassoSettings) -> com.inknote.app.model.LassoSettings) -> Unit = {},
    onUpdateShapeSettings: ((ShapeSettings) -> ShapeSettings) -> Unit,
    onOpenColorPickerForPen: (PenType) -> Unit,
    onOpenColorPickerForShape: () -> Unit,
    onOpenStickerSheet: () -> Unit,
    onInsertImage: () -> Unit,
    onAddStickyNote: (() -> Unit)? = null,
    onToggleAutoConvert: () -> Unit,
    onSetAutoFontSize: (Boolean) -> Unit,
    onSetManualFontSize: (Float) -> Unit,
    onConvertNow: () -> Unit,
    onSelectFont: (AppFontOption) -> Unit,
    onImportCustomFont: () -> Unit,
    onDownloadTurkishModel: () -> Unit,
    onRequestClear: () -> Unit,
    dockPosition: ToolbarDockPosition = ToolbarDockPosition.TOP,
    dockEdge: ToolbarDockEdge = ToolbarDockEdge.fromToolbarDockPosition(dockPosition),
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    gridSnapStrength: GridSnapStrength = GridSnapStrength.STANDARD,
    onGridSnapStrengthChange: (GridSnapStrength) -> Unit = {},
    isCompactMode: Boolean = false,
    isDraggingFree: Boolean = false,
    onToggleCompactMode: () -> Unit = {},
    onDockDragStart: () -> Unit = {},
    onDockDragDelta: (Offset) -> Unit = {},
    onDockDragEnd: () -> Unit = {},
    onCycleDockPosition: () -> Unit = {},
    hiddenToolbarTools: Set<String> = emptySet(),
    onToggleToolbarItem: (String) -> Unit = {},
    activeTapeColor: Color = com.inknote.app.model.NoteTape.Palette.first(),
    activeTapeThicknessPx: Float = 44f,
    hasAnyTapes: Boolean = false,
    onSetTapeColor: (Color) -> Unit = {},
    onSetTapeThickness: (Float) -> Unit = {},
    onRevealAllTapes: () -> Unit = {},
    onHideAllTapes: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val surfaceBg by animateColorAsState(colors.toolbarBackground, tween(350), label = "floatingToolbarBg")
    val borderCol by animateColorAsState(
        targetValue = if (isDraggingFree) MaterialTheme.colorScheme.primary else colors.toolbarBorder,
        animationSpec = tween(220),
        label = "floatingToolbarBorder"
    )
    val dragLiftScale by animateFloatAsState(
        targetValue = if (isDraggingFree) 1.015f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "toolbarDragScale"
    )
    val dragAlpha by animateFloatAsState(
        targetValue = if (isDraggingFree) 0.94f else 1f,
        animationSpec = tween(160),
        label = "toolbarDragAlpha"
    )
    val isVertical = dockEdge.isVertical
    val popoverOffset = remember(dockEdge) { popoverOffsetFor(dockEdge) }
    val popoverOrigin = remember(dockEdge) { popoverTransformOriginFor(dockEdge) }
    val filteredPens = OrderedPenTypes.filterNot { it.name in hiddenToolbarTools }.ifEmpty { listOf(selectedPenType) }
    val visiblePenTypes = if (isCompactMode) listOf(selectedPenType) else filteredPens
    var showCustomizeDialog by remember { mutableStateOf(false) }
    val latestOnDragStart by rememberUpdatedState(onDockDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDockDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDockDragEnd)
    val latestOnCycleDock by rememberUpdatedState(onCycleDockPosition)
    val latestOnToggleCollapsed by rememberUpdatedState(onToggleCollapsed)

    var openPenPopover by remember { mutableStateOf<PenType?>(null) }
    var eraserPopoverExpanded by remember { mutableStateOf(false) }
    var lassoPopoverExpanded by remember { mutableStateOf(false) }
    var shapePopoverExpanded by remember { mutableStateOf(false) }
    var fontPopoverExpanded by remember { mutableStateOf(false) }

    val toolbarItems: @Composable () -> Unit = {
        // --- TUTAMAÇ (⋮⋮): Anında 1:1 sürükleyerek istediğin yere taşı / Tek tıkla Yatay↔Dikey çevir ---
        Box(
            modifier = Modifier
                .size(width = if (isVertical) 38.dp else 30.dp, height = if (isVertical) 30.dp else 38.dp)
                .clip(RoundedCornerShape(10.dp))
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startLocal = down.position
                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                if (dragging) {
                                    latestOnDragEnd()
                                } else {
                                    latestOnCycleDock()
                                }
                                break
                            }
                            val stepDelta = change.positionChange()
                            if (!dragging) {
                                val distFromStart = (change.position - startLocal).getDistance()
                                if (distFromStart > touchSlop) {
                                    dragging = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnDragStart()
                                    if (stepDelta != Offset.Zero) {
                                        latestOnDragDelta(stepDelta)
                                    }
                                    change.consume()
                                }
                            } else {
                                if (stepDelta != Offset.Zero) {
                                    latestOnDragDelta(stepDelta)
                                }
                                change.consume()
                            }
                        }
                    }
                }
                .semantics { contentDescription = "Araç Çubuğunu Taşı" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Araç Çubuğunu Taşı",
                tint = if (isDraggingFree) colors.toolbarAccent else colors.toolbarContentSecondary.copy(alpha = 0.78f),
                modifier = Modifier
                    .size(19.dp)
                    .graphicsLayer { rotationZ = if (isVertical) 90f else 0f }
            )
        }

        // --- GRUP 1: KALEM TİPLERİ (Kompakt modda sadece aktif kalem, tam modda 7 kalem) ---
        visiblePenTypes.forEach { penType ->
                val isSelected = activeTool == DrawingTool.PEN && selectedPenType == penType
                val settings = penSettingsMap[penType] ?: PenSettings.defaultMap().getValue(penType)

                Box {
                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) colors.toolbarActiveChip else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "penBg"
                    )
                    val bodyColor by animateColorAsState(
                        targetValue = if (isSelected) colors.toolbarContentPrimary else colors.toolbarContentSecondary,
                        label = "penBody"
                    )
                    val liftOffsetY by animateDpAsState(
                        targetValue = if (isSelected) (-3).dp else 0.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "penLift"
                    )

                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (isPressed) 0.92f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh
                        ),
                        label = "penPressScale"
                    )

                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 42.dp)
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(containerColor)
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    if (isSelected) {
                                        openPenPopover = penType
                                    } else {
                                        onSelectPenType(penType)
                                    }
                                },
                                onLongClick = {
                                    onSelectPenType(penType)
                                    openPenPopover = penType
                                }
                            )
                            .semantics { contentDescription = penType.label },
                        contentAlignment = Alignment.Center
                    ) {
                        InkTipPenIcon(
                            penType = penType,
                            inkColor = settings.color,
                            bodyColor = bodyColor,
                            modifier = Modifier
                                .offset(y = liftOffsetY)
                                .size(22.dp)
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isSelected,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.4f),
                            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.4f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(settings.color)
                                    .border(0.5.dp, Color(0x330F172A), RoundedCornerShape(2.dp))
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = openPenPopover == penType,
                        onDismissRequest = { openPenPopover = null },
                        offset = popoverOffset,
                        shape = RoundedCornerShape(24.dp),
                        containerColor = if (isDarkTheme) Color(0xFF282A2C) else Color.White,
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        AnimatedVisibility(
                            visible = openPenPopover == penType,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, transformOrigin = popoverOrigin),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, transformOrigin = popoverOrigin)
                        ) {
                            EditorPenPopoverContent(
                                penType = penType,
                                settings = settings,
                                isDarkTheme = isDarkTheme,
                                onUpdate = { transform -> onUpdatePenSettings(penType, transform) },
                                onOpenCustomColorPicker = {
                                    openPenPopover = null
                                    onOpenColorPickerForPen(penType)
                                }
                            )
                        }
                    }
                }
            }

            EditorToolbarDivider(borderCol, isVertical)

            // --- GRUP 2: Evrensel Silgi, Kement, Şekil, Sticker, Fotoğraf ---

            // 1. Evrensel Silgi (Aktifken tekrar basınca Silgi Popover'ı açılır)
            Box {
                val isEraserSelected = activeTool == DrawingTool.ERASER
                val bg by animateColorAsState(
                    targetValue = if (isEraserSelected) colors.toolbarActiveChip else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "eraserBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isEraserSelected) colors.toolbarAccent else colors.toolbarContentSecondary,
                    label = "eraserFg"
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(bg)
                        .combinedClickable(
                            onClick = {
                                if (isEraserSelected) {
                                    eraserPopoverExpanded = true
                                } else {
                                    onSelectTool(DrawingTool.ERASER)
                                }
                            },
                            onLongClick = {
                                onSelectTool(DrawingTool.ERASER)
                                eraserPopoverExpanded = true
                            }
                        )
                        .semantics { contentDescription = "Silgi" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = stringResource(R.string.tool_eraser),
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = eraserPopoverExpanded,
                    onDismissRequest = { eraserPopoverExpanded = false },
                    offset = popoverOffset,
                    shape = RoundedCornerShape(24.dp),
                    containerColor = if (isDarkTheme) Color(0xFF282A2C) else Color.White,
                    tonalElevation = 0.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    AnimatedVisibility(
                        visible = eraserPopoverExpanded,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, transformOrigin = popoverOrigin),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, transformOrigin = popoverOrigin)
                    ) {
                        EditorEraserPopoverContent(
                            settings = eraserSettings,
                            isDarkTheme = isDarkTheme,
                            hasCanvasContent = hasCanvasContent,
                            onUpdate = onUpdateEraserSettings,
                            onRequestClearPage = {
                                eraserPopoverExpanded = false
                                onRequestClear()
                            }
                        )
                    }
                }
            }

            // 2. Kement (Lasso) Seçme Aracı (Tek basım: seç, aktifken tekrar bas / basılı tut: Ayarlar)
            if ("TOOL_LASSO" !in hiddenToolbarTools) {
            Box {
                val isLassoSelected = activeTool == DrawingTool.LASSO
                var lassoPopoverExpanded by remember { mutableStateOf(false) }
                val bg by animateColorAsState(
                    targetValue = if (isLassoSelected) colors.toolbarActiveChip else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "lassoBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isLassoSelected) colors.toolbarAccent else colors.toolbarContentSecondary,
                    label = "lassoFg"
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(bg)
                        .combinedClickable(
                            onClick = {
                                if (isLassoSelected) {
                                    lassoPopoverExpanded = true
                                } else {
                                    onSelectTool(DrawingTool.LASSO)
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelectTool(DrawingTool.LASSO)
                                lassoPopoverExpanded = true
                            }
                        )
                        .semantics { contentDescription = "Kement Seçim Aracı" },
                    contentAlignment = Alignment.Center
                ) {
                    // Modern eğik kement (lasso) vektör ikonu: kesikli üst yay + akıcı düğüm ve kuyruk
                    Canvas(modifier = Modifier.size(21.dp)) {
                        val w = size.width
                        val h = size.height
                        val strokePx = 1.95.dp.toPx()
                        val loopPath = Path().apply {
                            moveTo(w * 0.24f, h * 0.56f)
                            cubicTo(
                                w * 0.06f, h * 0.34f,
                                w * 0.22f, h * 0.10f,
                                w * 0.56f, h * 0.12f
                            )
                            cubicTo(
                                w * 0.88f, h * 0.14f,
                                w * 0.94f, h * 0.44f,
                                w * 0.72f, h * 0.62f
                            )
                            cubicTo(
                                w * 0.56f, h * 0.74f,
                                w * 0.36f, h * 0.70f,
                                w * 0.24f, h * 0.56f
                            )
                        }
                        drawPath(
                            path = loopPath,
                            color = fg,
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(3.0.dp.toPx(), 2.2.dp.toPx()),
                                    0f
                                )
                            )
                        )
                        // Alt düğüm halkası ve zarif kuyruk ucu
                        val knotCenter = Offset(w * 0.44f, h * 0.70f)
                        drawCircle(
                            color = fg,
                            radius = 2.1.dp.toPx(),
                            center = knotCenter,
                            style = Stroke(width = strokePx * 0.95f)
                        )
                        val tailPath = Path().apply {
                            moveTo(knotCenter.x - 0.6.dp.toPx(), knotCenter.y + 1.8.dp.toPx())
                            quadraticTo(
                                w * 0.34f, h * 0.86f,
                                w * 0.18f, h * 0.90f
                            )
                        }
                        drawPath(
                            path = tailPath,
                            color = fg,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                DropdownMenu(
                    expanded = lassoPopoverExpanded,
                    onDismissRequest = { lassoPopoverExpanded = false },
                    offset = popoverOffset,
                    shape = RoundedCornerShape(24.dp),
                    containerColor = if (isDarkTheme) Color(0xFF282A2C) else Color.White,
                    tonalElevation = 0.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    AnimatedVisibility(
                        visible = lassoPopoverExpanded,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, transformOrigin = popoverOrigin),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, transformOrigin = popoverOrigin)
                    ) {
                        FreenotesLassoPopoverContent(
                            settings = lassoSettings,
                            onUpdate = onUpdateLassoSettings
                        )
                    }
                }
            }
            }

            // 3. Şekil Ekleme (Shape)
            if ("TOOL_SHAPE" !in hiddenToolbarTools) {
            Box {
                val isShapeSelected = activeTool == DrawingTool.SHAPE
                val bg by animateColorAsState(
                    targetValue = if (isShapeSelected) colors.toolbarActiveChip else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "shapeBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isShapeSelected) colors.toolbarAccent else colors.toolbarContentSecondary,
                    label = "shapeFg"
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(bg)
                        .combinedClickable(
                            onClick = {
                                if (isShapeSelected) {
                                    shapePopoverExpanded = true
                                } else {
                                    onSelectTool(DrawingTool.SHAPE)
                                    shapePopoverExpanded = true
                                }
                            },
                            onLongClick = {
                                onSelectTool(DrawingTool.SHAPE)
                                shapePopoverExpanded = true
                            }
                        )
                        .semantics { contentDescription = "Şekil Ekle" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Category,
                        contentDescription = "Şekil Ekle",
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = shapePopoverExpanded,
                    onDismissRequest = { shapePopoverExpanded = false },
                    offset = popoverOffset,
                    shape = RoundedCornerShape(24.dp),
                    containerColor = if (isDarkTheme) Color(0xFF282A2C) else Color.White,
                    tonalElevation = 0.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    AnimatedVisibility(
                        visible = shapePopoverExpanded,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, transformOrigin = popoverOrigin),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, transformOrigin = popoverOrigin)
                    ) {
                        EditorShapePopoverContent(
                            settings = shapeSettings,
                            isDarkTheme = isDarkTheme,
                            onUpdate = onUpdateShapeSettings,
                            onOpenCustomColorPicker = {
                                shapePopoverExpanded = false
                                onOpenColorPickerForShape()
                            }
                        )
                    }
                }
            }
            }

            // 3b. Çalışma Bandı (Tape / Ezber Kapatma Şeridi) + Popover
            if ("TOOL_TAPE" !in hiddenToolbarTools) {
                val isTapeSelected = activeTool == DrawingTool.TAPE
                var tapePopoverExpanded by remember { mutableStateOf(false) }
                val tapeBg by animateColorAsState(
                    if (isTapeSelected) colors.activeChipBackground else Color.Transparent,
                    tween(180),
                    label = "tapeBtnBg"
                )
                val tapeFg by animateColorAsState(
                    if (isTapeSelected) colors.toolbarAccent else colors.toolbarContentPrimary,
                    tween(180),
                    label = "tapeBtnFg"
                )
                Box {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(tapeBg)
                            .clickable {
                                if (isTapeSelected) {
                                    tapePopoverExpanded = true
                                } else {
                                    onSelectTool(DrawingTool.TAPE)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = "Çalışma Bandı",
                            tint = tapeFg,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = tapePopoverExpanded,
                        onDismissRequest = { tapePopoverExpanded = false },
                        offset = popoverOffset,
                        shape = RoundedCornerShape(22.dp),
                        containerColor = if (isDarkTheme) Color(0xFF282A2C) else Color.White,
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        EditorTapePopoverContent(
                            activeTapeColor = activeTapeColor,
                            activeTapeThicknessPx = activeTapeThicknessPx,
                            hasAnyTapes = hasAnyTapes,
                            onSetTapeColor = onSetTapeColor,
                            onSetTapeThickness = onSetTapeThickness,
                            onRevealAllTapes = onRevealAllTapes,
                            onHideAllTapes = onHideAllTapes,
                            onDismiss = { tapePopoverExpanded = false }
                        )
                    }
                }
            }

            // 4. Sticker, Fotoğraf, Yapışkan Not ve Font Dönüşüm araçları (Tam Modda görünür, özelleştirilebilir)
            if (!isCompactMode) {
                if ("TOOL_STICKER" !in hiddenToolbarTools) {
                    EditorToolButton(
                        icon = Icons.Rounded.EmojiEmotions,
                        contentDescription = "Çıkartmalar",
                        selected = false,
                        colors = colors,
                        onClick = onOpenStickerSheet
                    )
                }

                if ("TOOL_IMAGE" !in hiddenToolbarTools) {
                    EditorToolButton(
                        icon = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Fotoğraf Ekle",
                        selected = false,
                        colors = colors,
                        onClick = onInsertImage
                    )
                }

                if (onAddStickyNote != null && "TOOL_STICKY" !in hiddenToolbarTools) {
                    EditorToolButton(
                        icon = Icons.AutoMirrored.Rounded.StickyNote2,
                        contentDescription = "Yapışkan Not Ekle",
                        selected = false,
                        colors = colors,
                        onClick = onAddStickyNote
                    )
                }

                if ("TOOL_CONVERT" !in hiddenToolbarTools) {
                EditorToolbarDivider(borderCol, isVertical)

                // --- GRUP 3: TEK BUTON EL YAZISI -> FONT DÖNÜŞÜMÜ (Tek basım: Oto-Dönüşüm, Basılı tut: Font Ayarları) ---
                Box {
                    val fontBg by animateColorAsState(
                        targetValue = if (isAutoConvertEnabled || fontPopoverExpanded) colors.toolbarActiveChip else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "fontBtnBg"
                    )
                    val fontFg by animateColorAsState(
                        targetValue = if (isAutoConvertEnabled || fontPopoverExpanded) colors.toolbarAccent else colors.toolbarContentPrimary,
                        label = "fontBtnFg"
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(fontBg)
                            .combinedClickable(
                                onClick = onToggleAutoConvert,
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    fontPopoverExpanded = true
                                }
                            )
                            .semantics { contentDescription = "El Yazısını Metne Çevir (Basılı tut: Font Seç)" },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isRecognizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.primaryAccent
                            )
                        } else {
                            Text(
                                text = "A",
                                color = fontFg,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = fontPopoverExpanded,
                        onDismissRequest = { fontPopoverExpanded = false },
                        offset = popoverOffset,
                        shape = RoundedCornerShape(24.dp),
                        containerColor = if (isDarkTheme) Color(0xFF282A2C) else Color.White,
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        AnimatedVisibility(
                            visible = fontPopoverExpanded,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, transformOrigin = popoverOrigin),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, transformOrigin = popoverOrigin)
                        ) {
                            EditorFontPopoverContent(
                                availableFonts = availableFonts,
                                selectedFont = selectedFont,
                                isDarkTheme = isDarkTheme,
                                useAutoFontSize = useAutoFontSize,
                                manualFontSizeSp = manualFontSizeSp,
                                gridSnapStrength = gridSnapStrength,
                                onGridSnapStrengthChange = onGridSnapStrengthChange,
                                isRecognizing = isRecognizing,
                                hasConvertibleStrokes = hasConvertibleStrokes,
                                modelState = recognitionModelState,
                                onSelectFont = onSelectFont,
                                onImportCustomFont = {
                                    fontPopoverExpanded = false
                                    onImportCustomFont()
                                },
                                onSetAutoFontSize = onSetAutoFontSize,
                                onSetManualFontSize = onSetManualFontSize,
                                onConvertNow = {
                                    fontPopoverExpanded = false
                                    onConvertNow()
                                },
                                onDownloadModel = onDownloadTurkishModel
                            )
                        }
                    }
                }
                }
            }

            // Araç Çubuğunu Özelleştir (Ekle / Kaldır) düğmesi
            EditorToolButton(
                icon = Icons.Rounded.Tune,
                contentDescription = "Araç Çubuğunu Özelleştir",
                selected = false,
                colors = colors,
                onClick = { showCustomizeDialog = true }
            )

            // Kompakt Mod Aç / Kapa düğmesi
            EditorToolButton(
                icon = if (isCompactMode) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                contentDescription = if (isCompactMode) "Araç Çubuğunu Genişlet" else "Kompakt Mod",
                selected = isCompactMode,
                colors = colors,
                onClick = onToggleCompactMode
            )

            // Tek Düğmeye Küçült (Collapse) düğmesi — yapışık kenara doğru ok
            val collapseIcon = when (dockEdge) {
                ToolbarDockEdge.TOP -> Icons.Rounded.KeyboardArrowUp
                ToolbarDockEdge.BOTTOM -> Icons.Rounded.KeyboardArrowDown
                ToolbarDockEdge.LEFT -> Icons.Rounded.ChevronLeft
                ToolbarDockEdge.RIGHT -> Icons.Rounded.ChevronRight
            }
            EditorToolButton(
                icon = collapseIcon,
                contentDescription = "Araç Çubuğunu Küçült",
                selected = false,
                colors = colors,
                onClick = {
                    openPenPopover = null
                    eraserPopoverExpanded = false
                    lassoPopoverExpanded = false
                    shapePopoverExpanded = false
                    fontPopoverExpanded = false
                    onToggleCollapsed()
                }
            )
        }

    val activePenSettings = penSettingsMap[selectedPenType] ?: PenSettings.defaultMap().getValue(selectedPenType)

    Box(
        modifier = modifier.padding(10.dp)
    ) {
        AnimatedContent(
            targetState = isCollapsed,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.82f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )).togetherWith(
                    fadeOut(tween(140)) + scaleOut(targetScale = 0.82f)
                )
            },
            label = "toolbarCollapseExpand"
        ) { collapsed ->
            if (collapsed) {
                // Küçültülmüş Tek Yüzen Dairesel Düğme (Dokun: Genişlet, Sürükle: Kenara Yasla)
                Surface(
                    modifier = Modifier
                        .size(52.dp)
                        .graphicsLayer {
                            scaleX = dragLiftScale
                            scaleY = dragLiftScale
                            alpha = dragAlpha
                            clip = false
                        }
                        .pointerInput(Unit) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startLocal = down.position
                                var dragging = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        if (dragging) {
                                            latestOnDragEnd()
                                        } else {
                                            latestOnToggleCollapsed()
                                        }
                                        break
                                    }
                                    val stepDelta = change.positionChange()
                                    if (!dragging) {
                                        if ((change.position - startLocal).getDistance() > touchSlop) {
                                            dragging = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            latestOnDragStart()
                                            if (stepDelta != Offset.Zero) {
                                                latestOnDragDelta(stepDelta)
                                            }
                                            change.consume()
                                        }
                                    } else {
                                        if (stepDelta != Offset.Zero) {
                                            latestOnDragDelta(stepDelta)
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                        .semantics { contentDescription = "Araç Çubuğunu Aç" },
                    shape = CircleShape,
                    color = surfaceBg,
                    tonalElevation = if (isDarkTheme) 4.dp else 1.dp,
                    shadowElevation = if (isDraggingFree) 12.dp else if (isDarkTheme) 8.dp else 6.dp,
                    border = BorderStroke(
                        width = if (isDraggingFree) 2.dp else 1.2.dp,
                        color = if (isDraggingFree) borderCol else colors.toolbarAccent.copy(alpha = 0.55f)
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        when (activeTool) {
                            DrawingTool.PEN -> {
                                InkTipPenIcon(
                                    penType = selectedPenType,
                                    inkColor = activePenSettings.color,
                                    bodyColor = colors.toolbarContentPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 7.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(activePenSettings.color)
                                        .border(0.6.dp, Color(0x440F172A), CircleShape)
                                )
                            }
                            DrawingTool.ERASER -> Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = "Araç Çubuğunu Aç",
                                tint = colors.toolbarAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            DrawingTool.SHAPE -> Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = "Araç Çubuğunu Aç",
                                tint = colors.toolbarAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            DrawingTool.TAPE -> Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Araç Çubuğunu Aç",
                                tint = colors.toolbarAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            DrawingTool.LASSO -> Icon(
                                imageVector = Icons.Rounded.Gesture,
                                contentDescription = "Araç Çubuğunu Aç",
                                tint = colors.toolbarAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = dragLiftScale
                            scaleY = dragLiftScale
                            alpha = dragAlpha
                            clip = false
                        }
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                        .pointerInput(Unit) {
                            // Araç çubuğunun herhangi bir boş yerine veya kenarına basılı tutup 1:1 serbest taşıma
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val longPress = awaitLongPressOrCancellation(down.id)
                                if (longPress != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnDragStart()
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            latestOnDragEnd()
                                            break
                                        }
                                        val delta = change.positionChange()
                                        if (delta != Offset.Zero) {
                                            latestOnDragDelta(delta)
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        },
                    shape = RoundedCornerShape(32.dp),
                    color = surfaceBg,
                    tonalElevation = if (isDarkTheme) 3.dp else 0.dp,
                    shadowElevation = if (isDraggingFree) 12.dp else if (isDarkTheme) 8.dp else 6.dp,
                    border = BorderStroke(
                        width = if (isDraggingFree) 1.8.dp else 0.8.dp,
                        color = if (isDraggingFree) borderCol else borderCol.copy(alpha = if (isDarkTheme) 0.55f else 0.45f)
                    )
                ) {
                    if (isVertical) {
                        val vScroll = rememberScrollState()
                        Box(contentAlignment = Alignment.TopCenter) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(vScroll)
                                    .padding(horizontal = 5.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                toolbarItems()
                            }
                            if (vScroll.canScrollBackward) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(surfaceBg, surfaceBg.copy(alpha = 0f))
                                            )
                                        )
                                        .padding(top = 2.dp, bottom = 10.dp, start = 8.dp, end = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (vScroll.canScrollForward) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(surfaceBg.copy(alpha = 0f), surfaceBg)
                                            )
                                        )
                                        .padding(top = 10.dp, bottom = 2.dp, start = 8.dp, end = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        val hScroll = rememberScrollState()
                        Box(contentAlignment = Alignment.CenterStart) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(hScroll)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                toolbarItems()
                            }
                            if (hScroll.canScrollBackward) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(surfaceBg, surfaceBg.copy(alpha = 0f))
                                            )
                                        )
                                        .padding(start = 2.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (hScroll.canScrollForward) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(surfaceBg.copy(alpha = 0f), surfaceBg)
                                            )
                                        )
                                        .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Araç Çubuğunu Özelleştir",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Kalemler",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OrderedPenTypes.forEach { pen ->
                        val visible = pen.name !in hiddenToolbarTools
                        PopoverSwitchRow(
                            label = pen.label,
                            checked = visible,
                            onCheckedChange = { onToggleToolbarItem(pen.name) }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Text(
                        text = "Araçlar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    listOf(
                        "TOOL_LASSO" to "Kement (Seçim)",
                        "TOOL_SHAPE" to "Şekiller",
                        "TOOL_TAPE" to "Çalışma Bandı",
                        "TOOL_STICKER" to "Çıkartmalar",
                        "TOOL_IMAGE" to "Fotoğraf Ekle",
                        "TOOL_STICKY" to "Yapışkan Not",
                        "TOOL_CONVERT" to "El Yazısı → Font"
                    ).forEach { (key, label) ->
                        PopoverSwitchRow(
                            label = label,
                            checked = key !in hiddenToolbarTools,
                            onCheckedChange = { onToggleToolbarItem(key) }
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showCustomizeDialog = false }) {
                    Text(stringResource(R.string.action_ok), fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
