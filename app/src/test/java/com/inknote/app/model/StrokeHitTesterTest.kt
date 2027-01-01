package com.inknote.app.model

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeHitTesterTest {

    private fun horizontalStroke(id: String = "stroke_1", width: Float = 6f): DrawingStroke =
        DrawingStroke(
            id = id,
            points = listOf(
                StrokePoint(0f, 100f, 1_000L, 0.5f),
                StrokePoint(100f, 100f, 1_040L, 0.5f)
            ),
            color = Color.Black,
            strokeWidth = width
        )

    @Test
    fun intersects_detectsCrossingEraserSegment() {
        val stroke = horizontalStroke()
        assertTrue(StrokeHitTester.intersects(stroke, 50f, 80f, 50f, 120f))
        assertTrue(StrokeHitTester.intersects(stroke, 90f, 100f, 120f, 100f))
    }

    @Test
    fun intersects_rejectsDistantEraserSegment() {
        val stroke = horizontalStroke()
        assertFalse(StrokeHitTester.intersects(stroke, 50f, 200f, 50f, 220f))
        assertFalse(StrokeHitTester.intersects(stroke, 200f, 100f, 240f, 100f))
    }

    @Test
    fun intersects_singlePointStrokeUsesEraserRadius() {
        val dot = DrawingStroke(
            id = "dot",
            points = listOf(StrokePoint(50f, 50f, 1_000L, 0.5f)),
            color = Color.Black,
            strokeWidth = 6f
        )
        assertTrue(StrokeHitTester.intersects(dot, 60f, 50f, 60f, 50f))
        assertFalse(StrokeHitTester.intersects(dot, 100f, 50f, 100f, 50f))
    }

    @Test
    fun intersects_expandsHitRadiusForWideStrokes() {
        val wideStroke = horizontalStroke(width = 100f)
        // Hit radius = max(24, 100 * 0.6 + 12) = 72 px, so a segment 40 px away hits.
        assertTrue(StrokeHitTester.intersects(wideStroke, 40f, 140f, 60f, 140f))
        assertFalse(StrokeHitTester.intersects(wideStroke, 40f, 180f, 60f, 180f))
    }
}
