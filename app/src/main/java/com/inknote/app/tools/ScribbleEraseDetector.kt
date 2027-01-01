package com.inknote.app.tools

import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.StrokeHitTester
import com.inknote.app.model.StrokePoint
import kotlin.math.hypot

/**
 * GoodNotes & Freenotes AI tarzı **Karalama ile Silme (Scribble-to-Erase)** algılayıcısı.
 *
 * Yanlış pozitifleri (normal el yazısı, zikzak grafik çizimi, uzun gölgelendirme) önlemek için:
 * 1. En az 3 keskin yön değişimi (> 105° geri dönüş) arar.
 * 2. Toplam çizgi uzunluğunun kapsayıcı kutu köşegenine oranı >= 2.35 olmalıdır.
 * 3. Hızlı silme hareketi (<= 2200 ms) olmalıdır.
 * 4. **Kritik kural:** En az 1 mevcut çizgi ile kesişmiyorsa asla silme sayılmaz;
 *    boş kağıda yapılan zikzak çizimler normal mürekkep olarak korunur.
 */
object ScribbleEraseDetector {

    fun isScribbleGesture(points: List<StrokePoint>): Boolean {
        if (points.size < 10) return false

        val durationMs = (points.last().timestamp - points.first().timestamp).coerceAtLeast(0L)
        if (durationMs > 2400L) return false

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var totalLength = 0f

        for (i in points.indices) {
            val p = points[i]
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
            if (i > 0) {
                val prev = points[i - 1]
                totalLength += hypot(p.x - prev.x, p.y - prev.y)
            }
        }

        val width = maxX - minX
        val height = maxY - minY
        val diagonal = hypot(width, height)
        if (diagonal < 24f || totalLength < 90f) return false

        // Normal bir kelime yazarken uzunluk/köşegen oranı genelde 1.1..2.0 arasındadır;
        // ileri-geri karalamada >= 2.35 olur.
        if (totalLength / diagonal < 2.35f) return false

        // En az 9 px aralıklı yön vektörleri üzerinden keskin geri dönüşleri say
        var reversals = 0
        var prevDirX = 0f
        var prevDirY = 0f
        var hasPrevDir = false
        var anchor = points[0]

        for (i in 1 until points.size) {
            val cur = points[i]
            val dx = cur.x - anchor.x
            val dy = cur.y - anchor.y
            val dist = hypot(dx, dy)
            if (dist < 9f) continue

            val nx = dx / dist
            val ny = dy / dist
            if (hasPrevDir) {
                val dot = prevDirX * nx + prevDirY * ny
                // cos(105°) ≈ -0.258 -> keskin yön terslenmesi
                if (dot < -0.25f) {
                    reversals++
                }
            }
            prevDirX = nx
            prevDirY = ny
            hasPrevDir = true
            anchor = cur
        }

        return reversals >= 3
    }

    /**
     * Karalama hareketinin kapsayıcı alanı ve segmentleriyle gerçekten kesişen
     * düzenlenebilir katmandaki çizgilerin kimliklerini döndürür.
     */
    fun findIntersectingStrokeIds(
        scribblePoints: List<StrokePoint>,
        candidateStrokes: List<DrawingStroke>,
        editableLayerIds: Set<String>,
        padPx: Float = 14f
    ): Set<String> {
        if (scribblePoints.isEmpty() || candidateStrokes.isEmpty()) return emptySet()

        var sMinX = Float.POSITIVE_INFINITY
        var sMinY = Float.POSITIVE_INFINITY
        var sMaxX = Float.NEGATIVE_INFINITY
        var sMaxY = Float.NEGATIVE_INFINITY
        for (p in scribblePoints) {
            if (p.x < sMinX) sMinX = p.x
            if (p.y < sMinY) sMinY = p.y
            if (p.x > sMaxX) sMaxX = p.x
            if (p.y > sMaxY) sMaxY = p.y
        }
        sMinX -= padPx
        sMinY -= padPx
        sMaxX += padPx
        sMaxY += padPx

        // Performans için karalama noktalarını ~12px aralıklı örnekle
        val sampled = ArrayList<StrokePoint>(32)
        var lastKept = scribblePoints.first()
        sampled.add(lastKept)
        for (i in 1 until scribblePoints.size) {
            val p = scribblePoints[i]
            if (hypot(p.x - lastKept.x, p.y - lastKept.y) >= 12f || i == scribblePoints.lastIndex) {
                sampled.add(p)
                lastKept = p
            }
        }

        val hitIds = LinkedHashSet<String>()
        for (stroke in candidateStrokes) {
            if (stroke.layerId !in editableLayerIds) continue
            if (stroke.points.isEmpty()) continue

            // Hızlı AABB ön elemesi
            var bMinX = Float.POSITIVE_INFINITY
            var bMinY = Float.POSITIVE_INFINITY
            var bMaxX = Float.NEGATIVE_INFINITY
            var bMaxY = Float.NEGATIVE_INFINITY
            for (pt in stroke.points) {
                if (pt.x < bMinX) bMinX = pt.x
                if (pt.y < bMinY) bMinY = pt.y
                if (pt.x > bMaxX) bMaxX = pt.x
                if (pt.y > bMaxY) bMaxY = pt.y
            }
            if (bMaxX < sMinX || bMinX > sMaxX || bMaxY < sMinY || bMinY > sMaxY) continue

            // Gerçek segment kesişim kontrolü
            var hits = false
            val radius = (padPx + stroke.strokeWidth * 0.5f).coerceAtLeast(10f)
            for (i in 0 until sampled.size - 1) {
                val a = sampled[i]
                val b = sampled[i + 1]
                if (StrokeHitTester.intersects(stroke, a.x, a.y, b.x, b.y, radius)) {
                    hits = true
                    break
                }
            }
            if (hits) {
                hitIds.add(stroke.id)
            }
        }
        return hitIds
    }
}
