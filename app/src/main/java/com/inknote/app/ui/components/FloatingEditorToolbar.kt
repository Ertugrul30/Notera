package com.inknote.app.ui.components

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
import androidx.compose.material.icons.rounded.StickyNote2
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
                        Column(
                            modifier = Modifier
                                .width(236.dp)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Çalışma Bandı (Ezber)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                com.inknote.app.model.NoteTape.Palette.forEach { c ->
                                    val sel = activeTapeColor == c
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (sel) 2.5.dp else 1.dp,
                                                color = if (sel) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.15f),
                                                shape = CircleShape
                                            )
                                            .clickable { onSetTapeColor(c) }
                                    )
                                }
                            }
                            PopoverSliderRow(
                                label = "Şerit Kalınlığı",
                                valueText = "${activeTapeThicknessPx.roundToInt()} px",
                                value = activeTapeThicknessPx,
                                valueRange = 22f..88f,
                                onValueChange = onSetTapeThickness
                            )
                            if (hasAnyTapes) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            tapePopoverExpanded = false
                                            onRevealAllTapes()
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text("Tümünü Aç", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            tapePopoverExpanded = false
                                            onHideAllTapes()
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text("Gizle", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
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
                    Text("Tamam", fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

private fun popoverOffsetFor(dockEdge: ToolbarDockEdge): DpOffset = when (dockEdge) {
    ToolbarDockEdge.TOP -> DpOffset(0.dp, 8.dp)
    ToolbarDockEdge.BOTTOM -> DpOffset(0.dp, (-8).dp)
    ToolbarDockEdge.LEFT -> DpOffset(48.dp, 0.dp)
    ToolbarDockEdge.RIGHT -> DpOffset((-48).dp, 0.dp)
}

private fun popoverTransformOriginFor(dockEdge: ToolbarDockEdge): TransformOrigin = when (dockEdge) {
    ToolbarDockEdge.TOP -> TransformOrigin(0.5f, 0f)
    ToolbarDockEdge.BOTTOM -> TransformOrigin(0.5f, 1f)
    ToolbarDockEdge.LEFT -> TransformOrigin(0f, 0.5f)
    ToolbarDockEdge.RIGHT -> TransformOrigin(1f, 0.5f)
}

@Composable
private fun EditorToolButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    colors: EditorChromeColors,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) colors.toolbarActiveChip else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "editorToolBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.toolbarAccent else colors.toolbarContentSecondary,
        label = "editorToolFg"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "toolPressScale"
    )

    Box(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EditorToolbarDivider(color: Color, isVertical: Boolean = false) {
    Box(
        modifier = if (isVertical) {
            Modifier
                .padding(vertical = 4.dp)
                .height(1.dp)
                .width(22.dp)
                .background(color)
        } else {
            Modifier
                .padding(horizontal = 4.dp)
                .width(1.dp)
                .height(22.dp)
                .background(color)
        }
    )
}

@Composable
private fun EditorColorDot(
    color: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ringColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "colorRing"
    )
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .border(2.dp, ringColor, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(color)
                .border(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), CircleShape)
        )
    }
}

