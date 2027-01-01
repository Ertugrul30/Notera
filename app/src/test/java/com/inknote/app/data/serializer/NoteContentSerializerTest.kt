package com.inknote.app.data.serializer

import androidx.compose.ui.graphics.Color
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeType
import com.inknote.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteContentSerializerTest {

    @Test
    fun encodeStrokes_keepsSmallPayloadsUncompressed() {
        val stroke = DrawingStroke(
            id = "small",
            points = listOf(StrokePoint(10f, 20f, 1_000L, 0.5f)),
            color = Color.Black,
            strokeWidth = 4f,
            penType = PenType.BALLPOINT
        )

        val encoded = NoteContentSerializer.encodeStrokes(listOf(stroke))
        assertFalse(encoded.startsWith("GZ1:"))
        val decoded = NoteContentSerializer.decodeStrokes(encoded)
        assertEquals(1, decoded.size)
        assertEquals("small", decoded.first().id)
        assertEquals("[]", NoteContentSerializer.encodeStrokes(emptyList()))
    }

    @Test
    fun decodeStrokes_returnsEmptyListForCorruptedData() {
        assertEquals(0, NoteContentSerializer.decodeStrokes("GZ1:not-valid-base64").size)
        assertEquals(0, NoteContentSerializer.decodeStrokes("{invalid-json").size)
        assertEquals(0, NoteContentSerializer.decodeStrokes(" ").size)
    }

    @Test
    fun shapes_roundTripAndUnknownTypeFallsBack() {
        val shape = NoteShape(
            id = "shape_1",
            type = ShapeType.ELLIPSE,
            startX = 10f,
            startY = 20f,
            endX = 120f,
            endY = 140f,
            color = Color(0xFF1E40AF),
            strokeWidth = 5f,
            isDashed = true,
            isFilled = true,
            fillAlpha = 0.4f,
            rotationDegrees = 15f,
            layerId = "layer_default"
        )

        val encoded = NoteContentSerializer.encodeShapes(listOf(shape))
        val decoded = NoteContentSerializer.decodeShapes(encoded)
        assertEquals(1, decoded.size)
        assertEquals(shape.id, decoded[0].id)
        assertEquals(ShapeType.ELLIPSE, decoded[0].type)
        assertEquals(5f, decoded[0].strokeWidth, 0.01f)
        assertTrue(decoded[0].isDashed)
        assertTrue(decoded[0].isFilled)
        assertEquals(0.4f, decoded[0].fillAlpha, 0.01f)
        assertEquals(15f, decoded[0].rotationDegrees, 0.01f)

        val unknownJson = """[{"id":"s2","type":"FUTURE_SHAPE","startX":1.0,"startY":2.0,"endX":3.0,"endY":4.0,"colorArgb":-16777216,"strokeWidth":4.0}]"""
        val fallback = NoteContentSerializer.decodeShapes(unknownJson)
        assertEquals(1, fallback.size)
        assertEquals(ShapeType.RECTANGLE, fallback[0].type)
    }

    @Test
    fun images_skipBlankPathsAndCoerceMinimumSize() {
        val images = listOf(
            NoteImage(
                id = "img_1",
                filePath = "/tmp/a.png",
                centerX = 100f,
                centerY = 100f,
                width = 20f,
                height = 30f
            ),
            NoteImage(
                id = "img_blank",
                filePath = "",
                centerX = 0f,
                centerY = 0f,
                width = 50f,
                height = 50f
            )
        )

        val encoded = NoteContentSerializer.encodeImages(images)
        val decoded = NoteContentSerializer.decodeImages(encoded)
        assertEquals(1, decoded.size)
        assertEquals("img_1", decoded[0].id)
        assertEquals(80f, decoded[0].width, 0.01f)
        assertEquals(80f, decoded[0].height, 0.01f)
        assertEquals(0, NoteContentSerializer.decodeImages("not-json").size)
    }
}
