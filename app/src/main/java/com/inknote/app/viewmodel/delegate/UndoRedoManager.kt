package com.inknote.app.viewmodel.delegate

import com.inknote.app.model.CanvasAction
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.IndexedStroke
import com.inknote.app.viewmodel.DrawingUiState

/**
 * R5: Çizim tuvalindeki tüm Undo/Redo yığınını ve aksiyon uygulama motorunu yöneten
 * saf, durum-odaklı ve birim test edilebilir alt yönetici.
 */
class UndoRedoManager {

    private val undoStack = ArrayDeque<CanvasAction>()
    private val redoStack = ArrayDeque<CanvasAction>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoDepth: Int get() = undoStack.size
    val redoDepth: Int get() = redoStack.size

    fun record(action: CanvasAction) {
        undoStack.addLast(action)
        redoStack.clear()
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }

    /**
     * Yığından son aksiyonu çıkarır ve redo yığınına taşır (atomik `_uiState.update` ile kullanım için).
     */
    fun popUndo(): CanvasAction? {
        val action = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(action)
        return action
    }

    /**
     * Redo yığınından son aksiyonu çıkarır ve undo yığınına taşır (atomik `_uiState.update` ile kullanım için).
     */
    fun popRedo(): CanvasAction? {
        val action = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(action)
        return action
    }

    /**
     * Yığından son aksiyonu geri alır ve güncellenmiş [DrawingUiState] döndürür.
     * Geri alınacak aksiyon yoksa `null` döner.
     */
    fun undo(state: DrawingUiState): DrawingUiState? {
        val action = popUndo() ?: return null
        return applyUndo(state, action)
    }

    /**
     * Geri alınmış son aksiyonu yeniden uygular ve güncellenmiş [DrawingUiState] döndürür.
     * Yeniden uygulanacak aksiyon yoksa `null` döner.
     */
    fun redo(state: DrawingUiState): DrawingUiState? {
        val action = popRedo() ?: return null
        return applyRedo(state, action)
    }

