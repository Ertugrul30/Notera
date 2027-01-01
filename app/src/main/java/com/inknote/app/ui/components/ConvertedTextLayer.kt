package com.inknote.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Sıfırdan tasarlanan 120 FPS El Yazısı → Font Metin Katmanı:
 * - Sabit dünya boyutunda ölçülüp yalnızca GPU `graphicsLayer(scaleX, scaleY)` ile ölçeklenir
 *   (büyütüp küçültürken 0 layout pass, 0 font yeniden rasterizasyonu, 0 kasma).
 * - Parmakla tek dokunuş veya kalemle kısa basılı tutma (~220ms) ile seçilir;
 *   çift dokunuşla doğrudan metin düzenleyici açılır.
 * - Seçili metin tek merkezden [UniversalTransformOverlay] üzerinden titremesiz 1:1 taşınır,
 *   köşelerden punto ölçeklenir, kenarlardan genişlik ayarlanır, 360° döndürülür veya silinir.
 */
@Composable
fun ConvertedTextLayer(
    textBlocks: List<ConvertedTextBlock>,
    layers: List<CanvasLayer>,
    transform: CanvasTransformState,
    paperStyle: PaperStyle,
    paperSpacing: PaperSpacing,
    isPlayingAudio: Boolean,
    audioPlaybackMs: Long,
    isAudioListenMode: Boolean,
    isEraserActive: Boolean = false,
    selectedBlockId: String?,
    availableFonts: List<AppFontOption>,
    onSelectBlock: (String?) -> Unit,
    onAudioTapBlock: (ConvertedTextBlock) -> Unit,
    onEditBlock: (ConvertedTextBlock) -> Unit,
    onMoveBlock: (blockId: String, newX: Float, newY: Float) -> Unit,
    onTransformBlock: (blockId: String, newX: Float, newY: Float, newFontSize: Float, newBoxWidth: Float) -> Unit,
    onRotateBlock: (blockId: String, newRotationDegrees: Float) -> Unit,
    onDeleteBlock: (String) -> Unit,
    liveLassoTransform: LassoLiveTransform? = null,
    lassoSelectedIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val horizPadPx = with(density) { 8.dp.toPx() }
    val vertPadPx = with(density) { 4.dp.toPx() }

    val fontFamilyMap: Map<String, FontFamily> = remember(availableFonts) {
        availableFonts.associate { it.name to it.toFontFamily() }
    }
    val layerMap = remember(layers) { layers.associateBy { it.id } }
    val measuredWorldSizes = remember { mutableStateMapOf<String, Size>() }
    // İlk yüklemedeki mevcut metinleri kaydet; yalnızca yeni dönüşen el yazıları morph animasyonu oynatır
    val initialBlockIds = remember { textBlocks.mapTo(HashSet()) { it.id } }

    var cornerStartFont by remember(selectedBlockId) { mutableFloatStateOf(0f) }
    var cornerStartStoredBoxW by remember(selectedBlockId) { mutableFloatStateOf(0f) }
    var cornerStartMeasuredW by remember(selectedBlockId) { mutableFloatStateOf(0f) }
    var cornerStartMeasuredH by remember(selectedBlockId) { mutableFloatStateOf(0f) }
    var cornerStartCenterX by remember(selectedBlockId) { mutableFloatStateOf(0f) }
    var cornerStartCenterY by remember(selectedBlockId) { mutableFloatStateOf(0f) }
    var cornerWasWrapped by remember(selectedBlockId) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Tüm görünür metin blokları (saf tipografi, gölgesiz/karesiz, 120 FPS GPU ölçekli)
        textBlocks.forEach { block ->
            val layer = layerMap[block.layerId]
            if (layer == null || layer.isVisible) {
                val isAudioHighlighted = isPlayingAudio &&
                    block.audioTimestampMs != null &&
                    abs(audioPlaybackMs - block.audioTimestampMs) <= 1200L
                key(block.id) {
                    CleanConvertedTextItem(
                        block = block,
                        fontFamily = fontFamilyMap[block.fontFamilyName] ?: FontFamily.Default,
                        transform = transform,
                        layerOpacity = layer?.opacity ?: 1f,
                        isLocked = layer?.isLocked ?: false,
                        isAudioListenMode = isAudioListenMode,
                        isEraserActive = isEraserActive,
                        isAudioHighlighted = isAudioHighlighted,
                        animateConvertMorph = block.id !in initialBlockIds,
                        liveLasso = if (block.id in lassoSelectedIds) liveLassoTransform else null,
                        onSelect = { onSelectBlock(block.id) },
                        onDoubleTapEdit = { onEditBlock(block) },
                        onAudioTap = { onAudioTapBlock(block) },
                        onMeasuredWorldSize = { sz -> measuredWorldSizes[block.id] = sz }
                    )
                }
            }
        }

        // 2. Seçili metin için tek ortak titremesiz UniversalTransformOverlay
        val selected = if (isEraserActive) null else textBlocks.firstOrNull { it.id == selectedBlockId }
        val selectedLayer = selected?.let { layerMap[it.layerId] }
        if (selected != null && (selectedLayer == null || (selectedLayer.isVisible && !selectedLayer.isLocked))) {
            val worldSize = measuredWorldSizes[selected.id]
                ?: Size(
                    width = if (selected.boxWidth > 0f) selected.boxWidth else (selected.text.length * selected.fontSize * 0.65f).coerceIn(80f, 520f),
                    height = (selected.fontSize * 1.8f).coerceAtLeast(44f)
                )
            val boxW = worldSize.width.coerceAtLeast(24f)
            val boxH = worldSize.height.coerceAtLeast(20f)
            val centerX = selected.x + boxW * 0.5f
            val centerY = selected.y + boxH * 0.5f

            val selectedFontFamily = fontFamilyMap[selected.fontFamilyName] ?: FontFamily.Default
            // En uzun kelimenin ve doğal tek satırın piksel genişliğini yalnızca metin/punto/font değiştiğinde hesapla
            val (safeMinWrapWidth, naturalMaxWidth) = remember(
                selected.id,
                selected.text,
                selected.fontSize,
                selected.fontFamilyName,
                density
            ) {
                val clampedSp = selected.fontSize.coerceIn(
                    ConvertedTextBlock.MIN_FONT_SIZE_SP,
                    ConvertedTextBlock.MAX_FONT_SIZE_SP
                )
                val style = TextStyle(fontSize = clampedSp.sp, fontFamily = selectedFontFamily)
                val longestWord = selected.text
                    .split(Regex("\\s+"))
                    .maxByOrNull { it.length }
                    ?.takeIf { it.isNotEmpty() }
                val minW = if (longestWord == null) {
                    ConvertedTextBlock.MIN_BOX_WIDTH_PX
                } else {
                    val wordPx = textMeasurer.measure(
                        text = longestWord,
                        style = style,
                        maxLines = 1,
                        softWrap = false
                    ).size.width.toFloat()
                    // +4f alt-piksel payı: en uzun kelimeyi asla ortadan bölmez ("Nabe\nr" engellenir)
                    (wordPx + horizPadPx + 4f).coerceIn(ConvertedTextBlock.MIN_BOX_WIDTH_PX, 420f)
                }
                val longestLinePx = selected.text.lines().maxOfOrNull { line ->
                    if (line.isEmpty()) 0f
                    else textMeasurer.measure(
                        text = line,
                        style = style,
                        maxLines = 1,
                        softWrap = false
                    ).size.width.toFloat()
                } ?: 0f
                val natMaxW = (longestLinePx + horizPadPx + 4f)
                    .coerceIn(minW, ConvertedTextBlock.MAX_BOX_WIDTH_PX)
                minW to natMaxW
            }

            UniversalTransformOverlay(
                itemId = selected.id,
                centerX = centerX,
                centerY = centerY,
                width = boxW,
                height = boxH,
                rotationDegrees = selected.rotationDegrees,
                transform = transform,
                minSize = 24f,
                minHeight = 20f,
                minEdgeWidth = safeMinWrapWidth,
                onMoveDelta = { dxWorld, dyWorld ->
                    onMoveBlock(selected.id, selected.x + dxWorld, selected.y + dyWorld)
                },
                onCornerResizeStart = {
                    cornerStartFont = selected.fontSize
                    cornerStartStoredBoxW = selected.boxWidth
                    cornerStartMeasuredW = boxW
                    cornerStartMeasuredH = boxH
                    cornerStartCenterX = centerX
                    cornerStartCenterY = centerY
                    cornerWasWrapped = selected.boxWidth > 0f && (selected.boxWidth - boxW) <= 12f
                },
                onCornerResize = { _, _, scaleFactor ->
                    val baseFont = if (cornerStartFont > 0f) cornerStartFont else selected.fontSize
                    val baseMeasuredW = if (cornerStartMeasuredW > 0f) cornerStartMeasuredW else boxW
                    val baseMeasuredH = if (cornerStartMeasuredH > 0f) cornerStartMeasuredH else boxH
                    val newFont = (baseFont * scaleFactor).coerceIn(
                        ConvertedTextBlock.MIN_FONT_SIZE_SP,
                        ConvertedTextBlock.MAX_FONT_SIZE_SP
                    )
                    // Punto sınırlandığında kutu genişliği de aynı efektif ölçekte dursun (0 senkron kayması)
                    val effectiveScale = (newFont / baseFont.coerceAtLeast(1f)).coerceAtLeast(0.05f)
                    val newBoxW = if (cornerWasWrapped && cornerStartStoredBoxW > 0f) {
                        val innerW = (cornerStartStoredBoxW - horizPadPx).coerceAtLeast(1f)
                        (innerW * effectiveScale + horizPadPx + 4f)
                            .coerceIn(ConvertedTextBlock.MIN_BOX_WIDTH_PX, ConvertedTextBlock.MAX_BOX_WIDTH_PX)
                    } else {
                        cornerStartStoredBoxW
                    }
                    val expectedW = (baseMeasuredW - horizPadPx).coerceAtLeast(1f) * effectiveScale + horizPadPx
                    val expectedH = (baseMeasuredH - vertPadPx).coerceAtLeast(1f) * effectiveScale + vertPadPx
                    val newX = cornerStartCenterX - expectedW * 0.5f
                    val newY = cornerStartCenterY - expectedH * 0.5f
                    onTransformBlock(selected.id, newX, newY, newFont, newBoxW)
                },
                onEdgeResize = { newCx, newCy, newW, newH ->
                    val isHorizontalDrag = abs(newW - boxW) >= 0.5f
                    if (isHorizontalDrag) {
                        val edgeMaxW = maxOf(naturalMaxWidth, boxW)
                        val clampedW = newW.coerceIn(safeMinWrapWidth, edgeMaxW)
                        val rawLeft = newCx - newW * 0.5f
                        val isLeftEdgeDrag = abs(rawLeft - selected.x) > 0.5f
                        val newX = if (isLeftEdgeDrag) {
                            selected.x + boxW - clampedW
                        } else {
                            selected.x
                        }
                        onTransformBlock(selected.id, newX, selected.y, selected.fontSize, clampedW)
                    } else {
                        val newY = newCy - newH * 0.5f
                        val hRatio = (newH / boxH.coerceAtLeast(20f)).coerceIn(0.6f, 1.8f)
                        val newFont = if (abs(hRatio - 1f) > 0.03f) {
                            (selected.fontSize * hRatio).coerceIn(
                                ConvertedTextBlock.MIN_FONT_SIZE_SP,
                                ConvertedTextBlock.MAX_FONT_SIZE_SP
                            )
                        } else {
                            selected.fontSize
                        }
                        onTransformBlock(selected.id, selected.x, newY, newFont, selected.boxWidth)
                    }
                },
                onRotate = { deg -> onRotateBlock(selected.id, deg) },
                onEdit = { onEditBlock(selected) },
                onDelete = { onDeleteBlock(selected.id) }
            )
        }
    }
}

