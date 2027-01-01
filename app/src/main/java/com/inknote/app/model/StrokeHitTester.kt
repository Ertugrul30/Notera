package com.inknote.app.model

import androidx.compose.ui.geometry.Rect
import kotlin.math.max
import kotlin.math.min

/**
 * Vuruş Silgisi (Stroke Eraser) için geometrik çarpışma testi (hit-testing) yardımcısı.
 *
 * Silgi parmağının/kaleminin önceki konumu ile yeni konumu arasındaki doğru parçasının
 * mevcut [DrawingStroke] nesnelerinden herhangi biriyle kesişip kesişmediğini hesaplar.
 */
object StrokeHitTester {

    /** Silginin kolay yakalama yapabilmesi için minimum çarpışma yarıçapı (piksel). */
    private const val MIN_ERASER_RADIUS_PX = 24f

    /**
     * [fromX],[fromY] ile [toX],[toY] arasındaki silgi hareketinin [stroke] ile
     * temas edip etmediğini döndürür.
     */
    fun intersects(
        stroke: DrawingStroke,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        eraserRadius: Float = MIN_ERASER_RADIUS_PX
    ): Boolean {
        val points = stroke.points
        if (points.isEmpty()) return false

        val hitRadius = max(eraserRadius, stroke.strokeWidth * 0.6f + 12f)

        // 1. Aşama: Hızlı kapsayıcı dikdörtgen (Bounding Box) elemesi
        val eraserRect = Rect(
            left = min(fromX, toX) - hitRadius,
            top = min(fromY, toY) - hitRadius,
            right = max(fromX, toX) + hitRadius,
            bottom = max(fromY, toY) + hitRadius
        )
        if (!stroke.bounds.overlaps(eraserRect)) {
            return false
        }

        val hitRadiusSquared = hitRadius * hitRadius

        // Tek noktalı vuruş (nokta / i, ö, ü noktaları gibi)
        if (points.size == 1) {
            val p = points[0]
            return distancePointToSegmentSquared(p.x, p.y, fromX, fromY, toX, toY) <= hitRadiusSquared
        }

        // 2. Aşama: Vuruşun her segmenti ile silgi segmenti arasındaki mesafe kontrolü
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            if (distanceSegmentToSegmentSquared(a.x, a.y, b.x, b.y, fromX, fromY, toX, toY) <= hitRadiusSquared) {
                return true
            }
        }
        return false
    }

    /**
     * Bir noktanın (px, py) bir doğru parçasına (x1, y1)-(x2, y2) olan en kısa mesafesinin karesi.
     */
    private fun distancePointToSegmentSquared(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lengthSq = dx * dx + dy * dy
        if (lengthSq == 0f) {
            val ex = px - x1
            val ey = py - y1
            return ex * ex + ey * ey
        }
        val t = (((px - x1) * dx + (py - y1) * dy) / lengthSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        val ex = px - projX
        val ey = py - projY
        return ex * ex + ey * ey
    }

    /**
     * İki doğru parçası arasındaki en kısa mesafenin karesi (kesişim dahil).
     */
    private fun distanceSegmentToSegmentSquared(
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, dx: Float, dy: Float
    ): Float {
        if (segmentsIntersect(ax, ay, bx, by, cx, cy, dx, dy)) return 0f
        val d1 = distancePointToSegmentSquared(ax, ay, cx, cy, dx, dy)
        val d2 = distancePointToSegmentSquared(bx, by, cx, cy, dx, dy)
        val d3 = distancePointToSegmentSquared(cx, cy, ax, ay, bx, by)
        val d4 = distancePointToSegmentSquared(dx, dy, ax, ay, bx, by)
        return min(min(d1, d2), min(d3, d4))
    }

    private fun segmentsIntersect(
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, dx: Float, dy: Float
    ): Boolean {
        val o1 = orientation(ax, ay, bx, by, cx, cy)
        val o2 = orientation(ax, ay, bx, by, dx, dy)
        val o3 = orientation(cx, cy, dx, dy, ax, ay)
        val o4 = orientation(cx, cy, dx, dy, bx, by)
        return (o1 != o2) && (o3 != o4)
    }

    private fun orientation(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float): Int {
        val cross = (by - ay) * (cx - bx) - (bx - ax) * (cy - by)
        return when {
            cross > 0f -> 1
            cross < 0f -> -1
            else -> 0
        }
    }
}
