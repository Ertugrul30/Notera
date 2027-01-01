package com.inknote.app.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Notera Material Design 3 Özel Renk Seçici (HSL Spektrum + Dikey Parlaklık Sütunu + RGB/HEX):
 * - Sol: Yatay 360° Ton (Hue) × Dikey Doygunluk (Saturation: üst canlı → alt gri) 2D spektrum alanı
 * - Sağ: Dikey Parlaklık (Lightness: üst beyaz → orta saf ton → alt siyah) çubuğu ve ok göstergesi
 * - Alt: `RGB` / `HEX` model geçişi + `Kırmızı (R)`, `Yeşil (G)`, `Mavi (B)` hassas adım/sayısal girişleri
 */
@Composable
fun NoteraSpectrumColorPicker(
    initialColor: Color,
    onColorChanged: (Color) -> Unit,
    modifier: Modifier = Modifier,
    spectrumHeight: Dp = 188.dp
) {
    val initHsl = remember(initialColor) { colorToHsl(initialColor) }
    var hue by remember { mutableFloatStateOf(initHsl[0]) }         // 0..360
    var sat by remember { mutableFloatStateOf(initHsl[1]) }         // 0..1 (1 = üst canlı, 0 = alt gri)
    var light by remember { mutableFloatStateOf(initHsl[2]) }       // 0..1 (1 = üst beyaz, 0.5 = saf, 0 = alt siyah)
    var modelTab by remember { mutableIntStateOf(0) }               // 0 = RGB, 1 = HEX

    val latestOnColorChanged by rememberUpdatedState(onColorChanged)
    val currentColor = remember(hue, sat, light) { hslToColor(hue, sat, light) }
    val argb = currentColor.toArgb()
    val rVal = (argb ushr 16) and 0xFF
    val gVal = (argb ushr 8) and 0xFF
    val bVal = argb and 0xFF
    val hexCode = remember(argb) { String.format("#%06X", 0xFFFFFF and argb) }

    var hexDraft by remember(hexCode) { mutableStateOf(hexCode) }

    fun emitHsl(h: Float, s: Float, l: Float) {
        hue = h.coerceIn(0f, 360f)
        sat = s.coerceIn(0f, 1f)
        light = l.coerceIn(0f, 1f)
        latestOnColorChanged(hslToColor(hue, sat, light))
    }

    fun emitRgb(r: Int, g: Int, b: Int) {
        val c = Color(
            red = r.coerceIn(0, 255) / 255f,
            green = g.coerceIn(0, 255) / 255f,
            blue = b.coerceIn(0, 255) / 255f,
            alpha = 1f
        )
        val hsl = colorToHsl(c)
        hue = hsl[0]
        sat = hsl[1]
        light = hsl[2]
        latestOnColorChanged(c)
    }

    val rainbowColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    val pureMidColor = remember(hue, sat) { hslToColor(hue, sat, 0.5f) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Üst Satır: Başlık + Seçili Renk & HEX Önizleme Rozeti
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Renkler",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(currentColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
                    )
                    Text(
                        text = hexCode,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Ana Alan: 2D Hue×Saturation Spektrum Dikdörtgeni + Sağda Dikey Parlaklık Çubuğu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(spectrumHeight),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Sol: 2D Hue (X) × Saturation (Y) Spektrum Kutusu
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            fun updateAt(pos: Offset) {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val nextHue = (pos.x / w).coerceIn(0f, 1f) * 360f
                                val nextSat = 1f - (pos.y / h).coerceIn(0f, 1f)
                                emitHsl(nextHue, nextSat, light)
                            }
                            updateAt(down.position)
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) break
                                updateAt(change.position)
                                change.consume()
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Yatay gökkuşağı tonları
                    drawRect(brush = Brush.horizontalGradient(rainbowColors))
                    // Dikey doygunluk (üst saf ton -> alt nötr gri #808080)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xFF808080))
                        )
                    )

                    // Nişangah (Crosshair) göstergesi
                    val cx = (hue / 360f).coerceIn(0f, 1f) * size.width
                    val cy = (1f - sat).coerceIn(0f, 1f) * size.height
                    val arm = 8.dp.toPx()
                    val gap = 3.5.dp.toPx()
                    val strokeW = 2.dp.toPx()

                    // Dış beyaz kontrast + iç koyu nişangah
                    drawCircle(
                        color = Color.White,
                        radius = 4.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawLine(Color.Black, Offset(cx - arm, cy), Offset(cx - gap, cy), strokeWidth = strokeW)
                    drawLine(Color.Black, Offset(cx + gap, cy), Offset(cx + arm, cy), strokeWidth = strokeW)
                    drawLine(Color.Black, Offset(cx, cy - arm), Offset(cx, cy - gap), strokeWidth = strokeW)
                    drawLine(Color.Black, Offset(cx, cy + gap), Offset(cx, cy + arm), strokeWidth = strokeW)
                }
            }

            // 2. Sağ: Dikey Parlaklık (Lightness: Beyaz -> Seçili Ton -> Siyah) + Ok Göstergesi
            Row(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            fun updateL(yPos: Float) {
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val nextLight = 1f - (yPos / h).coerceIn(0f, 1f)
                                emitHsl(hue, sat, nextLight)
                            }
                            updateL(down.position.y)
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) break
                                updateL(change.position.y)
                                change.consume()
                            }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(
                    modifier = Modifier
                        .width(26.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                ) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White,
                            0.5f to pureMidColor,
                            1.0f to Color.Black
                        )
                    )
                    val y = (1f - light).coerceIn(0f, 1f) * size.height
                    drawLine(
                        color = if (light > 0.55f) Color.Black else Color.White,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                // Sağdaki üçgen ok göstergesi (referans görseldeki gibi)
                val arrowColor = MaterialTheme.colorScheme.onSurface
                Canvas(
                    modifier = Modifier
                        .width(14.dp)
                        .fillMaxHeight()
                ) {
                    val y = (1f - light).coerceIn(0.03f, 0.97f) * size.height
                    val tri = Path().apply {
                        moveTo(2.dp.toPx(), y)
                        lineTo(11.dp.toPx(), y - 5.dp.toPx())
                        lineTo(11.dp.toPx(), y + 5.dp.toPx())
                        close()
                    }
                    drawPath(tri, color = arrowColor)
                }
            }
        }

        // Renk Modeli Seçici: RGB / HEX
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Renk modeli:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.width(172.dp)) {
                listOf("RGB", "HEX").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = modelTab == idx,
                        onClick = { modelTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                        icon = {}
                    ) {
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (modelTab == 0) {
            // RGB Hassas Kanal Kontrolleri (Kırmızı / Yeşil / Mavi + - / + adım düğmeleri)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RgbChannelStepperRow(
                    label = "Kırmızı",
                    accentDot = Color(0xFFEF4444),
                    value = rVal,
                    onValueChange = { emitRgb(it, gVal, bVal) }
                )
                RgbChannelStepperRow(
                    label = "Yeşil",
                    accentDot = Color(0xFF22C55E),
                    value = gVal,
                    onValueChange = { emitRgb(rVal, it, bVal) }
                )
                RgbChannelStepperRow(
                    label = "Mavi",
                    accentDot = Color(0xFF3B82F6),
                    value = bVal,
                    onValueChange = { emitRgb(rVal, gVal, it) }
                )
            }
        } else {
            // HEX Kodu Doğrudan Giriş
            OutlinedTextField(
                value = hexDraft,
                onValueChange = { raw ->
                    val clean = raw.uppercase().take(7)
                    hexDraft = clean
                    if (Regex("^#[0-9A-F]{6}$").matches(clean)) {
                        runCatching {
                            val parsed = AndroidColor.parseColor(clean)
                            emitRgb(
                                (parsed ushr 16) and 0xFF,
                                (parsed ushr 8) and 0xFF,
                                parsed and 0xFF
                            )
                        }
                    }
                },
                label = { Text("HEX Renk Kodu") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun RgbChannelStepperRow(
    label: String,
    accentDot: Color,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentDot)
            )
            Text(
                text = "$label:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onValueChange((value - 5).coerceIn(0, 255)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Azalt",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(44.dp)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onValueChange((value + 5).coerceIn(0, 255)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Arttır",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun colorToHsl(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) * 0.5f
    val d = max - min
    val s = if (d < 0.0001f) 0f else d / (1f - abs(2f * l - 1f)).coerceAtLeast(0.0001f)
    val h = when {
        d < 0.0001f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c * 0.5f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}
