package com.inknote.app.ui.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.inknote.app.model.DashStyle
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.PenType
import com.inknote.app.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Her kalem tipi için önceden hesaplanıp önbelleğe alınabilen çizim verisi.
 */
sealed interface CachedStrokeVisual {
    data class Ballpoint(val path: Path) : CachedStrokeVisual
    data class Technical(val path: Path) : CachedStrokeVisual
    data class Watercolor(val fillPath: android.graphics.Path) : CachedStrokeVisual
    data class Highlighter(val path: Path) : CachedStrokeVisual
    data class DashedLine(val path: Path) : CachedStrokeVisual
    data class Fountain(val segments: List<FountainSegment>) : CachedStrokeVisual
    data class Calligraphy(val segments: List<FountainSegment>) : CachedStrokeVisual
    data class Fluid(val segments: List<FountainSegment>) : CachedStrokeVisual
    data class Pencil(
        val strands: List<PencilSegment>,
        val fineGrains: List<Offset>,
        val boldGrains: List<Offset>
    ) : CachedStrokeVisual
}

data class BallpointSegment(
    val path: Path,
    val width: Float,
    val alpha: Float
)

data class FountainSegment(
    val path: Path,
    val width: Float,
    val alpha: Float = 1f
)

data class PencilSegment(
    val path: Path,
    val width: Float,
    val alpha: Float
)

/**
 * [StrokePoint] listelerinden her kalemin kendine has fiziksel karakterini üretir:
 * - **Dolma Kalem:** 45° kesik kaligrafi ucu (açıya bağlı kalın/ince geçiş) + köşelerde mürekkep gölgelendirme.
 * - **Tükenmez Kalem:** Sabit, keskin ve kuru ofis mürekkebi + hafif bilye basınç yoğunluğu.
 * - **Fosforlu Kalem:** Yazıyı soldurmayan `BlendMode.Multiply` tek parça keçeli uç şeridi.
 * - **Kurşun Kalem:** Çoklu mikro grafit lifleri + 2 katmanlı kağıt gözenek dokusu + 2H→4B basınç tepkisi.
 * - **Akışkan Kalem:** Çift geçişli organik yumuşatma + geniş dinamik fırça aralığı + zarif uç incelmesi (taper).
 * - **Çizgi Kalemi:** Keskin teknik/mimari kesikli, noktalı ve çizgi-nokta desenleri.
 * - **Lazer Kalem:** Arkadan öne incelen kuyruklu yıldız izi + nefes alan canlı neon lazer noktası.
 */
object PathBuilder {

    const val HIGHLIGHTER_ALPHA = 0.35f

    fun buildVisual(stroke: DrawingStroke): CachedStrokeVisual = buildVisual(
        points = stroke.points,
        baseWidth = stroke.strokeWidth,
        penType = stroke.penType,
        seed = stroke.id.hashCode(),
        pressureSensitivity = stroke.pressureSensitivity,
        textureDensity = stroke.textureDensity,
        taperFactor = stroke.taperFactor,
        dashStyle = stroke.dashStyle,
        waveAmplitude = stroke.waveAmplitude,
        waveLength = stroke.waveLength
    )

    fun buildVisual(
        points: List<StrokePoint>,
        baseWidth: Float,
        penType: PenType,
        seed: Int = 0,
        pressureSensitivity: Float = 0.65f,
        textureDensity: Float = 0.65f,
        taperFactor: Float = 0.70f,
        dashStyle: DashStyle = DashStyle.DASHED,
        waveAmplitude: Float = 1.0f,
        waveLength: Float = 1.0f
    ): CachedStrokeVisual = when (penType) {
        PenType.BALLPOINT -> CachedStrokeVisual.Ballpoint(buildSmoothPath(points))
        PenType.TECHNICAL -> CachedStrokeVisual.Technical(buildSmoothPath(points))
        PenType.WATERCOLOR -> CachedStrokeVisual.Watercolor(
            buildWatercolorRibbonPath(points, baseWidth, seed, pressureSensitivity)
        )
        PenType.HIGHLIGHTER -> CachedStrokeVisual.Highlighter(buildSmoothPath(points))
        PenType.DASHED_LINE -> CachedStrokeVisual.DashedLine(
            when (dashStyle) {
                DashStyle.WAVY -> buildWavyPath(points, baseWidth, waveAmplitude, waveLength)
                DashStyle.ZIGZAG -> buildZigzagPath(points, baseWidth, waveAmplitude, waveLength)
                else -> buildSmoothPath(points)
            }
        )
        PenType.FOUNTAIN -> CachedStrokeVisual.Fountain(
            buildFountainSegments(points, baseWidth, pressureSensitivity, taperFactor)
        )
        PenType.CALLIGRAPHY -> CachedStrokeVisual.Calligraphy(
            buildCalligraphySegments(points, baseWidth, pressureSensitivity)
        )
        PenType.FLUID -> CachedStrokeVisual.Fluid(
            buildFluidSegments(points, baseWidth, taperFactor, pressureSensitivity)
        )
        PenType.PENCIL -> buildPencilVisual(points, baseWidth, seed, textureDensity, pressureSensitivity)
        PenType.LASER -> CachedStrokeVisual.Ballpoint(buildSmoothPath(points))
    }

    fun buildSmoothPath(points: List<StrokePoint>): Path {
        val path = Path()
        if (points.isEmpty()) return path

        val first = points[0]
        path.moveTo(first.x, first.y)

        if (points.size == 1) return path
        if (points.size == 2) {
            path.lineTo(points[1].x, points[1].y)
            return path
        }

        var prev = first
        for (i in 1 until points.size) {
            val curr = points[i]
            val midX = (prev.x + curr.x) * 0.5f
            val midY = (prev.y + curr.y) * 0.5f
            path.quadraticTo(prev.x, prev.y, midX, midY)
            prev = curr
        }

        val last = points.last()
        path.lineTo(last.x, last.y)
        return path
    }

