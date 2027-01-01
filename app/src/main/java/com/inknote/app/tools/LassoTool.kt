package com.inknote.app.tools

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.LassoFilter
import com.inknote.app.model.LassoSettings
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PenType

/**
 * Evrensel Kement (Lasso) aracıyla seçilen çizim vuruşları, metin blokları, görseller,
 * şekiller, çıkartmalar ve çalışma bantlarının kimliklerini ve ortak sınırlayıcı çerçevesini tutar.
 */
@Immutable
data class LassoSelection(
    val strokeIds: Set<String> = emptySet(),
    val textBlockIds: Set<String> = emptySet(),
    val imageIds: Set<String> = emptySet(),
    val shapeIds: Set<String> = emptySet(),
    val stickerIds: Set<String> = emptySet(),
    val tapeIds: Set<String> = emptySet(),
    val bounds: Rect = Rect.Zero,
    val rotationDegrees: Float = 0f
) {
    val isEmpty: Boolean
        get() = strokeIds.isEmpty() && textBlockIds.isEmpty() && imageIds.isEmpty() &&
            shapeIds.isEmpty() && stickerIds.isEmpty() && tapeIds.isEmpty()

    val totalCount: Int
        get() = strokeIds.size + textBlockIds.size + imageIds.size + shapeIds.size +
            stickerIds.size + tapeIds.size
}

/**
 * Notera v1.1.0 Yenilenen Evrensel Kement (Lasso) Seçim Motoru:
 * - Hem nokta-içinde (Point-in-Polygon) hem de **kenar kesişimi (Segment-Polygon Intersection)**
 *   ve **dikdörtgen çakışması** kullanarak uzun çizgileri, metinleri, şekilleri, fotoğrafları
 *   ve çıkartmaları eksiksiz yakalar.
 */
object LassoTool {

