package com.inknote.app.export

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.inknote.app.model.AudioRecordingItem
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DashStyle
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeType
import com.inknote.app.model.StickerType
import com.inknote.app.model.StrokePoint
import com.inknote.app.model.TextEraseSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenNoteFormatTest {

    @Test
    fun encodeAndImport_roundTripsAllNoteElements() {
        val layerDefault = CanvasLayer.defaultLayer()
        val extraLayer = CanvasLayer(
            id = "layer_2",
            name = "Ek Katman",
            isVisible = false,
            opacity = 0.6f,
            isLocked = true,
            orderIndex = 1,
            isDocumentBackground = false
        )
        val stroke = DrawingStroke(
            id = "stroke_1",
            points = listOf(
                StrokePoint(10f, 20f, 1_000L, 0.35f),
                StrokePoint(30f, 40f, 1_010L, 0.75f)
            ),
            color = Color(0xFF1E40AF),
            strokeWidth = 6f,
            isEraser = false,
            penType = PenType.FOUNTAIN,
            layerId = layerDefault.id,
            audioTimestampMs = 5_000L,
            audioFilePath = "/tmp/audio.m4a",
            opacity = 0.8f,
            isRoundCap = false,
            pressureSensitivity = 0.7f,
            textureDensity = 0.6f,
            taperFactor = 0.5f,
            dashStyle = DashStyle.DOTTED,
            dashGapFactor = 1.5f,
            waveAmplitude = 1.2f,
            waveLength = 0.9f
        )
        val textBlock = ConvertedTextBlock(
            id = "text_1",
            text = "Merhaba",
            x = 15f,
            y = 25f,
            fontSize = 18f,
            fontFamilyName = "Caveat",
            color = Color(0xFF112233),
            boxWidth = 200f,
            rotationDegrees = 5f,
            layerId = extraLayer.id,
            audioTimestampMs = 7_000L,
            audioFilePath = "/tmp/audio.m4a",
            erasedSegments = listOf(TextEraseSegment(1f, 2f, 3f, 4f, 5f))
        )
        val image = NoteImage(
            id = "image_1",
            filePath = "/tmp/image.png",
            centerX = 100f,
            centerY = 200f,
            width = 240f,
            height = 180f,
            rotationDegrees = 10f,
            layerId = layerDefault.id,
            isLocked = true,
            lockedAtTimestampMs = 999L
        )
        val shape = NoteShape(
            id = "shape_1",
            type = ShapeType.STAR,
            startX = 10f,
            startY = 20f,
            endX = 110f,
            endY = 120f,
            color = Color(0xFFAA5500),
            strokeWidth = 5f,
            isDashed = true,
            isFilled = true,
            fillAlpha = 0.3f,
            rotationDegrees = 30f,
            layerId = layerDefault.id
        )
        val sticker = NoteSticker(
            id = "sticker_1",
            type = StickerType.CAT,
            centerX = 200f,
            centerY = 300f,
            width = 160f,
            height = 140f,
            rotationDegrees = 15f,
            color = Color(0xFF22AA66),
            customImagePath = "/tmp/custom.png",
            layerId = extraLayer.id
        )
        val tape = NoteTape(
            id = "tape_1",
            startX = 5f,
            startY = 6f,
            endX = 205f,
            endY = 6f,
            thicknessPx = 50f,
            color = Color(0xFFFFCA28),
            isRevealed = true,
            layerId = layerDefault.id
        )
        val background = PageBackgroundImage(pageIndex = 0, imagePath = "/tmp/background.png")
        val audio = AudioRecordingItem(
            id = "audio_1",
            title = "Kayıt",
            filePath = "/tmp/audio.m4a",
            durationMs = 12_000L,
            createdAt = 12_345L
        )

        val raw = OpenNoteFormat.encodeJson(
            title = "Deneme Notu",
            pageFormat = PageFormat.A4_PORTRAIT,
            pageCount = 2,
            paperStyle = PaperStyle.GRID,
            paperTheme = PaperTheme.CLASSIC_WHITE,
            paperSpacing = PaperSpacing.MEDIUM,
            customLineSpacingDp = 24f,
            showMarginLine = true,
            sourceCanvasWidth = 1190f,
            sourceCanvasHeight = 1684f,
            sourceDensity = 2.5f,
            layers = listOf(layerDefault, extraLayer),
            strokes = listOf(stroke),
            textBlocks = listOf(textBlock),
            images = listOf(image),
            shapes = listOf(shape),
            stickers = listOf(sticker),
            tapes = listOf(tape),
            backgroundImages = listOf(background),
            audioRecordings = listOf(audio),
            audioFilePath = "/tmp/audio.m4a"
        )

        assertTrue(raw.contains("\"format\": \"${OpenNoteFormat.FORMAT_ID}\""))
        assertTrue(raw.contains("\"version\": ${OpenNoteFormat.SCHEMA_VERSION}"))
        assertTrue(raw.contains("\"penType\": \"FOUNTAIN\""))

        val imported = OpenNoteFormat.importDocument(raw).getOrThrow()
        assertEquals("Deneme Notu", imported.title)
        assertEquals(PageFormat.A4_PORTRAIT, imported.pageFormat)
        assertEquals(2, imported.pageCount)
        assertEquals(PaperStyle.GRID, imported.paperStyle)
        assertEquals(PaperTheme.CLASSIC_WHITE, imported.paperTheme)
        assertEquals(PaperSpacing.MEDIUM, imported.paperSpacing)
        assertEquals(24f, imported.customLineSpacingDp, 0.01f)
        assertTrue(imported.showMarginLine)
        assertEquals(2, imported.layers.size)
        assertEquals(extraLayer, imported.layers[1])

        val importedStroke = imported.strokes.single()
        assertEquals(stroke.id, importedStroke.id)
        assertEquals(stroke.points, importedStroke.points)
        assertEquals(stroke.color.toArgb(), importedStroke.color.toArgb())
        assertEquals(stroke.strokeWidth, importedStroke.strokeWidth, 0.01f)
        assertEquals(PenType.FOUNTAIN, importedStroke.penType)
        assertEquals(stroke.audioTimestampMs, importedStroke.audioTimestampMs)
        assertEquals(stroke.audioFilePath, importedStroke.audioFilePath)
        assertEquals(stroke.opacity, importedStroke.opacity, 0.01f)
        assertFalse(importedStroke.isRoundCap)
        assertEquals(stroke.pressureSensitivity, importedStroke.pressureSensitivity, 0.01f)
        assertEquals(stroke.textureDensity, importedStroke.textureDensity, 0.01f)
        assertEquals(stroke.taperFactor, importedStroke.taperFactor, 0.01f)
        assertEquals(DashStyle.DOTTED, importedStroke.dashStyle)
        assertEquals(stroke.dashGapFactor, importedStroke.dashGapFactor, 0.01f)
        assertEquals(stroke.waveAmplitude, importedStroke.waveAmplitude, 0.01f)
        assertEquals(stroke.waveLength, importedStroke.waveLength, 0.01f)

        val importedText = imported.textBlocks.single()
        assertEquals(textBlock.text, importedText.text)
        assertEquals(textBlock.color.toArgb(), importedText.color.toArgb())
        assertEquals(textBlock.erasedSegments, importedText.erasedSegments)
        assertEquals(textBlock.audioTimestampMs, importedText.audioTimestampMs)
        assertEquals(textBlock.fontFamilyName, importedText.fontFamilyName)

        val importedImage = imported.images.single()
        assertEquals(image.id, importedImage.id)
        assertEquals(image.filePath, importedImage.filePath)
        assertEquals(image.width, importedImage.width, 0.01f)
        assertTrue(importedImage.isLocked)
        assertEquals(image.lockedAtTimestampMs, importedImage.lockedAtTimestampMs)

        val importedShape = imported.shapes.single()
        assertEquals(ShapeType.STAR, importedShape.type)
        assertEquals(shape.color.toArgb(), importedShape.color.toArgb())
        assertTrue(importedShape.isDashed)
        assertTrue(importedShape.isFilled)
        assertEquals(shape.fillAlpha, importedShape.fillAlpha, 0.01f)

        val importedSticker = imported.stickers.single()
        assertEquals(StickerType.CAT, importedSticker.type)
        assertEquals(sticker.customImagePath, importedSticker.customImagePath)
        assertEquals(sticker.color.toArgb(), importedSticker.color.toArgb())

        val importedTape = imported.tapes.single()
        assertEquals(tape.startX, importedTape.startX, 0.01f)
        assertEquals(tape.thicknessPx, importedTape.thicknessPx, 0.01f)
        assertTrue(importedTape.isRevealed)

        assertEquals(background, imported.backgroundImages.single())
        assertEquals(audio, imported.audioRecordings.single())
        assertEquals("/tmp/audio.m4a", imported.audioFilePath)
    }

    @Test
    fun importDocument_fallsBackForUnknownEnumsAndMissingOptionalFields() {
        val minimal = """
            {
              "format": "notera.open.note",
              "version": 1,
              "note": {
                "title": "",
                "pageFormat": "FUTURE_FORMAT",
                "paperStyle": "FUTURE_STYLE",
                "paperTheme": "FUTURE_THEME",
                "paperSpacing": "FUTURE_SPACING",
                "layers": [],
                "strokes": [
                  {
                    "id": "s1",
                    "points": [{"x": 1.0, "y": 2.0, "timestamp": 3}],
                    "colorArgb": -16777216,
                    "strokeWidth": 4.0,
                    "penType": "FUTURE_PEN",
                    "dashStyle": "FUTURE_DASH"
                  }
                ],
                "shapes": [
                  {"id": "sh1", "type": "FUTURE_SHAPE", "startX": 0.0, "startY": 0.0, "endX": 10.0, "endY": 10.0, "colorArgb": -16777216}
                ],
                "stickers": [
                  {"id": "st1", "type": "FUTURE_STICKER", "centerX": 5.0, "centerY": 5.0, "colorArgb": -16777216}
                ],
                "images": [
                  {"id": "img1", "filePath": "/tmp/a.png", "centerX": 1.0, "centerY": 2.0, "width": 10.0, "height": 10.0}
                ]
              }
            }
        """.trimIndent()

        val imported = OpenNoteFormat.importDocument(minimal).getOrThrow()
        assertEquals("Adsız Not", imported.title)
        assertEquals(PageFormat.A4_PORTRAIT, imported.pageFormat)
        assertEquals(PaperStyle.BLANK, imported.paperStyle)
        assertEquals(PaperTheme.CLASSIC_WHITE, imported.paperTheme)
        assertEquals(PaperSpacing.MEDIUM, imported.paperSpacing)
        assertEquals(1, imported.layers.size)
        assertEquals(PenType.BALLPOINT, imported.strokes.single().penType)
        assertEquals(DashStyle.DASHED, imported.strokes.single().dashStyle)
        assertEquals(ShapeType.RECTANGLE, imported.shapes.single().type)
        assertEquals(StickerType.STAR, imported.stickers.single().type)
        assertEquals(80f, imported.images.single().width, 0.01f)
        assertEquals(80f, imported.images.single().height, 0.01f)
    }

    @Test
    fun importDocument_rejectsUnknownFormatVersionAndInvalidJson() {
        assertTrue(OpenNoteFormat.importDocument("not-json").isFailure)
        assertTrue(
            OpenNoteFormat.importDocument("""{"format":"other","version":1,"note":{"title":"x"}}""").isFailure
        )
        assertTrue(
            OpenNoteFormat.importDocument("""{"format":"notera.open.note","version":2,"note":{"title":"x"}}""").isFailure
        )
    }
}
