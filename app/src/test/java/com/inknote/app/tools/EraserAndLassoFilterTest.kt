package com.inknote.app.tools

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.inknote.app.model.CanvasAction
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.IndexedStroke
import com.inknote.app.model.LassoFilter
import com.inknote.app.model.LassoMode
import com.inknote.app.model.LassoSettings
import com.inknote.app.model.LassoShapeMode
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeType
import com.inknote.app.model.StrokePoint
import com.inknote.app.viewmodel.DrawingUiState
import com.inknote.app.viewmodel.delegate.LassoSelectionDelegate
import com.inknote.app.viewmodel.delegate.UndoRedoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R7: Akıllı Silgi (M9: highlighterOnly, autoDeselect, Kement Silgi) ve
 * Kement nesne filtreleri + dikdörtgen kement (M10) + LassoSelectionDelegate birim testleri.
 */
class EraserAndLassoFilterTest {

    private val defaultLayers = listOf(CanvasLayer.defaultLayer())

    private fun rectPolygon(left: Float, top: Float, right: Float, bottom: Float): List<Offset> = listOf(
        Offset(left, top),
        Offset(right, top),
        Offset(right, bottom),
        Offset(left, bottom)
    )

    private fun stroke(id: String, penType: PenType, x1: Float, y1: Float, x2: Float, y2: Float): DrawingStroke =
        DrawingStroke(
            id = id,
            points = listOf(
                StrokePoint(x1, y1, 1L, 0.5f),
                StrokePoint(x2, y2, 2L, 0.5f)
            ),
            color = Color.Black,
            strokeWidth = 6f,
            penType = penType
        )

    @Test
    fun lassoEraserPolygonRespectsHighlighterOnlyAndLayerLockVisibility() {
        val visibleLayer = CanvasLayer.defaultLayer()
        val lockedLayer = CanvasLayer(id = "locked", name = "Kilitli", isVisible = true, isLocked = true, orderIndex = 1)
        val hiddenLayer = CanvasLayer(id = "hidden", name = "Gizli", isVisible = false, isLocked = false, orderIndex = 2)
        val layers = listOf(visibleLayer, lockedLayer, hiddenLayer)

        val penStroke = stroke("pen1", PenType.BALLPOINT, 100f, 100f, 200f, 100f)
        val hiStroke = stroke("hi1", PenType.HIGHLIGHTER, 100f, 140f, 200f, 140f)
        val lockedHiStroke = stroke("lockedHi", PenType.HIGHLIGHTER, 100f, 150f, 200f, 150f).copy(layerId = "locked")
        val hiddenHiStroke = stroke("hiddenHi", PenType.HIGHLIGHTER, 100f, 160f, 200f, 160f).copy(layerId = "hidden")
        val outsideStroke = stroke("out1", PenType.HIGHLIGHTER, 600f, 600f, 700f, 600f)
        val allStrokes = listOf(penStroke, hiStroke, lockedHiStroke, hiddenHiStroke, outsideStroke)
        val poly = rectPolygon(50f, 50f, 250f, 200f)

        val allHit = LassoTool.findStrokeIdsInPolygon(
            polygon = poly,
            strokes = allStrokes,
            layers = layers,
            highlighterOnly = false
        )
        assertEquals(setOf("pen1", "hi1"), allHit)

        // M9: Gerçek LassoTool.findStrokeIdsInPolygon(highlighterOnly = true) normal mürekkebi, kilitli ve gizli katmanları korur
        val highlighterOnlyHits = LassoTool.findStrokeIdsInPolygon(
            polygon = poly,
            strokes = allStrokes,
            layers = layers,
            highlighterOnly = true
        )
        assertEquals(setOf("hi1"), highlighterOnlyHits)

        // Kenar durumu: 3'ten az noktalı poligon hiçbir şey silmez
        assertTrue(
            LassoTool.findStrokeIdsInPolygon(
                polygon = listOf(Offset(0f, 0f), Offset(200f, 200f)),
                strokes = allStrokes,
                layers = layers,
                highlighterOnly = false
            ).isEmpty()
        )
    }

