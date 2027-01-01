package com.inknote.app.tools

import androidx.compose.ui.graphics.Color
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumInteractionToolsTest {

    @Test
    fun scribbleGesture_detectsRapidBackAndForthZigZag() {
        val pts = mutableListOf<StrokePoint>()
        var t = 1000L
        val xs = listOf(100f, 160f, 220f, 160f, 100f, 160f, 220f, 160f, 100f, 160f, 220f, 150f, 100f)
        for ((idx, x) in xs.withIndex()) {
            val y = 200f + idx * 4f
            pts.add(StrokePoint(x = x, y = y, timestamp = t, pressure = 0.6f))
            t += 45L
        }
        assertTrue("Rapid zig-zag scribble should be detected", ScribbleEraseDetector.isScribbleGesture(pts))
    }

    @Test
    fun scribbleGesture_rejectsNormalStraightWordStroke() {
        val pts = (0..18).map { i ->
            StrokePoint(x = 100f + i * 12f, y = 200f + (if (i % 2 == 0) 4f else -4f), timestamp = 1000L + i * 30L, pressure = 0.5f)
        }
        assertFalse("Normal left-to-right writing must NOT trigger scribble erase", ScribbleEraseDetector.isScribbleGesture(pts))
    }

    @Test
    fun scribbleGesture_onlyErasesIntersectingStrokes() {
        val targetStroke = DrawingStroke(
            id = "target_1",
            points = listOf(
                StrokePoint(120f, 210f, 100L, 0.5f),
                StrokePoint(200f, 215f, 140L, 0.5f)
            ),
            color = Color.Black,
            strokeWidth = 6f,
            layerId = "layer_1"
        )
        val distantStroke = DrawingStroke(
            id = "far_1",
            points = listOf(
                StrokePoint(700f, 800f, 100L, 0.5f),
                StrokePoint(820f, 810f, 140L, 0.5f)
            ),
            color = Color.Black,
            strokeWidth = 6f,
            layerId = "layer_1"
        )
        val scribble = listOf(
            StrokePoint(110f, 200f, 1000L, 0.6f),
            StrokePoint(210f, 208f, 1040L, 0.6f),
            StrokePoint(110f, 216f, 1080L, 0.6f),
            StrokePoint(210f, 224f, 1120L, 0.6f),
            StrokePoint(110f, 232f, 1160L, 0.6f)
        )
        val hits = ScribbleEraseDetector.findIntersectingStrokeIds(
            scribblePoints = scribble,
            candidateStrokes = listOf(targetStroke, distantStroke),
            editableLayerIds = setOf("layer_1")
        )
        assertEquals(setOf("target_1"), hits)
    }
}
