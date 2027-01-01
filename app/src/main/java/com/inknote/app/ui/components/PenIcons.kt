package com.inknote.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.inknote.app.model.PenType

/**
 * Notera v1.1.2 Google Material Design 3 Modern Vektör Kalem Simgeleri:
 * - Temiz geometrik gövde + canlı mürekkep ucu (Ink-Tip Tinting)
 * - Her kalem türü (Tükenmez, Dolma, Akışkan Fırça, Kurşun, Fosforlu, Kesikli, Lazer)
 *   22dp boyutunda dahi tek bakışta ayırt edilebilen modern silüetlerle tasarlandı.
 */
@Composable
fun InkTipPenIcon(
    penType: PenType,
    inkColor: Color,
    bodyColor: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.082f
        val tipStroke: Color? = when {
            inkColor.luminance() < 0.14f -> Color(0x88E3E3E3)
            inkColor.luminance() > 0.86f -> Color(0x661F1F1F)
            else -> null
        }

        when (penType) {
            PenType.BALLPOINT -> {
                // Modern ince tükenmez kalem: kapsül gövde + klips + renkli bilye ucu
                rotate(degrees = 40f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.37f, h * 0.11f),
                        size = Size(w * 0.26f, h * 0.50f),
                        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                        style = Stroke(width = sw, join = StrokeJoin.Round)
                    )
                    // Modern yan klips
                    drawLine(
                        color = bodyColor.copy(alpha = 0.75f),
                        start = Offset(w * 0.68f, h * 0.18f),
                        end = Offset(w * 0.68f, h * 0.42f),
                        strokeWidth = sw * 0.85f,
                        cap = StrokeCap.Round
                    )
                    // Mürekkep bileziği
                    drawLine(
                        color = inkColor,
                        start = Offset(w * 0.38f, h * 0.53f),
                        end = Offset(w * 0.62f, h * 0.53f),
                        strokeWidth = sw * 1.45f,
                        cap = StrokeCap.Round
                    )
                    // Konik uç
                    val tip = Path().apply {
                        moveTo(w * 0.39f, h * 0.61f)
                        lineTo(w * 0.50f, h * 0.90f)
                        lineTo(w * 0.61f, h * 0.61f)
                        close()
                    }
                    drawPath(tip, color = inkColor)
                    tipStroke?.let { drawPath(tip, color = it, style = Stroke(width = sw * 0.5f)) }
                }
            }

            PenType.FOUNTAIN -> {
                // Zarif dolma kalem: altın/mürekkepli elmas uç + nefes deliği
                rotate(degrees = 40f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.36f, h * 0.08f),
                        size = Size(w * 0.28f, h * 0.32f),
                        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
                    )
                    val nib = Path().apply {
                        moveTo(w * 0.38f, h * 0.40f)
                        lineTo(w * 0.28f, h * 0.64f)
                        lineTo(w * 0.50f, h * 0.93f)
                        lineTo(w * 0.72f, h * 0.64f)
                        lineTo(w * 0.62f, h * 0.40f)
                        close()
                    }
                    drawPath(nib, color = inkColor)
                    tipStroke?.let { drawPath(nib, color = it, style = Stroke(width = sw * 0.5f)) }
                    // Uç yarığı ve nefes noktası
                    drawLine(
                        color = Color.White.copy(alpha = 0.9f),
                        start = Offset(w * 0.50f, h * 0.62f),
                        end = Offset(w * 0.50f, h * 0.89f),
                        strokeWidth = sw * 0.72f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = w * 0.045f,
                        center = Offset(w * 0.50f, h * 0.61f)
                    )
                }
            }

            PenType.FLUID -> {
                // Modern kaligrafi / akışkan fırça kalemi
                rotate(degrees = 40f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.41f, h * 0.08f),
                        size = Size(w * 0.18f, h * 0.40f),
                        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
                    )
                    // Metal ferül halkası
                    drawRoundRect(
                        color = bodyColor.copy(alpha = 0.55f),
                        topLeft = Offset(w * 0.37f, h * 0.46f),
                        size = Size(w * 0.26f, h * 0.10f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                    // Damla formunda akışkan fırça ucu
                    val brushTip = Path().apply {
                        moveTo(w * 0.37f, h * 0.56f)
                        cubicTo(w * 0.24f, h * 0.74f, w * 0.36f, h * 0.88f, w * 0.50f, h * 0.93f)
                        cubicTo(w * 0.64f, h * 0.88f, w * 0.76f, h * 0.74f, w * 0.63f, h * 0.56f)
                        close()
                    }
                    drawPath(brushTip, color = inkColor)
                    tipStroke?.let { drawPath(brushTip, color = it, style = Stroke(width = sw * 0.5f)) }
                }
            }

            PenType.PENCIL -> {
                // Altıgen çizim kurşun kalemi: silgi başlık + ahşap koni + grafit uç
                rotate(degrees = 40f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.36f, h * 0.12f),
                        size = Size(w * 0.28f, h * 0.50f),
                        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                        style = Stroke(width = sw)
                    )
                    // Orta altıgen çizgisi
                    drawLine(
                        color = bodyColor.copy(alpha = 0.45f),
                        start = Offset(w * 0.50f, h * 0.24f),
                        end = Offset(w * 0.50f, h * 0.62f),
                        strokeWidth = sw * 0.65f
                    )
                    // Üst renk şeridi
                    drawLine(
                        color = inkColor,
                        start = Offset(w * 0.37f, h * 0.22f),
                        end = Offset(w * 0.63f, h * 0.22f),
                        strokeWidth = sw * 1.4f
                    )
                    val cone = Path().apply {
                        moveTo(w * 0.36f, h * 0.62f)
                        lineTo(w * 0.50f, h * 0.91f)
                        lineTo(w * 0.64f, h * 0.62f)
                        close()
                    }
                    drawPath(cone, color = bodyColor.copy(alpha = 0.28f))
                    val lead = Path().apply {
                        moveTo(w * 0.44f, h * 0.78f)
                        lineTo(w * 0.50f, h * 0.92f)
                        lineTo(w * 0.56f, h * 0.78f)
                        close()
                    }
                    drawPath(lead, color = inkColor)
                }
            }

            PenType.HIGHLIGHTER -> {
                // Modern geniş fosforlu kalem + kesik eğik keçe uç
                rotate(degrees = 36f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.28f, h * 0.10f),
                        size = Size(w * 0.44f, h * 0.48f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                        style = Stroke(width = sw)
                    )
                    drawRoundRect(
                        color = inkColor.copy(alpha = 0.85f),
                        topLeft = Offset(w * 0.33f, h * 0.42f),
                        size = Size(w * 0.34f, h * 0.12f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                    val chisel = Path().apply {
                        moveTo(w * 0.35f, h * 0.58f)
                        lineTo(w * 0.65f, h * 0.58f)
                        lineTo(w * 0.61f, h * 0.88f)
                        lineTo(w * 0.35f, h * 0.78f)
                        close()
                    }
                    drawPath(chisel, color = inkColor)
                }
            }

            PenType.DASHED_LINE -> {
                // Modern kesikli çizgi aracı: eğik teknik kalem + 3 parlak kesikli segment
                val penBody = Path().apply {
                    moveTo(w * 0.24f, h * 0.46f)
                    lineTo(w * 0.60f, h * 0.12f)
                    lineTo(w * 0.76f, h * 0.28f)
                    lineTo(w * 0.40f, h * 0.62f)
                    close()
                }
                drawPath(penBody, color = bodyColor, style = Stroke(width = sw, join = StrokeJoin.Round))
                val y = h * 0.82f
                drawLine(inkColor, Offset(w * 0.10f, y), Offset(w * 0.28f, y), sw * 1.45f, StrokeCap.Round)
                drawLine(inkColor, Offset(w * 0.41f, y), Offset(w * 0.59f, y), sw * 1.45f, StrokeCap.Round)
                drawLine(inkColor, Offset(w * 0.72f, y), Offset(w * 0.90f, y), sw * 1.45f, StrokeCap.Round)
            }

            PenType.CALLIGRAPHY -> {
                // 40° kesik uçlu kaligrafi kalemi
                rotate(degrees = 40f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.34f, h * 0.10f),
                        size = Size(w * 0.32f, h * 0.44f),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                    )
                    val chisel = Path().apply {
                        moveTo(w * 0.34f, h * 0.54f)
                        lineTo(w * 0.66f, h * 0.54f)
                        lineTo(w * 0.60f, h * 0.88f)
                        lineTo(w * 0.38f, h * 0.78f)
                        close()
                    }
                    drawPath(chisel, color = inkColor)
                    tipStroke?.let { drawPath(chisel, color = it, style = Stroke(width = sw * 0.5f)) }
                }
            }

            PenType.TECHNICAL -> {
                // İnce iğne uçlu teknik çizim kalemi (Rapido)
                rotate(degrees = 40f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.38f, h * 0.10f),
                        size = Size(w * 0.24f, h * 0.46f),
                        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                        style = Stroke(width = sw, join = StrokeJoin.Round)
                    )
                    drawRect(
                        color = inkColor,
                        topLeft = Offset(w * 0.41f, h * 0.56f),
                        size = Size(w * 0.18f, h * 0.16f)
                    )
                    drawLine(
                        color = inkColor,
                        start = Offset(w * 0.50f, h * 0.72f),
                        end = Offset(w * 0.50f, h * 0.92f),
                        strokeWidth = sw * 1.15f,
                        cap = StrokeCap.Round
                    )
                }
            }

            PenType.WATERCOLOR -> {
                // Yumuşak damla uçlu sulu boya fırçası
                rotate(degrees = 40f) {
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.37f, h * 0.08f),
                        size = Size(w * 0.26f, h * 0.44f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    val brushTip = Path().apply {
                        moveTo(w * 0.36f, h * 0.52f)
                        cubicTo(w * 0.28f, h * 0.70f, w * 0.38f, h * 0.86f, w * 0.50f, h * 0.94f)
                        cubicTo(w * 0.62f, h * 0.86f, w * 0.72f, h * 0.70f, w * 0.64f, h * 0.52f)
                        close()
                    }
                    drawPath(brushTip, color = inkColor.copy(alpha = 0.85f))
                    tipStroke?.let { drawPath(brushTip, color = it, style = Stroke(width = sw * 0.5f)) }
                }
            }

            PenType.LASER -> {
                // Modern neon lazer işaretçi: ince gövde + ışın halesi + beyaz çekirdek
                drawLine(
                    color = bodyColor,
                    start = Offset(w * 0.16f, h * 0.84f),
                    end = Offset(w * 0.54f, h * 0.46f),
                    strokeWidth = w * 0.15f,
                    cap = StrokeCap.Round
                )
                val tip = Offset(w * 0.72f, h * 0.28f)
                drawCircle(color = inkColor.copy(alpha = 0.22f), radius = w * 0.26f, center = tip)
                drawCircle(color = inkColor.copy(alpha = 0.55f), radius = w * 0.17f, center = tip)
                drawCircle(color = inkColor, radius = w * 0.11f, center = tip)
                drawCircle(color = Color.White, radius = w * 0.055f, center = tip)
            }
        }
    }
}