    @Test
    fun lassoFilterSeparatesHandwritingHighlighterTextShapesAndTapes() {
        val penStroke = stroke("pen1", PenType.FOUNTAIN, 100f, 100f, 180f, 100f)
        val hiStroke = stroke("hi1", PenType.HIGHLIGHTER, 100f, 120f, 180f, 120f)
        val textBlock = ConvertedTextBlock(
            id = "txt1",
            text = "Başlık",
            x = 110f,
            y = 130f,
            fontSize = 18f,
            fontFamilyName = "SYSTEM_SANS",
            color = Color.Black
        )
        val shape = NoteShape(
            id = "shp1",
            type = ShapeType.RECTANGLE,
            startX = 100f,
            startY = 150f,
            endX = 160f,
            endY = 190f,
            color = Color.Blue
        )
        val tape = NoteTape(
            id = "tp1",
            startX = 100f,
            startY = 200f,
            endX = 180f,
            endY = 200f
        )

        val rectPoly = rectPolygon(80f, 80f, 220f, 220f)
        assertEquals(LassoMode.RECTANGLE, LassoShapeMode.RECTANGLE.toLassoMode())
        assertEquals(LassoShapeMode.FREEHAND, LassoMode.FREEHAND.toShapeMode())

        // Yalnızca fosforlu kalem seçili
        val onlyHighlighter = LassoTool.selectItemsInPolygon(
            polygon = rectPoly,
            strokes = listOf(penStroke, hiStroke),
            textBlocks = listOf(textBlock),
            images = emptyList(),
            shapes = listOf(shape),
            tapes = listOf(tape),
            layers = defaultLayers,
            settings = LassoSettings(mode = LassoMode.RECTANGLE),
            filter = LassoFilter(
                includeHandwriting = false,
                includeHighlighter = true,
                includeText = false,
                includeImages = false,
                includeTapes = false,
                includeShapes = false,
                includeStickers = false
            )
        )
        assertNotNull(onlyHighlighter)
        assertEquals(setOf("hi1"), onlyHighlighter!!.strokeIds)
        assertTrue(onlyHighlighter.textBlockIds.isEmpty())
        assertTrue(onlyHighlighter.shapeIds.isEmpty())
        assertTrue(onlyHighlighter.tapeIds.isEmpty())

        // Yalnızca metin + bant seçili
        val textAndTape = LassoTool.selectItemsInPolygon(
            polygon = rectPoly,
            strokes = listOf(penStroke, hiStroke),
            textBlocks = listOf(textBlock),
            images = emptyList(),
            shapes = listOf(shape),
            tapes = listOf(tape),
            layers = defaultLayers,
            filter = LassoFilter(
                includeHandwriting = false,
                includeHighlighter = false,
                includeText = true,
                includeImages = false,
                includeTapes = true,
                includeShapes = false,
                includeStickers = false
            )
        )
        assertNotNull(textAndTape)
        assertTrue(textAndTape!!.strokeIds.isEmpty())
        assertEquals(setOf("txt1"), textAndTape.textBlockIds)
        assertEquals(setOf("tp1"), textAndTape.tapeIds)
    }

    @Test
    fun lassoSelectionDelegateMoveRecolorDuplicateAndDeleteWorkEndToEnd() {
        val delegate = LassoSelectionDelegate()
        val s1 = stroke("s1", PenType.BALLPOINT, 100f, 100f, 160f, 160f)
        val initialState = DrawingUiState(
            strokes = listOf(s1),
            layers = defaultLayers,
            pageFormat = PageFormat.A4_PORTRAIT,
            pageCount = 1
        )

        val selected = delegate.selectByPolygon(initialState, rectPolygon(80f, 80f, 200f, 200f))
        assertNotNull(selected.lassoSelection)

        val moved = delegate.moveSelection(selected, 50f, 30f)!!
        assertEquals(150f, moved.strokes.first().points.first().x, 0.01f)
        assertEquals(130f, moved.strokes.first().points.first().y, 0.01f)

        val recolored = delegate.recolorSelection(moved, Color.Red)!!
        assertEquals(Color.Red, recolored.strokes.first().color)

        val duplicated = delegate.duplicateSelection(recolored, offset = 40f)!!
        assertEquals(2, duplicated.strokes.size)
        assertFalse(duplicated.lassoSelection!!.strokeIds.contains("s1"))

        val deleted = delegate.deleteSelection(duplicated)!!
        assertEquals(1, deleted.strokes.size)
        assertEquals("s1", deleted.strokes.first().id)
        assertNull(deleted.lassoSelection)
    }

