package com.inknote.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.tools.LassoSelection
import kotlin.math.roundToInt

private enum class LassoHandle {
    BODY, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

/**
 * Kement ile sürükleme/boyutlandırma anında 120 FPS canlı GPU önizleme dönüşümü.
 * Sürükleme bitince ViewModel'e tek seferde işlenir.
 */
@androidx.compose.runtime.Immutable
data class LassoLiveTransform(
    val dxWorld: Float = 0f,
    val dyWorld: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val pivotX: Float = 0f,
    val pivotY: Float = 0f
)

/**
 * 120 FPS Kement (Lasso) seçim katmanı:
 * - Sürekli 120Hz animasyon recomposition'ı kaldırıldı (statik kesikli çerçeve -> 0 FPS kaybı).
 * - Taşıma ve boyutlandırma sırasında yalnızca hafif çerçeve GPU'da canlı kayar,
 *   parmak bırakılınca ViewModel tek seferde güncellenir (0 takılma, 0 GPU cache yenileme fırtınası).
 * - Eylem çubuğu her zaman seçimin üstünde ekran içine sabitlenir; sürüklerken nazikçe gizlenir.
 */
@Composable
fun LassoOverlay(
    selection: LassoSelection,
    transform: CanvasTransformState,
    onMove: (deltaWorldX: Float, deltaWorldY: Float) -> Unit,
    onResizeBounds: (centerX: Float, centerY: Float, newWidth: Float, newHeight: Float) -> Unit,
    onRecolor: () -> Unit,
    onQuickRecolor: (Color) -> Unit,
    onDuplicate: () -> Unit,
    onConvertToText: () -> Unit,
    onDelete: () -> Unit,
    onClearSelection: () -> Unit,
    onLiveTransformChanged: (LassoLiveTransform?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val accent = Color(0xFF2563EB)
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var colorBarExpanded by remember(selection) { mutableStateOf(false) }

    val latestSelection by rememberUpdatedState(selection)
    val latestTransform by rememberUpdatedState(transform)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnResize by rememberUpdatedState(onResizeBounds)
    val latestOnClear by rememberUpdatedState(onClearSelection)
    val latestOnLiveTransform by rememberUpdatedState(onLiveTransformChanged)

    var activeHandle by remember { mutableStateOf<LassoHandle?>(null) }
    // Sürükleme/boyutlandırma anında sıfır-recomposition canlı dünya kutusu (parmak kalkınca tek seferde commit edilir)
    var liveLeftW by remember(selection) { mutableFloatStateOf(selection.bounds.left) }
    var liveTopW by remember(selection) { mutableFloatStateOf(selection.bounds.top) }
    var liveRightW by remember(selection) { mutableFloatStateOf(selection.bounds.right) }
    var liveBottomW by remember(selection) { mutableFloatStateOf(selection.bounds.bottom) }

    val curLeftW = if (activeHandle != null) liveLeftW else selection.bounds.left
    val curTopW = if (activeHandle != null) liveTopW else selection.bounds.top
    val curRightW = if (activeHandle != null) liveRightW else selection.bounds.right
    val curBottomW = if (activeHandle != null) liveBottomW else selection.bounds.bottom

    val topLeftScreen = transform.worldToScreen(Offset(curLeftW, curTopW))
    val bottomRightScreen = transform.worldToScreen(Offset(curRightW, curBottomW))
    val boxLeft = topLeftScreen.x
    val boxTop = topLeftScreen.y
    val boxW = (bottomRightScreen.x - topLeftScreen.x).coerceAtLeast(48f)
    val boxH = (bottomRightScreen.y - topLeftScreen.y).coerceAtLeast(48f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { overlaySize = it }
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    val tf = latestTransform
                    val tl = tf.worldToScreen(latestSelection.bounds.topLeft)
                    val br = tf.worldToScreen(latestSelection.bounds.bottomRight)
                    val pad = 28f
                    val inside = tap.x in (tl.x - pad)..(br.x + pad) && tap.y in (tl.y - pad)..(br.y + pad)
                    if (!inside) {
                        latestOnClear()
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        val tf = latestTransform
                        val b = latestSelection.bounds
                        val tl = tf.worldToScreen(b.topLeft)
                        val br = tf.worldToScreen(b.bottomRight)
                        val tr = Offset(br.x, tl.y)
                        val bl = Offset(tl.x, br.y)
                        val cornerHit = 38f * density.density
                        val handle = when {
                            (start - tl).getDistance() <= cornerHit -> LassoHandle.TOP_LEFT
                            (start - tr).getDistance() <= cornerHit -> LassoHandle.TOP_RIGHT
                            (start - bl).getDistance() <= cornerHit -> LassoHandle.BOTTOM_LEFT
                            (start - br).getDistance() <= cornerHit -> LassoHandle.BOTTOM_RIGHT
                            start.x in (tl.x - 18f)..(br.x + 18f) && start.y in (tl.y - 18f)..(br.y + 18f) -> LassoHandle.BODY
                            else -> null
                        }
                        if (handle != null) {
                            liveLeftW = b.left
                            liveTopW = b.top
                            liveRightW = b.right
                            liveBottomW = b.bottom
                            activeHandle = handle
                        }
                    },
                    onDragEnd = {
                        val handle = activeHandle
                        val orig = latestSelection.bounds
                        activeHandle = null
                        latestOnLiveTransform(null)
                        if (handle == LassoHandle.BODY) {
                            val totalDx = liveLeftW - orig.left
                            val totalDy = liveTopW - orig.top
                            if (totalDx != 0f || totalDy != 0f) {
                                latestOnMove(totalDx, totalDy)
                            }
                        } else if (handle != null) {
                            val newW = (liveRightW - liveLeftW).coerceAtLeast(48f)
                            val newH = (liveBottomW - liveTopW).coerceAtLeast(48f)
                            latestOnResize(
                                (liveLeftW + liveRightW) * 0.5f,
                                (liveTopW + liveBottomW) * 0.5f,
                                newW,
                                newH
                            )
                        }
                    },
                    onDragCancel = {
                        activeHandle = null
                        latestOnLiveTransform(null)
                    },
                    onDrag = { change, dragAmount ->
                        val handle = activeHandle ?: return@detectDragGestures
                        change.consume()
                        val tf = latestTransform
                        val dxWorld = dragAmount.x / tf.scale
                        val dyWorld = dragAmount.y / tf.scale
                        val orig = latestSelection.bounds
                        when (handle) {
                            LassoHandle.BODY -> {
                                liveLeftW += dxWorld
                                liveRightW += dxWorld
                                liveTopW += dyWorld
                                liveBottomW += dyWorld
                                latestOnLiveTransform(
                                    LassoLiveTransform(
                                        dxWorld = liveLeftW - orig.left,
                                        dyWorld = liveTopW - orig.top,
                                        scaleX = 1f,
                                        scaleY = 1f,
                                        pivotX = orig.center.x,
                                        pivotY = orig.center.y
                                    )
                                )
                            }
                            LassoHandle.TOP_LEFT -> {
                                liveLeftW = (liveLeftW + dxWorld).coerceAtMost(liveRightW - 48f)
                                liveTopW = (liveTopW + dyWorld).coerceAtMost(liveBottomW - 48f)
                                val newCx = (liveLeftW + liveRightW) * 0.5f
                                val newCy = (liveTopW + liveBottomW) * 0.5f
                                latestOnLiveTransform(
                                    LassoLiveTransform(
                                        dxWorld = newCx - orig.center.x,
                                        dyWorld = newCy - orig.center.y,
                                        scaleX = ((liveRightW - liveLeftW) / orig.width.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        scaleY = ((liveBottomW - liveTopW) / orig.height.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        pivotX = orig.center.x,
                                        pivotY = orig.center.y
                                    )
                                )
                            }
                            LassoHandle.TOP_RIGHT -> {
                                liveRightW = (liveRightW + dxWorld).coerceAtLeast(liveLeftW + 48f)
                                liveTopW = (liveTopW + dyWorld).coerceAtMost(liveBottomW - 48f)
                                val newCx = (liveLeftW + liveRightW) * 0.5f
                                val newCy = (liveTopW + liveBottomW) * 0.5f
                                latestOnLiveTransform(
                                    LassoLiveTransform(
                                        dxWorld = newCx - orig.center.x,
                                        dyWorld = newCy - orig.center.y,
                                        scaleX = ((liveRightW - liveLeftW) / orig.width.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        scaleY = ((liveBottomW - liveTopW) / orig.height.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        pivotX = orig.center.x,
                                        pivotY = orig.center.y
                                    )
                                )
                            }
                            LassoHandle.BOTTOM_LEFT -> {
                                liveLeftW = (liveLeftW + dxWorld).coerceAtMost(liveRightW - 48f)
                                liveBottomW = (liveBottomW + dyWorld).coerceAtLeast(liveTopW + 48f)
                                val newCx = (liveLeftW + liveRightW) * 0.5f
                                val newCy = (liveTopW + liveBottomW) * 0.5f
                                latestOnLiveTransform(
                                    LassoLiveTransform(
                                        dxWorld = newCx - orig.center.x,
                                        dyWorld = newCy - orig.center.y,
                                        scaleX = ((liveRightW - liveLeftW) / orig.width.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        scaleY = ((liveBottomW - liveTopW) / orig.height.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        pivotX = orig.center.x,
                                        pivotY = orig.center.y
                                    )
                                )
                            }
                            LassoHandle.BOTTOM_RIGHT -> {
                                liveRightW = (liveRightW + dxWorld).coerceAtLeast(liveLeftW + 48f)
                                liveBottomW = (liveBottomW + dyWorld).coerceAtLeast(liveTopW + 48f)
                                val newCx = (liveLeftW + liveRightW) * 0.5f
                                val newCy = (liveTopW + liveBottomW) * 0.5f
                                latestOnLiveTransform(
                                    LassoLiveTransform(
                                        dxWorld = newCx - orig.center.x,
                                        dyWorld = newCy - orig.center.y,
                                        scaleX = ((liveRightW - liveLeftW) / orig.width.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        scaleY = ((liveBottomW - liveTopW) / orig.height.coerceAtLeast(20f)).coerceIn(0.2f, 5f),
                                        pivotX = orig.center.x,
                                        pivotY = orig.center.y
                                    )
                                )
                            }
                        }
                    }
                )
            }
    ) {
        // 1. Kesikli seçim çerçevesi + 4 köşe tutamağı (0 sürekli animasyon -> 120 FPS)
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer()) {
            drawRoundRect(
                color = accent.copy(alpha = if (activeHandle != null) 0.14f else 0.08f),
                topLeft = Offset(boxLeft, boxTop),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(boxLeft, boxTop),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(
                    width = 2.4f * density.density,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                )
            )
            val handleR = 7.5f * density.density
            listOf(
                Offset(boxLeft, boxTop),
                Offset(boxLeft + boxW, boxTop),
                Offset(boxLeft, boxTop + boxH),
                Offset(boxLeft + boxW, boxTop + boxH)
            ).forEach { c ->
                drawCircle(color = Color.White, radius = handleR, center = c)
                drawCircle(
                    color = accent,
                    radius = handleR,
                    center = c,
                    style = Stroke(width = 2.4f * density.density)
                )
            }
        }

        // 2. Yüzen Eylem Menüsü (Kopyala, Renk, Metin, Sil, Kapat)
        val canRecolor = selection.strokeIds.isNotEmpty() ||
            selection.shapeIds.isNotEmpty() ||
            selection.textBlockIds.isNotEmpty() ||
            selection.tapeIds.isNotEmpty()
        val canConvert = selection.strokeIds.isNotEmpty()
        val quickColors = listOf(
            Color(0xFF1C1B1F),
            Color(0xFF2563EB),
            Color(0xFFDC2626),
            Color(0xFF16A34A),
            Color(0xFF9333EA),
            Color(0xFFEA580C)
        )

        var barSize by remember { mutableStateOf(IntSize.Zero) }
        val estW = if (barSize.width > 0) barSize.width.toFloat() else 300f * density.density
        val estH = if (barSize.height > 0) barSize.height.toFloat() else 52f * density.density
        val maxX = (overlaySize.width - estW - 16f).coerceAtLeast(12f)
        val barX = (boxLeft + boxW * 0.5f - estW * 0.5f).coerceIn(12f, maxX)
        val minTopY = 64f * density.density
        val maxBottomY = (overlaySize.height - estH - 20f).coerceAtLeast(minTopY)
        val barY = (boxTop - estH - 14f * density.density).coerceIn(minTopY, maxBottomY)
        val barAlpha by animateFloatAsState(
            targetValue = if (activeHandle != null) 0f else 1f,
            animationSpec = tween(durationMillis = 120),
            label = "lassoBarAlpha"
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .offset { IntOffset(barX.roundToInt(), barY.roundToInt()) }
                .graphicsLayer { alpha = barAlpha }
                .onSizeChanged { barSize = it }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    LassoActionChip(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Kopyala",
                        onClick = onDuplicate
                    )
                    if (canRecolor) {
                        LassoActionChip(
                            icon = Icons.Rounded.Palette,
                            label = "Renk",
                            highlighted = colorBarExpanded,
                            onClick = { colorBarExpanded = !colorBarExpanded }
                        )
                    }
                    if (canConvert) {
                        LassoActionChip(
                            icon = Icons.Rounded.TextFields,
                            label = "Metin",
                            onClick = onConvertToText
                        )
                    }
                    LassoActionChip(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Sil",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = onDelete
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(22.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClearSelection),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Seçimi Kapat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = colorBarExpanded && canRecolor) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickColors.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                                    .clickable { onQuickRecolor(col) }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable {
                                    colorBarExpanded = false
                                    onRecolor()
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Özel",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LassoActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val bg = if (highlighted) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else tint
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = fg
        )
    }
}
