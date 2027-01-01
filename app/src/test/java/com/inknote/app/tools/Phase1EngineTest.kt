package com.inknote.app.tools

import androidx.compose.ui.graphics.Color
import com.inknote.app.data.serializer.NoteContentSerializer
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.PenType
import com.inknote.app.model.StrokePoint
import com.inknote.app.ui.canvas.MotionPredictionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1EngineTest {

    @Test
    fun noteContentSerializer_compressesLargeStrokesWithGzipAndRoundTrips() {
        val strokes = (1..40).map { sIdx ->
            val pts = (0..25).map { pIdx ->
                StrokePoint(
                    x = sIdx * 15f + pIdx * 4f,
                    y = 100f + pIdx * 3f,
                    timestamp = 1_000_000L + sIdx * 500L + pIdx * 8L,
                    pressure = 0.55f
                )
            }
            DrawingStroke(
                id = "stroke_$sIdx",
                points = pts,
                color = Color(0xFF1E40AF),
                strokeWidth = 7f,
                penType = PenType.BALLPOINT,
                layerId = "layer_default"
            )
        }

        val encoded = NoteContentSerializer.encodeStrokes(strokes)
        assertTrue("Large stroke payload should be GZIP compressed with GZ1: prefix", encoded.startsWith("GZ1:"))

        val decoded = NoteContentSerializer.decodeStrokes(encoded)
        assertEquals(strokes.size, decoded.size)
        assertEquals(strokes.first().id, decoded.first().id)
        assertEquals(strokes.last().points.size, decoded.last().points.size)
        assertEquals(strokes[10].points[5].x, decoded[10].points[5].x, 0.01f)
    }

    @Test
    fun noteContentSerializer_decodesLegacyUncompressedJson() {
        val legacyJson = """[{"id":"legacy_1","points":[{"x":10.0,"y":20.0,"timestamp":100,"pressure":0.5}],"colorArgb":-16777216,"strokeWidth":6.0,"isEraser":false,"penType":"BALLPOINT","layerId":"layer_default"}]"""
        val decoded = NoteContentSerializer.decodeStrokes(legacyJson)
        assertEquals(1, decoded.size)
        assertEquals("legacy_1", decoded[0].id)
        assertEquals(10f, decoded[0].points[0].x, 0.01f)
    }

    @Test
    fun motionPrediction_predictsLeadingPointForFastSmoothStroke() {
        val pts = listOf(
            StrokePoint(100f, 100f, 1000L, 0.6f),
            StrokePoint(110f, 102f, 1008L, 0.6f),
            StrokePoint(120f, 104f, 1016L, 0.6f)
        )
        val pred = MotionPredictionHelper.predictLeadingPoint(pts)
        assertNotNull("Fast smooth stroke should produce a leading predicted point", pred)
        assertTrue("Predicted X should lead ahead of last point", pred!!.x > 125f)
        assertTrue("Predicted X should be bounded to avoid overshoot", pred.x <= 148f)
    }

    @Test
    fun motionPrediction_returnsNullOnSharpCornerToPreventOvershoot() {
        val pts = listOf(
            StrokePoint(100f, 100f, 1000L, 0.6f),
            StrokePoint(120f, 100f, 1008L, 0.6f),
            StrokePoint(100f, 105f, 1016L, 0.6f) // sharp 165-degree reversal
        )
        val pred = MotionPredictionHelper.predictLeadingPoint(pts)
        assertNull("Sharp corner must suppress motion prediction", pred)
    }
}
