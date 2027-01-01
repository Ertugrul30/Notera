package com.inknote.app.viewmodel.delegate

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.inknote.app.model.PageFormat
import com.inknote.app.tools.LassoTool
import com.inknote.app.viewmodel.DrawingUiState
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * R5: Kement (Lasso) seçim, taşıma, boyutlandırma, döndürme, silme,
 * renklendirme, kalınlık ayarı ve çoğaltma işlemlerini yöneten saf delegate.
 */
class LassoSelectionDelegate {

    fun selectByPolygon(state: DrawingUiState, polygon: List<Offset>): DrawingUiState {
        val selection = LassoTool.selectItemsInPolygon(
            polygon = polygon,
            strokes = state.strokes,
            textBlocks = state.textBlocks,
            images = state.images,
            shapes = state.shapes,
            stickers = state.stickers,
            tapes = state.tapes,
            layers = state.layers,
            settings = state.lassoSettings,
            filter = state.lassoFilter
        )
        return state.copy(
            lassoSelection = selection,
            selectedTextBlockId = if (selection != null) null else state.selectedTextBlockId,
            selectedImageId = if (selection != null) null else state.selectedImageId,
            selectedShapeId = if (selection != null) null else state.selectedShapeId,
            selectedStickerId = if (selection != null) null else state.selectedStickerId,
            statusMessage = if (selection == null) "Seçili alanda öğe bulunamadı." else null
        )
    }

    fun moveSelection(state: DrawingUiState, deltaWorldX: Float, deltaWorldY: Float): DrawingUiState? {
        val sel = state.lassoSelection ?: return null
        val (dx, dy) = if (state.pageFormat.isBounded) {
            val totalH = state.pageCount.coerceAtLeast(1) * state.pageFormat.pageHeight +
                (state.pageCount.coerceAtLeast(1) - 1) * PageFormat.PAGE_GAP
            val clampedDx = deltaWorldX.coerceIn(-sel.bounds.left, state.pageFormat.pageWidth - sel.bounds.right)
            val clampedDy = deltaWorldY.coerceIn(-sel.bounds.top, totalH - sel.bounds.bottom)
            clampedDx to clampedDy
        } else {
            deltaWorldX to deltaWorldY
        }

        return state.copy(
            strokes = state.strokes.map { s ->
                if (s.id in sel.strokeIds) {
                    s.copy(points = s.points.map { p -> p.copy(x = p.x + dx, y = p.y + dy) })
                } else s
            },
            textBlocks = state.textBlocks.map { b ->
                if (b.id in sel.textBlockIds) b.copy(x = b.x + dx, y = b.y + dy) else b
            },
            images = state.images.map { img ->
                if (img.id in sel.imageIds) img.copy(centerX = img.centerX + dx, centerY = img.centerY + dy) else img
            },
            shapes = state.shapes.map { sh ->
                if (sh.id in sel.shapeIds) {
                    sh.copy(
                        startX = sh.startX + dx,
                        startY = sh.startY + dy,
                        endX = sh.endX + dx,
                        endY = sh.endY + dy
                    )
                } else sh
            },
            stickers = state.stickers.map { st ->
                if (st.id in sel.stickerIds) st.copy(centerX = st.centerX + dx, centerY = st.centerY + dy) else st
            },
            tapes = state.tapes.map { tp ->
                if (tp.id in sel.tapeIds) {
                    tp.copy(
                        startX = tp.startX + dx,
                        startY = tp.startY + dy,
                        endX = tp.endX + dx,
                        endY = tp.endY + dy
                    )
                } else tp
            },
            lassoSelection = sel.copy(bounds = sel.bounds.translate(dx, dy))
        )
    }

