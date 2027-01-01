package com.inknote.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val RULER_MIN_LENGTH_PX = 280f
private const val RULER_MAX_LENGTH_PX = 1480f

@Immutable
data class VirtualRulerState(
    val isVisible: Boolean = false,
    val centerX: Float = 560f,
    val centerY: Float = 420f,
    val angleDegrees: Float = 0f,
    val lengthPx: Float = 680f,
    val thicknessPx: Float = 112f
) {
    /**
     * Kalem ilk dokunduğunda cetvelin üst (`-1`) veya alt (`+1`) kenarına yakınsa
     * o kenarı döndürür; böylece tüm vuruş boyunca çizgi cetvele kilitlenir.
     */
    fun detectSnapEdge(screenPoint: Offset, snapMarginPx: Float = 72f): Int? {
        if (!isVisible) return null
        val rad = angleDegrees * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = screenPoint.x - centerX
        val dy = screenPoint.y - centerY
        val u = dx * cosA + dy * sinA
        val v = -dx * sinA + dy * cosA
        val halfLen = lengthPx * 0.5f + 42f
        val halfThick = thicknessPx * 0.5f
        if (abs(u) > halfLen) return null

        val topDist = abs(v + halfThick)
        val bottomDist = abs(v - halfThick)
        return when {
            topDist <= snapMarginPx && topDist <= bottomDist -> -1
            bottomDist <= snapMarginPx -> 1
            else -> null
        }
    }

    /**
     * Herhangi bir ekran noktasını kilitlenmiş cetvel kenarına (`edge = -1` üst, `+1` alt)
     * tam dik olarak izdüşürerek cetvel boyunca jilet gibi düz çizgi üretir.
     */
    fun projectOntoEdge(screenPoint: Offset, edge: Int): Offset {
        val rad = angleDegrees * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = screenPoint.x - centerX
        val dy = screenPoint.y - centerY
        val halfLen = lengthPx * 0.5f + 16f
        val u = (dx * cosA + dy * sinA).coerceIn(-halfLen, halfLen)
        val snappedV = if (edge < 0) -(thicknessPx * 0.5f + 3f) else (thicknessPx * 0.5f + 3f)
        return Offset(
            x = centerX + u * cosA - snappedV * sinA,
            y = centerY + u * sinA + snappedV * cosA
        )
    }

    /**
     * Ekran koordinatındaki bir kalem noktasını cetvelin üst veya alt kenarına yakınsa
     * manyetik olarak o kenara hizalar.
     */
    fun snapScreenPoint(screenPoint: Offset, snapMarginPx: Float = 72f): Offset? {
        val edge = detectSnapEdge(screenPoint, snapMarginPx) ?: return null
        return projectOntoEdge(screenPoint, edge)
    }

    companion object {
        fun snapAngle(rawDeg: Float): Float {
            var a = rawDeg % 360f
            if (a < 0f) a += 360f
            val targets = floatArrayOf(0f, 30f, 45f, 60f, 90f, 120f, 135f, 150f, 180f, 210f, 225f, 240f, 270f, 300f, 315f, 330f, 360f)
            for (t in targets) {
                if (abs(a - t) <= 3.0f) return t % 360f
            }
            return a
        }
    }
}

/**
 * Baştan tasarlanmış, sıfır titremeli Google M3 Sanal Cetvel & İletki aracı:
 * - **Gövde (1 parmak):** 1:1 pürüzsüz taşıma.
 * - **Gövde (2 parmak):** Aynı anda 360° döndürme + boy büyütme/küçültme.
 * - **Sol & Sağ Uç Tutamaçları:** Tek parmakla/kalemle cetveli uzatma/kısaltma (karşı uç sabit kalır).
 * - **Üst Dairesel Döndürme Tutamacı:** Tek parmakla/kalemle `atan2` tabanlı 360° hassas döndürme
 *   (`0° / 30° / 45° / 60° / 90°` manyetik kilit + canlı derece göstergesi).
 */
