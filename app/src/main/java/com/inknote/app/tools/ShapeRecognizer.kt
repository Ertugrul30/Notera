package com.inknote.app.tools

import com.inknote.app.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Akıllı Şekil Düzeltme (Draw & Hold — 500ms basılı tutma) motoru.
 *
 * Ham [StrokePoint] listesini analiz ederek düzgün vektörel:
 * - Doğru çizgi (Line)
 * - Ok (Arrow)
 * - Daire / Elips (Circle / Ellipse)
 * - Üçgen (Triangle)
 * - Dikdörtgen (Rectangle)
 * şekillerinden birine dönüştürür; eşleşme yoksa `null` döndürür.
 */
object ShapeRecognizer {

    fun recognizeAndSnap(points: List<StrokePoint>): List<StrokePoint>? {
        if (points.size < 6) return null

        val first = points.first()
        val last = points.last()
        val totalLength = computePathLength(points)
        if (totalLength < 40f) return null

        val endToEndDist = hypot(last.x - first.x, last.y - first.y)
        val baseTime = first.timestamp
        val pressure = points.map { it.pressure }.average().toFloat().coerceIn(0.3f, 1.0f)

        // 1. Açık şekil kontrolü: Doğru çizgi veya Ok
        if (endToEndDist / totalLength >= 0.88f) {
            return buildLine(first.x, first.y, last.x, last.y, baseTime, pressure)
        }

        // Ok kontrolü: Çizginin büyük kısmı doğrusal ama son %25'inde geri dönen ok ucu var
        val arrowResult = tryRecognizeArrow(points, totalLength, baseTime, pressure)
        if (arrowResult != null) return arrowResult

        // 2. Kapalı şekil kontrolü (başlangıç ve bitiş birbirine yeterince yakın)
        val bounds = computeBounds(points)
        val diagonal = hypot(bounds.width, bounds.height).coerceAtLeast(1f)
        val isClosed = endToEndDist <= diagonal * 0.38f
        if (!isClosed) {
            // Kapalı değil ama yeterince düzse çizgiye tamamla
            if (endToEndDist / totalLength >= 0.78f) {
                return buildLine(first.x, first.y, last.x, last.y, baseTime, pressure)
            }
            return null
        }

        // 3. Daire / Elips testi (elips denklemine göre normalize yarıçap sapması)
        val cx = bounds.centerX
        val cy = bounds.centerY
        val rx = (bounds.width * 0.5f).coerceAtLeast(1f)
        val ry = (bounds.height * 0.5f).coerceAtLeast(1f)

        var radialErrorSum = 0f
        for (p in points) {
            val nx = (p.x - cx) / rx
            val ny = (p.y - cy) / ry
            val r = sqrt(nx * nx + ny * ny)
            radialErrorSum += abs(r - 1f)
        }
        val avgRadialError = radialErrorSum / points.size

        // Köşe analizi için Ramer-Douglas-Peucker sadeleştirmesi
        val simplified = simplifyClosedPolygon(points, epsilon = diagonal * 0.065f)
        val vertexCount = simplified.size

        if (avgRadialError < 0.145f && vertexCount >= 5) {
            // Daireye çok yakınsa tam daire, değilse düzgün elips yap
            val ratio = rx / ry
            val finalRx = if (ratio in 0.82f..1.22f) (rx + ry) * 0.5f else rx
            val finalRy = if (ratio in 0.82f..1.22f) finalRx else ry
            return buildEllipse(cx, cy, finalRx, finalRy, baseTime, pressure)
        }

        // 4. Üçgen (3 köşe)
        if (vertexCount == 3) {
            return buildPolygon(simplified, baseTime, pressure)
        }

        // 5. Dikdörtgen (4 köşe veya sınırlayıcı kutuya yakın 4-5 köşe)
        if (vertexCount == 4) {
            return buildPolygon(
                listOf(
                    bounds.minX to bounds.minY,
                    bounds.maxX to bounds.minY,
                    bounds.maxX to bounds.maxY,
                    bounds.minX to bounds.maxY
                ),
                baseTime,
                pressure
            )
        }

        // Yedek kapalı şekil: Daire/elips daha yakınsa elips, değilse dikdörtgen
        return if (avgRadialError < 0.22f) {
            buildEllipse(cx, cy, rx, ry, baseTime, pressure)
        } else {
            buildPolygon(
                listOf(
                    bounds.minX to bounds.minY,
                    bounds.maxX to bounds.minY,
                    bounds.maxX to bounds.maxY,
                    bounds.minX to bounds.maxY
                ),
                baseTime,
                pressure
            )
        }
    }

    private fun tryRecognizeArrow(
        points: List<StrokePoint>,
        totalLength: Float,
        baseTime: Long,
        pressure: Float
    ): List<StrokePoint>? {
        val first = points.first()
        var furthestIdx = 0
        var maxDist = 0f
        for (i in points.indices) {
            val d = hypot(points[i].x - first.x, points[i].y - first.y)
            if (d > maxDist) {
                maxDist = d
                furthestIdx = i
            }
        }
        // En uzak nokta (okun sivri ucu) çizimin %55-%92'si arasındaysa ve gövde düzse ok olarak tanı
        val tipFraction = furthestIdx.toFloat() / points.lastIndex.toFloat()
        if (tipFraction !in 0.52f..0.92f) return null

        val shaftPoints = points.subList(0, furthestIdx + 1)
        val shaftLen = computePathLength(shaftPoints)
        val tip = points[furthestIdx]
        val tailLen = totalLength - shaftLen

        if (maxDist / shaftLen.coerceAtLeast(1f) >= 0.88f && tailLen in (maxDist * 0.12f)..(maxDist * 0.65f)) {
            return buildArrow(first.x, first.y, tip.x, tip.y, baseTime, pressure)
        }
        return null
    }