@Composable
private fun EditorCustomColorPlus(
    activeColor: Color?,
    onClick: () -> Unit
) {
    val rainbow = remember {
        Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
    }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .border(2.2.dp, rainbow, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Özel Renk Seç" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(activeColor ?: MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = if (activeColor != null) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Resmi Google Material 3 Segmented Pill Button (tek parça çerçeveli, seçilide primaryContainer + tik).
 */
@Composable
private fun GoogleSegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
        shape = RoundedCornerShape(19.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(19.dp))
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(180),
                    label = "segBg_$index"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    animationSpec = tween(180),
                    label = "segFg_$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(bgColor)
                        .clickable(role = Role.RadioButton) { onSelect(index) }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = label,
                            color = contentColor,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (index < options.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(borderColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun DashStyleSelectorRow(
    selectedStyle: DashStyle,
    onSelect: (DashStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        DashStyle.entries.forEach { style ->
            val isSelected = style == selectedStyle
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                animationSpec = tween(160),
                label = "dashStyleBg_${style.name}"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                animationSpec = tween(160),
                label = "dashStyleFg_${style.name}"
            )
            val strokeBorder = if (isSelected) MaterialTheme.colorScheme.primary else borderColor
            val shortLabel = when (style) {
                DashStyle.DASHED -> "Kesikli"
                DashStyle.DOTTED -> "Noktalı"
                DashStyle.DASH_DOT -> "Çiz-Nok"
                DashStyle.WAVY -> "Dalgalı"
                DashStyle.ZIGZAG -> "Zikzak"
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = bgColor,
                border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, strokeBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(role = Role.RadioButton) { onSelect(style) }
                        .padding(horizontal = 3.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        val cy = size.height * 0.5f
                        val sw = 2.1.dp.toPx()
                        when (style) {
                            DashStyle.DASHED -> {
                                drawLine(
                                    color = contentColor,
                                    start = Offset(0f, cy),
                                    end = Offset(size.width, cy),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Butt,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(sw * 2.6f, sw * 1.6f), 0f)
                                )
                            }
                            DashStyle.DOTTED -> {
                                drawLine(
                                    color = contentColor,
                                    start = Offset(sw, cy),
                                    end = Offset(size.width - sw, cy),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.5f, sw * 2.2f), 0f)
                                )
                            }
                            DashStyle.DASH_DOT -> {
                                drawLine(
                                    color = contentColor,
                                    start = Offset(sw, cy),
                                    end = Offset(size.width - sw, cy),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(sw * 3.0f, sw * 1.4f, 0.5f, sw * 1.4f), 0f)
                                )
                            }
                            DashStyle.WAVY -> {
                                val p = Path()
                                val steps = 20
                                val amp = size.height * 0.34f
                                for (i in 0..steps) {
                                    val t = i.toFloat() / steps
                                    val x = size.width * t
                                    val y = cy - sin(t * 4.0 * PI).toFloat() * amp
                                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                                }
                                drawPath(
                                    path = p,
                                    color = contentColor,
                                    style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            DashStyle.ZIGZAG -> {
                                val p = Path()
                                val peaks = 6
                                val amp = size.height * 0.34f
                                p.moveTo(0f, cy)
                                for (i in 1 until peaks) {
                                    val x = size.width * (i.toFloat() / peaks)
                                    val y = cy + if (i % 2 == 1) -amp else amp
                                    p.lineTo(x, y)
                                }
                                p.lineTo(size.width, cy)
                                drawPath(
                                    path = p,
                                    color = contentColor,
                                    style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                    Text(
                        text = shortLabel,
                        color = contentColor,
                        fontSize = 9.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

@Composable
private fun PopoverSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.height(30.dp)
        )
    }
}

@Composable
private fun PopoverSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/**
 * Kaleme özel canlı S-dalga veya vurgulayıcı/lazer önizleme kutusu.
 */
@Composable
private fun PenLivePreviewBox(
    penType: PenType,
    settings: PenSettings,
    isDarkTheme: Boolean
) {
    val isLaser = penType == PenType.LASER
    val wellBg = when {
        isLaser -> Color(0xFF131314)
        isDarkTheme -> Color(0xFF1E1F20)
        else -> Color(0xFFF8FAFD)
    }
    val wellBorder = if (isLaser) {
        Color(0xFF3C4043)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp),
        shape = RoundedCornerShape(16.dp),
        color = wellBg,
        border = BorderStroke(1.dp, wellBorder)
    ) {
        if (penType == PenType.HIGHLIGHTER) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    val bandY = size.height * 0.30f
                    val bandH = (settings.strokeWidth * 0.65f).coerceIn(10f, 26f)
                    drawLine(
                        color = settings.color.copy(alpha = settings.highlighterAlpha),
                        start = Offset(4f, bandY),
                        end = Offset(size.width * 0.86f, bandY),
                        strokeWidth = bandH,
                        cap = if (settings.highlighterRoundCap) StrokeCap.Round else StrokeCap.Butt
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Önemli ders notları burada.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Satır arası vurgulama örneği.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val w = size.width
                val h = size.height
                val midY = h * 0.5f
                val amp = h * 0.32f
                val previewW = settings.strokeWidth.coerceIn(2f, h * 0.56f)

                fun sPoint(t: Float): Offset {
                    val x = w * t
                    val y = midY - sin(t * 2.0 * PI).toFloat() * amp
                    return Offset(x, y)
                }

                fun buildSCurvePath(): Path = Path().apply {
                    val steps = 48
                    val p0 = sPoint(0f)
                    moveTo(p0.x, p0.y)
                    for (i in 1..steps) {
                        val p = sPoint(i.toFloat() / steps)
                        lineTo(p.x, p.y)
                    }
                }

                when (penType) {
                    PenType.FOUNTAIN -> {
                        val steps = 44
                        var prev = sPoint(0f)
                        for (i in 1..steps) {
                            val t = i.toFloat() / steps
                            val curr = sPoint(t)
                            val pressure = 0.35f + 0.65f * sin(t * PI).toFloat()
                            val segW = (previewW * (1f - settings.pressureSensitivity * 0.55f + settings.pressureSensitivity * 0.75f * pressure))
                                .coerceIn(1.5f, h * 0.65f)
                            drawLine(
                                color = settings.color,
                                start = prev,
                                end = curr,
                                strokeWidth = segW,
                                cap = StrokeCap.Round
                            )
                            prev = curr
                        }
                    }

                    PenType.FLUID -> {
                        val steps = 44
                        var prev = sPoint(0f)
                        for (i in 1..steps) {
                            val t = i.toFloat() / steps
                            val curr = sPoint(t)
                            val edgeDist = minOf(t, 1f - t) / 0.25f
                            val taperFactor = if (edgeDist < 1f) {
                                1f - settings.fluidTaper * (1f - edgeDist) * 0.78f
                            } else {
                                1f
                            }
                            drawLine(
                                color = settings.color,
                                start = prev,
                                end = curr,
                                strokeWidth = (previewW * taperFactor).coerceAtLeast(1.5f),
                                cap = StrokeCap.Round
                            )
                            prev = curr
                        }
                    }

                    PenType.PENCIL -> {
                        val path = buildSCurvePath()
                        val alpha = (0.35f + settings.textureDensity * 0.50f).coerceIn(0.25f, 0.90f)
                        drawPath(
                            path = path,
                            color = settings.color.copy(alpha = alpha * 0.72f),
                            style = Stroke(width = previewW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        // Grafit doku tanecikleri
                        val grains = 56
                        for (i in 0..grains) {
                            val t = i.toFloat() / grains
                            val p = sPoint(t)
                            val jitterY = (((i * 37) % 11) - 5) / 5f * (previewW * 0.38f)
                            drawCircle(
                                color = settings.color.copy(alpha = alpha),
                                radius = (previewW * 0.14f).coerceIn(0.8f, 2.6f),
                                center = Offset(p.x, p.y + jitterY)
                            )
                        }
                    }

                    PenType.DASHED_LINE -> {
                        val previewPts = if (settings.horizontalLock) {
                            listOf(
                                StrokePoint(0f, midY, 0L, 0.5f),
                                StrokePoint(w, midY, 1L, 0.5f)
                            )
                        } else {
                            (0..28).map { i ->
                                val pt = sPoint(i / 28f)
                                StrokePoint(pt.x, pt.y, i.toLong(), 0.5f)
                            }
                        }
                        when (settings.dashStyle) {
                            DashStyle.WAVY -> {
                                val wavePath = PathBuilder.buildWavyPath(
                                    points = previewPts,
                                    baseWidth = previewW.coerceAtMost(h * 0.24f),
                                    waveAmplitude = settings.waveAmplitude,
                                    waveLength = settings.waveLength
                                )
                                drawPath(
                                    path = wavePath,
                                    color = settings.color,
                                    style = Stroke(width = previewW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            DashStyle.ZIGZAG -> {
                                val zigPath = PathBuilder.buildZigzagPath(
                                    points = previewPts,
                                    baseWidth = previewW.coerceAtMost(h * 0.24f),
                                    waveAmplitude = settings.waveAmplitude,
                                    waveLength = settings.waveLength
                                )
                                drawPath(
                                    path = zigPath,
                                    color = settings.color,
                                    style = Stroke(width = previewW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            else -> {
                                val intervals = PathBuilder.buildDashIntervals(previewW, settings.dashStyle, settings.dashGapFactor)
                                val basePath = if (settings.horizontalLock) {
                                    Path().apply {
                                        moveTo(0f, midY)
                                        lineTo(w, midY)
                                    }
                                } else {
                                    buildSCurvePath()
                                }
                                drawPath(
                                    path = basePath,
                                    color = settings.color,
                                    style = Stroke(
                                        width = previewW,
                                        cap = if (settings.dashStyle == DashStyle.DASHED) StrokeCap.Butt else StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                        pathEffect = PathEffect.dashPathEffect(intervals, 0f)
                                    )
                                )
                            }
                        }
                    }

                    PenType.CALLIGRAPHY -> {
                        drawPath(
                            path = buildSCurvePath(),
                            color = settings.color,
                            style = Stroke(width = previewW * 1.15f, cap = StrokeCap.Square, join = StrokeJoin.Bevel)
                        )
                    }
                    PenType.TECHNICAL -> {
                        drawPath(
                            path = buildSCurvePath(),
                            color = settings.color,
                            style = Stroke(width = previewW.coerceAtMost(8f), cap = StrokeCap.Round, join = StrokeJoin.Miter)
                        )
                    }
                    PenType.WATERCOLOR -> {
                        val previewPts = (0..22).map { i ->
                            val t = i / 22f
                            val pt = sPoint(t)
                            val pVal = 0.25f + kotlin.math.sin(t * Math.PI).toFloat() * 0.65f
                            StrokePoint(x = pt.x, y = pt.y, pressure = pVal, timestamp = i.toLong())
                        }
                        val ribbon = PathBuilder.buildWatercolorRibbonPath(
                            points = previewPts,
                            baseWidth = (previewW * 1.15f).coerceIn(8f, h * 0.58f),
                            seed = 42,
                            pressureSensitivity = settings.pressureSensitivity
                        )
                        drawIntoCanvas { canvas ->
                            WatercolorTextureEngine.drawWatercolorPath(
                                canvas = canvas.nativeCanvas,
                                fillPath = ribbon,
                                color = settings.color,
                                strokeWidth = previewW,
                                opacity = settings.highlighterAlpha.coerceIn(0.20f, 0.85f)
                            )
                        }
                    }
                    PenType.LASER -> {
                        if (!settings.laserTrailEnabled || settings.laserMode == LaserMode.DOT) {
                            val center = Offset(w * 0.5f, midY)
                            drawCircle(settings.color.copy(alpha = 0.25f), radius = (previewW * 1.4f).coerceAtMost(h * 0.48f), center = center)
                            drawCircle(settings.color.copy(alpha = 0.72f), radius = (previewW * 0.8f).coerceAtMost(h * 0.34f), center = center)
                            drawCircle(Color.White, radius = (previewW * 0.34f).coerceAtLeast(3f), center = center)
                        } else {
                            val path = buildSCurvePath()
                            drawPath(path, settings.color.copy(alpha = 0.25f), style = Stroke((previewW * 2.2f).coerceAtMost(h * 0.85f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawPath(path, settings.color.copy(alpha = 0.72f), style = Stroke((previewW * 1.3f).coerceAtMost(h * 0.60f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawPath(path, Color.White, style = Stroke((previewW * 0.45f).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }

                    else -> {
                        drawPath(
                            path = buildSCurvePath(),
                            color = settings.color,
                            style = Stroke(width = previewW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorPenPopoverContent(
    penType: PenType,
    settings: PenSettings,
    isDarkTheme: Boolean,
    onUpdate: ((PenSettings) -> PenSettings) -> Unit,
    onOpenCustomColorPicker: () -> Unit
) {
    val quickColors = when {
        penType == PenType.HIGHLIGHTER -> HighlighterColorOption.entries.map { it.label to it.color }
        penType == PenType.LASER -> LaserColorOption.entries.map { it.label to it.color }
        isDarkTheme -> listOf(
            PenColorOption.WHITE, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE
        ).map { it.label to it.color }
        else -> listOf(
            PenColorOption.BLACK, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE
        ).map { it.label to it.color }
    }
    val isWritingPen = penType == PenType.FOUNTAIN || penType == PenType.BALLPOINT ||
        penType == PenType.PENCIL || penType == PenType.FLUID

    Column(
        modifier = Modifier
            .width(284.dp)
            .heightIn(max = 500.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = penType.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        PenLivePreviewBox(
            penType = penType,
            settings = settings,
            isDarkTheme = isDarkTheme
        )

        // Freenotes tarzı tek sade Kalınlık kontrolü: - / + hassas adım + Slider + İnce/Orta/Kalın
        val widthRange = if (penType == PenType.HIGHLIGHTER) 8f..54f else 1f..45f
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kalınlık",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val next = (settings.strokeWidth - 1f).coerceIn(widthRange.start, widthRange.endInclusive)
                                    onUpdate { it.copy(strokeWidth = next) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("−", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${settings.strokeWidth.roundToInt()} px",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val next = (settings.strokeWidth + 1f).coerceIn(widthRange.start, widthRange.endInclusive)
                                    onUpdate { it.copy(strokeWidth = next) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Slider(
                value = settings.strokeWidth.coerceIn(widthRange.start, widthRange.endInclusive),
                onValueChange = { w -> onUpdate { it.copy(strokeWidth = w) } },
                valueRange = widthRange,
                modifier = Modifier.height(28.dp)
            )
        }

        // Hızlı Kalınlık Önayarları (İnce / Orta / Kalın)
        val presets = if (penType == PenType.HIGHLIGHTER) {
            listOf("İnce" to 18f, "Orta" to 30f, "Kalın" to 44f)
        } else {
            listOf("İnce" to 4f, "Orta" to 9f, "Kalın" to 18f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (label, wVal) ->
                val isClose = kotlin.math.abs(settings.strokeWidth - wVal) <= 2f
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isClose) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isClose) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onUpdate { it.copy(strokeWidth = wVal) } }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isClose) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isClose) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickColors.forEach { (label, color) ->
                EditorColorDot(color = color, label = label, selected = settings.color == color) {
                    onUpdate { it.copy(color = color) }
                }
            }
            if (penType != PenType.LASER) {
                val isCustom = quickColors.none { it.second == settings.color }
                EditorCustomColorPlus(
                    activeColor = if (isCustom) settings.color else null,
                    onClick = onOpenCustomColorPicker
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        when (penType) {
            PenType.BALLPOINT -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
            }
            PenType.FOUNTAIN -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
                PopoverSliderRow(
                    label = "Uç Sivriliği",
                    valueText = "${(settings.fluidTaper * 100).roundToInt()}%",
                    value = settings.fluidTaper,
                    valueRange = 0f..1f,
                    onValueChange = { v -> onUpdate { it.copy(fluidTaper = v) } }
                )
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "${(settings.pressureSensitivity * 100).roundToInt()}%",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
            }
            PenType.PENCIL -> {
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "${(settings.pressureSensitivity * 100).roundToInt()}%",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
                PopoverSliderRow(
                    label = "Doku Yoğunluğu",
                    valueText = "${(settings.textureDensity * 100).roundToInt()}%",
                    value = settings.textureDensity,
                    valueRange = 0.2f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(textureDensity = v) } }
                )
            }
            PenType.HIGHLIGHTER -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
                PopoverSliderRow(
                    label = "Yoğunluk",
                    valueText = "${(settings.highlighterAlpha * 100).roundToInt()}%",
                    value = settings.highlighterAlpha,
                    valueRange = 0.15f..0.60f,
                    onValueChange = { v -> onUpdate { it.copy(highlighterAlpha = v) } }
                )
                GoogleSegmentedToggle(
                    options = listOf("Düz Uç", "Yuvarlak Uç"),
                    selectedIndex = if (settings.highlighterRoundCap) 1 else 0,
                    onSelect = { idx -> onUpdate { it.copy(highlighterRoundCap = idx == 1) } }
                )
                PopoverSwitchRow(
                    label = "Otomatik Düz Çizgi",
                    checked = settings.highlighterAutoStraighten || settings.highlighterStraightLine,
                    onCheckedChange = { c ->
                        onUpdate { it.copy(highlighterAutoStraighten = c, highlighterStraightLine = c) }
                    }
                )
            }
            PenType.FLUID -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
                PopoverSliderRow(
                    label = "Uç Sivriliği",
                    valueText = "${(settings.fluidTaper * 100).roundToInt()}%",
                    value = settings.fluidTaper,
                    valueRange = 0f..1f,
                    onValueChange = { v -> onUpdate { it.copy(fluidTaper = v) } }
                )
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "${(settings.pressureSensitivity * 100).roundToInt()}%",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
            }
            PenType.DASHED_LINE -> {
                DashStyleSelectorRow(
                    selectedStyle = settings.dashStyle,
                    onSelect = { style -> onUpdate { it.copy(dashStyle = style) } }
                )
                if (settings.dashStyle == DashStyle.WAVY || settings.dashStyle == DashStyle.ZIGZAG) {
                    val isWavy = settings.dashStyle == DashStyle.WAVY
                    PopoverSliderRow(
                        label = if (isWavy) "Dalga Yüksekliği" else "Zikzak Yüksekliği",
                        valueText = String.format(Locale.US, "%.1fx", settings.waveAmplitude),
                        value = settings.waveAmplitude,
                        valueRange = 0.5f..2.0f,
                        onValueChange = { v -> onUpdate { it.copy(waveAmplitude = v) } }
                    )
                    PopoverSliderRow(
                        label = if (isWavy) "Dalga Boyu" else "Zikzak Genişliği",
                        valueText = String.format(Locale.US, "%.1fx", settings.waveLength),
                        value = settings.waveLength,
                        valueRange = 0.5f..2.0f,
                        onValueChange = { v -> onUpdate { it.copy(waveLength = v) } }
                    )
                } else {
                    PopoverSliderRow(
                        label = "Boşluk Aralığı",
                        valueText = String.format(Locale.US, "%.1fx", settings.dashGapFactor),
                        value = settings.dashGapFactor,
                        valueRange = 0.5f..2.5f,
                        onValueChange = { v -> onUpdate { it.copy(dashGapFactor = v) } }
                    )
                }
                PopoverSwitchRow(
                    label = "Yatay çizgiler",
                    checked = settings.horizontalLock,
                    onCheckedChange = { c -> onUpdate { it.copy(horizontalLock = c) } }
                )
                PopoverSwitchRow(
                    label = "Otomatik Düz Çizgi",
                    checked = settings.dashStraightLine,
                    onCheckedChange = { c -> onUpdate { it.copy(dashStraightLine = c) } }
                )
            }
            PenType.CALLIGRAPHY -> {
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "%${(settings.pressureSensitivity * 100f).roundToInt()}",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
            }
            PenType.TECHNICAL -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "%${(settings.stabilization * 100f).roundToInt()}",
                    value = settings.stabilization,
                    valueRange = 0f..1f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
            }
            PenType.WATERCOLOR -> {
                PopoverSliderRow(
                    label = "Boya Yoğunluğu",
                    valueText = "%${(settings.highlighterAlpha * 100f).roundToInt()}",
                    value = settings.highlighterAlpha.coerceIn(0.20f, 0.85f),
                    valueRange = 0.20f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(highlighterAlpha = v) } }
                )
            }
            PenType.LASER -> {
                val trailEnabled = settings.laserTrailEnabled && settings.laserMode != LaserMode.DOT
                GoogleSegmentedToggle(
                    options = listOf("Kuyruk", "Kuyruk Yok"),
                    selectedIndex = if (trailEnabled) 0 else 1,
                    onSelect = { idx ->
                        val nextTrail = idx == 0
                        onUpdate {
                            it.copy(
                                laserTrailEnabled = nextTrail,
                                laserMode = if (nextTrail) LaserMode.TRAIL else LaserMode.DOT
                            )
                        }
                    }
                )
                val clampedDuration = settings.laserFadeDurationSec.coerceIn(0.5f, 3.0f)
                PopoverSliderRow(
                    label = "Süre",
                    valueText = String.format(Locale.US, "%.1fs", clampedDuration),
                    value = clampedDuration,
                    valueRange = 0.5f..3.0f,
                    onValueChange = { v ->
                        val clamped = v.coerceIn(0.5f, 3.0f)
                        onUpdate {
                            it.copy(
                                laserFadeDurationSec = clamped,
                                laserFadeSeconds = clamped
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun EditorEraserPopoverContent(
    settings: EraserSettings,
    isDarkTheme: Boolean,
    hasCanvasContent: Boolean,
    onUpdate: ((EraserSettings) -> EraserSettings) -> Unit,
    onRequestClearPage: () -> Unit
) {
    val wellBg = if (isDarkTheme) Color(0xFF1E1F20) else Color(0xFFF8FAFD)
    val errorAccent = MaterialTheme.colorScheme.error

    Column(
        modifier = Modifier
            .width(284.dp)
            .heightIn(max = 500.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Evrensel Silgi",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp),
            shape = RoundedCornerShape(16.dp),
            color = wellBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val maxR = size.minDimension * 0.44f
                    val r = (settings.sizePx / 100f * maxR).coerceIn(5f, maxR)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(errorAccent.copy(alpha = 0.24f), errorAccent.copy(alpha = 0.06f)),
                            center = center,
                            radius = r * 1.15f
                        ),
                        radius = r * 1.15f
                    )
                    drawCircle(errorAccent.copy(alpha = 0.16f), radius = r)
                    drawCircle(errorAccent.copy(alpha = 0.85f), radius = r, style = Stroke(width = 2.2f))
                }
            }
        }

        PopoverSliderRow(
            label = "Silgi Boyutu",
            valueText = "${settings.sizePx.roundToInt()} px",
            value = settings.sizePx,
            valueRange = 10f..100f,
            onValueChange = { v -> onUpdate { it.copy(sizePx = v) } }
        )

        val modes = EraserMode.entries
        GoogleSegmentedToggle(
            options = modes.map { it.label },
            selectedIndex = modes.indexOf(settings.mode).coerceAtLeast(0),
            onSelect = { idx -> onUpdate { it.copy(mode = modes[idx]) } }
        )

        PopoverSwitchRow(
            label = "Sadece Fosforluyu Sil",
            checked = settings.highlighterOnly,
            onCheckedChange = { c -> onUpdate { it.copy(highlighterOnly = c) } }
        )

        PopoverSwitchRow(
            label = "Otomatik Kaleme Dön",
            checked = settings.autoDeselect,
            onCheckedChange = { c -> onUpdate { it.copy(autoDeselect = c) } }
        )

        PopoverSwitchRow(
            label = "Basınca Duyarlı Silgi",
            checked = settings.pressureSensitive,
            onCheckedChange = { c -> onUpdate { it.copy(pressureSensitive = c) } }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Button(
            onClick = onRequestClearPage,
            enabled = hasCanvasContent,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sayfayı Temizle", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FreenotesLassoPopoverContent(
    settings: com.inknote.app.model.LassoSettings,
    onUpdate: ((com.inknote.app.model.LassoSettings) -> com.inknote.app.model.LassoSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .width(276.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Kement",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val modes = com.inknote.app.model.LassoMode.entries
        GoogleSegmentedToggle(
            options = listOf("Serbest Şekil", "Dikdörtgen"),
            selectedIndex = modes.indexOf(settings.mode).coerceAtLeast(0),
            onSelect = { idx -> onUpdate { it.copy(mode = modes[idx]) } }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Text(
            text = "Seçilecek Öğeler",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        PopoverSwitchRow(
            label = "El Yazısı",
            checked = settings.includeHandwriting,
            onCheckedChange = { c -> onUpdate { it.copy(includeHandwriting = c) } }
        )
        PopoverSwitchRow(
            label = "Vurgu Kalemi",
            checked = settings.includeHighlighter,
            onCheckedChange = { c -> onUpdate { it.copy(includeHighlighter = c) } }
        )
        PopoverSwitchRow(
            label = "Metin",
            checked = settings.includeText,
            onCheckedChange = { c -> onUpdate { it.copy(includeText = c) } }
        )
        PopoverSwitchRow(
            label = "Görüntü",
            checked = settings.includeImages,
            onCheckedChange = { c -> onUpdate { it.copy(includeImages = c) } }
        )
        PopoverSwitchRow(
            label = "Bant",
            checked = settings.includeTapes,
            onCheckedChange = { c -> onUpdate { it.copy(includeTapes = c) } }
        )
        PopoverSwitchRow(
            label = "Şekiller",
            checked = settings.includeShapes,
            onCheckedChange = { c -> onUpdate { it.copy(includeShapes = c) } }
        )
        PopoverSwitchRow(
            label = "Çıkartmalar",
            checked = settings.includeStickers,
            onCheckedChange = { c -> onUpdate { it.copy(includeStickers = c) } }
        )
    }
}

@Composable
private fun EditorShapePopoverContent(
    settings: ShapeSettings,
    isDarkTheme: Boolean,
    onUpdate: ((ShapeSettings) -> ShapeSettings) -> Unit,
    onOpenCustomColorPicker: () -> Unit
) {
    val quickColors = if (isDarkTheme) {
        listOf(PenColorOption.WHITE, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE)
    } else {
        listOf(PenColorOption.BLACK, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE)
    }
    val wellBg = if (isDarkTheme) Color(0xFF1E1F20) else Color(0xFFF8FAFD)

    Column(
        modifier = Modifier
            .width(296.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Şekil Aracı",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = wellBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 204.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShapeType.entries.chunked(3).forEach { rowShapes ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowShapes.forEach { shapeType ->
                            val isSelected = settings.type == shapeType
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onUpdate { it.copy(type = shapeType) } }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Canvas(modifier = Modifier.size(26.dp)) {
                                        val pad = 4f
                                        val isLine = shapeType == ShapeType.LINE || shapeType == ShapeType.ARROW_SINGLE || shapeType == ShapeType.ARROW_DOUBLE
                                        val preview = NoteShape(
                                            type = shapeType,
                                            startX = pad,
                                            startY = if (isLine) size.height - pad else pad,
                                            endX = size.width - pad,
                                            endY = if (isLine) pad else size.height - pad,
                                            color = settings.color,
                                            strokeWidth = 2.6f,
                                            isDashed = settings.isDashed,
                                            isFilled = settings.isFilled && shapeType.supportsFill,
                                            fillAlpha = settings.fillAlpha
                                        )
                                        with(ShapeRenderer) { drawNoteShape(preview, 1f) }
                                    }
                                    Text(
                                        text = shapeType.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickColors.forEach { option ->
                EditorColorDot(option.color, option.label, settings.color == option.color) {
                    onUpdate { it.copy(color = option.color) }
                }
            }
            val isCustom = quickColors.none { it.color == settings.color }
            EditorCustomColorPlus(if (isCustom) settings.color else null, onOpenCustomColorPicker)
        }

        PopoverSliderRow(
            label = "Çizgi Kalınlığı",
            valueText = "${settings.strokeWidth.roundToInt()} px",
            value = settings.strokeWidth,
            valueRange = 2f..24f,
            onValueChange = { w -> onUpdate { it.copy(strokeWidth = w) } }
        )

        GoogleSegmentedToggle(
            options = listOf("Düz Çizgi", "Kesikli"),
            selectedIndex = if (settings.isDashed) 1 else 0,
            onSelect = { idx -> onUpdate { it.copy(isDashed = idx == 1) } }
        )

        if (settings.type.supportsFill) {
            PopoverSwitchRow(
                label = "İç Dolgu",
                checked = settings.isFilled,
                onCheckedChange = { c -> onUpdate { it.copy(isFilled = c) } }
            )
            if (settings.isFilled) {
                PopoverSliderRow(
                    label = "Dolgu Opaklığı",
                    valueText = "${(settings.fillAlpha * 100).roundToInt()}%",
                    value = settings.fillAlpha,
                    valueRange = 0.10f..0.60f,
                    onValueChange = { a -> onUpdate { it.copy(fillAlpha = a) } }
                )
            }
        }
    }
}

@Composable
private fun EditorFontPopoverContent(
    availableFonts: List<AppFontOption>,
    selectedFont: AppFontOption,
    isDarkTheme: Boolean,
    useAutoFontSize: Boolean,
    manualFontSizeSp: Float,
    gridSnapStrength: GridSnapStrength,
    onGridSnapStrengthChange: (GridSnapStrength) -> Unit,
    isRecognizing: Boolean,
    hasConvertibleStrokes: Boolean,
    modelState: RecognitionModelState,
    onSelectFont: (AppFontOption) -> Unit,
    onImportCustomFont: () -> Unit,
    onSetAutoFontSize: (Boolean) -> Unit,
    onSetManualFontSize: (Float) -> Unit,
    onConvertNow: () -> Unit,
    onDownloadModel: () -> Unit
) {
    val cardUnselectedBg = if (isDarkTheme) Color(0xFF1E1F20) else Color(0xFFF8FAFD)

    Column(
        modifier = Modifier
            .width(296.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Font ve Dönüşüm",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 176.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableFonts.forEach { fontOption ->
                val previewFamily = remember(fontOption) { fontOption.toFontFamily() }
                val isSelected = fontOption.name == selectedFont.name
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else cardUnselectedBg,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectFont(fontOption) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fontOption.displayName,
                                fontFamily = previewFamily,
                                fontSize = 17.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = fontOption.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onImportCustomFont,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.filledTonalButtonColors(),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(".ttf Font Ekle", fontWeight = FontWeight.Medium)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        PopoverSwitchRow(
            label = "Otomatik Punto",
            checked = useAutoFontSize,
            onCheckedChange = onSetAutoFontSize
        )
        if (!useAutoFontSize) {
            PopoverSliderRow(
                label = "Metin Boyutu",
                valueText = "${manualFontSizeSp.roundToInt()} sp",
                value = manualFontSizeSp,
                valueRange = 14f..48f,
                onValueChange = onSetManualFontSize
            )
        }

        // M13: Yapışma Yoğunluğu (Zayıf / Standart / Güçlü)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Yapışma Yoğunluğu",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val snapStrengths = GridSnapStrength.entries
            GoogleSegmentedToggle(
                options = snapStrengths.map { it.label },
                selectedIndex = snapStrengths.indexOf(gridSnapStrength).coerceAtLeast(0),
                onSelect = { idx -> onGridSnapStrengthChange(snapStrengths[idx]) }
            )
            Text(
                text = gridSnapStrength.desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = onConvertNow,
            enabled = hasConvertibleStrokes && !isRecognizing,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            if (isRecognizing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("Şimdi Fonta Çevir", fontWeight = FontWeight.SemiBold)
        }

        // Alt model durum kapsülü
        val statusBg = when (modelState) {
            RecognitionModelState.Ready -> if (isDarkTheme) Color(0xFF132B1A) else Color(0xFFE6F4EA)
            RecognitionModelState.Downloading, RecognitionModelState.Checking -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.errorContainer
        }
        val statusFg = when (modelState) {
            RecognitionModelState.Ready -> if (isDarkTheme) Color(0xFF81C995) else Color(0xFF137333)
            RecognitionModelState.Downloading, RecognitionModelState.Checking -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onErrorContainer
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = statusBg
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (modelState) {
                        RecognitionModelState.Ready -> {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusFg)
                            )
                            Text(
                                text = "Türkçe Model Hazır",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = statusFg
                            )
                        }
                        RecognitionModelState.Downloading, RecognitionModelState.Checking -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Türkçe Model İndiriliyor…",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusFg
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Türkçe Model Yüklü Değil",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusFg
                            )
                        }
                    }
                }
                if (modelState !is RecognitionModelState.Ready && modelState !is RecognitionModelState.Downloading) {
                    TextButton(
                        onClick = onDownloadModel,
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("İndir", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