    @Test
    fun lassoSelectionDelegateResizeRotateAndAdjustStrokeWidth() {
        val delegate = LassoSelectionDelegate()
        val s1 = stroke("s1", PenType.BALLPOINT, 100f, 100f, 200f, 100f)
        val initialState = DrawingUiState(
            strokes = listOf(s1),
            layers = defaultLayers,
            pageFormat = PageFormat.A4_PORTRAIT,
            pageCount = 1
        )
        val selected = delegate.selectByPolygon(initialState, rectPolygon(80f, 80f, 220f, 140f))
        val bounds = selected.lassoSelection!!.bounds

        // 2x yatay büyütme
        val resized = delegate.resizeSelectionBounds(
            state = selected,
            newCenterX = bounds.center.x,
            newCenterY = bounds.center.y,
            newWidth = bounds.width * 2f,
            newHeight = bounds.height
        )!!
        val resizedPts = resized.strokes.first().points
        assertEquals(200f, resizedPts[1].x - resizedPts[0].x, 1.0f)

        // 90 derece döndürme: yatay çizgi dikey olur
        val rotated = delegate.rotateSelection(selected, 90f)!!
        assertEquals(90f, rotated.lassoSelection!!.rotationDegrees, 0.01f)
        val rotPts = rotated.strokes.first().points
        assertEquals(0f, rotPts[1].x - rotPts[0].x, 0.5f)
        assertEquals(100f, kotlin.math.abs(rotPts[1].y - rotPts[0].y), 0.5f)

        // Çok küçük açı farkında null dönerek gereksiz güncellemeyi atlar
        assertNull(delegate.rotateSelection(rotated, 90.001f))

        // Kalınlık artırma ve [2f, 56f] sınır koruması
        val thicker = delegate.adjustStrokeWidth(selected, 100f)!!
        assertEquals(56f, thicker.strokes.first().strokeWidth, 0.01f)
        val thinner = delegate.adjustStrokeWidth(selected, -100f)!!
        assertEquals(2f, thinner.strokes.first().strokeWidth, 0.01f)
    }

    @Test
    fun lassoEraserHitsConvertedTextBlocksWhenNotHighlighterOnlyAndSupportsUndoRedo() {
        val visibleLayer = CanvasLayer.defaultLayer()
        val lockedLayer = CanvasLayer(id = "locked", name = "Kilitli", isVisible = true, isLocked = true, orderIndex = 1)
        val hiddenLayer = CanvasLayer(id = "hidden", name = "Gizli", isVisible = false, isLocked = false, orderIndex = 2)
        val layers = listOf(visibleLayer, lockedLayer, hiddenLayer)

        val editableText = ConvertedTextBlock(
            id = "txt_edit",
            text = "Merhaba",
            x = 120f,
            y = 120f,
            fontSize = 22f,
            fontFamilyName = "SYSTEM_SANS",
            color = Color.Black,
            layerId = visibleLayer.id
        )
        val lockedText = editableText.copy(id = "txt_locked", layerId = "locked")
        val hiddenText = editableText.copy(id = "txt_hidden", layerId = "hidden")
        val outsideText = editableText.copy(id = "txt_outside", x = 700f, y = 700f)
        val allTextBlocks = listOf(editableText, lockedText, hiddenText, outsideText)
        val poly = rectPolygon(80f, 80f, 320f, 240f)

        val textOnlyFilter = LassoFilter(
            includeHandwriting = false,
            includeHighlighter = false,
            includeText = true,
            includeImages = false,
            includeTapes = false,
            includeShapes = false,
            includeStickers = false
        )

        // !highlighterOnly -> düzenlenebilir katmandaki fonta dönüştürülmüş metin yakalanır
        val hitTextIds = LassoTool.selectItemsInPolygon(
            polygon = poly,
            strokes = emptyList(),
            textBlocks = allTextBlocks,
            images = emptyList(),
            layers = layers,
            filter = textOnlyFilter
        )?.textBlockIds.orEmpty()
        assertEquals(setOf("txt_edit"), hitTextIds)

        // EraseUniversal kaydı tek adımda hem siler hem geri alır
        val penStroke = stroke("pen1", PenType.BALLPOINT, 100f, 100f, 180f, 100f)
        val undoRedo = UndoRedoManager()
        val afterErase = DrawingUiState(
            strokes = emptyList(),
            textBlocks = listOf(lockedText, hiddenText, outsideText),
            selectedTextBlockId = null,
            layers = layers
        )
        undoRedo.record(
            CanvasAction.EraseUniversal(
                removedStrokes = listOf(IndexedStroke(0, penStroke)),
                removedTextBlocks = listOf(editableText)
            )
        )

        val undone = undoRedo.undo(afterErase)!!
        assertEquals(1, undone.strokes.size)
        assertTrue(undone.textBlocks.any { it.id == "txt_edit" })

        val redone = undoRedo.redo(undone.copy(selectedTextBlockId = "txt_edit"))!!
        assertTrue(redone.strokes.isEmpty())
        assertFalse(redone.textBlocks.any { it.id == "txt_edit" })
        assertNull(redone.selectedTextBlockId)
    }
}