    private fun buildLine(
        x1: Float, y1: Float, x2: Float, y2: Float,
        baseTime: Long, pressure: Float
    ): List<StrokePoint> {
        val steps = 24
        return (0..steps).map { i ->
            val t = i.toFloat() / steps
            StrokePoint(
                x = x1 + (x2 - x1) * t,
                y = y1 + (y2 - y1) * t,
                timestamp = baseTime + i * 8L,
                pressure = pressure
            )
        }
    }

    private fun buildArrow(
        x1: Float, y1: Float, x2: Float, y2: Float,
        baseTime: Long, pressure: Float
    ): List<StrokePoint> {
        val result = mutableListOf<StrokePoint>()
        result.addAll(buildLine(x1, y1, x2, y2, baseTime, pressure))

        val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
        val shaftLen = hypot(x2 - x1, y2 - y1)
        val headLen = (shaftLen * 0.22f).coerceIn(22f, 64f)
        val wingAngle = Math.toRadians(30.0)

        val leftX = x2 - (headLen * cos(angle - wingAngle)).toFloat()
        val leftY = y2 - (headLen * sin(angle - wingAngle)).toFloat()
        val rightX = x2 - (headLen * cos(angle + wingAngle)).toFloat()
        val rightY = y2 - (headLen * sin(angle + wingAngle)).toFloat()

        var t = baseTime + result.size * 8L
        result.add(StrokePoint(leftX, leftY, t, pressure))
        t += 8L
        result.add(StrokePoint(x2, y2, t, pressure))
        t += 8L
        result.add(StrokePoint(rightX, rightY, t, pressure))
        return result
    }

    private fun buildEllipse(
        cx: Float, cy: Float, rx: Float, ry: Float,
        baseTime: Long, pressure: Float
    ): List<StrokePoint> {
        val segments = 64
        return (0..segments).map { i ->
            val angle = (2.0 * PI * i) / segments
            StrokePoint(
                x = cx + (rx * cos(angle)).toFloat(),
                y = cy + (ry * sin(angle)).toFloat(),
                timestamp = baseTime + i * 6L,
                pressure = pressure
            )
        }
    }

    private fun buildPolygon(
        vertices: List<Pair<Float, Float>>,
        baseTime: Long,
        pressure: Float
    ): List<StrokePoint> {
        val result = mutableListOf<StrokePoint>()
        val stepsPerEdge = 12
        var time = baseTime
        for (i in vertices.indices) {
            val (x1, y1) = vertices[i]
            val (x2, y2) = vertices[(i + 1) % vertices.size]
            for (s in 0 until stepsPerEdge) {
                val t = s.toFloat() / stepsPerEdge
                result.add(
                    StrokePoint(
                        x = x1 + (x2 - x1) * t,
                        y = y1 + (y2 - y1) * t,
                        timestamp = time,
                        pressure = pressure
                    )
                )
                time += 6L
            }
        }
        val (fx, fy) = vertices.first()
        result.add(StrokePoint(fx, fy, time, pressure))
        return result
    }

    private fun simplifyClosedPolygon(
        points: List<StrokePoint>,
        epsilon: Float
    ): List<Pair<Float, Float>> {
        val simplified = rdp(points, epsilon)
        val rawVertices = simplified.map { it.x to it.y }.toMutableList()
        if (rawVertices.size > 2) {
            val (fx, fy) = rawVertices.first()
            val (lx, ly) = rawVertices.last()
            if (hypot(lx - fx, ly - fy) < epsilon * 1.4f) {
                rawVertices.removeAt(rawVertices.lastIndex)
            }
        }
        return rawVertices
    }

    private fun rdp(points: List<StrokePoint>, epsilon: Float): List<StrokePoint> {
        if (points.size <= 2) return points
        var maxDist = 0f
        var index = 0
        val start = points.first()
        val end = points.last()

        for (i in 1 until points.lastIndex) {
            val d = perpendicularDistance(points[i], start, end)
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }

        return if (maxDist > epsilon) {
            val left = rdp(points.subList(0, index + 1), epsilon)
            val right = rdp(points.subList(index, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(start, end)
        }
    }

    private fun perpendicularDistance(p: StrokePoint, a: StrokePoint, b: StrokePoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy)
        if (len < 0.001f) return hypot(p.x - a.x, p.y - a.y)
        return abs(dy * p.x - dx * p.y + b.x * a.y - b.y * a.x) / len
    }

    private fun computePathLength(points: List<StrokePoint>): Float {
        var len = 0f
        for (i in 1 until points.size) {
            len += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return len
    }

    private data class ShapeBounds(
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float
    ) {
        val width: Float get() = maxX - minX
        val height: Float get() = maxY - minY
        val centerX: Float get() = (minX + maxX) * 0.5f
        val centerY: Float get() = (minY + maxY) * 0.5f
    }

    private fun computeBounds(points: List<StrokePoint>): ShapeBounds {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        return ShapeBounds(minX, minY, maxX, maxY)
    }
}
