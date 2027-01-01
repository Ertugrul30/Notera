package com.inknote.app.tools

import com.inknote.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class ShapeRecognizerTest {

    private fun point(x: Float, y: Float, time: Long, pressure: Float = 0.6f) =
        StrokePoint(x, y, time, pressure)

    @Test
    fun recognizeAndSnap_rejectsTooShortStrokes() {
        val tooFew = (0..4).map { point(it * 20f, 0f, 1_000L + it * 10L) }
        assertNull(ShapeRecognizer.recognizeAndSnap(tooFew))

        val tooShort = (0..9).map { point(it * 2f, 0f, 1_000L + it * 10L) }
        assertNull(ShapeRecognizer.recognizeAndSnap(tooShort))
    }

    @Test
    fun recognizeAndSnap_snapsStraightStrokeToLine() {
        val points = (0..19).map { index ->
            point(index * 10f, 0f, 1_000L + index * 10L, 0.6f)
        }

        val snapped = ShapeRecognizer.recognizeAndSnap(points)
        assertNotNull(snapped)
        snapped!!
        assertEquals(25, snapped.size)
        assertEquals(0f, snapped.first().x, 0.01f)
        assertEquals(190f, snapped.last().x, 0.01f)
        assertEquals(0f, snapped.last().y, 0.01f)
        assertTrue(snapped.all { it.y == 0f })
        assertEquals(0.6f, snapped.first().pressure, 0.01f)
    }

    @Test
    fun recognizeAndSnap_snapsClosedCircleToEllipse() {
        val cx = 200f
        val cy = 200f
        val radius = 80f
        val points = (0..80).map { index ->
            val angle = 2.0 * PI * index / 80.0
            point(
                x = cx + (radius * cos(angle)).toFloat(),
                y = cy + (radius * sin(angle)).toFloat(),
                time = 1_000L + index * 8L
            )
        }

        val snapped = ShapeRecognizer.recognizeAndSnap(points)
        assertNotNull(snapped)
        snapped!!
        assertEquals(65, snapped.size)
        assertEquals(cx + radius, snapped.first().x, 1.5f)
        assertEquals(cy, snapped.first().y, 1.5f)

        val maxRadiusError = snapped.maxOf { p ->
            kotlin.math.abs(hypot(p.x - cx, p.y - cy) - radius)
        }
        assertTrue("Snapped ellipse should stay within 2px of the original circle", maxRadiusError < 2f)
    }

    @Test
    fun recognizeAndSnap_snapsRectangleToItsBounds() {
        val corners = listOf(
            0f to 0f,
            200f to 0f,
            200f to 100f,
            0f to 100f,
            0f to 0f
        )
        val points = mutableListOf<StrokePoint>()
        var time = 1_000L
        for (edge in 0 until corners.lastIndex) {
            val (x1, y1) = corners[edge]
            val (x2, y2) = corners[edge + 1]
            for (step in 0 until 20) {
                val t = step / 20f
                points.add(point(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, time))
                time += 6L
            }
        }
        points.add(point(0f, 0f, time))

        val snapped = ShapeRecognizer.recognizeAndSnap(points)
        assertNotNull(snapped)
        snapped!!
        assertEquals(49, snapped.size)
        assertEquals(0f, snapped.minOf { it.x }, 0.01f)
        assertEquals(200f, snapped.maxOf { it.x }, 0.01f)
        assertEquals(0f, snapped.minOf { it.y }, 0.01f)
        assertEquals(100f, snapped.maxOf { it.y }, 0.01f)
    }

    @Test
    fun recognizeAndSnap_rejectsOpenCurvedScribble() {
        val points = (0..30).map { index ->
            val angle = PI * index / 30.0
            point(
                x = 100f + (60f * cos(angle)).toFloat(),
                y = 100f + (60f * sin(angle)).toFloat(),
                time = 1_000L + index * 10L
            )
        }
        assertNull(ShapeRecognizer.recognizeAndSnap(points))
    }
}