    fun applyUndo(state: DrawingUiState, action: CanvasAction): DrawingUiState {
        return when (action) {
            is CanvasAction.AddStroke -> state.copy(
                strokes = state.strokes.filterNot { it.id == action.stroke.id },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.EraseStrokes -> state.copy(
                strokes = restoreIndexedStrokes(state.strokes, action.removedStrokes),
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.EraseUniversal -> state.copy(
                strokes = restoreIndexedStrokes(state.strokes, action.removedStrokes),
                textBlocks = state.textBlocks + action.removedTextBlocks,
                shapes = state.shapes + action.removedShapes,
                stickers = state.stickers + action.removedStickers,
                images = state.images + action.removedImages,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.ConvertToText -> state.copy(
                strokes = restoreIndexedStrokes(state.strokes, action.removedStrokes),
                textBlocks = state.textBlocks.filterNot { it.id == action.addedBlock.id },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.ConvertToTextBatch -> {
                val addedIds = action.addedBlocks.mapTo(HashSet()) { it.id }
                state.copy(
                    strokes = restoreIndexedStrokes(state.strokes, action.removedStrokes),
                    textBlocks = state.textBlocks.filterNot { it.id in addedIds },
                    selectedTextBlockId = if (state.selectedTextBlockId in addedIds) null else state.selectedTextBlockId,
                    canUndo = canUndo,
                    canRedo = canRedo
                )
            }
            is CanvasAction.EditTextBlock -> state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == action.blockId) it.copy(text = action.previousText) else it
                },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.MoveTextBlock -> state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == action.blockId) it.copy(x = action.previousX, y = action.previousY) else it
                },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.DeleteTextBlock -> {
                val mutable = state.textBlocks.toMutableList()
                mutable.add(action.index.coerceIn(0, mutable.size), action.block)
                state.copy(
                    textBlocks = mutable.toList(),
                    canUndo = canUndo,
                    canRedo = canRedo
                )
            }
            is CanvasAction.AddSticker -> state.copy(
                stickers = state.stickers.filterNot { it.id == action.sticker.id },
                selectedStickerId = if (state.selectedStickerId == action.sticker.id) null else state.selectedStickerId,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.DeleteSticker -> {
                val mutable = state.stickers.toMutableList()
                mutable.add(action.index.coerceIn(0, mutable.size), action.sticker)
                state.copy(
                    stickers = mutable.toList(),
                    selectedStickerId = action.sticker.id,
                    canUndo = canUndo,
                    canRedo = canRedo
                )
            }
            is CanvasAction.AddTape -> state.copy(
                tapes = state.tapes.filterNot { it.id == action.tape.id },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.DeleteTape -> state.copy(
                tapes = state.tapes + action.tape,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.PrecisionErase -> state.copy(
                strokes = action.beforeStrokes,
                textBlocks = action.beforeTextBlocks ?: state.textBlocks,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.ClearCanvas -> state.copy(
                strokes = action.previousStrokes,
                textBlocks = action.previousTextBlocks,
                canUndo = canUndo,
                canRedo = canRedo
            )
        }
    }

    fun applyRedo(state: DrawingUiState, action: CanvasAction): DrawingUiState {
        return when (action) {
            is CanvasAction.AddStroke -> state.copy(
                strokes = state.strokes + action.stroke,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.EraseStrokes -> {
                val ids = action.removedStrokes.mapTo(HashSet()) { it.stroke.id }
                state.copy(
                    strokes = state.strokes.filterNot { it.id in ids },
                    canUndo = canUndo,
                    canRedo = canRedo
                )
            }
            is CanvasAction.EraseUniversal -> {
                val strokeIds = action.removedStrokes.mapTo(HashSet()) { it.stroke.id }
                val textIds = action.removedTextBlocks.mapTo(HashSet()) { it.id }
                val shapeIds = action.removedShapes.mapTo(HashSet()) { it.id }
                val stickerIds = action.removedStickers.mapTo(HashSet()) { it.id }
                val imageIds = action.removedImages.mapTo(HashSet()) { it.id }
                state.copy(
                    strokes = state.strokes.filterNot { it.id in strokeIds },
                    textBlocks = state.textBlocks.filterNot { it.id in textIds },
                    shapes = state.shapes.filterNot { it.id in shapeIds },
                    stickers = state.stickers.filterNot { it.id in stickerIds },
                    images = state.images.filterNot { it.id in imageIds },
                    selectedTextBlockId = if (state.selectedTextBlockId in textIds) null else state.selectedTextBlockId,
                    canUndo = canUndo,
                    canRedo = canRedo
                )
            }
            is CanvasAction.ConvertToText -> {
                val ids = action.removedStrokes.mapTo(HashSet()) { it.stroke.id }
                state.copy(
                    strokes = state.strokes.filterNot { it.id in ids },
                    textBlocks = state.textBlocks + action.addedBlock,
                    canUndo = canUndo,
                    canRedo = canRedo
                )
            }
            is CanvasAction.ConvertToTextBatch -> {
                val ids = action.removedStrokes.mapTo(HashSet()) { it.stroke.id }
                state.copy(
                    strokes = state.strokes.filterNot { it.id in ids },
                    textBlocks = state.textBlocks + action.addedBlocks,
                    canUndo = canUndo,
                    canRedo = canRedo
                )
            }
            is CanvasAction.EditTextBlock -> state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == action.blockId) it.copy(text = action.newText) else it
                },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.MoveTextBlock -> state.copy(
                textBlocks = state.textBlocks.map {
                    if (it.id == action.blockId) it.copy(x = action.newX, y = action.newY) else it
                },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.DeleteTextBlock -> state.copy(
                textBlocks = state.textBlocks.filterNot { it.id == action.block.id },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.AddSticker -> state.copy(
                stickers = state.stickers + action.sticker,
                selectedStickerId = action.sticker.id,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.DeleteSticker -> state.copy(
                stickers = state.stickers.filterNot { it.id == action.sticker.id },
                selectedStickerId = if (state.selectedStickerId == action.sticker.id) null else state.selectedStickerId,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.AddTape -> state.copy(
                tapes = state.tapes + action.tape,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.DeleteTape -> state.copy(
                tapes = state.tapes.filterNot { it.id == action.tape.id },
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.PrecisionErase -> state.copy(
                strokes = action.afterStrokes,
                textBlocks = action.afterTextBlocks ?: state.textBlocks,
                canUndo = canUndo,
                canRedo = canRedo
            )
            is CanvasAction.ClearCanvas -> state.copy(
                strokes = emptyList(),
                textBlocks = emptyList(),
                selectedTextBlockId = null,
                canUndo = canUndo,
                canRedo = canRedo
            )
        }
    }

    fun restoreIndexedStrokes(
        currentStrokes: List<DrawingStroke>,
        removedStrokes: List<IndexedStroke>
    ): List<DrawingStroke> {
        val mutable = currentStrokes.toMutableList()
        removedStrokes.sortedBy { it.index }.forEach { indexed ->
            mutable.add(indexed.index.coerceIn(0, mutable.size), indexed.stroke)
        }
        return mutable.toList()
    }
}