    fun selectItemsInPolygon(
        polygon: List<Offset>,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        images: List<NoteImage>,
        shapes: List<NoteShape> = emptyList(),
        stickers: List<NoteSticker> = emptyList(),
        tapes: List<NoteTape> = emptyList(),
        layers: List<CanvasLayer>,
        settings: LassoSettings = LassoSettings(),
        filter: LassoFilter? = null
    ): LassoSelection? {
        if (polygon.size < 3) return null

        val effectiveFilter = filter ?: settings.toLassoFilter()
        val polyBounds = computePolygonBounds(polygon)
        val editableLayerIds = layers
            .filter { it.isVisible && !it.isLocked }
            .mapTo(HashSet()) { it.id }

        val selectedStrokeIds = mutableSetOf<String>()
        val selectedTextIds = mutableSetOf<String>()
        val selectedImageIds = mutableSetOf<String>()
        val selectedShapeIds = mutableSetOf<String>()
        val selectedStickerIds = mutableSetOf<String>()
        val selectedTapeIds = mutableSetOf<String>()

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        fun expandBounds(left: Float, top: Float, right: Float, bottom: Float) {
            if (left < minX) minX = left
            if (top < minY) minY = top
            if (right > maxX) maxX = right
            if (bottom > maxY) maxY = bottom
        }

        if (effectiveFilter.includeHandwriting || effectiveFilter.includeHighlighter) {
            for (stroke in strokes) {
                if (stroke.layerId !in editableLayerIds || stroke.points.isEmpty()) continue
                val isHighlighter = stroke.penType == PenType.HIGHLIGHTER
                if (isHighlighter && !effectiveFilter.includeHighlighter) continue
                if (!isHighlighter && !effectiveFilter.includeHandwriting) continue
                val b = stroke.bounds
                if (!rectsOverlap(b, polyBounds)) continue
                val hit = isPointInPolygon(b.center.x, b.center.y, polygon) ||
                    stroke.points.any { p -> isPointInPolygon(p.x, p.y, polygon) } ||
                    doesStrokeCrossPolygon(stroke, polygon)
                if (hit) {
                    selectedStrokeIds.add(stroke.id)
                    expandBounds(b.left, b.top, b.right, b.bottom)
                }
            }
        }

        if (effectiveFilter.includeText) {
            for (block in textBlocks) {
                if (block.layerId !in editableLayerIds) continue
                val estW = if (block.boxWidth > 0f) block.boxWidth else (block.text.length * block.fontSize * 0.65f).coerceIn(64f, 520f)
                val estH = ((block.text.count { it == '\n' } + 1) * block.fontSize * 1.6f).coerceAtLeast(48f)
                val rect = Rect(block.x, block.y, block.x + estW, block.y + estH)
                if (doesRectIntersectPolygon(rect, polygon, polyBounds)) {
                    selectedTextIds.add(block.id)
                    expandBounds(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }

        if (effectiveFilter.includeImages) {
            for (img in images) {
                if (img.layerId !in editableLayerIds || img.isLocked) continue
                val rect = Rect(img.left, img.top, img.right, img.bottom)
                if (doesRectIntersectPolygon(rect, polygon, polyBounds)) {
                    selectedImageIds.add(img.id)
                    expandBounds(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }

        if (effectiveFilter.includeShapes) {
            for (shape in shapes) {
                if (shape.layerId !in editableLayerIds) continue
                val rect = Rect(
                    minOf(shape.startX, shape.endX),
                    minOf(shape.startY, shape.endY),
                    maxOf(shape.startX, shape.endX),
                    maxOf(shape.startY, shape.endY)
                )
                val hit = doesRectIntersectPolygon(rect, polygon, polyBounds) ||
                    doesSegmentCrossPolygon(Offset(shape.startX, shape.startY), Offset(shape.endX, shape.endY), polygon)
                if (hit) {
                    selectedShapeIds.add(shape.id)
                    expandBounds(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }

        if (effectiveFilter.includeStickers) {
            for (sticker in stickers) {
                if (sticker.layerId !in editableLayerIds) continue
                val hw = sticker.width * 0.5f
                val hh = sticker.height * 0.5f
                val rect = Rect(sticker.centerX - hw, sticker.centerY - hh, sticker.centerX + hw, sticker.centerY + hh)
                if (doesRectIntersectPolygon(rect, polygon, polyBounds)) {
                    selectedStickerIds.add(sticker.id)
                    expandBounds(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }

        if (effectiveFilter.includeTapes) {
            for (tape in tapes) {
                if (tape.layerId !in editableLayerIds) continue
                val halfT = tape.thicknessPx * 0.5f
                val rect = Rect(
                    minOf(tape.startX, tape.endX) - halfT,
                    minOf(tape.startY, tape.endY) - halfT,
                    maxOf(tape.startX, tape.endX) + halfT,
                    maxOf(tape.startY, tape.endY) + halfT
                )
                val hit = doesRectIntersectPolygon(rect, polygon, polyBounds) ||
                    doesSegmentCrossPolygon(Offset(tape.startX, tape.startY), Offset(tape.endX, tape.endY), polygon)
                if (hit) {
                    selectedTapeIds.add(tape.id)
                    expandBounds(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }

        if (selectedStrokeIds.isEmpty() && selectedTextIds.isEmpty() &&
            selectedImageIds.isEmpty() && selectedShapeIds.isEmpty() &&
            selectedStickerIds.isEmpty() && selectedTapeIds.isEmpty()
        ) {
            return null
        }

        val pad = 16f
        return LassoSelection(
            strokeIds = selectedStrokeIds,
            textBlockIds = selectedTextIds,
            imageIds = selectedImageIds,
            shapeIds = selectedShapeIds,
            stickerIds = selectedStickerIds,
            tapeIds = selectedTapeIds,
            bounds = Rect(minX - pad, minY - pad, maxX + pad, maxY + pad)
        )
    }

    /**
     * Kement Silgisi (EraserMode.LASSO) için poligon içindeki veya poligonla kesişen
     * düzenlenebilir katman vuruşlarının kimliklerini döndürür.
     */
    fun findStrokeIdsInPolygon(
        polygon: List<Offset>,
        strokes: List<DrawingStroke>,
        layers: List<CanvasLayer>,
        highlighterOnly: Boolean = false
    ): Set<String> {
        if (polygon.size < 3 || strokes.isEmpty()) return emptySet()
        val polyBounds = computePolygonBounds(polygon)
        val editableLayerIds = layers
            .filter { it.isVisible && !it.isLocked }
            .mapTo(HashSet()) { it.id }
        val result = HashSet<String>()
        for (stroke in strokes) {
            if (stroke.layerId !in editableLayerIds || stroke.points.isEmpty()) continue
            if (highlighterOnly && stroke.penType != PenType.HIGHLIGHTER) continue
            val b = stroke.bounds
            if (!rectsOverlap(b, polyBounds)) continue
            val hit = isPointInPolygon(b.center.x, b.center.y, polygon) ||
                stroke.points.any { p -> isPointInPolygon(p.x, p.y, polygon) } ||
                doesStrokeCrossPolygon(stroke, polygon)
            if (hit) {
                result.add(stroke.id)
            }
        }
        return result
    }

    private fun computePolygonBounds(polygon: List<Offset>): Rect {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in polygon) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        return Rect(minX, minY, maxX, maxY)
    }

    private fun rectsOverlap(a: Rect, b: Rect): Boolean {
        return a.left <= b.right && a.right >= b.left && a.top <= b.bottom && a.bottom >= b.top
    }

    private fun doesRectIntersectPolygon(rect: Rect, polygon: List<Offset>, polyBounds: Rect): Boolean {
        if (!rectsOverlap(rect, polyBounds)) return false
        val cx = rect.center.x
        val cy = rect.center.y
        if (isPointInPolygon(cx, cy, polygon) ||
            isPointInPolygon(rect.left, rect.top, polygon) ||
            isPointInPolygon(rect.right, rect.top, polygon) ||
            isPointInPolygon(rect.left, rect.bottom, polygon) ||
            isPointInPolygon(rect.right, rect.bottom, polygon)
        ) return true
        // Poligonun herhangi bir noktası nesne dikdörtgeninin içindeyse de seç
        if (polygon.any { p -> p.x in rect.left..rect.right && p.y in rect.top..rect.bottom }) return true
        // Dikdörtgen kenarları poligon kenarlarını kesiyorsa seç
        val tl = Offset(rect.left, rect.top)
        val tr = Offset(rect.right, rect.top)
        val br = Offset(rect.right, rect.bottom)
        val bl = Offset(rect.left, rect.bottom)
        return doesSegmentCrossPolygon(tl, tr, polygon) ||
            doesSegmentCrossPolygon(tr, br, polygon) ||
            doesSegmentCrossPolygon(br, bl, polygon) ||
            doesSegmentCrossPolygon(bl, tl, polygon)
    }

    private fun doesStrokeCrossPolygon(stroke: DrawingStroke, polygon: List<Offset>): Boolean {
        val pts = stroke.points
        if (pts.size < 2) return false
        for (i in 1 until pts.size) {
            val a = Offset(pts[i - 1].x, pts[i - 1].y)
            val b = Offset(pts[i].x, pts[i].y)
            if (doesSegmentCrossPolygon(a, b, polygon)) return true
        }
        return false
    }

    private fun doesSegmentCrossPolygon(a: Offset, b: Offset, polygon: List<Offset>): Boolean {
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            if (segmentsIntersect(a, b, polygon[j], polygon[i])) return true
            j = i
        }
        return false
    }

    private fun segmentsIntersect(p1: Offset, p2: Offset, q1: Offset, q2: Offset): Boolean {
        fun ccw(a: Offset, b: Offset, c: Offset): Float =
            (c.y - a.y) * (b.x - a.x) - (b.y - a.y) * (c.x - a.x)
        val d1 = ccw(p1, p2, q1)
        val d2 = ccw(p1, p2, q2)
        val d3 = ccw(q1, q2, p1)
        val d4 = ccw(q1, q2, p2)
        return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
            ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
    }

    fun isPointInPolygon(x: Float, y: Float, polygon: List<Offset>): Boolean {
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val xi = polygon[i].x
            val yi = polygon[i].y
            val xj = polygon[j].x
            val yj = polygon[j].y
            val intersect = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0f } ?: 0.0001f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }
}
