package com.inknote.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Parmakla canlı takip eden (interactive) veya butonla otomatik oynatılan
 * gerçekçi 3D kitap sayfası çevirme gölge + kıvrım ışığı katmanı.
 *
 * @param signedProgress `-1f..0f` = sonraki sayfaya çevirme (sağdan sola),
 *                       `0f..+1f` = önceki sayfaya çevirme (soldan sağa).
 */
@Composable
fun InteractiveBookPageTurnOverlay(
    signedProgress: Float,
    targetPageLabel: String?,
    paperColor: Color,
    isDarkPaper: Boolean,
    modifier: Modifier = Modifier
) {
    val absP = abs(signedProgress).coerceIn(0f, 1f)
    if (absP <= 0.005f || absP >= 0.995f) return

    val forward = signedProgress < 0f // Sola kaydırma -> sonraki sayfa

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Kıvrım sırtının ekran boyunca gerçek zamanlı konumu
            val foldX = if (forward) w * (1f - absP) else w * absP
            val arch = sin(absP * PI).toFloat()
            val curlWidth = (w * 0.17f * arch).coerceAtLeast(16f)
            val shadowWidth = (w * 0.16f * arch).coerceAtLeast(16f)

            val ambientShade = Color.Black.copy(alpha = (if (isDarkPaper) 0.28f else 0.12f) * arch)
            val castShadow = Color.Black.copy(alpha = (if (isDarkPaper) 0.58f else 0.30f) * arch)
            val spineShadow = Color.Black.copy(alpha = (if (isDarkPaper) 0.45f else 0.22f) * arch)

            val paperBackTint = if (isDarkPaper) {
                Color(
                    red = (paperColor.red + 0.07f).coerceAtMost(1f),
                    green = (paperColor.green + 0.07f).coerceAtMost(1f),
                    blue = (paperColor.blue + 0.07f).coerceAtMost(1f),
                    alpha = 0.96f
                )
            } else {
                Color(
                    red = (paperColor.red * 0.96f),
                    green = (paperColor.green * 0.96f),
                    blue = (paperColor.blue * 0.95f),
                    alpha = 0.97f
                )
            }

            // 1. Açılan sayfa tarafına yumuşak derinlik karartması + kıvrım gölgesi
            if (forward) {
                if (foldX < w) {
                    drawRect(
                        color = ambientShade,
                        topLeft = Offset(foldX, 0f),
                        size = Size(w - foldX, h)
                    )
                }
                val shEnd = (foldX + shadowWidth).coerceAtMost(w)
                if (shEnd > foldX) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(castShadow, Color.Transparent),
                            startX = foldX,
                            endX = shEnd
                        ),
                        topLeft = Offset(foldX, 0f),
                        size = Size(shEnd - foldX, h)
                    )
                }
            } else {
                if (foldX > 0f) {
                    drawRect(
                        color = ambientShade,
                        topLeft = Offset.Zero,
                        size = Size(foldX, h)
                    )
                }
                val shStart = (foldX - shadowWidth).coerceAtLeast(0f)
                if (foldX > shStart) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, castShadow),
                            startX = shStart,
                            endX = foldX
                        ),
                        topLeft = Offset(shStart, 0f),
                        size = Size(foldX - shStart, h)
                    )
                }
            }

            // 2. Kavisli kitap sayfası kıvrım sırtı ve parlayan kağıt bükülmesi
            val bend = w * 0.032f * arch
            val curlLeft = if (forward) (foldX - curlWidth).coerceAtLeast(0f) else foldX
            val curlRight = if (forward) foldX else (foldX + curlWidth).coerceAtMost(w)

            if (curlRight > curlLeft) {
                val curlPath = Path().apply {
                    moveTo(curlLeft, 0f)
                    lineTo(curlRight, 0f)
                    quadraticTo(
                        if (forward) curlRight + bend else curlRight - bend,
                        h * 0.5f,
                        curlRight,
                        h
                    )
                    lineTo(curlLeft, h)
                    quadraticTo(
                        if (forward) curlLeft + bend * 0.45f else curlLeft - bend * 0.45f,
                        h * 0.5f,
                        curlLeft,
                        0f
                    )
                    close()
                }

                val highlight = if (isDarkPaper) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.99f)
                val curlColors = if (forward) {
                    listOf(spineShadow, paperBackTint, highlight, paperBackTint, castShadow)
                } else {
                    listOf(castShadow, paperBackTint, highlight, paperBackTint, spineShadow)
                }

                drawPath(
                    path = curlPath,
                    brush = Brush.horizontalGradient(
                        colors = curlColors,
                        startX = curlLeft,
                        endX = curlRight
                    )
                )
            }
        }

        // 3. Çevirme sırasında hedef sayfa rozeti
        if (!targetPageLabel.isNullOrBlank() && absP > 0.12f) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = targetPageLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}