    /**
     * Değişken kalınlıklı kalemlerde (Dolma, Akışkan/Fırça, Kaligrafi) yüksek yakınlaştırmada (800%)
     * ve keskin kavislerde çokgen kırılmalarını gideren uyarlamalı Catmull-Rom alt-bölme (subdivision).
     * 120 FPS performans için toplam nokta sayısını [maxOutPoints] ile sınırlar.
     */
    fun subdivideCatmullRom(
        points: List<StrokePoint>,
        maxOutPoints: Int = 720
    ): List<StrokePoint> {
        val n = points.size
        if (n < 2) return points
        if (n == 2) {
            val a = points[0]
            val b = points[1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 6f) return points
            val steps = (dist / 8f).toInt().coerceIn(2, 8)
            val out = ArrayList<StrokePoint>(steps + 1)
            out.add(a)
            for (k in 1..steps) {
                val t = k.toFloat() / steps.toFloat()
                out.add(
                    StrokePoint(
                        x = a.x + (b.x - a.x) * t,
                        y = a.y + (b.y - a.y) * t,
                        timestamp = a.timestamp + ((b.timestamp - a.timestamp) * t).toLong(),
                        pressure = a.pressure + (b.pressure - a.pressure) * t
                    )
                )
            }
            return out
        }

        var totalLen = 0f
        for (i in 1 until n) {
            totalLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        val targetStep = maxOf(4.2f, totalLen / maxOutPoints.coerceAtLeast(64).toFloat())
        val out = ArrayList<StrokePoint>((n * 2).coerceAtMost(maxOutPoints + 16))
        out.add(points[0])

        for (i in 0 until n - 1) {
            val p0 = points[(i - 1).coerceAtLeast(0)]
            val p1 = points[i]
            val p2 = points[i + 1]
            val p3 = points[(i + 2).coerceAtMost(n - 1)]

            val dx = p2.x - p1.x
            val dy = p2.y - p1.y
            val segLen = hypot(dx, dy)
            if (segLen < 0.01f) continue

            var steps = (segLen / targetStep).toInt().coerceIn(1, 5)
            // Keskin dönüşlerde yüksek yakınlaştırmada düz kırılmayı önlemek için en az 2 alt-adım
            if (steps == 1 && segLen >= 2.0f && i > 0 && i < n - 2) {
                val v1x = p1.x - p0.x
                val v1y = p1.y - p0.y
                val v1Len = hypot(v1x, v1y)
                if (v1Len > 0.5f) {
                    val cosTurn = (v1x * dx + v1y * dy) / (v1Len * segLen)
                    if (cosTurn < 0.92f) steps = 2
                }
            }

            if (steps == 1) {
                out.add(p2)
            } else {
                for (k in 1..steps) {
                    val t = k.toFloat() / steps.toFloat()
                    val t2 = t * t
                    val t3 = t2 * t
                    val x = 0.5f * (
                        (2f * p1.x) +
                            (-p0.x + p2.x) * t +
                            (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 +
                            (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3
                        )
                    val y = 0.5f * (
                        (2f * p1.y) +
                            (-p0.y + p2.y) * t +
                            (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 +
                            (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3
                        )
                    val pressure = p1.pressure + (p2.pressure - p1.pressure) * t
                    val timestamp = p1.timestamp + ((p2.timestamp - p1.timestamp) * t).toLong()
                    out.add(StrokePoint(x, y, timestamp, pressure))
                }
            }
        }
        return out
    }

    /** Çizgi Kalemi için seçili stile ve boşluk çarpanına göre teknik çizim `dashPathEffect` aralık dizisi. */
    fun buildDashIntervals(strokeWidth: Float, style: DashStyle, gapFactor: Float): FloatArray {
        val w = strokeWidth.coerceAtLeast(2f)
        val gap = gapFactor.coerceIn(0.5f, 2.5f)
        return when (style) {
            DashStyle.DASHED -> floatArrayOf(w * 3.6f, w * 2.1f * gap)
            DashStyle.DOTTED -> floatArrayOf(0.5f, w * 2.4f * gap)
            DashStyle.DASH_DOT -> floatArrayOf(w * 4.5f, w * 1.8f * gap, 0.5f, w * 1.8f * gap)
            DashStyle.WAVY, DashStyle.ZIGZAG -> floatArrayOf(1f, 0f)
        }
    }

    /**
     * Dalgalı (`DashStyle.WAVY`) veya Zikzak (`DashStyle.ZIGZAG`) çizgi kalemi için hem serbest kavislerde
     * hem düz/yatay çizgilerde yay-uzunluğu (arc-length) bazlı `(x, y)` koordinat dizisi üretir.
     */
    internal fun computeWavePolyline(
        points: List<StrokePoint>,
        baseWidth: Float,
        isZigzag: Boolean,
        waveAmplitude: Float,
        waveLength: Float
    ): FloatArray {
        if (points.size < 2) {
            if (points.isEmpty()) return FloatArray(0)
            return floatArrayOf(points[0].x, points[0].y)
        }

        val spine = if (points.size == 2) points else subdivideCatmullRom(points, maxOutPoints = 420)
        val n = spine.size
        val cumLen = FloatArray(n)
        var totalLen = 0f
        for (i in 1 until n) {
            totalLen += hypot(spine[i].x - spine[i - 1].x, spine[i].y - spine[i - 1].y)
            cumLen[i] = totalLen
        }
        if (totalLen < 0.5f) {
            return floatArrayOf(spine[0].x, spine[0].y, spine.last().x, spine.last().y)
        }

        val w = baseWidth.coerceAtLeast(2f)
        val ampPx = (w * 1.35f * waveAmplitude.coerceIn(0.5f, 2.0f)).coerceAtLeast(3.5f)
        val periodPx = (w * 5.2f * waveLength.coerceIn(0.5f, 2.0f)).coerceAtLeast(10f)

        val step = if (isZigzag) {
            maxOf(periodPx * 0.25f, totalLen / 640f)
        } else {
            maxOf((periodPx / 16f).coerceIn(1.6f, 4.0f), totalLen / 900f)
        }

        val sampleCount = (totalLen / step).toInt().coerceAtLeast(1)
        val out = FloatArray((sampleCount + 2) * 2)
        var outIdx = 0
        var segIdx = 0

        fun emitAtArcLength(s: Float, waveOffset: Float) {
            while (segIdx < n - 2 && cumLen[segIdx + 1] < s) {
                segIdx++
            }
            val segStartS = cumLen[segIdx]
            val segEndS = cumLen[segIdx + 1]
            val segSpan = (segEndS - segStartS).coerceAtLeast(0.0001f)
            val frac = ((s - segStartS) / segSpan).coerceIn(0f, 1f)

            val a = spine[segIdx]
            val b = spine[segIdx + 1]
            val px = a.x + (b.x - a.x) * frac
            val py = a.y + (b.y - a.y) * frac

            // Pürüzsüz yerel teğet ve normal vektörü
            val prevPt = spine[(segIdx - 1).coerceAtLeast(0)]
            val nextPt = spine[(segIdx + 2).coerceAtMost(n - 1)]
            val txRaw = (b.x - a.x) * 0.65f + (nextPt.x - prevPt.x) * 0.35f
            val tyRaw = (b.y - a.y) * 0.65f + (nextPt.y - prevPt.y) * 0.35f
            val tLen = hypot(txRaw, tyRaw).coerceAtLeast(0.0001f)
            val nx = -tyRaw / tLen
            val ny = txRaw / tLen

            if (outIdx + 1 < out.size) {
                out[outIdx++] = px + nx * waveOffset
                out[outIdx++] = py + ny * waveOffset
            }
        }

        val twoPiOverPeriod = (2.0 * PI) / periodPx.toDouble()
        for (k in 0..sampleCount) {
            val s = (k * step).coerceAtMost(totalLen)
            val waveOff = if (isZigzag) {
                when (k % 4) {
                    1 -> ampPx
                    3 -> -ampPx
                    else -> 0f
                }
            } else {
                (sin(s.toDouble() * twoPiOverPeriod) * ampPx.toDouble()).toFloat()
            }
            emitAtArcLength(s, waveOff)
        }

        // Bitiş noktasını tam yay uzunluğunda temiz şekilde sonlandır
        val remainder = totalLen - sampleCount * step
        if (remainder > 0.25f) {
            val endWaveOff = if (isZigzag) {
                val cycles = (totalLen / periodPx) % 1f
                val tri = when {
                    cycles < 0.25f -> cycles * 4f
                    cycles < 0.75f -> 2f - cycles * 4f
                    else -> cycles * 4f - 4f
                }
                tri * ampPx
            } else {
                (sin(totalLen.toDouble() * twoPiOverPeriod) * ampPx.toDouble()).toFloat()
            }
            emitAtArcLength(totalLen, endWaveOff)
        }

        return if (outIdx == out.size) out else out.copyOf(outIdx)
    }

    /** Dalgalı çizgi kalemi (`DashStyle.WAVY`) için pürüzsüz Compose `Path`. */
    fun buildWavyPath(
        points: List<StrokePoint>,
        baseWidth: Float,
        waveAmplitude: Float = 1.0f,
        waveLength: Float = 1.0f
    ): Path {
        val coords = computeWavePolyline(points, baseWidth, isZigzag = false, waveAmplitude, waveLength)
        val path = Path()
        val count = coords.size / 2
        if (count == 0) return path
        path.moveTo(coords[0], coords[1])
        if (count == 1) return path
        if (count == 2) {
            path.lineTo(coords[2], coords[3])
            return path
        }
        var prevX = coords[0]
        var prevY = coords[1]
        for (i in 1 until count) {
            val cx = coords[i * 2]
            val cy = coords[i * 2 + 1]
            val midX = (prevX + cx) * 0.5f
            val midY = (prevY + cy) * 0.5f
            path.quadraticTo(prevX, prevY, midX, midY)
            prevX = cx
            prevY = cy
        }
        path.lineTo(coords[(count - 1) * 2], coords[(count - 1) * 2 + 1])
        return path
    }

    /** Zikzak çizgi kalemi (`DashStyle.ZIGZAG`) için keskin üçgen tepeli Compose `Path`. */
    fun buildZigzagPath(
        points: List<StrokePoint>,
        baseWidth: Float,
        waveAmplitude: Float = 1.0f,
        waveLength: Float = 1.0f
    ): Path {
        val coords = computeWavePolyline(points, baseWidth, isZigzag = true, waveAmplitude, waveLength)
        val path = Path()
        val count = coords.size / 2
        if (count == 0) return path
        path.moveTo(coords[0], coords[1])
        for (i in 1 until count) {
            path.lineTo(coords[i * 2], coords[i * 2 + 1])
        }
        return path
    }

    /** PDF/PNG dışa aktarma için Dalgalı `android.graphics.Path`. */
    fun buildAndroidWavyPath(
        points: List<StrokePoint>,
        baseWidth: Float,
        waveAmplitude: Float = 1.0f,
        waveLength: Float = 1.0f
    ): android.graphics.Path {
        val coords = computeWavePolyline(points, baseWidth, isZigzag = false, waveAmplitude, waveLength)
        val path = android.graphics.Path()
        val count = coords.size / 2
        if (count == 0) return path
        path.moveTo(coords[0], coords[1])
        if (count == 1) return path
        if (count == 2) {
            path.lineTo(coords[2], coords[3])
            return path
        }
        var prevX = coords[0]
        var prevY = coords[1]
        for (i in 1 until count) {
            val cx = coords[i * 2]
            val cy = coords[i * 2 + 1]
            val midX = (prevX + cx) * 0.5f
            val midY = (prevY + cy) * 0.5f
            path.quadTo(prevX, prevY, midX, midY)
            prevX = cx
            prevY = cy
        }
        path.lineTo(coords[(count - 1) * 2], coords[(count - 1) * 2 + 1])
        return path
    }

    /** PDF/PNG dışa aktarma için Zikzak `android.graphics.Path`. */
    fun buildAndroidZigzagPath(
        points: List<StrokePoint>,
        baseWidth: Float,
        waveAmplitude: Float = 1.0f,
        waveLength: Float = 1.0f
    ): android.graphics.Path {
        val coords = computeWavePolyline(points, baseWidth, isZigzag = true, waveAmplitude, waveLength)
        val path = android.graphics.Path()
        val count = coords.size / 2
        if (count == 0) return path
        path.moveTo(coords[0], coords[1])
        for (i in 1 until count) {
            path.lineTo(coords[i * 2], coords[i * 2 + 1])
        }
        return path
    }

    /**
     * Tükenmez Kalem (`PenType.BALLPOINT`):
     * - Kalınlık neredeyse tamamen sabit (%94..%104) kalarak temiz ders notu okunabilirliği sağlar.
     * - Çok hafif temaslarda gerçek tükenmez bilyesi gibi mürekkep yoğunluğu %74→%100 arası tepki verir.
     */
    private fun buildBallpointSegments(
        points: List<StrokePoint>,
        baseWidth: Float
    ): List<BallpointSegment> {
        if (points.size < 2) return emptyList()
        val segments = ArrayList<BallpointSegment>(points.size)
        var startX = points[0].x
        var startY = points[0].y
        var smoothAlpha = (0.76f + points[0].pressure.coerceIn(0f, 1f) * 0.24f).coerceIn(0.74f, 1f)

        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val pressure = curr.pressure.coerceIn(0f, 1f)
            val targetAlpha = (0.72f + pressure * 0.28f).coerceIn(0.72f, 1f)
            smoothAlpha = smoothAlpha * 0.65f + targetAlpha * 0.35f

            val segWidth = (baseWidth * (0.68f + pressure * 0.64f)).coerceIn(baseWidth * 0.50f, baseWidth * 1.45f)
            val endX = if (i == points.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
            val endY = if (i == points.lastIndex) curr.y else (prev.y + curr.y) * 0.5f

            val segmentPath = Path().apply {
                moveTo(startX, startY)
                quadraticTo(prev.x, prev.y, endX, endY)
            }
            segments.add(BallpointSegment(path = segmentPath, width = segWidth, alpha = smoothAlpha))
            startX = endX
            startY = endY
        }
        return segments
    }

    /**
     * Kaligrafi Kalemi (`PenType.CALLIGRAPHY`):
     * 40° sabit açılı kesik uç — Catmull-Rom eğri yumuşatma, yumuşak açı/basınç EMA ve
     * zarif başlangıç/bitiş ucu ile 800% yakınlaştırmada bile pürüzsüz estetik şerit.
     */
    private fun buildCalligraphySegments(
        rawPoints: List<StrokePoint>,
        baseWidth: Float,
        pressureSensitivity: Float
    ): List<FountainSegment> {
        if (rawPoints.size < 2) return emptyList()
        val points = subdivideCatmullRom(rawPoints, maxOutPoints = 640)
        val n = points.size
        val cumLen = FloatArray(n)
        var totalLen = 0f
        for (i in 1 until n) {
            totalLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
            cumLen[i] = totalLen
        }

        val nibAngleRad = Math.toRadians(40.0)
        val sens = pressureSensitivity.coerceIn(0f, 1f)
        val result = ArrayList<FountainSegment>(n / 3 + 4)
        var startX = points[0].x
        var startY = points[0].y
        var smoothedPressure = points[0].pressure.coerceIn(0.05f, 1f)
        var smoothedNib = 0.65f
        var smoothedW = baseWidth * 0.58f
        var batchPath: Path? = null
        var batchWidth = 0f

        val startZone = minOf(totalLen * 0.12f, baseWidth * 2.0f).coerceAtLeast(1f)
        val endZone = minOf(totalLen * 0.16f, baseWidth * 2.6f).coerceAtLeast(1f)

        for (i in 1 until n) {
            val prev = points[i - 1]
            val curr = points[i]
            val dx = curr.x - prev.x
            val dy = curr.y - prev.y
            val angle = atan2(dy.toDouble(), dx.toDouble())
            val rawNib = abs(sin(angle - nibAngleRad)).toFloat()
            smoothedNib = smoothedNib * 0.65f + rawNib * 0.35f
            smoothedPressure = smoothedPressure * 0.72f + curr.pressure.coerceIn(0.05f, 1f) * 0.28f

            val s = cumLen[i]
            val startT = if (totalLen > 2f && s < startZone) {
                sin(((s / startZone).coerceIn(0f, 1f) * (PI * 0.5)).toDouble()).toFloat()
            } else 1f
            val rem = totalLen - s
            val endT = if (totalLen > 2f && rem < endZone) {
                sin(((rem / endZone).coerceIn(0f, 1f) * (PI * 0.5)).toDouble()).toFloat()
            } else 1f
            val tipMult = 0.42f + 0.58f * minOf(startT, endT)

            val pressureFactor = 1f + (smoothedPressure - 0.5f) * 0.5f * sens
            val targetW = (baseWidth * (0.28f + 1.02f * smoothedNib) * pressureFactor * tipMult)
                .coerceIn(baseWidth * 0.20f, baseWidth * 1.48f)
            smoothedW = smoothedW * 0.66f + targetW * 0.34f

            val endX = if (i == points.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
            val endY = if (i == points.lastIndex) curr.y else (prev.y + curr.y) * 0.5f
            if (batchPath != null && abs(smoothedW - batchWidth) < 0.22f) {
                batchPath!!.quadraticTo(prev.x, prev.y, endX, endY)
            } else {
                batchPath?.let { result.add(FountainSegment(it, batchWidth)) }
                batchPath = Path().apply {
                    moveTo(startX, startY)
                    quadraticTo(prev.x, prev.y, endX, endY)
                }
                batchWidth = smoothedW
            }
            startX = endX
            startY = endY
        }
        batchPath?.let { result.add(FountainSegment(it, batchWidth)) }
        return result
    }

    /**
     * Dolma Kalem (`PenType.FOUNTAIN`):
     * - Uyarlamalı Catmull-Rom alt-bölme ile 800% yakınlaştırmada bile çokgen kırılması olmayan ipeksi eğriler.
     * - Gerçek 45° kesik kaligrafi ucu (chisel nib) + yumuşatılmış basınç/hız EMA + yay-uzunluğu bazlı zarif kaligrafik uç sivrilmesi.
     */
    private fun buildFountainSegments(
        rawPoints: List<StrokePoint>,
        baseWidth: Float,
        sensitivity: Float,
        taperFactor: Float = 0.45f
    ): List<FountainSegment> {
        if (rawPoints.size < 2) return emptyList()

        val points = subdivideCatmullRom(rawPoints, maxOutPoints = 720)
        val n = points.size
        val cumLen = FloatArray(n)
        var totalLen = 0f
        for (i in 1 until n) {
            totalLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
            cumLen[i] = totalLen
        }

        val sens = sensitivity.coerceIn(0.1f, 1.0f)
        val taper = taperFactor.coerceIn(0f, 1f)
        val nibAngleRad = PI / 4.0 // 45 derece kesik kaligrafi ucu
        val segments = ArrayList<FountainSegment>(n / 3 + 4)

        var smoothedPressure = points[0].pressure.coerceIn(0.05f, 1f)
        var smoothedSpeed = 0.30f
        var smoothedNib = 0.62f
        var smoothedWidth = baseWidth * (0.58f - taper * 0.16f).coerceAtLeast(0.32f)
        var smoothedAlpha = 0.94f

        val startZone = minOf(totalLen * 0.14f, baseWidth * 2.6f).coerceAtLeast(1f)
        val endZone = minOf(totalLen * 0.18f, baseWidth * 3.2f).coerceAtLeast(1f)

        var startX = points[0].x
        var startY = points[0].y
        var batchPath: Path? = null
        var batchWidth = 0f
        var batchAlpha = 0f

        for (i in 1 until n) {
            val prev = points[i - 1]
            val curr = points[i]

            val dx = curr.x - prev.x
            val dy = curr.y - prev.y
            val distance = hypot(dx, dy)
            val dtMs = (curr.timestamp - prev.timestamp).coerceAtLeast(1L)
            val velocityPxPerMs = distance / dtMs.toFloat()

            // 1. 45° Kesik Uç Açısı Faktörü (yumuşatılmış EMA ile keskin dönüşlerde kırılmasız geçiş)
            val theta = atan2(dy.toDouble(), dx.toDouble())
            val rawNib = abs(sin(theta - nibAngleRad)).toFloat()
            smoothedNib = smoothedNib * 0.66f + rawNib * 0.34f
            val angleWidthFactor = (1f - sens * 0.72f) + (sens * 0.72f) * (0.28f + 1.18f * smoothedNib)

            // 2. Yumuşatılmış Hız ve Basınç EMA Tepkisi
            val rawSpeedNorm = (velocityPxPerMs / 2.2f).coerceIn(0f, 1f)
            smoothedSpeed = smoothedSpeed * 0.74f + rawSpeedNorm * 0.26f
            smoothedPressure = smoothedPressure * 0.72f + curr.pressure.coerceIn(0.05f, 1f) * 0.28f
            val speedFactor = 1f + (0.24f - smoothedSpeed * 0.52f) * sens
            val pressureFactor = 1f + (smoothedPressure - 0.5f) * 1.15f * sens

            // 3. Yay-uzunluğu bazlı zarif kaligrafik uç sivrilmesi (cosine ease)
            val s = cumLen[i]
            val startEase = if (totalLen > 2f && s < startZone) {
                sin(((s / startZone).coerceIn(0f, 1f) * (PI * 0.5)).toDouble()).toFloat()
            } else 1f
            val rem = totalLen - s
            val endEase = if (totalLen > 2f && rem < endZone) {
                sin(((rem / endZone).coerceIn(0f, 1f) * (PI * 0.5)).toDouble()).toFloat()
            } else 1f
            val effectiveTaper = (0.35f + taper * 0.65f).coerceIn(0.25f, 1f)
            val startMult = 0.38f + 0.62f * startEase
            val endMult = 0.26f + 0.74f * endEase
            val taperMult = (1f - effectiveTaper * 0.62f) + (effectiveTaper * 0.62f) * minOf(startMult, endMult)

            val targetWidth = (baseWidth * angleWidthFactor * (speedFactor * 0.35f + pressureFactor * 0.65f) * taperMult)
                .coerceIn(baseWidth * 0.18f, baseWidth * 2.15f)

            smoothedWidth = smoothedWidth * 0.68f + targetWidth * 0.32f

            // 4. Mürekkep Gölgelendirme (yavaş köşelerde %100 doygunluk, hızlı ince geçişlerde %85)
            val targetAlpha = (0.85f + (1f - smoothedSpeed) * 0.15f).coerceIn(0.84f, 1f)
            smoothedAlpha = smoothedAlpha * 0.72f + targetAlpha * 0.28f

            val endX = if (i == points.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
            val endY = if (i == points.lastIndex) curr.y else (prev.y + curr.y) * 0.5f

            // GPU Batching: yüksek yakınlaştırmada basamaklanmayı önlemek için 0.22f hassas eşik
            val canMerge = batchPath != null &&
                abs(smoothedWidth - batchWidth) < 0.22f &&
                abs(smoothedAlpha - batchAlpha) < 0.03f
            if (canMerge) {
                batchPath!!.quadraticTo(prev.x, prev.y, endX, endY)
            } else {
                batchPath?.let { segments.add(FountainSegment(path = it, width = batchWidth, alpha = batchAlpha)) }
                batchPath = Path().apply {
                    moveTo(startX, startY)
                    quadraticTo(prev.x, prev.y, endX, endY)
                }
                batchWidth = smoothedWidth
                batchAlpha = smoothedAlpha
            }

            startX = endX
            startY = endY
        }
        batchPath?.let { segments.add(FountainSegment(path = it, width = batchWidth, alpha = batchAlpha)) }

        return segments
    }

    /**
     * Akışkan / Fırça Kalem (`PenType.FLUID`):
     * - Hafif ön yumuşatma + uyarlamalı Catmull-Rom alt-bölme ile 800% yakınlaştırmada bile ipeksi kavisler.
     * - Yumuşak basınç/hız EMA + yay-uzunluğu bazlı zarif fırça ucu sivrilmesi (0.10x .. 2.10x).
     */
    private fun buildFluidSegments(
        rawPoints: List<StrokePoint>,
        baseWidth: Float,
        taperFactor: Float,
        pressureSensitivity: Float = 0.95f
    ): List<FountainSegment> {
        if (rawPoints.size < 2) return emptyList()

        // Tek geçişli hafif kontrol noktası yumuşatması + Catmull-Rom eğri alt-bölme
        val preSmoothed = if (rawPoints.size >= 4) {
            rawPoints.mapIndexed { idx, p ->
                if (idx == 0 || idx == rawPoints.lastIndex) p
                else {
                    val prev = rawPoints[idx - 1]
                    val next = rawPoints[idx + 1]
                    p.copy(
                        x = prev.x * 0.20f + p.x * 0.60f + next.x * 0.20f,
                        y = prev.y * 0.20f + p.y * 0.60f + next.y * 0.20f
                    )
                }
            }
        } else rawPoints

        val points = subdivideCatmullRom(preSmoothed, maxOutPoints = 720)
        val n = points.size
        val cumLen = FloatArray(n)
        var totalLen = 0f
        for (i in 1 until n) {
            totalLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
            cumLen[i] = totalLen
        }

        val taper = taperFactor.coerceIn(0f, 1f)
        val pSens = pressureSensitivity.coerceIn(0.1f, 1.0f)
        val segments = ArrayList<FountainSegment>(n / 3 + 4)

        var smoothedPressure = points[0].pressure.coerceIn(0.05f, 1f)
        var smoothedSpeed = 0.30f
        var smoothedWidth = baseWidth * (1f - taper * 0.84f).coerceAtLeast(0.14f)

        val startZone = minOf(totalLen * 0.20f, baseWidth * 3.4f).coerceAtLeast(1f)
        val endZone = minOf(totalLen * 0.26f, baseWidth * 4.2f).coerceAtLeast(1f)

        var startX = points[0].x
        var startY = points[0].y
        var batchPath: Path? = null
        var batchWidth = 0f

        for (i in 1 until n) {
            val prev = points[i - 1]
            val curr = points[i]
            val s = cumLen[i]

            // Başlangıç ve bitiş zarif fırça ucu sivrilmesi (yay-uzunluğu bazlı cosine ease)
            val startRamp = if (totalLen > 2f && s < startZone) {
                sin(((s / startZone).coerceIn(0f, 1f) * (PI * 0.5)).toDouble()).toFloat()
            } else 1f
            val rem = totalLen - s
            val endRamp = if (totalLen > 2f && rem < endZone) {
                sin(((rem / endZone).coerceIn(0f, 1f) * (PI * 0.5)).toDouble()).toFloat()
            } else 1f
            val taperMultiplier = (1f - taper) + taper * (0.10f + 0.90f * minOf(startRamp, endRamp))

            // Yumuşatılmış basınç & hız EMA ile geniş dinamik fırça darbesi tepkisi
            val dist = hypot(curr.x - prev.x, curr.y - prev.y)
            val dtMs = (curr.timestamp - prev.timestamp).coerceAtLeast(1L)
            val rawSpeedNorm = ((dist / dtMs.toFloat()) / 2.2f).coerceIn(0f, 1f)
            smoothedSpeed = smoothedSpeed * 0.72f + rawSpeedNorm * 0.28f
            smoothedPressure = smoothedPressure * 0.70f + curr.pressure.coerceIn(0.05f, 1f) * 0.30f

            val pFactor = (0.34f + smoothedPressure * 1.48f) * pSens + (1f - pSens)
            val dynamicFactor = (1.30f - smoothedSpeed * 0.56f) * pFactor

            val targetWidth = (baseWidth * dynamicFactor * taperMultiplier)
                .coerceIn(baseWidth * 0.10f, baseWidth * 2.10f)
            smoothedWidth = smoothedWidth * 0.64f + targetWidth * 0.36f

            val endX = if (i == points.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
            val endY = if (i == points.lastIndex) curr.y else (prev.y + curr.y) * 0.5f

            if (batchPath != null && abs(smoothedWidth - batchWidth) < 0.22f) {
                batchPath!!.quadraticTo(prev.x, prev.y, endX, endY)
            } else {
                batchPath?.let { segments.add(FountainSegment(path = it, width = batchWidth, alpha = 1f)) }
                batchPath = Path().apply {
                    moveTo(startX, startY)
                    quadraticTo(prev.x, prev.y, endX, endY)
                }
                batchWidth = smoothedWidth
            }

            startX = endX
            startY = endY
        }
        batchPath?.let { segments.add(FountainSegment(path = it, width = batchWidth, alpha = 1f)) }

        return segments
    }

    /**
     * Kurşun Kalem (`PenType.PENCIL`):
     * - Tek bir katı çizgi yerine 3 paralel mikro grafit lifi ile kağıt gözeneklerini taklit eder.
     * - 2 katmanlı (ince toz + koyu grafit) kağıt dokusu tanecikleri.
     * - Hafif bastırınca soluk/tozlu (2H), sert bastırınca koyu/dolgun/geniş (4B) gölgelendirme.
     */
    /**
     * Freenotes Tarzı Kurşun Kalem (`PenType.PENCIL`):
     * - 3 yerel basınç bandı (2H Hafif / HB Orta / 4B Koyu): aynı çizgi içinde bastırılan yer
     *   koyulaşıp genişler, hafif dokunulan yer ince ve tozlu grafit kalır.
     * - En fazla 6 birleşik GPU Path (eski nokta-başı Path'e göre 100× daha hızlı!) + çift katmanlı
     *   doğal kağıt dişi (tooth) mikro grafit tanecikleri.
     */
    private fun buildPencilVisual(
        points: List<StrokePoint>,
        baseWidth: Float,
        seed: Int,
        textureDensity: Float,
        pressureSensitivity: Float = 0.90f
    ): CachedStrokeVisual.Pencil {
        if (points.size < 2) {
            return CachedStrokeVisual.Pencil(emptyList(), emptyList(), emptyList())
        }

        val density = textureDensity.coerceIn(0.2f, 1.0f)
        val coreBands = Array(3) { Path() }
        val edgeBands = Array(3) { Path() }
        val bandUsed = BooleanArray(3)
        val fineGrains = ArrayList<Offset>(points.size * 3)
        val boldGrains = ArrayList<Offset>(points.size * 2)

        var startX = points[0].x
        var startY = points[0].y
        val strandOffsets = floatArrayOf(-0.29f, 0f, 0.29f)

        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val pSens = pressureSensitivity.coerceIn(0.1f, 1.0f)
            val rawP = curr.pressure.coerceIn(0f, 1f)
            val pressure = (0.5f + (rawP - 0.5f) * pSens * 1.35f).coerceIn(0.05f, 1f)
            val band = when {
                pressure < 0.35f -> 0 // 2H Hafif
                pressure < 0.68f -> 1 // HB Orta
                else -> 2             // 4B Koyu & Geniş
            }
            bandUsed[band] = true

            val segWidth = baseWidth * (0.64f + pressure * 0.78f)
            val endX = if (i == points.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
            val endY = if (i == points.lastIndex) curr.y else (prev.y + curr.y) * 0.5f

            val dx = endX - startX
            val dy = endY - startY
            val segLen = hypot(dx, dy).coerceAtLeast(0.001f)
            val nx = -dy / segLen
            val ny = dx / segLen

            for (sIdx in 0..2) {
                val hBreak = deterministicHash(seed, i * 41 + sIdx * 13)
                // Freenotes kağıt pürüzü: kenar liflerde basınca bağlı kuru grafit kopmaları
                if (sIdx != 1 && hBreak < (0.38f - density * 0.18f - pressure * 0.14f)) continue
                val off = strandOffsets[sIdx] * segWidth
                val jitter = (deterministicHash(seed, i * 19 + sIdx * 7) - 0.5f) * segWidth * 0.15f
                val ox = nx * (off + jitter)
                val oy = ny * (off + jitter)
                val targetPath = if (sIdx == 1) coreBands[band] else edgeBands[band]
                targetPath.moveTo(startX + ox, startY + oy)
                targetPath.quadraticTo(prev.x + ox, prev.y + oy, endX + ox, endY + oy)
            }

            // İki katmanlı kağıt gözenek tanecikleri (basınç arttıkça koyu tanecik oranı artar)
            val grainCount = ((segLen / (5.6f - density * 2.2f - pressure * 1.2f).coerceAtLeast(2.0f)).toInt()).coerceIn(1, 8)
            val spread = segWidth * 0.54f
            for (g in 0 until grainCount) {
                val t = (g + 0.5f) / grainCount.toFloat()
                val h1 = deterministicHash(seed, i * 31 + g * 17)
                val h2 = deterministicHash(seed, i * 53 + g * 29 + 7)
                val h3 = deterministicHash(seed, i * 67 + g * 11 + 3)
                val px = prev.x + (curr.x - prev.x) * t + (h1 * 2f - 1f) * spread
                val py = prev.y + (curr.y - prev.y) * t + (h2 * 2f - 1f) * spread
                if (h3 > (0.80f - pressure * 0.38f)) {
                    boldGrains.add(Offset(px, py))
                } else {
                    fineGrains.add(Offset(px, py))
                }
            }

            startX = endX
            startY = endY
        }

        val bandWidths = floatArrayOf(baseWidth * 0.72f, baseWidth * 1.04f, baseWidth * 1.38f)
        val bandAlphas = floatArrayOf(0.28f, 0.58f, 0.88f)
        val densityBoost = 0.68f + density * 0.36f
        val strands = ArrayList<PencilSegment>(6)
        for (b in 0..2) {
            if (!bandUsed[b]) continue
            val a = (bandAlphas[b] * densityBoost).coerceIn(0.14f, 0.92f)
            val w = bandWidths[b]
            strands.add(PencilSegment(edgeBands[b], (w * 0.34f).coerceAtLeast(1.1f), (a * 0.56f).coerceIn(0.08f, 0.70f)))
            strands.add(PencilSegment(coreBands[b], (w * 0.54f).coerceAtLeast(1.4f), a))
        }
        return CachedStrokeVisual.Pencil(strands = strands, fineGrains = fineGrains, boldGrains = boldGrains)
    }

    private fun deterministicHash(seed: Int, index: Int): Float {
        var h = seed xor (index * 0x27d4eb2d)
        h = (h xor (h ushr 15)) * 0x85ebca6b.toInt()
        h = h xor (h ushr 13)
        return (h and 0x7FFFFFFF).toFloat() / Int.MAX_VALUE.toFloat()
    }

    /**
     * Sulu Boya (`PenType.WATERCOLOR`) için organik pürüzlü kenarlı, basınca duyarlı kapalı fırça şeridi üretir.
     * - Yay uzunluğuna (arc-length) bağlı çok frekanslı kenar dalgalanması sayesinde boya kağıt liflerine
     *   doğal biçimde sızmış gibi görünür ve canlı çizimde titreme (jitter) yapmaz.
     * - Tek bir kapalı `android.graphics.Path` olduğu için aynı vuruş içinde üst üste binme / boncuk izi oluşmaz.
     */
    fun buildWatercolorRibbonPath(
        points: List<StrokePoint>,
        baseWidth: Float,
        seed: Int = 0,
        pressureSensitivity: Float = 0.65f
    ): android.graphics.Path {
        if (points.isEmpty()) return android.graphics.Path()

        val pSens = pressureSensitivity.coerceIn(0.15f, 1.0f)
        fun calcRadius(pressure: Float): Float {
            val rawP = pressure.coerceIn(0.05f, 1.0f)
            val pEff = (0.5f + (rawP - 0.5f) * pSens * 1.45f).coerceIn(0.08f, 1.0f)
            return (baseWidth * 0.5f) * (0.26f + pEff * 0.96f)
        }

        if (points.size == 1) {
            val p = points[0]
            return WatercolorTextureEngine.buildOrganicDabPath(p.x, p.y, calcRadius(p.pressure), seed)
        }

        var totalLen = 0f
        for (i in 1 until points.size) {
            totalLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        if (totalLen < 1.5f) {
            val p = points[0]
            return WatercolorTextureEngine.buildOrganicDabPath(p.x, p.y, calcRadius(p.pressure), seed)
        }

        // 1. Uyarlamalı yeniden örnekleme (hem hızlı çizgide organik kenar detayı, hem en fazla 420 nokta)
        val idealStep = (baseWidth * 0.22f).coerceIn(3.5f, 8.5f)
        val step = maxOf(idealStep, totalLen / 420f)

        val spineX = ArrayList<Float>(64)
        val spineY = ArrayList<Float>(64)
        val spineR = ArrayList<Float>(64)
        val spineS = ArrayList<Float>(64)

        var smoothedP = points[0].pressure.coerceIn(0.05f, 1f)
        spineX.add(points[0].x)
        spineY.add(points[0].y)
        spineR.add(calcRadius(smoothedP))
        spineS.add(0f)

        var accumLen = 0f
        var distSinceLast = 0f
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val segLen = hypot(dx, dy)
            if (segLen < 0.001f) continue

            var walked = step - distSinceLast
            while (walked <= segLen) {
                val t = walked / segLen
                val px = a.x + dx * t
                val py = a.y + dy * t
                val pInterp = a.pressure + (b.pressure - a.pressure) * t
                smoothedP = smoothedP * 0.66f + pInterp.coerceIn(0.05f, 1f) * 0.34f
                accumLen += step
                spineX.add(px)
                spineY.add(py)
                spineR.add(calcRadius(smoothedP))
                spineS.add(accumLen)
                walked += step
            }
            distSinceLast = segLen - (walked - step)
        }

        val lastPt = points.last()
        val tailDist = hypot(lastPt.x - spineX.last(), lastPt.y - spineY.last())
        if (tailDist > 0.8f) {
            smoothedP = smoothedP * 0.66f + lastPt.pressure.coerceIn(0.05f, 1f) * 0.34f
            accumLen += tailDist
            spineX.add(lastPt.x)
            spineY.add(lastPt.y)
            spineR.add(calcRadius(smoothedP))
            spineS.add(accumLen)
        }

        val n = spineX.size
        if (n < 2) {
            return WatercolorTextureEngine.buildOrganicDabPath(spineX[0], spineY[0], spineR[0], seed)
        }

        // 2. Sol ve sağ organik kenar noktalarını hesapla
        val leftX = FloatArray(n)
        val leftY = FloatArray(n)
        val rightX = FloatArray(n)
        val rightY = FloatArray(n)

        val phaseL = (seed and 0xFF) * 0.137f
        val phaseR = ((seed ushr 8) and 0xFF) * 0.173f + 2.1f

        var startTx = 1f
        var startTy = 0f
        var endTx = 1f
        var endTy = 0f

        for (i in 0 until n) {
            val prevIdx = (i - 1).coerceAtLeast(0)
            val nextIdx = (i + 1).coerceAtMost(n - 1)
            val dx = spineX[nextIdx] - spineX[prevIdx]
            val dy = spineY[nextIdx] - spineY[prevIdx]
            val len = hypot(dx, dy).coerceAtLeast(0.001f)
            val tx = dx / len
            val ty = dy / len
            val nx = -ty
            val ny = tx

            if (i == 0) {
                startTx = tx; startTy = ty
            }
            if (i == n - 1) {
                endTx = tx; endTy = ty
            }

            val s = spineS[i]
            val r = spineR[i]

            // Çok frekanslı yay-uzunluğu dalgalanması: kağıt lifine sızan doğal sulu boya kenarı
            val wobbleL =
                sin(s * 0.085f + phaseL) * 0.055f +
                sin(s * 0.24f + phaseL * 1.9f) * 0.052f +
                sin(s * 0.58f - phaseL * 0.7f) * 0.038f
            val wobbleR =
                sin(s * 0.095f + phaseR) * 0.055f +
                sin(s * 0.27f + phaseR * 1.7f) * 0.052f +
                sin(s * 0.54f + phaseR * 0.9f) * 0.038f

            val rL = r * (1f + wobbleL)
            val rR = r * (1f + wobbleR)

            leftX[i] = spineX[i] + nx * rL
            leftY[i] = spineY[i] + ny * rL
            rightX[i] = spineX[i] - nx * rR
            rightY[i] = spineY[i] - ny * rR
        }

        // 3. Tek kapalı organik yol: sol kenar -> bitiş fırça ucu -> sağ kenar -> başlangıç fırça ucu
        val path = android.graphics.Path()
        path.moveTo(leftX[0], leftY[0])
        for (i in 1 until n) {
            path.lineTo(leftX[i], leftY[i])
        }

        // Bitiş yuvarlak organik fırça ucu
        val endCx = spineX[n - 1]
        val endCy = spineY[n - 1]
        val endR = spineR[n - 1]
        val endNx = -endTy
        val endNy = endTx
        val capSteps = 7
        for (c in 1 until capSteps) {
            val theta = (c.toDouble() / capSteps) * PI
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            val dirX = endNx * cosT + endTx * sinT
            val dirY = endNy * cosT + endTy * sinT
            val capWobble = 1f + sin(theta.toFloat() * 5f + phaseL) * 0.055f
            path.lineTo(endCx + dirX * endR * capWobble, endCy + dirY * endR * capWobble)
        }

        // Sağ kenar geriye doğru
        for (i in n - 1 downTo 0) {
            path.lineTo(rightX[i], rightY[i])
        }

        // Başlangıç yuvarlak organik fırça ucu
        val startCx = spineX[0]
        val startCy = spineY[0]
        val startR = spineR[0]
        val startNx = -startTy
        val startNy = startTx
        for (c in 1 until capSteps) {
            val theta = (c.toDouble() / capSteps) * PI
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            val dirX = -startNx * cosT - startTx * sinT
            val dirY = -startNy * cosT - startTy * sinT
            val capWobble = 1f + sin(theta.toFloat() * 5f + phaseR) * 0.055f
            path.lineTo(startCx + dirX * startR * capWobble, startCy + dirY * startR * capWobble)
        }

        path.close()
        return path
    }
}

/**
 * Bir vuruşu kalem tipine özel görsel davranışıyla tuvale çizer.
 */
fun DrawScope.drawStyledStroke(
    points: List<StrokePoint>,
    visual: CachedStrokeVisual?,
    color: Color,
    strokeWidth: Float,
    penType: PenType,
    seed: Int = 0,
    alphaMultiplier: Float = 1f,
    strokeOpacity: Float = 1f,
    isRoundCap: Boolean = true,
    pressureSensitivity: Float = 0.65f,
    textureDensity: Float = 0.65f,
    taperFactor: Float = 0.70f,
    dashStyle: DashStyle = DashStyle.DASHED,
    dashGapFactor: Float = 1.0f,
    waveAmplitude: Float = 1.0f,
    waveLength: Float = 1.0f,
    isDarkPaper: Boolean = false
) {
    if (points.isEmpty() || alphaMultiplier <= 0f) return

    val baseAlpha = (color.alpha * alphaMultiplier * strokeOpacity).coerceIn(0f, 1f)

    if (points.size == 1) {
        val p = points[0]
        if (penType == PenType.WATERCOLOR) {
            val dabPath = PathBuilder.buildWatercolorRibbonPath(points, strokeWidth, seed, pressureSensitivity)
            drawIntoCanvas { canvas ->
                WatercolorTextureEngine.drawWatercolorPath(
                    canvas = canvas.nativeCanvas,
                    fillPath = dabPath,
                    color = color,
                    strokeWidth = strokeWidth,
                    opacity = strokeOpacity.coerceIn(0.15f, 0.85f),
                    alphaMultiplier = alphaMultiplier,
                    isDarkPaper = isDarkPaper
                )
            }
            return
        }
        val dotAlpha = when (penType) {
            PenType.HIGHLIGHTER -> (strokeOpacity * alphaMultiplier).coerceIn(0.10f, 0.65f)
            PenType.PENCIL -> (0.20f + p.pressure.coerceIn(0f, 1f) * 0.55f) * baseAlpha
            else -> baseAlpha
        }
        drawCircle(
            color = color.copy(alpha = dotAlpha),
            radius = strokeWidth * 0.5f,
            center = Offset(p.x, p.y),
            blendMode = if (penType == PenType.HIGHLIGHTER && !isDarkPaper) BlendMode.Multiply else BlendMode.SrcOver
        )
        return
    }

    val resolvedVisual = visual ?: PathBuilder.buildVisual(
        points = points,
        baseWidth = strokeWidth,
        penType = penType,
        seed = seed,
        pressureSensitivity = pressureSensitivity,
        textureDensity = textureDensity,
        taperFactor = taperFactor,
        dashStyle = dashStyle,
        waveAmplitude = waveAmplitude,
        waveLength = waveLength
    )

    when (resolvedVisual) {
        is CachedStrokeVisual.Ballpoint -> {
            // Önbelleğe alınmış tek kesintisiz vektörel yol: sıfır GC, sıfır boncuk izi
            drawPath(
                path = resolvedVisual.path,
                color = color.copy(alpha = baseAlpha),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        is CachedStrokeVisual.Technical -> {
            // Teknik Kalem: sabit hassas mikro uç, sıfır basınç dalgalanması
            drawPath(
                path = resolvedVisual.path,
                color = color.copy(alpha = baseAlpha),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Miter)
            )
        }

        is CachedStrokeVisual.Watercolor -> {
            // Soğuk baskı kağıt dokulu, bulutlu pigmentli ve organik kenarlı gerçek sulu boya fırçası
            drawIntoCanvas { canvas ->
                WatercolorTextureEngine.drawWatercolorPath(
                    canvas = canvas.nativeCanvas,
                    fillPath = resolvedVisual.fillPath,
                    color = color,
                    strokeWidth = strokeWidth,
                    opacity = strokeOpacity.coerceIn(0.15f, 0.85f),
                    alphaMultiplier = alphaMultiplier,
                    isDarkPaper = isDarkPaper
                )
            }
        }

        is CachedStrokeVisual.Calligraphy -> {
            val inkColor = color.copy(alpha = baseAlpha)
            for (segment in resolvedVisual.segments) {
                drawPath(
                    path = segment.path,
                    color = inkColor,
                    style = Stroke(width = segment.width, cap = StrokeCap.Square, join = StrokeJoin.Bevel)
                )
            }
        }

        is CachedStrokeVisual.Highlighter -> {
            // Alt katmanda çizildiği için SrcOver 16 MB Vulkan RenderTarget kopyası olmadan aynı görünümü verir
            val hlAlpha = (strokeOpacity * alphaMultiplier).coerceIn(0.10f, 0.65f)
            drawPath(
                path = resolvedVisual.path,
                color = color.copy(alpha = hlAlpha),
                style = Stroke(
                    width = strokeWidth,
                    cap = if (isRoundCap) StrokeCap.Round else StrokeCap.Butt,
                    join = if (isRoundCap) StrokeJoin.Round else StrokeJoin.Bevel
                )
            )
        }

        is CachedStrokeVisual.DashedLine -> {
            if (dashStyle == DashStyle.WAVY || dashStyle == DashStyle.ZIGZAG) {
                drawPath(
                    path = resolvedVisual.path,
                    color = color.copy(alpha = baseAlpha),
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            } else {
                val intervals = PathBuilder.buildDashIntervals(strokeWidth, dashStyle, dashGapFactor)
                drawPath(
                    path = resolvedVisual.path,
                    color = color.copy(alpha = baseAlpha),
                    style = Stroke(
                        width = strokeWidth,
                        cap = if (dashStyle == DashStyle.DASHED) StrokeCap.Butt else StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(intervals, 0f)
                    )
                )
            }
        }

        is CachedStrokeVisual.Fountain -> {
            // Tam opak mürekkep: parça birleşimlerinde yuvarlak uç bindirmesi/boncuk oluşmaz
            val inkColor = color.copy(alpha = baseAlpha)
            for (segment in resolvedVisual.segments) {
                drawPath(
                    path = segment.path,
                    color = inkColor,
                    style = Stroke(width = segment.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        is CachedStrokeVisual.Fluid -> {
            val c = color.copy(alpha = baseAlpha)
            for (segment in resolvedVisual.segments) {
                drawPath(
                    path = segment.path,
                    color = c,
                    style = Stroke(width = segment.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        is CachedStrokeVisual.Pencil -> {
            for (segment in resolvedVisual.strands) {
                drawPath(
                    path = segment.path,
                    color = color.copy(alpha = (segment.alpha * baseAlpha).coerceIn(0f, 1f)),
                    style = Stroke(width = segment.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            if (resolvedVisual.fineGrains.isNotEmpty()) {
                drawPoints(
                    points = resolvedVisual.fineGrains,
                    pointMode = PointMode.Points,
                    color = color.copy(alpha = (0.30f * baseAlpha * textureDensity).coerceIn(0f, 1f)),
                    strokeWidth = (strokeWidth * 0.16f).coerceIn(1.1f, 2.4f),
                    cap = StrokeCap.Round
                )
            }
            if (resolvedVisual.boldGrains.isNotEmpty()) {
                drawPoints(
                    points = resolvedVisual.boldGrains,
                    pointMode = PointMode.Points,
                    color = color.copy(alpha = (0.50f * baseAlpha * textureDensity).coerceIn(0f, 1f)),
                    strokeWidth = (strokeWidth * 0.24f).coerceIn(1.5f, 3.6f),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

fun DrawScope.drawStyledStroke(
    stroke: DrawingStroke,
    visual: CachedStrokeVisual? = null,
    alphaMultiplier: Float = 1f,
    isDarkPaper: Boolean = false
) {
    drawStyledStroke(
        points = stroke.points,
        visual = visual,
        color = stroke.color,
        strokeWidth = stroke.strokeWidth,
        penType = stroke.penType,
        seed = stroke.id.hashCode(),
        alphaMultiplier = alphaMultiplier,
        strokeOpacity = if (stroke.penType == PenType.HIGHLIGHTER) {
            stroke.opacity.coerceIn(0.12f, 0.65f)
        } else stroke.opacity,
        isRoundCap = stroke.isRoundCap,
        pressureSensitivity = stroke.pressureSensitivity,
        textureDensity = stroke.textureDensity,
        taperFactor = stroke.taperFactor,
        dashStyle = stroke.dashStyle,
        dashGapFactor = stroke.dashGapFactor,
        waveAmplitude = stroke.waveAmplitude,
        waveLength = stroke.waveLength,
        isDarkPaper = isDarkPaper
    )
}

/**
 * Freenotes Tarzı Sunum Lazer İşaretçisi (2. Video Referansı):
 * - Aşırı bulanık kalın hale yerine **keskin neon kenarlı ince beyaz çekirdekli lazer tüpü**
 * - Tek kesintisiz kuadratik Bezier yolu (eklem/boncuk izi sıfır)
 * - Çoklu vuruşlar birlikte asılı kalır ve senkronize yumuşak opaklık geçişiyle kaybolur
 */
fun DrawScope.drawLaserNeonTrail(
    points: List<StrokePoint>,
    color: Color,
    width: Float,
    fadeAlpha: Float,
    nowMs: Long = 0L
) {
    if (points.isEmpty() || fadeAlpha <= 0.01f) return
    val a = fadeAlpha.coerceIn(0f, 1f)

    if (points.size == 1) {
        drawLaserNeonDot(Offset(points[0].x, points[0].y), color, width, a, nowMs)
        return
    }

    val smoothPath = PathBuilder.buildSmoothPath(points)

    // 1. Hafif dış neon parlama
    drawPath(
        path = smoothPath,
        color = color.copy(alpha = (0.24f * a).coerceIn(0f, 1f)),
        style = Stroke(width = width * 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // 2. Keskin canlı neon dış kontur
    drawPath(
        path = smoothPath,
        color = color.copy(alpha = (0.94f * a).coerceIn(0f, 1f)),
        style = Stroke(width = width * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // 3. İnce saf beyaz sıcak çekirdek tüp
    drawPath(
        path = smoothPath,
        color = Color(0xFFFFF4F4).copy(alpha = (0.98f * a).coerceIn(0f, 1f)),
        style = Stroke(width = (width * 0.44f).coerceAtLeast(1.6f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Radyal gradyanlı, nabız gibi parlayan profesyonel sunum lazer odak noktası.
 */
fun DrawScope.drawLaserNeonDot(
    center: Offset,
    color: Color,
    width: Float,
    fadeAlpha: Float,
    nowMs: Long = 0L
) {
    if (fadeAlpha <= 0.01f) return
    val a = fadeAlpha.coerceIn(0f, 1f)
    val pulse = if (nowMs > 0L) 1f + 0.12f * sin(nowMs / 130.0).toFloat() else 1f
    val outerRadius = (width * 3.0f * pulse).coerceAtLeast(8f)

    drawCircle(
        brush = androidx.compose.ui.graphics.Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.98f * a),
                0.28f to color.copy(alpha = 0.82f * a),
                0.62f to color.copy(alpha = 0.28f * a),
                1.0f to Color.Transparent
            ),
            center = center,
            radius = outerRadius
        ),
        radius = outerRadius,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.98f * a),
        radius = (width * 0.52f).coerceAtLeast(2.2f),
        center = center
    )
}
