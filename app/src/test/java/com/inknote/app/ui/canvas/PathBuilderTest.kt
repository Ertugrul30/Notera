package com.inknote.app.ui.canvas

import com.inknote.app.model.DashStyle
import com.inknote.app.model.StrokePoint
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PathBuilderTest {

    @Test
    fun subdivideCatmullRom_returnsInputForFewerThanTwoPoints() {
        val single = listOf(StrokePoint(10f, 20f, 100L, 0.5f))
        assertEquals(single, PathBuilder.subdivideCatmullRom(single))
        assertEquals(emptyList<StrokePoint>(), PathBuilder.subdivideCatmullRom(emptyList()))
    }

    @Test
    fun subdivideCatmullRom_interpolatesTwoPointSegment() {
        val points = listOf(
            StrokePoint(0f, 0f, 100L, 0.2f),
            StrokePoint(80f, 0f, 180L, 0.6f)
        )

        val result = PathBuilder.subdivideCatmullRom(points)

        assertTrue(result.size in 3..9)
        assertEquals(0f, result.first().x, 0.01f)
        assertEquals(80f, result.last().x, 0.01f)
        assertEquals(0.2f, result.first().pressure, 0.01f)
        assertEquals(0.6f, result.last().pressure, 0.01f)
        assertTrue(result.all { abs(it.y) < 0.01f })
        for (i in 1 until result.size) {
            assertTrue(result[i].timestamp >= result[i - 1].timestamp)
            assertTrue(result[i].x >= result[i - 1].x - 0.01f)
        }
    }

    @Test
    fun subdivideCatmullRom_preservesEndpointsAndAddsDensity() {
        val points = (0..4).map { index ->
            StrokePoint(
                x = index * 40f,
                y = if (index % 2 == 0) 0f else 20f,
                timestamp = 1_000L + index * 10L,
                pressure = 0.5f
            )
        }

        val result = PathBuilder.subdivideCatmullRom(points)

        assertTrue(result.size > points.size)
        assertEquals(points.first().x, result.first().x, 0.01f)
        assertEquals(points.first().y, result.first().y, 0.01f)
        assertEquals(points.last().x, result.last().x, 0.01f)
        assertEquals(points.last().y, result.last().y, 0.01f)
        assertTrue(result.all { it.x in -20f..180f && it.y in -20f..40f })
    }

    @Test
    fun buildDashIntervals_scalesWithWidthAndGapFactor() {
        val dashed = PathBuilder.buildDashIntervals(strokeWidth = 10f, style = DashStyle.DASHED, gapFactor = 1f)
        assertEquals(2, dashed.size)
        assertEquals(36f, dashed[0], 0.01f)
        assertEquals(21f, dashed[1], 0.01f)

        val widerGap = PathBuilder.buildDashIntervals(strokeWidth = 10f, style = DashStyle.DASHED, gapFactor = 2f)
        assertEquals(42f, widerGap[1], 0.01f)

        // Width is coerced to at least 2 px and gap factor to 0.5..2.5.
        val tiny = PathBuilder.buildDashIntervals(strokeWidth = 0.5f, style = DashStyle.DASHED, gapFactor = 0.1f)
        assertEquals(7.2f, tiny[0], 0.01f)
        assertEquals(2.1f, tiny[1], 0.01f)
    }

    @Test
    fun buildDashIntervals_handlesAllDashStyles() {
        val dotted = PathBuilder.buildDashIntervals(10f, DashStyle.DOTTED, 1f)
        assertEquals(2, dotted.size)
        assertEquals(0.5f, dotted[0], 0.01f)
        assertEquals(24f, dotted[1], 0.01f)

        val dashDot = PathBuilder.buildDashIntervals(10f, DashStyle.DASH_DOT, 1f)
        assertEquals(4, dashDot.size)
        assertEquals(45f, dashDot[0], 0.01f)
        assertEquals(0.5f, dashDot[2], 0.01f)

        assertArrayEquals(floatArrayOf(1f, 0f), PathBuilder.buildDashIntervals(10f, DashStyle.WAVY, 1f), 0.001f)
        assertArrayEquals(floatArrayOf(1f, 0f), PathBuilder.buildDashIntervals(10f, DashStyle.ZIGZAG, 1f), 0.001f)
    }
}
