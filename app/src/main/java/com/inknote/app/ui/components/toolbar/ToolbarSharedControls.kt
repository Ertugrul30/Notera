package com.inknote.app.ui.components.toolbar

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
import com.inknote.app.ui.components.*

internal fun popoverOffsetFor(dockEdge: ToolbarDockEdge): DpOffset = when (dockEdge) {
    ToolbarDockEdge.TOP -> DpOffset(0.dp, 8.dp)
    ToolbarDockEdge.BOTTOM -> DpOffset(0.dp, (-8).dp)
    ToolbarDockEdge.LEFT -> DpOffset(48.dp, 0.dp)
    ToolbarDockEdge.RIGHT -> DpOffset((-48).dp, 0.dp)
}

internal fun popoverTransformOriginFor(dockEdge: ToolbarDockEdge): TransformOrigin = when (dockEdge) {
    ToolbarDockEdge.TOP -> TransformOrigin(0.5f, 0f)
    ToolbarDockEdge.BOTTOM -> TransformOrigin(0.5f, 1f)
    ToolbarDockEdge.LEFT -> TransformOrigin(0f, 0.5f)
    ToolbarDockEdge.RIGHT -> TransformOrigin(1f, 0.5f)
}

@Composable
internal fun EditorToolButton(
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
internal fun EditorToolbarDivider(color: Color, isVertical: Boolean = false) {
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
internal fun EditorColorDot(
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
internal fun EditorCustomColorPlus(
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
internal fun GoogleSegmentedToggle(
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
internal fun DashStyleSelectorRow(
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
internal fun PopoverSliderRow(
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
internal fun PopoverSwitchRow(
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
internal fun PenLivePreviewBox(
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
