package com.inknote.app.tools

import androidx.compose.ui.graphics.Color
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScribbleEraseDetectorTest {

    @Test
    fun isScribbleGesture_requiresMinimumPointsAndFastDuration() {
        val zigzag = listOf(100f, 200f, 100f, 200f, 100f, 200f, 100f, 200f, 100f, 200f, 100f, 200f)
        val short = zigzag.mapIndexed { index, x ->
            StrokePoint(x, 200f + index * 4f, 1_000L + index * 30L, 0.6f)
        }
        assertTrue(ScribbleEraseDetector.isScribbleGesture(short))
        assertFalse(ScribbleEraseDetector.isScribbleGesture(short.take(9)))

        val slow = zigzag.mapIndexed { index, x ->
            StrokePoint(x, 200f + index * 4f, 1_000L + index * 400L, 0.6f)
        }
        assertFalse("Slow scribble must not erase", ScribbleEraseDetector.isScribbleGesture(slow))
    }

    @Test
    fun findIntersectingStrokeIds_onlyIncludesEditableLayers() {
        val editableStroke = DrawingStroke(
            id = "editable",
            points = listOf(StrokePoint(100f, 200f, 1L, 0.5f), StrokePoint(250f, 200f, 2L, 0.5f)),
            color = Color.Black,
            strokeWidth = 6f,
            layerId = "layer_a"
        )
        val lockedLayerStroke = DrawingStroke(
            id = "other_layer",
            points = listOf(StrokePoint(100f, 210f, 1L, 0.5f), StrokePoint(250f, 210f, 2L, 0.5f)),
            color = Color.Black,
            strokeWidth = 6f,
            layerId = "layer_b"
        )
        val scribble = listOf(
            StrokePoint(100f, 200f, 1_000L, 0.6f),
            StrokePoint(250f, 200f, 1_040L, 0.6f)
        )

        val hits = ScribbleEraseDetector.findIntersectingStrokeIds(
            scribblePoints = scribble,
            candidateStrokes = listOf(editableStroke, lockedLayerStroke),
            editableLayerIds = setOf("layer_a")
        )
        assertEquals(setOf("editable"), hits)
        assertTrue(
            ScribbleEraseDetector.findIntersectingStrokeIds(
                scribblePoints = emptyList(),
                candidateStrokes = listOf(editableStroke),
                editableLayerIds = setOf("layer_a")
            ).isEmpty()
        )
    }

    @Test
    fun findIntersectingStrokeIds_detectsSinglePointStroke() {
        val dot = DrawingStroke(
            id = "dot",
            points = listOf(StrokePoint(150f, 200f, 1L, 0.5f)),
            color = Color.Black,
            strokeWidth = 4f,
            layerId = "layer_a"
        )
        val scribble = listOf(
            StrokePoint(100f, 200f, 1_000L, 0.6f),
            StrokePoint(220f, 200f, 1_040L, 0.6f)
        )

        val hits = ScribbleEraseDetector.findIntersectingStrokeIds(
            scribblePoints = scribble,
            candidateStrokes = listOf(dot),
            editableLayerIds = setOf("layer_a")
        )
        assertEquals(setOf("dot"), hits)
    }
}
