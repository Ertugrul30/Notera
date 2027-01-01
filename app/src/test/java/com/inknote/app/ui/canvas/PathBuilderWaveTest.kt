package com.inknote.app.ui.canvas

import com.inknote.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * R7: PathBuilder birim testleri — Catmull-Rom alt örnekleme (M6) ve
 * Dalgalı (WAVY) / Zikzak (ZIGZAG) yol üretimi (M7).
 */
class PathBuilderWaveTest {

    @Test
    fun catmullRomHandlesEmptySingleAndTwoPointInputsSafely() {
        assertTrue(PathBuilder.subdivideCatmullRom(emptyList()).isEmpty())

        val single = listOf(StrokePoint(10f, 20f, 1L, 0.5f))
        assertEquals(single, PathBuilder.subdivideCatmullRom(single))

        val pair = listOf(
            StrokePoint(0f, 0f, 1L, 0.2f),
            StrokePoint(80f, 0f, 101L, 0.8f)
        )
        val sub = PathBuilder.subdivideCatmullRom(pair)
        assertTrue("Uzun 2-noktalı segment alt-örneklenmelidir", sub.size > 2)
        assertEquals(0f, sub.first().x, 0.01f)
        assertEquals(80f, sub.last().x, 0.01f)
        assertEquals(0.2f, sub.first().pressure, 0.01f)
        assertEquals(0.8f, sub.last().pressure, 0.01f)
    }

    @Test
    fun catmullRomSubdividesSharpCurveAndRespectsMaxOutPointsCap() {
        val sharpCurve = listOf(
            StrokePoint(0f, 0f, 1L, 0.5f),
            StrokePoint(40f, 0f, 2L, 0.6f),
            StrokePoint(40f, 40f, 3L, 0.7f),
            StrokePoint(80f, 40f, 4L, 0.8f)
        )
        val smooth = PathBuilder.subdivideCatmullRom(sharpCurve, maxOutPoints = 200)
        assertTrue("Keskin kavis alt-bölünerek yumuşatılmalıdır", smooth.size > sharpCurve.size)
        assertEquals(0f, smooth.first().x, 0.01f)
        assertEquals(80f, smooth.last().x, 0.01f)

        // Çok uzun vuruşta 120 FPS için targetStep = totalLen / maxOutPoints ile alt-bölme kısıtlanır
        val longSmooth = (0..40).map { i -> StrokePoint(i * 100f, 100f, i.toLong(), 0.5f) }
        val capped = PathBuilder.subdivideCatmullRom(longSmooth, maxOutPoints = 160)
        assertTrue("Uzun düz çizgi alt-bölünmeli", capped.size > longSmooth.size)
        assertTrue("Çıktı nokta sayısı maxOutPoints ile sınırlandırılmalı (${capped.size})", capped.size <= 220)
    }

    @Test
    fun wavyAndZigzagPolylinesOscillateAroundSpineAndScaleWithAmplitude() {
        val straightLine = listOf(
            StrokePoint(0f, 100f, 1L, 0.5f),
            StrokePoint(300f, 100f, 10L, 0.5f)
        )

        val wavyLow = PathBuilder.computeWavePolyline(
            points = straightLine,
            baseWidth = 6f,
            isZigzag = false,
            waveAmplitude = 0.6f,
            waveLength = 1.0f
        )
        val wavyHigh = PathBuilder.computeWavePolyline(
            points = straightLine,
            baseWidth = 6f,
            isZigzag = false,
            waveAmplitude = 1.8f,
            waveLength = 1.0f
        )
        val zigzag = PathBuilder.computeWavePolyline(
            points = straightLine,
            baseWidth = 6f,
            isZigzag = true,
            waveAmplitude = 1.2f,
            waveLength = 1.0f
        )

        assertTrue("Dalgalı çizgi çoklu örnek üretmelidir", wavyLow.size >= 20)
        assertTrue("Zikzak çizgi çoklu köşe üretmelidir", zigzag.size >= 12)

        fun maxDeviationFromY100(coords: FloatArray): Float {
            var maxDev = 0f
            var i = 1
            while (i < coords.size) {
                val dev = abs(coords[i] - 100f)
                if (dev > maxDev) maxDev = dev
                i += 2
            }
            return maxDev
        }

        val devLow = maxDeviationFromY100(wavyLow)
        val devHigh = maxDeviationFromY100(wavyHigh)
        val devZigzag = maxDeviationFromY100(zigzag)

        assertTrue("Düşük genlikte dahi belirgin dalga oluşmalıdır", devLow > 3f)
        assertTrue("Yüksek genlik daha büyük sapma üretmelidir ($devHigh > $devLow)", devHigh > devLow * 2f)
        assertTrue("Zikzak belirgin tepe/çukur sapması üretmelidir", devZigzag > 5f)
    }

    @Test
    fun wavePolylineHandlesEmptyAndSinglePointEdgeCases() {
        assertEquals(0, PathBuilder.computeWavePolyline(emptyList(), 6f, false, 1f, 1f).size)

        val single = listOf(StrokePoint(42f, 84f, 1L, 0.5f))
        val out = PathBuilder.computeWavePolyline(single, 6f, true, 1f, 1f)
        assertEquals(2, out.size)
        assertEquals(42f, out[0], 0.01f)
        assertEquals(84f, out[1], 0.01f)
    }
}