@Composable
private fun CleanConvertedTextItem(
    block: ConvertedTextBlock,
    fontFamily: FontFamily,
    transform: CanvasTransformState,
    layerOpacity: Float,
    isLocked: Boolean,
    isAudioListenMode: Boolean,
    isEraserActive: Boolean,
    isAudioHighlighted: Boolean,
    animateConvertMorph: Boolean = false,
    liveLasso: LassoLiveTransform? = null,
    onSelect: () -> Unit,
    onDoubleTapEdit: () -> Unit,
    onAudioTap: () -> Unit,
    onMeasuredWorldSize: (Size) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val accentColor = MaterialTheme.colorScheme.primary
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTapEdit)
    val currentOnAudioTap by rememberUpdatedState(onAudioTap)

    var measuredSize by remember(block.id) { mutableStateOf<Size?>(null) }
    val hasMeasured = measuredSize != null && measuredSize!!.width > 0f && measuredSize!!.height > 0f
    val measuredW = measuredSize?.width ?: 0f
    val measuredH = measuredSize?.height ?: 0f
    val liveScale = if (liveLasso != null) ((liveLasso.scaleX + liveLasso.scaleY) * 0.5f) else 1f
    val effX = if (liveLasso != null) {
        liveLasso.pivotX + (block.x - liveLasso.pivotX) * liveLasso.scaleX + liveLasso.dxWorld
    } else block.x
    val effY = if (liveLasso != null) {
        liveLasso.pivotY + (block.y - liveLasso.pivotY) * liveLasso.scaleY + liveLasso.dyWorld
    } else block.y
    val layoutOffset = if (hasMeasured) {
        val screenCenter = transform.worldToScreen(
            Offset(effX + measuredW * 0.5f * liveScale, effY + measuredH * 0.5f * liveScale)
        )
        IntOffset(
            (screenCenter.x - measuredW * 0.5f).roundToInt(),
            (screenCenter.y - measuredH * 0.5f).roundToInt()
        )
    } else {
        val screenPos = transform.worldToScreen(Offset(effX, effY))
        IntOffset(screenPos.x.roundToInt(), screenPos.y.roundToInt())
    }

    // El yazısı -> Font dönüşümünde sade, akıcı "Mürekkep -> Tipografi" yerleşim animasyonu (~320ms)
    val enterAlpha = remember(block.id) { Animatable(if (animateConvertMorph) 0f else 1f) }
    val enterScale = remember(block.id) { Animatable(if (animateConvertMorph) 0.94f else 1f) }
    val enterOffsetY = remember(block.id) { Animatable(if (animateConvertMorph) 6f else 0f) }
    val revealProgress = remember(block.id) { Animatable(if (animateConvertMorph) 0f else 1f) }

    LaunchedEffect(block.id) {
        if (animateConvertMorph) {
            launch { enterAlpha.animateTo(1f, animationSpec = tween(190, easing = FastOutSlowInEasing)) }
            launch {
                enterScale.animateTo(
                    1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch {
                enterOffsetY.animateTo(
                    0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch { revealProgress.animateTo(1f, animationSpec = tween(340, easing = FastOutSlowInEasing)) }
        }
    }

    Box(
        modifier = Modifier
            .offset { layoutOffset }
            .then(
                if (block.boxWidth > 0f) {
                    Modifier.requiredWidthIn(max = with(density) { block.boxWidth.coerceAtLeast(36f).toDp() })
                } else Modifier
            )
            .onSizeChanged { intSize ->
                val sz = Size(intSize.width.toFloat(), intSize.height.toFloat())
                measuredSize = sz
                onMeasuredWorldSize(sz)
            }
            .alpha(layerOpacity * enterAlpha.value)
            .graphicsLayer {
                transformOrigin = if (hasMeasured) TransformOrigin.Center else TransformOrigin(0f, 0f)
                rotationZ = block.rotationDegrees
                translationY = enterOffsetY.value * transform.scale
                scaleX = transform.scale * enterScale.value * liveScale
                scaleY = transform.scale * enterScale.value * liveScale
                compositingStrategy = if (block.erasedSegments.isNotEmpty()) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
            }
            .drawWithContent {
                drawContent()
                if (block.erasedSegments.isNotEmpty()) {
                    for (seg in block.erasedSegments) {
                        val startPt = Offset(seg.fromX, seg.fromY)
                        val endPt = Offset(seg.toX, seg.toY)
                        val strokeW = (seg.radius * 2f).coerceIn(3f, 44f)
                        if ((endPt - startPt).getDistanceSquared() < 1f) {
                            drawCircle(
                                color = Color.Black,
                                radius = strokeW * 0.5f,
                                center = startPt,
                                blendMode = BlendMode.Clear
                            )
                        } else {
                            drawLine(
                                color = Color.Black,
                                start = startPt,
                                end = endPt,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                                blendMode = BlendMode.Clear
                            )
                        }
                    }
                }
                // Sade ve zarif "Mürekkep -> Tipografi" geçişi: soldan sağa yumuşak vurgu + ince satır altı çizgisi
                val rp = revealProgress.value
                if (rp < 0.999f && size.width > 4f && size.height > 4f) {
                    val fadeEnvelope = sin(rp * PI).toFloat().coerceIn(0f, 1f)
                    // 1. Soldan sağa hafif mürekkep vurgusu (dikkat dağıtmadan dönüşümü hissettirir)
                    val sweepX = size.width * (-0.1f + 1.2f * rp)
                    val sweepHalfW = (size.width * 0.24f).coerceIn(18f, 72f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentColor.copy(alpha = fadeEnvelope * 0.18f),
                                Color.Transparent
                            ),
                            startX = sweepX - sweepHalfW,
                            endX = sweepX + sweepHalfW
                        )
                    )
                    // 2. Satır tabanında soldan sağa süzülen ince odak çizgisi
                    val lineStartX = size.width * (rp * 0.35f)
                    val lineEndX = size.width * (rp * 1.15f).coerceAtMost(1f)
                    if (lineEndX > lineStartX) {
                        drawLine(
                            color = accentColor.copy(alpha = fadeEnvelope * 0.55f),
                            start = Offset(lineStartX, size.height - 2f),
                            end = Offset(lineEndX, size.height - 2f),
                            strokeWidth = 2f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            .background(
                color = if (isAudioHighlighted) Color(0x44FFC107) else Color.Transparent,
                shape = RoundedCornerShape(6.dp)
            )
            .then(
                if (isAudioListenMode && !isEraserActive) {
                    Modifier.pointerInput(block.id, isAudioListenMode) {
                        detectTapGestures(onTap = { currentOnAudioTap() })
                    }
                } else if (!isLocked && !isEraserActive) {
                    Modifier.pointerInput(block.id) {
                        detectTapGestures(
                            onTap = { currentOnSelect() },
                            onDoubleTap = { currentOnDoubleTap() },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnSelect()
                            }
                        )
                    }
                } else Modifier
            )
    ) {
        val clampedFontSp = block.fontSize.coerceIn(
            ConvertedTextBlock.MIN_FONT_SIZE_SP,
            ConvertedTextBlock.MAX_FONT_SIZE_SP
        )
        Text(
            text = block.text,
            color = block.color,
            fontSize = clampedFontSp.sp,
            lineHeight = (clampedFontSp * 1.20f).sp,
            fontFamily = fontFamily,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}
