package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import java.util.UUID

/**
 * Kullanıcının kalemi ekrana değdirip kaldırması arasında oluşan tek bir el yazısı vuruşu.
 *
 * Nesne bazlı saklandığı için hem Vuruş Silgisi (Stroke Eraser) ile bütün olarak silinebilir
 * hem de ileride ML Kit Digital Ink `Ink.Stroke` nesnesine doğrudan dönüştürülebilir.
 *
 * @property id Vuruşun benzersiz kimliği.
 * @property points Vuruşu oluşturan sıralı [StrokePoint] listesi.
 * @property color Vuruşun rengi.
 * @property strokeWidth Vuruşun piksel cinsinden kalınlığı.
 * @property isEraser Vuruşun silgi amaçlı olup olmadığını belirtir (gelecekteki piksel silgisi veya
 *                    özel harmanlama modları için ayrılmıştır; mevcut aşamada nesne bazlı silme kullanılır).
 * @property penType İleride eklenecek farklı kalem tipleri için genişletme alanı.
 */
@Immutable
data class DrawingStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<StrokePoint>,
    val color: Color,
    val strokeWidth: Float,
    val isEraser: Boolean = false,
    val penType: PenType = PenType.BALLPOINT,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    val audioTimestampMs: Long? = null,
    val audioFilePath: String? = null,
    val opacity: Float = 1f,
    val isRoundCap: Boolean = true,
    val pressureSensitivity: Float = 0.65f,
    val textureDensity: Float = 0.65f,
    val taperFactor: Float = 0.70f,
    val dashStyle: DashStyle = DashStyle.DASHED,
    val dashGapFactor: Float = 1.0f,
    val waveAmplitude: Float = 1.0f,
    val waveLength: Float = 1.0f
) {
    /**
     * Vuruş Silgisi çarpışma testlerini (hit-test) hızlandırmak için vuruşun
     * kapsayıcı dikdörtgenini (bounding box) hesaplar.
     */
    val bounds: Rect by lazy {
        if (points.isEmpty()) {
            Rect.Zero
        } else {
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            for (p in points) {
                if (p.x < minX) minX = p.x
                if (p.y < minY) minY = p.y
                if (p.x > maxX) maxX = p.x
                if (p.y > maxY) maxY = p.y
            }
            val waveExtra = if (
                penType == PenType.DASHED_LINE &&
                (dashStyle == DashStyle.WAVY || dashStyle == DashStyle.ZIGZAG)
            ) {
                (strokeWidth.coerceAtLeast(2f) * 1.45f * waveAmplitude.coerceIn(0.5f, 2.0f)).coerceAtLeast(4f)
            } else 0f
            val padding = strokeWidth / 2f + waveExtra
            Rect(
                left = minX - padding,
                top = minY - padding,
                right = maxX + padding,
                bottom = maxY + padding
            )
        }
    }
}
