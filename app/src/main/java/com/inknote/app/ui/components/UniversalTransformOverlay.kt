package com.inknote.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.inknote.app.model.CanvasTransformState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val UniversalSelectionBlue = Color(0xFF1A73E8)
private const val DEFAULT_MIN_SIZE = 60f

private enum class EdgeHandle { TOP, BOTTOM, LEFT, RIGHT }

/**
 * Tuvaldeki tüm seçilebilir nesneler (Fotoğraf, Şekil, Çıkartma, Fontlu Metin) için
 * tek ortak **8 tutamaçlı + 360° döndürmeli + Zoom/Pan uyumlu** dönüşüm motoru:
 *
 * - **Gövde sürükleme:** `dragAmount / transform.scale` + `consume()` ile 1:1 akıcı taşıma.
 * - **4 Köşe Tutamacı (yuvarlak, `32.dp` dokunma alanı):** En-boy oranını koruyarak büyütme/küçültme.
 * - **4 Kenar Tutamacı (kapsül, `32.dp` dokunma alanı):** Sürükleme vektörünü `cos(-rad), sin(-rad)` ile
 *   nesnenin kendi açısına çevirerek yalnızca genişliği (`width`) veya yalnızca yüksekliği (`height`)
 *   karşı kenarı sabit tutarak bağımsız büyütüp küçültür.
 * - **Döndürme Tutamacı (`36.dp` dokunma alanı):** `atan2` ile 360° döndürme + 0°/90°/180°/270° ±3° mıknatıslanma.
 * - **Üst Hızlı Araç Çubuğu:** İsteğe bağlı Düzenle (`onEdit`) ve Sil (`onDelete`) butonları.
 */