    fun resizeSelectionBounds(
        state: DrawingUiState,
        newCenterX: Float,
        newCenterY: Float,
        newWidth: Float,
        newHeight: Float
    ): DrawingUiState? {
        val sel = state.lassoSelection ?: return null
        val oldW = sel.bounds.width.coerceAtLeast(20f)
        val oldH = sel.bounds.height.coerceAtLeast(20f)
        val safeW = newWidth.coerceIn(48f, 4000f)
        val safeH = newHeight.coerceIn(48f, 4000f)
        val oldCx = sel.bounds.center.x
        val oldCy = sel.bounds.center.y
        val sx = safeW / oldW
        val sy = safeH / oldH
        val avgS = (sx + sy) * 0.5f

        return state.copy(
            strokes = state.strokes.map { s ->
                if (s.id in sel.strokeIds) {
                    s.copy(
                        points = s.points.map { p ->
                            p.copy(
                                x = newCenterX + (p.x - oldCx) * sx,
                                y = newCenterY + (p.y - oldCy) * sy
                            )
                        }
                    )
                } else s
            },
            textBlocks = state.textBlocks.map { b ->
                if (b.id in sel.textBlockIds) {
                    b.copy(
                        x = newCenterX + (b.x - oldCx) * sx,
                        y = newCenterY + (b.y - oldCy) * sy,
                        fontSize = (b.fontSize * avgS).coerceIn(12f, 96f),
                        boxWidth = if (b.boxWidth > 0f) (b.boxWidth * sx).coerceIn(80f, 1600f) else 0f
                    )
                } else b
            },
            images = state.images.map { img ->
                if (img.id in sel.imageIds) {
                    img.copy(
                        centerX = newCenterX + (img.centerX - oldCx) * sx,
                        centerY = newCenterY + (img.centerY - oldCy) * sy,
                        width = (img.width * sx).coerceIn(60f, 3000f),
                        height = (img.height * sy).coerceIn(60f, 3000f)
                    )
                } else img
            },
            shapes = state.shapes.map { sh ->
                if (sh.id in sel.shapeIds) {
                    sh.copy(
                        startX = newCenterX + (sh.startX - oldCx) * sx,
                        startY = newCenterY + (sh.startY - oldCy) * sy,
                        endX = newCenterX + (sh.endX - oldCx) * sx,
                        endY = newCenterY + (sh.endY - oldCy) * sy
                    )
                } else sh
            },
            stickers = state.stickers.map { st ->
                if (st.id in sel.stickerIds) {
                    st.copy(
                        centerX = newCenterX + (st.centerX - oldCx) * sx,
                        centerY = newCenterY + (st.centerY - oldCy) * sy,
                        width = (st.width * sx).coerceIn(40f, 1600f),
                        height = (st.height * sy).coerceIn(40f, 1600f)
                    )
                } else st
            },
            tapes = state.tapes.map { tp ->
                if (tp.id in sel.tapeIds) {
                    tp.copy(
                        startX = newCenterX + (tp.startX - oldCx) * sx,
                        startY = newCenterY + (tp.startY - oldCy) * sy,
                        endX = newCenterX + (tp.endX - oldCx) * sx,
                        endY = newCenterY + (tp.endY - oldCy) * sy,
                        thicknessPx = (tp.thicknessPx * avgS).coerceIn(22f, 96f)
                    )
                } else tp
            },
            lassoSelection = sel.copy(
                bounds = Rect(
                    left = newCenterX - safeW * 0.5f,
                    top = newCenterY - safeH * 0.5f,
                    right = newCenterX + safeW * 0.5f,
                    bottom = newCenterY + safeH * 0.5f
                )
            )
        )
    }

