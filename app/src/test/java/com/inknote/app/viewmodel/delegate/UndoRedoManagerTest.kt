package com.inknote.app.viewmodel.delegate

import androidx.compose.ui.graphics.Color
import com.inknote.app.model.CanvasAction
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.IndexedStroke
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PenType
import com.inknote.app.model.StrokePoint
import com.inknote.app.viewmodel.DrawingUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R7: UndoRedoManager birim testleri — çizgi ekleme, silme, evrensel silme,
 * metne çevirme, metin bloğu düzenleme/taşıma/silme, bant ve tüm tuvali temizleme bütünlüğü.
 */
class UndoRedoManagerTest {

    private fun sampleStroke(id: String, x: Float = 10f): DrawingStroke = DrawingStroke(
        id = id,
        points = listOf(
            StrokePoint(x, 20f, 1L, 0.5f),
            StrokePoint(x + 40f, 60f, 2L, 0.6f)
        ),
        color = Color.Black,
        strokeWidth = 4f,
        penType = PenType.BALLPOINT
    )

    private fun sampleText(id: String, text: String = "Merhaba", x: Float = 50f, y: Float = 80f): ConvertedTextBlock =
        ConvertedTextBlock(
            id = id,
            text = text,
            x = x,
            y = y,
            fontSize = 20f,
            fontFamilyName = "SYSTEM_SANS",
            color = Color.Black
        )

    @Test
    fun emptyStacksReturnNull() {
        val manager = UndoRedoManager()
        val state = DrawingUiState()
        assertFalse(manager.canUndo)
        assertFalse(manager.canRedo)
        assertNull(manager.undo(state))
        assertNull(manager.redo(state))
    }

    @Test
    fun addStrokeUndoAndRedoMaintainsIntegrity() {
        val manager = UndoRedoManager()
        val stroke = sampleStroke("s1")
        manager.record(CanvasAction.AddStroke(stroke))

        val withStroke = DrawingUiState(strokes = listOf(stroke), canUndo = true)
        val afterUndo = manager.undo(withStroke)!!
        assertTrue(afterUndo.strokes.isEmpty())
        assertFalse(afterUndo.canUndo)
        assertTrue(afterUndo.canRedo)

        val afterRedo = manager.redo(afterUndo)!!
        assertEquals(listOf(stroke), afterRedo.strokes)
        assertTrue(afterRedo.canUndo)
        assertFalse(afterRedo.canRedo)
    }

    @Test
    fun eraseStrokesRestoresExactIndicesOnUndo() {
        val manager = UndoRedoManager()
        val s0 = sampleStroke("s0", 0f)
        val s1 = sampleStroke("s1", 50f)
        val s2 = sampleStroke("s2", 100f)
        manager.record(CanvasAction.EraseStrokes(listOf(IndexedStroke(1, s1))))

        val afterErase = DrawingUiState(strokes = listOf(s0, s2), canUndo = true)
        val restored = manager.undo(afterErase)!!
        assertEquals(listOf("s0", "s1", "s2"), restored.strokes.map { it.id })

        val reErased = manager.redo(restored)!!
        assertEquals(listOf("s0", "s2"), reErased.strokes.map { it.id })
    }

    @Test
    fun textBlockEditMoveAndDeleteUndoRedoCycle() {
        val manager = UndoRedoManager()
        val block = sampleText("t1", text = "İlk", x = 40f, y = 60f)

        // 1. Edit
        manager.record(CanvasAction.EditTextBlock("t1", "İlk", "Güncel"))
        // 2. Move
        manager.record(CanvasAction.MoveTextBlock("t1", 40f, 60f, 120f, 180f))
        // 3. Delete
        val movedBlock = block.copy(text = "Güncel", x = 120f, y = 180f)
        manager.record(CanvasAction.DeleteTextBlock(0, movedBlock))

        var state = DrawingUiState(textBlocks = emptyList(), canUndo = true)

        // Undo Delete
        state = manager.undo(state)!!
        assertEquals(1, state.textBlocks.size)
        assertEquals(120f, state.textBlocks.first().x, 0.01f)

        // Undo Move
        state = manager.undo(state)!!
        assertEquals(40f, state.textBlocks.first().x, 0.01f)
        assertEquals(60f, state.textBlocks.first().y, 0.01f)

        // Undo Edit
        state = manager.undo(state)!!
        assertEquals("İlk", state.textBlocks.first().text)
        assertFalse(state.canUndo)
        assertTrue(state.canRedo)

        // Redo all 3
        state = manager.redo(state)!!
        assertEquals("Güncel", state.textBlocks.first().text)
        state = manager.redo(state)!!
        assertEquals(120f, state.textBlocks.first().x, 0.01f)
        state = manager.redo(state)!!
        assertTrue(state.textBlocks.isEmpty())
    }

    @Test
    fun recordingNewActionClearsRedoStack() {
        val manager = UndoRedoManager()
        val s1 = sampleStroke("s1")
        val s2 = sampleStroke("s2")
        manager.record(CanvasAction.AddStroke(s1))

        val undone = manager.undo(DrawingUiState(strokes = listOf(s1)))!!
        assertTrue(manager.canRedo)

        manager.record(CanvasAction.AddStroke(s2))
        assertFalse(manager.canRedo)
        assertNull(manager.redo(undone))
    }