@Composable
fun UniversalTransformOverlay(
    itemId: String,
    centerX: Float,
    centerY: Float,
    width: Float,
    height: Float,
    rotationDegrees: Float,
    transform: CanvasTransformState,
    minSize: Float = DEFAULT_MIN_SIZE,
    minHeight: Float = minSize,
    minEdgeWidth: Float = minSize,
    enableBodyDrag: Boolean = true,
    onMoveDelta: (dxWorld: Float, dyWorld: Float) -> Unit,
    onCornerResizeStart: (() -> Unit)? = null,
    onCornerResize: (newWidth: Float, newHeight: Float, scaleFactor: Float) -> Unit,
    onEdgeResize: (newCenterX: Float, newCenterY: Float, newWidth: Float, newHeight: Float) -> Unit,
    onRotate: (newRotationDegrees: Float) -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val curCenterX by rememberUpdatedState(centerX)
    val curCenterY by rememberUpdatedState(centerY)
    val curWidth by rememberUpdatedState(width)
    val curHeight by rememberUpdatedState(height)
    val curRotation by rememberUpdatedState(rotationDegrees)
    val curTransform by rememberUpdatedState(transform)
    val curMinSize by rememberUpdatedState(minSize)
    val curMinHeight by rememberUpdatedState(minHeight)
    val curMinEdgeWidth by rememberUpdatedState(minEdgeWidth)
    val curOnMoveDelta by rememberUpdatedState(onMoveDelta)
    val curOnCornerResizeStart by rememberUpdatedState(onCornerResizeStart)
    val curOnCornerResize by rememberUpdatedState(onCornerResize)
    val curOnEdgeResize by rememberUpdatedState(onEdgeResize)
    val curOnRotate by rememberUpdatedState(onRotate)

    val screenCenter = transform.worldToScreen(Offset(centerX, centerY))
    val screenW = (width * transform.scale).coerceAtLeast(24f)
    val screenH = (height * transform.scale).coerceAtLeast(24f)
    val halfW = screenW * 0.5f
    val halfH = screenH * 0.5f

    fun rotateAroundCenter(localX: Float, localY: Float): Offset {
        val rad = Math.toRadians(rotationDegrees.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        return Offset(
            x = screenCenter.x + localX * cosA - localY * sinA,
            y = screenCenter.y + localX * sinA + localY * cosA
        )
    }

    val topLeft = rotateAroundCenter(-halfW, -halfH)
    val topRight = rotateAroundCenter(halfW, -halfH)
    val bottomRight = rotateAroundCenter(halfW, halfH)
    val bottomLeft = rotateAroundCenter(-halfW, halfH)

    val topCenter = rotateAroundCenter(0f, -halfH)
    val bottomCenter = rotateAroundCenter(0f, halfH)
    val leftCenter = rotateAroundCenter(-halfW, 0f)
    val rightCenter = rotateAroundCenter(halfW, 0f)

    val stemPx = with(density) { 38.dp.toPx() }
    val rotateHandlePos = rotateAroundCenter(0f, -halfH - stemPx)

    var isRotating by remember(itemId) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // 0. Gövde Taşıma Alanı (Seçili çerçevenin içinden sürükleyerek 1:1 taşıma)
        if (enableBodyDrag) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (screenCenter.x - halfW).roundToInt(),
                            (screenCenter.y - halfH).roundToInt()
                        )
                    }
                    .size(
                        width = with(density) { screenW.toDp() },
                        height = with(density) { screenH.toDp() }
                    )
                    .graphicsLayer { rotationZ = rotationDegrees }
                    .pointerInput(itemId) {
                        // Titremesiz (0 feedback-loop) 1:1 taşıma: hareket eden Box'ta her zaman positionChange() kullanılır!
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val slop = if (down.type == androidx.compose.ui.input.pointer.PointerType.Stylus) {
                                2.dp.toPx()
                            } else {
                                viewConfiguration.touchSlop * 0.4f
                            }
                            var started = false
                            var totalTravel = 0f
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val delta = change.position - change.previousPosition
                                if (delta == Offset.Zero) continue
                                if (!started) {
                                    totalTravel += delta.getDistance()
                                    if (totalTravel >= slop) {
                                        started = true
                                    }
                                }
                                if (started) {
                                    change.consume()
                                    val rad = Math.toRadians(curRotation.toDouble())
                                    val cosA = cos(rad).toFloat()
                                    val sinA = sin(rad).toFloat()
                                    val screenDx = delta.x * cosA - delta.y * sinA
                                    val screenDy = delta.x * sinA + delta.y * cosA
                                    val scale = curTransform.scale.coerceAtLeast(0.05f)
                                    curOnMoveDelta(screenDx / scale, screenDy / scale)
                                }
                            }
                        }
                    }
            )
        }

        // 1. Mavi seçim çerçevesi ve döndürme kolu çizgisi
        Canvas(modifier = Modifier.fillMaxSize()) {
            val borderPath = Path().apply {
                moveTo(topLeft.x, topLeft.y)
                lineTo(topRight.x, topRight.y)
                lineTo(bottomRight.x, bottomRight.y)
                lineTo(bottomLeft.x, bottomLeft.y)
                close()
            }
            drawPath(borderPath, color = UniversalSelectionBlue, style = Stroke(width = 2.dp.toPx()))
            drawLine(UniversalSelectionBlue, start = topCenter, end = rotateHandlePos, strokeWidth = 2.dp.toPx())
        }

        val hitPx = with(density) { 32.dp.toPx() }

        // 2. 4 KENAR TUTAMACI (Üst, Alt, Sol, Sağ ortalarında kapsül şeklinde — bağımsız W / H)
        val edgeHandles = listOf(
            EdgeHandle.TOP to topCenter,
            EdgeHandle.BOTTOM to bottomCenter,
            EdgeHandle.LEFT to leftCenter,
            EdgeHandle.RIGHT to rightCenter
        )
        edgeHandles.forEach { (edge, edgePos) ->
            val isHorizontalCapsule = edge == EdgeHandle.TOP || edge == EdgeHandle.BOTTOM
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (edgePos.x - hitPx * 0.5f).roundToInt(),
                            (edgePos.y - hitPx * 0.5f).roundToInt()
                        )
                    }
                    .size(32.dp)
                    .pointerInput(itemId, edge) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val deltaScreen = change.position - change.previousPosition
                                change.consume()
                                if (deltaScreen == Offset.Zero) continue

                                val tf = curTransform
                                val dxWorld = deltaScreen.x / tf.scale
                                val dyWorld = deltaScreen.y / tf.scale

                                // Sürükleme vektörünü nesnenin kendi açısına (-rotationDegrees) göre yerel eksene çevir
                                val rotDeg = curRotation.toDouble()
                                val negRad = Math.toRadians(-rotDeg)
                                val cosN = cos(negRad).toFloat()
                                val sinN = sin(negRad).toFloat()
                                val localDx = dxWorld * cosN - dyWorld * sinN
                                val localDy = dxWorld * sinN + dyWorld * cosN

                                val w0 = curWidth
                                val h0 = curHeight
                                var newW = w0
                                var newH = h0
                                var localShiftX = 0f
                                var localShiftY = 0f

                                when (edge) {
                                    EdgeHandle.RIGHT -> {
                                        newW = (w0 + localDx).coerceAtLeast(curMinEdgeWidth)
                                        localShiftX = (newW - w0) * 0.5f
                                    }
                                    EdgeHandle.LEFT -> {
                                        newW = (w0 - localDx).coerceAtLeast(curMinEdgeWidth)
                                        localShiftX = -(newW - w0) * 0.5f
                                    }
                                    EdgeHandle.BOTTOM -> {
                                        newH = (h0 + localDy).coerceAtLeast(curMinHeight)
                                        localShiftY = (newH - h0) * 0.5f
                                    }
                                    EdgeHandle.TOP -> {
                                        newH = (h0 - localDy).coerceAtLeast(curMinHeight)
                                        localShiftY = -(newH - h0) * 0.5f
                                    }
                                }

                                // Merkez kaymasını (+rotationDegrees) dünya eksenine geri çevir
                                val posRad = Math.toRadians(rotDeg)
                                val cosP = cos(posRad).toFloat()
                                val sinP = sin(posRad).toFloat()
                                val worldShiftX = localShiftX * cosP - localShiftY * sinP
                                val worldShiftY = localShiftX * sinP + localShiftY * cosP

                                curOnEdgeResize(
                                    curCenterX + worldShiftX,
                                    curCenterY + worldShiftY,
                                    newW,
                                    newH
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // İnce kapsül/çubuk tutamaç (nesne döndükçe kenarla paralel döner)
                Box(
                    modifier = Modifier
                        .graphicsLayer { rotationZ = rotationDegrees }
                        .size(
                            width = if (isHorizontalCapsule) 22.dp else 8.dp,
                            height = if (isHorizontalCapsule) 8.dp else 22.dp
                        )
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White)
                        .border(2.dp, UniversalSelectionBlue, RoundedCornerShape(4.dp))
                )
            }
        }

        // 3. 4 KÖŞE TUTAMACI (Yuvarlak noktalar, 32.dp dokunma alanı — en-boy oranını koruyarak ölçekleme)
        listOf(topLeft, topRight, bottomRight, bottomLeft).forEachIndexed { idx, cornerPos ->
            val curCornerPos by rememberUpdatedState(cornerPos)
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (cornerPos.x - hitPx * 0.5f).roundToInt(),
                            (cornerPos.y - hitPx * 0.5f).roundToInt()
                        )
                    }
                    .size(32.dp)
                    .pointerInput(itemId, idx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            curOnCornerResizeStart?.invoke()

                            val startCx = curCenterX
                            val startCy = curCenterY
                            val startW = curWidth
                            val startH = curHeight
                            val aspect = (startW / startH.coerceAtLeast(1f)).coerceAtLeast(0.05f)
                            val startHalfDiag = hypot(startW * 0.5f, startH * 0.5f).coerceAtLeast(1f)
                            val effectiveMinW = min(curMinSize, startW).coerceAtLeast(12f)
                            val effectiveMinH = min(curMinHeight, startH).coerceAtLeast(12f)

                            var pointerScreen = Offset(
                                curCornerPos.x - hitPx * 0.5f + down.position.x,
                                curCornerPos.y - hitPx * 0.5f + down.position.y
                            )
                            val startTf = curTransform
                            val startCenterScreen = startTf.worldToScreen(Offset(startCx, startCy))
                            val startPointerDist = hypot(
                                pointerScreen.x - startCenterScreen.x,
                                pointerScreen.y - startCenterScreen.y
                            ) / startTf.scale.coerceAtLeast(0.05f)
                            val refDist = startPointerDist.coerceAtLeast(startHalfDiag * 0.5f).coerceAtLeast(1f)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                pointerScreen += (change.position - change.previousPosition)
                                change.consume()

                                val tf = curTransform
                                val cScreen = tf.worldToScreen(Offset(startCx, startCy))
                                val worldDist = hypot(
                                    pointerScreen.x - cScreen.x,
                                    pointerScreen.y - cScreen.y
                                ) / tf.scale.coerceAtLeast(0.05f)

                                val factor = (worldDist / refDist).coerceAtLeast(0.05f)
                                var newW = startW * factor
                                var newH = newW / aspect

                                if (newW < effectiveMinW) {
                                    newW = effectiveMinW
                                    newH = newW / aspect
                                }
                                if (newH < effectiveMinH) {
                                    newH = effectiveMinH
                                    newW = newH * aspect
                                }
                                val effectiveFactor = (newW / startW.coerceAtLeast(1f)).coerceAtLeast(0.05f)
                                curOnCornerResize(newW, newH, effectiveFactor)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.2.dp, UniversalSelectionBlue, CircleShape)
                )
            }
        }

        // 4. DÖNDÜRME TUTAMACI (36.dp dokunma alanı, atan2 ile 360° + 0/90/180/270° ±3° mıknatıslanma)
        val rotHitPx = with(density) { 36.dp.toPx() }
        val curRotateHandlePos by rememberUpdatedState(rotateHandlePos)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (rotateHandlePos.x - rotHitPx * 0.5f).roundToInt(),
                        (rotateHandlePos.y - rotHitPx * 0.5f).roundToInt()
                    )
                }
                .size(36.dp)
                .pointerInput(itemId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isRotating = true

                        var pointerScreen = Offset(
                            curRotateHandlePos.x - rotHitPx * 0.5f + down.position.x,
                            curRotateHandlePos.y - rotHitPx * 0.5f + down.position.y
                        )

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                pointerScreen += (change.position - change.previousPosition)
                                change.consume()

                                val tf = curTransform
                                val cScreen = tf.worldToScreen(Offset(curCenterX, curCenterY))
                                val angleRad = atan2(
                                    (pointerScreen.y - cScreen.y).toDouble(),
                                    (pointerScreen.x - cScreen.x).toDouble()
                                )
                                val rawDeg = ((angleRad * 180.0 / PI) + 90.0 + 360.0) % 360.0
                                curOnRotate(snapUniversalAngle(rawDeg.toFloat()))
                            }
                        } finally {
                            isRotating = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = UniversalSelectionBlue,
                shadowElevation = 4.dp,
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                        contentDescription = "Döndür",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (isRotating) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xDD1C1B1F),
                modifier = Modifier.offset {
                    IntOffset(
                        (rotateHandlePos.x + 22f * density.density).roundToInt(),
                        (rotateHandlePos.y - 14f * density.density).roundToInt()
                    )
                }
            ) {
                Text(
                    text = "${rotationDegrees.roundToInt()}°",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // 5. ÜST HIZLI ARAÇ ÇUBUĞU (Düzenle [opsiyonel] + Sil)
        // Merkezin üst-sağında sabit durur (döndürürken köşeyle birlikte dönmez) ve
        // döndürme tutamacının (rotateHandlePos) üzerini ASLA kapatmaz!
        if (!isRotating) {
            val minY = min(min(topLeft.y, topRight.y), min(bottomLeft.y, bottomRight.y))
            val barWidthPx = with(density) { (if (onEdit != null) 76.dp else 40.dp).toPx() }
            val barHeightPx = with(density) { 36.dp.toPx() }
            val sideGapPx = with(density) { 34.dp.toPx() }
            val barY = (minY - with(density) { 54.dp.toPx() }).roundToInt().coerceAtLeast(16)
            val rightCandidateX = screenCenter.x + sideGapPx
            val distToRotate = hypot(
                (rightCandidateX + barWidthPx * 0.5f) - rotateHandlePos.x,
                (barY + barHeightPx * 0.5f) - rotateHandlePos.y
            )
            val barX = if (distToRotate < with(density) { 46.dp.toPx() }) {
                (screenCenter.x - sideGapPx - barWidthPx).roundToInt().coerceAtLeast(16)
            } else {
                rightCandidateX.roundToInt().coerceAtLeast(16)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 5.dp,
                modifier = Modifier.offset { IntOffset(barX, barY) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onEdit != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Düzenle",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Sil",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun snapUniversalAngle(deg: Float): Float {
    val targets = floatArrayOf(0f, 90f, 180f, 270f, 360f)
    for (t in targets) {
        if (abs(deg - t) <= 3f) return if (t == 360f) 0f else t
    }
    return deg
}
