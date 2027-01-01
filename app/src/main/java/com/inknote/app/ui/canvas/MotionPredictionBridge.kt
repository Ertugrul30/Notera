package com.inknote.app.ui.canvas

import android.view.View
import androidx.input.motionprediction.MotionEventPredictor
import com.inknote.app.model.StrokePoint
import kotlin.math.hypot

/**
 * Jetpack `androidx.input:input-motionprediction` tabanlı kalem hareket tahmin köprüsü.
 *
 * Hızlı yazarken kalem ucunun son 3 gerçek noktasının hız ve ivmesine bakarak
 * ~9 ms ileriye (1 kare) güvenli, sınırlı bir geçici uç noktası üretir.
 * Bu nokta YALNIZCA Katman 2 canlı önizlemede çizilir; kalıcı [com.inknote.app.model.DrawingStroke]
 * içine asla kaydedilmez.
 */
object MotionPredictionHelper {

    fun createPlatformPredictor(view: View): MotionEventPredictor? =
        runCatching { MotionEventPredictor.newInstance(view) }.getOrNull()

    /**
     * Son gerçek vuruş noktalarından 1 kare (~9 ms) sonrası için kontrollü tahmin noktası döndürür.
     * Yavaş harekette, keskin dönüşlerde veya duraklamada `null` döndürerek taşmayı (overshoot) önler.
     */
    fun predictLeadingPoint(
        points: List<StrokePoint>,
        horizonMs: Float = 9f,
        maxLeadWorldPx: Float = 28f,
        zoomScale: Float = 1f
    ): StrokePoint? {
        val n = points.size
        if (n < 3) return null
        val p0 = points[n - 3]
        val p1 = points[n - 2]
        val p2 = points[n - 1]

        val dt1 = (p1.timestamp - p0.timestamp).coerceIn(1L, 40L).toFloat()
        val dt2 = (p2.timestamp - p1.timestamp).coerceIn(1L, 40L).toFloat()
        if (dt2 > 28f) return null // Duraklama / yavaş yazım -> tahmine gerek yok

        val safeZoom = zoomScale.coerceAtLeast(0.5f)
        val vx1 = (p1.x - p0.x) / dt1
        val vy1 = (p1.y - p0.y) / dt1
        val vx2 = (p2.x - p1.x) / dt2
        val vy2 = (p2.y - p1.y) / dt2

        val speed2 = hypot(vx2, vy2)
        // Çok yavaş hareketlerde tahmin çizme (yakınlaştırma oranına göre ölçekli)
        val minSpeed = (0.25f / safeZoom).coerceIn(0.05f, 0.25f)
        if (speed2 < minSpeed) return null

        // Keskin köşe dönüşlerinde (cos < 0.55) overshoot'u engellemek için tahmini kapat
        val speed1 = hypot(vx1, vy1)
        if (speed1 > 0.02f) {
            val cosAngle = (vx1 * vx2 + vy1 * vy2) / (speed1 * speed2)
            if (cosAngle < 0.55f) return null
        }

        // Yumuşatılmış hız (0.72 * güncel + 0.28 * önceki) ile ~9ms ileriye ekstrapolasyon
        val vx = vx2 * 0.72f + vx1 * 0.28f
        val vy = vy2 * 0.72f + vy1 * 0.28f
        var leadX = vx * horizonMs
        var leadY = vy * horizonMs
        val leadDist = hypot(leadX, leadY)
        val minLead = (1.5f / safeZoom).coerceIn(0.35f, 1.5f)
        val effectiveMaxLead = (maxLeadWorldPx / safeZoom).coerceIn(4f, maxLeadWorldPx)
        if (leadDist < minLead) return null
        if (leadDist > effectiveMaxLead) {
            val ratio = effectiveMaxLead / leadDist
            leadX *= ratio
            leadY *= ratio
        }

        return StrokePoint(
            x = p2.x + leadX,
            y = p2.y + leadY,
            timestamp = p2.timestamp + horizonMs.toLong(),
            pressure = p2.pressure
        )
    }
}