@Composable
fun VirtualRulerOverlay(
    state: VirtualRulerState,
    isDarkTheme: Boolean,
    onUpdateState: (VirtualRulerState) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.isVisible) return

    val density = LocalDensity.current
    val widthDp = with(density) { state.lengthPx.toDp() }
    val heightDp = with(density) { state.thicknessPx.toDp() }

    val rulerBg = if (isDarkTheme) Color(0xE0282A2C) else Color(0xE8FFFFFF)
    val tickColor = if (isDarkTheme) Color(0xFFC4C7C5) else Color(0xFF444746)
    val accentColor = MaterialTheme.colorScheme.primary

    val latestState by rememberUpdatedState(state)
    val latestOnUpdate by rememberUpdatedState(onUpdateState)
    var isRotating by remember { mutableStateOf(false) }

    val rad = state.angleDegrees * (PI / 180.0)
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()

    // Ekran koordinatlarında Sol Uç, Sağ Uç ve Üst Döndürme tutamaç konumları
    val halfLen = state.lengthPx * 0.5f
    val leftEndScreen = Offset(state.centerX - halfLen * cosA, state.centerY - halfLen * sinA)
    val rightEndScreen = Offset(state.centerX + halfLen * cosA, state.centerY + halfLen * sinA)
    val knobDist = state.thicknessPx * 0.5f + with(density) { 30.dp.toPx() }
    val rotateKnobScreen = Offset(state.centerX + knobDist * sinA, state.centerY - knobDist * cosA)

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Cetvel Gövdesi (1 parmak taşıma + 2 parmak döndürme & boy büyütme/küçültme)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = rulerBg,
            shadowElevation = 6.dp,
            border = BorderStroke(1.4.dp, accentColor.copy(alpha = 0.65f)),
            modifier = Modifier
                .offset {
                    IntOffset(
                        (state.centerX - state.lengthPx * 0.5f).roundToInt(),
                        (state.centerY - state.thicknessPx * 0.5f).roundToInt()
                    )
                }
                .size(width = widthDp, height = heightDp)
                .graphicsLayer {
                    rotationZ = state.angleDegrees
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, rotation ->
                        val cur = latestState
                        val r = cur.angleDegrees * (PI / 180.0)
                        val c = cos(r).toFloat()
                        val s = sin(r).toFloat()
                        val worldPanX = pan.x * c - pan.y * s
                        val worldPanY = pan.x * s + pan.y * c
                        val nextAngle = if (abs(rotation) > 0.01f) {
                            VirtualRulerState.snapAngle(cur.angleDegrees + rotation)
                        } else {
                            cur.angleDegrees
                        }
                        val nextLen = if (abs(zoom - 1f) > 0.002f) {
                            (cur.lengthPx * zoom).coerceIn(RULER_MIN_LENGTH_PX, RULER_MAX_LENGTH_PX)
                        } else {
                            cur.lengthPx
                        }
                        latestOnUpdate(
                            cur.copy(
                                centerX = cur.centerX + worldPanX,
                                centerY = cur.centerY + worldPanY,
                                angleDegrees = nextAngle,
                                lengthPx = nextLen
                            )
                        )
                    }
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Üst ve alt kenar çizim rehberi çizgisi + milimetre / santimetre çentikleri
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Belirgin çizim kenarı kılavuzları (üst ve alt)
                    drawLine(accentColor.copy(alpha = 0.65f), Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), 2.dp.toPx())
                    drawLine(accentColor.copy(alpha = 0.65f), Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx())

                    val stepPx = 10.dp.toPx()
                    var x = stepPx
                    var idx = 1
                    while (x < size.width - stepPx * 0.5f) {
                        val isCm = idx % 5 == 0
                        val tickH = if (isCm) 14.dp.toPx() else 7.dp.toPx()
                        val stroke = if (isCm) 1.5.dp.toPx() else 1.dp.toPx()
                        val col = if (isCm) accentColor.copy(alpha = 0.85f) else tickColor.copy(alpha = 0.55f)
                        drawLine(col, Offset(x, 0f), Offset(x, tickH), stroke)
                        drawLine(col, Offset(x, size.height), Offset(x, size.height - tickH), stroke)
                        x += stepPx
                        idx++
                    }
                }

                // Orta kontrol kapsülü: Canlı Derece Göstergesi + Kapat
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${state.angleDegrees.roundToInt()}°",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cetveli Kapat",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // 2. Döndürme tutamacı bağlantı çizgisi
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topEdgeMid = Offset(
                state.centerX + (state.thicknessPx * 0.5f) * sinA,
                state.centerY - (state.thicknessPx * 0.5f) * cosA
            )
            drawLine(
                color = accentColor.copy(alpha = 0.7f),
                start = topEdgeMid,
                end = rotateKnobScreen,
                strokeWidth = 2.dp.toPx()
            )
        }

        // 3. Sol Uç Uzatma/Kısaltma Tutamacı (Ekran koordinatında sıfır titreme!)
        RulerStretchHandle(
            screenCenter = leftEndScreen,
            accentColor = accentColor,
            isRightEnd = false,
            latestState = { latestState },
            onUpdate = { latestOnUpdate(it) }
        )

        // 4. Sağ Uç Uzatma/Kısaltma Tutamacı
        RulerStretchHandle(
            screenCenter = rightEndScreen,
            accentColor = accentColor,
            isRightEnd = true,
            latestState = { latestState },
            onUpdate = { latestOnUpdate(it) }
        )

        // 5. Üst Dairesel 360° Döndürme Tutamacı (atan2 ile hassas tek parmak/kalem döndürme)
        val knobSizePx = with(density) { 36.dp.toPx() }
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (rotateKnobScreen.x - knobSizePx * 0.5f).roundToInt(),
                        (rotateKnobScreen.y - knobSizePx * 0.5f).roundToInt()
                    )
                }
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isRotating) accentColor else MaterialTheme.colorScheme.primaryContainer)
                .border(1.5.dp, accentColor, CircleShape)
                .pointerInput(Unit) {
                    var dragPos = Offset.Zero
                    detectDragGestures(
                        onDragStart = {
                            isRotating = true
                            val cur = latestState
                            val r = cur.angleDegrees * (PI / 180.0)
                            val d = cur.thicknessPx * 0.5f + 30.dp.toPx()
                            dragPos = Offset(
                                cur.centerX + d * sin(r).toFloat(),
                                cur.centerY - d * cos(r).toFloat()
                            )
                        },
                        onDragEnd = { isRotating = false },
                        onDragCancel = { isRotating = false }
                    ) { change, dragAmount ->
                        change.consume()
                        dragPos += dragAmount
                        val cur = latestState
                        val rawAngleDeg = Math.toDegrees(
                            atan2(
                                (dragPos.y - cur.centerY).toDouble(),
                                (dragPos.x - cur.centerX).toDouble()
                            )
                        ).toFloat() + 90f
                        latestOnUpdate(cur.copy(angleDegrees = VirtualRulerState.snapAngle(rawAngleDeg)))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                contentDescription = "Cetveli Döndür",
                tint = if (isRotating) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun RulerStretchHandle(
    screenCenter: Offset,
    accentColor: Color,
    isRightEnd: Boolean,
    latestState: () -> VirtualRulerState,
    onUpdate: (VirtualRulerState) -> Unit
) {
    val density = LocalDensity.current
    val hitSizePx = with(density) { 34.dp.toPx() }
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (screenCenter.x - hitSizePx * 0.5f).roundToInt(),
                    (screenCenter.y - hitSizePx * 0.5f).roundToInt()
                )
            }
            .size(34.dp)
            .pointerInput(isRightEnd) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val cur = latestState()
                    val r = cur.angleDegrees * (PI / 180.0)
                    val c = cos(r).toFloat()
                    val s = sin(r).toFloat()
                    // Sürükleme vektörünü cetvel eksenine izdüşür
                    val alongAxis = dragAmount.x * c + dragAmount.y * s
                    val deltaLen = if (isRightEnd) alongAxis else -alongAxis
                    val newLen = (cur.lengthPx + deltaLen).coerceIn(RULER_MIN_LENGTH_PX, RULER_MAX_LENGTH_PX)
                    val actualDelta = newLen - cur.lengthPx
                    // Karşı ucu sabit tutmak için merkezi yarım delta kadar kaydır
                    val shift = if (isRightEnd) actualDelta * 0.5f else -actualDelta * 0.5f
                    onUpdate(
                        cur.copy(
                            lengthPx = newLen,
                            centerX = cur.centerX + shift * c,
                            centerY = cur.centerY + shift * s
                        )
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.5.dp, accentColor, CircleShape)
        )
    }
}