    @Test
    fun convertToTextAndTapeAndClearCanvasUndoRedo() {
        val manager = UndoRedoManager()
        val s1 = sampleStroke("s1")
        val converted = sampleText("tb1", "Notera")
        val tape = NoteTape(id = "tape1", startX = 10f, startY = 10f, endX = 100f, endY = 10f)

        manager.record(CanvasAction.ConvertToText(listOf(IndexedStroke(0, s1)), converted))
        var state = DrawingUiState(strokes = emptyList(), textBlocks = listOf(converted))
        state = manager.undo(state)!!
        assertEquals(listOf("s1"), state.strokes.map { it.id })
        assertTrue(state.textBlocks.isEmpty())

        state = manager.redo(state)!!
        assertTrue(state.strokes.isEmpty())
        assertEquals(listOf("tb1"), state.textBlocks.map { it.id })

        manager.record(CanvasAction.AddTape(tape))
        state = state.copy(tapes = listOf(tape))
        state = manager.undo(state)!!
        assertTrue(state.tapes.isEmpty())

        manager.record(CanvasAction.ClearCanvas(listOf(s1), listOf(converted)))
        val cleared = manager.undo(DrawingUiState())!!
        assertEquals(1, cleared.strokes.size)
        assertEquals(1, cleared.textBlocks.size)
    }

    @Test
    fun eraseUniversalStickerTapeAndPrecisionEraseUndoRedo() {
        val manager = UndoRedoManager()
        val s1 = sampleStroke("s1")
        val s2 = sampleStroke("s2", 120f)
        val tb = sampleText("tb1")
        val shape = com.inknote.app.model.NoteShape(
            id = "sh1",
            type = com.inknote.app.model.ShapeType.RECTANGLE,
            startX = 10f,
            startY = 10f,
            endX = 80f,
            endY = 80f,
            color = Color.Blue
        )
        val sticker = com.inknote.app.model.NoteSticker(
            id = "st1",
            type = com.inknote.app.model.StickerType.STAR,
            centerX = 100f,
            centerY = 100f,
            color = Color.Yellow
        )
        val tape = NoteTape(id = "tp1", startX = 0f, startY = 0f, endX = 50f, endY = 0f)

        // EraseUniversal: undo tüm silinen öğeleri geri getirir, redo tekrar siler
        manager.record(
            CanvasAction.EraseUniversal(
                removedStrokes = listOf(IndexedStroke(0, s1)),
                removedTextBlocks = listOf(tb),
                removedShapes = listOf(shape),
                removedStickers = listOf(sticker),
                removedImages = emptyList()
            )
        )
        val restored = manager.undo(DrawingUiState())!!
        assertEquals(listOf("s1"), restored.strokes.map { it.id })
        assertEquals(listOf("tb1"), restored.textBlocks.map { it.id })
        assertEquals(listOf("sh1"), restored.shapes.map { it.id })
        assertEquals(listOf("st1"), restored.stickers.map { it.id })

        val reErased = manager.redo(restored)!!
        assertTrue(reErased.strokes.isEmpty())
        assertTrue(reErased.textBlocks.isEmpty())
        assertTrue(reErased.shapes.isEmpty())
        assertTrue(reErased.stickers.isEmpty())

        // AddSticker & DeleteSticker + selectedStickerId tutarlılığı
        manager.record(CanvasAction.AddSticker(sticker))
        val afterAddUndo = manager.undo(DrawingUiState(stickers = listOf(sticker), selectedStickerId = "st1"))!!
        assertTrue(afterAddUndo.stickers.isEmpty())
        assertNull(afterAddUndo.selectedStickerId)

        manager.record(CanvasAction.DeleteSticker(0, sticker))
        val afterDelUndo = manager.undo(DrawingUiState())!!
        assertEquals(listOf("st1"), afterDelUndo.stickers.map { it.id })
        assertEquals("st1", afterDelUndo.selectedStickerId)

        // DeleteTape
        manager.record(CanvasAction.DeleteTape(tape))
        val afterTapeUndo = manager.undo(DrawingUiState())!!
        assertEquals(listOf("tp1"), afterTapeUndo.tapes.map { it.id })
        val afterTapeRedo = manager.redo(afterTapeUndo)!!
        assertTrue(afterTapeRedo.tapes.isEmpty())

        // PrecisionErase + atomik popUndo/applyUndo akışı
        manager.record(
            CanvasAction.PrecisionErase(
                beforeStrokes = listOf(s1, s2),
                afterStrokes = listOf(s2),
                beforeTextBlocks = listOf(tb),
                afterTextBlocks = emptyList()
            )
        )
        val poppedUndo = manager.popUndo()!!
        val precisionUndone = manager.applyUndo(DrawingUiState(strokes = listOf(s2)), poppedUndo)
        assertEquals(listOf("s1", "s2"), precisionUndone.strokes.map { it.id })
        assertEquals(listOf("tb1"), precisionUndone.textBlocks.map { it.id })

        val poppedRedo = manager.popRedo()!!
        val precisionRedone = manager.applyRedo(precisionUndone, poppedRedo)
        assertEquals(listOf("s2"), precisionRedone.strokes.map { it.id })
        assertTrue(precisionRedone.textBlocks.isEmpty())
    }
}
