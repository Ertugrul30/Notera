package com.inknote.app.tools

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.LassoSettings
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeType
import com.inknote.app.model.StickerType
import com.inknote.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LassoUniversalTest {

    @Test
    fun selectItemsInPolygon_selectsAllFiveTypesAndSkipsLockedImage() {
        val layer = CanvasLayer.defaultLayer()
        val poly = listOf(
            Offset(0f, 0f),
            Offset(400f, 0f),
            Offset(400f, 400f),
            Offset(0f, 400f)
        )

        val stroke = DrawingStroke(
            id = "s1",
            points = listOf(StrokePoint(50f, 50f, 1L), StrokePoint(120f, 90f, 2L)),
            color = Color.Black,
            strokeWidth = 6f,
            penType = PenType.BALLPOINT,
            layerId = layer.id
        )
        val text = ConvertedTextBlock(
            id = "t1",
            text = "Merhaba",
            x = 80f,
            y = 120f,
            fontSize = 20f,
            fontFamilyName = "Default",
            color = Color.Black,
            layerId = layer.id
        )
        val unlockedImg = NoteImage(
            id = "img_open",
            filePath = "/tmp/a.png",
            centerX = 200f,
            centerY = 200f,
            width = 100f,
            height = 100f,
            isLocked = false,
            layerId = layer.id
        )
        val lockedImg = NoteImage(
            id = "img_locked",
            filePath = "/tmp/b.png",
            centerX = 220f,
            centerY = 220f,
            width = 100f,
            height = 100f,
            isLocked = true,
            layerId = layer.id
        )
        val shape = NoteShape(
            id = "sh1",
            type = ShapeType.RECTANGLE,
            startX = 140f,
            startY = 140f,
            endX = 260f,
            endY = 240f,
            color = Color.Blue,
            strokeWidth = 5f,
            layerId = layer.id
        )
        val sticker = NoteSticker(
            id = "st1",
            type = StickerType.entries.first(),
            centerX = 300f,
            centerY = 300f,
            width = 80f,
            height = 80f,
            layerId = layer.id
        )

        val result = LassoTool.selectItemsInPolygon(
            polygon = poly,
            strokes = listOf(stroke),
            textBlocks = listOf(text),
            images = listOf(unlockedImg, lockedImg),
            shapes = listOf(shape),
            stickers = listOf(sticker),
            layers = listOf(layer),
            settings = LassoSettings()
        )

        assertNotNull(result)
        result!!
        assertEquals(setOf("s1"), result.strokeIds)
        assertEquals(setOf("t1"), result.textBlockIds)
        assertEquals(setOf("img_open"), result.imageIds)
        assertFalse("Locked image must not be selected by Lasso", "img_locked" in result.imageIds)
        assertEquals(setOf("sh1"), result.shapeIds)
        assertEquals(setOf("st1"), result.stickerIds)
        assertEquals(5, result.totalCount)
    }

    @Test
    fun selectItemsInPolygon_respectsObjectFilters() {
        val layer = CanvasLayer.defaultLayer()
        val poly = listOf(Offset(0f, 0f), Offset(400f, 0f), Offset(400f, 400f), Offset(0f, 400f))
        val shape = NoteShape(
            id = "sh1",
            type = ShapeType.entries.first(),
            startX = 100f,
            startY = 100f,
            endX = 200f,
            endY = 200f,
            color = Color.Red,
            strokeWidth = 4f,
            layerId = layer.id
        )
        val sticker = NoteSticker(
            id = "st1",
            type = StickerType.entries.first(),
            centerX = 250f,
            centerY = 250f,
            width = 80f,
            height = 80f,
            layerId = layer.id
        )

        val onlyShapes = LassoTool.selectItemsInPolygon(
            polygon = poly,
            strokes = emptyList(),
            textBlocks = emptyList(),
            images = emptyList(),
            shapes = listOf(shape),
            stickers = listOf(sticker),
            layers = listOf(layer),
            settings = LassoSettings(includeShapes = true, includeStickers = false)
        )
        assertNotNull(onlyShapes)
        assertTrue("sh1" in onlyShapes!!.shapeIds)
        assertTrue(onlyShapes.stickerIds.isEmpty())
    }
}