    fun rotateSelection(state: DrawingUiState, newRotationDegrees: Float): DrawingUiState? {
        val sel = state.lassoSelection ?: return null
        val deltaDeg = newRotationDegrees - sel.rotationDegrees
        if (abs(deltaDeg) < 0.01f) return null
        val rad = Math.toRadians(deltaDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val cx = sel.bounds.center.x
        val cy = sel.bounds.center.y

        return state.copy(
            strokes = state.strokes.map { s ->
                if (s.id in sel.strokeIds) {
                    s.copy(
                        points = s.points.map { p ->
                            val dx = p.x - cx
                            val dy = p.y - cy
                            p.copy(
                                x = cx + dx * cosA - dy * sinA,
                                y = cy + dx * sinA + dy * cosA
                            )
                        }
                    )
                } else s
            },
            textBlocks = state.textBlocks.map { b ->
                if (b.id in sel.textBlockIds) {
                    val dx = b.x - cx
                    val dy = b.y - cy
                    b.copy(
                        x = cx + dx * cosA - dy * sinA,
                        y = cy + dx * sinA + dy * cosA,
                        rotationDegrees = b.rotationDegrees + deltaDeg
                    )
                } else b
            },
            images = state.images.map { img ->
                if (img.id in sel.imageIds) {
                    val dx = img.centerX - cx
                    val dy = img.centerY - cy
                    img.copy(
                        centerX = cx + dx * cosA - dy * sinA,
                        centerY = cy + dx * sinA + dy * cosA,
                        rotationDegrees = img.rotationDegrees + deltaDeg
                    )
                } else img
            },
            shapes = state.shapes.map { sh ->
                if (sh.id in sel.shapeIds) {
                    val d1x = sh.startX - cx
                    val d1y = sh.startY - cy
                    val d2x = sh.endX - cx
                    val d2y = sh.endY - cy
                    sh.copy(
                        startX = cx + d1x * cosA - d1y * sinA,
                        startY = cy + d1x * sinA + d1y * cosA,
                        endX = cx + d2x * cosA - d2y * sinA,
                        endY = cy + d2x * sinA + d2y * cosA
                    )
                } else sh
            },
            stickers = state.stickers.map { st ->
                if (st.id in sel.stickerIds) {
                    val dx = st.centerX - cx
                    val dy = st.centerY - cy
                    st.copy(
                        centerX = cx + dx * cosA - dy * sinA,
                        centerY = cy + dx * sinA + dy * cosA,
                        rotationDegrees = st.rotationDegrees + deltaDeg
                    )
                } else st
            },
            tapes = state.tapes.map { tp ->
                if (tp.id in sel.tapeIds) {
                    val d1x = tp.startX - cx
                    val d1y = tp.startY - cy
                    val d2x = tp.endX - cx
                    val d2y = tp.endY - cy
                    tp.copy(
                        startX = cx + d1x * cosA - d1y * sinA,
                        startY = cy + d1x * sinA + d1y * cosA,
                        endX = cx + d2x * cosA - d2y * sinA,
                        endY = cy + d2x * sinA + d2y * cosA
                    )
                } else tp
            },
            lassoSelection = sel.copy(rotationDegrees = newRotationDegrees)
        )
    }

    fun deleteSelection(state: DrawingUiState): DrawingUiState? {
        val sel = state.lassoSelection ?: return null
        return state.copy(
            strokes = state.strokes.filterNot { it.id in sel.strokeIds },
            textBlocks = state.textBlocks.filterNot { it.id in sel.textBlockIds },
            images = state.images.filterNot { it.id in sel.imageIds },
            shapes = state.shapes.filterNot { it.id in sel.shapeIds },
            stickers = state.stickers.filterNot { it.id in sel.stickerIds },
            tapes = state.tapes.filterNot { it.id in sel.tapeIds },
            selectedTextBlockId = state.selectedTextBlockId?.takeUnless { it in sel.textBlockIds },
            selectedImageId = state.selectedImageId?.takeUnless { it in sel.imageIds },
            selectedShapeId = state.selectedShapeId?.takeUnless { it in sel.shapeIds },
            selectedStickerId = state.selectedStickerId?.takeUnless { it in sel.stickerIds },
            lassoSelection = null
        )
    }

    fun recolorSelection(state: DrawingUiState, color: Color): DrawingUiState? {
        val sel = state.lassoSelection ?: return null
        return state.copy(
            strokes = state.strokes.map { s -> if (s.id in sel.strokeIds) s.copy(color = color) else s },
            textBlocks = state.textBlocks.map { b -> if (b.id in sel.textBlockIds) b.copy(color = color) else b },
            shapes = state.shapes.map { sh -> if (sh.id in sel.shapeIds) sh.copy(color = color) else sh },
            tapes = state.tapes.map { tp -> if (tp.id in sel.tapeIds) tp.copy(color = color) else tp }
        )
    }

    fun adjustStrokeWidth(state: DrawingUiState, deltaPx: Float): DrawingUiState? {
        val sel = state.lassoSelection ?: return null
        if (sel.strokeIds.isEmpty()) return null
        return state.copy(
            strokes = state.strokes.map { s ->
                if (s.id in sel.strokeIds) {
                    s.copy(strokeWidth = (s.strokeWidth + deltaPx).coerceIn(2f, 56f))
                } else s
            }
        )
    }

    fun duplicateSelection(state: DrawingUiState, offset: Float = 38f): DrawingUiState? {
        val sel = state.lassoSelection ?: return null
        val newStrokeIds = linkedSetOf<String>()
        val newTextIds = linkedSetOf<String>()
        val newImageIds = linkedSetOf<String>()
        val newShapeIds = linkedSetOf<String>()
        val newStickerIds = linkedSetOf<String>()
        val newTapeIds = linkedSetOf<String>()

        val clonedStrokes = state.strokes.filter { it.id in sel.strokeIds }.map { s ->
            val nid = UUID.randomUUID().toString()
            newStrokeIds.add(nid)
            s.copy(
                id = nid,
                points = s.points.map { p -> p.copy(x = p.x + offset, y = p.y + offset) }
            )
        }
        val clonedTexts = state.textBlocks.filter { it.id in sel.textBlockIds }.map { b ->
            val nid = UUID.randomUUID().toString()
            newTextIds.add(nid)
            b.copy(id = nid, x = b.x + offset, y = b.y + offset)
        }
        val clonedImages = state.images.filter { it.id in sel.imageIds }.map { img ->
            val nid = UUID.randomUUID().toString()
            newImageIds.add(nid)
            img.copy(id = nid, centerX = img.centerX + offset, centerY = img.centerY + offset)
        }
        val clonedShapes = state.shapes.filter { it.id in sel.shapeIds }.map { sh ->
            val nid = UUID.randomUUID().toString()
            newShapeIds.add(nid)
            sh.copy(
                id = nid,
                startX = sh.startX + offset,
                startY = sh.startY + offset,
                endX = sh.endX + offset,
                endY = sh.endY + offset
            )
        }
        val clonedStickers = state.stickers.filter { it.id in sel.stickerIds }.map { st ->
            val nid = UUID.randomUUID().toString()
            newStickerIds.add(nid)
            st.copy(id = nid, centerX = st.centerX + offset, centerY = st.centerY + offset)
        }
        val clonedTapes = state.tapes.filter { it.id in sel.tapeIds }.map { tp ->
            val nid = UUID.randomUUID().toString()
            newTapeIds.add(nid)
            tp.copy(
                id = nid,
                startX = tp.startX + offset,
                startY = tp.startY + offset,
                endX = tp.endX + offset,
                endY = tp.endY + offset
            )
        }
        return state.copy(
            strokes = state.strokes + clonedStrokes,
            textBlocks = state.textBlocks + clonedTexts,
            images = state.images + clonedImages,
            shapes = state.shapes + clonedShapes,
            stickers = state.stickers + clonedStickers,
            tapes = state.tapes + clonedTapes,
            lassoSelection = sel.copy(
                strokeIds = newStrokeIds,
                textBlockIds = newTextIds,
                imageIds = newImageIds,
                shapeIds = newShapeIds,
                stickerIds = newStickerIds,
                tapeIds = newTapeIds,
                bounds = sel.bounds.translate(offset, offset)
            ),
            statusMessage = "Seçim çoğaltıldı."
        )
    }
}
