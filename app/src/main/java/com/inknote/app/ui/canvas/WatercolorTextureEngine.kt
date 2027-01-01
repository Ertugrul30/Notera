package com.inknote.app.ui.canvas

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Gerçekçi soğuk baskı (cold-press) sulu boya kağıt dokusu ve pigment bulutlanma motoru.
 *
 * - 256×256 kesintisiz döşenen (toroidal) çok oktavlı fBm gürültü dokusu tek seferde üretilir.
 * - GPU üzerinde `BitmapShader(TileMode.REPEAT)` + `PorterDuffColorFilter(SRC_IN)` ile
 *   her renk için sıfır bitmap ayırmasıyla 120 FPS'de çalışır.
 * - Hem canlı Compose Canvas'ta hem PDF/PNG dışa aktarımında ([com.inknote.app.export.NoteCanvasRenderer])
 *   birebir aynı sulu boya dokusunu üretir.
 */
object WatercolorTextureEngine {

    private const val TILE_SIZE = 256

    /**
     * Beyaz RGB + sulu boya bulutlanma/kağıt dokusunu taşıyan Alpha kanalına sahip 256×256 doku.
     * Tek seferde tembel (lazy) olarak üretilir (~2 ms, 256 KB bellek).
     */
    private val grainBitmap: Bitmap by lazy { generateSeamlessWatercolorTile() }

    private val grainShader: BitmapShader by lazy {
        BitmapShader(grainBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isFilterBitmap = true
    }

    private val wetEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isFilterBitmap = true
    }

    /**
     * Organik kenarlı kapalı sulu boya fırça yolunu 2 katmanlı gerçekçi pigment tekniğiyle çizer:
     * 1. Ana sulu boya bulutlu pigment dolgusu (`BitmapShader` + `SRC_IN` renk filtresi)
     * 2. Çok hafif dokulu ıslak kenar (wet-edge / pigment çökelmesi) konturu
     */
    fun drawWatercolorPath(
        canvas: Canvas,
        fillPath: Path,
        color: Color,
        strokeWidth: Float,
        opacity: Float,
        alphaMultiplier: Float = 1f,
        isDarkPaper: Boolean = false
    ) {
        drawWatercolorPathArgb(
            canvas = canvas,
            fillPath = fillPath,
            colorArgb = color.toArgb(),
            strokeWidth = strokeWidth,
            opacity = opacity,
            alphaMultiplier = alphaMultiplier,
            isDarkPaper = isDarkPaper
        )
    }

    fun drawWatercolorPathArgb(
        canvas: Canvas,
        fillPath: Path,
        colorArgb: Int,
        strokeWidth: Float,
        opacity: Float,
        alphaMultiplier: Float = 1f,
        isDarkPaper: Boolean = false
    ) {
        val opaqueRgb = colorArgb or (0xFF shl 24)
        val filter = PorterDuffColorFilter(opaqueRgb, PorterDuff.Mode.SRC_IN)
        val baseIntensity = (opacity * alphaMultiplier).coerceIn(0.08f, 0.92f)

        // Koyu kağıtta pigmentin soluk kalmaması için hafif görünürlük artışı
        val darkBoost = if (isDarkPaper) 1.15f else 1.0f

        // 1. Katman: Bulutlu soğuk baskı kağıt dokulu ana sulu boya yıkaması (wash)
        val washAlpha = (baseIntensity * 0.92f * darkBoost).coerceIn(0.08f, 0.88f)
        synchronized(washPaint) {
            washPaint.shader = grainShader
            washPaint.colorFilter = filter
            washPaint.alpha = (washAlpha * 255f).toInt().coerceIn(1, 255)
            canvas.drawPath(fillPath, washPaint)
        }

        // 2. Katman: Sulu boyanın kururken kenarlarda hafifçe biriken pigment halkası (wet-edge)
        val edgeAlpha = (baseIntensity * 0.24f * darkBoost).coerceIn(0.03f, 0.28f)
        val edgeWidth = (strokeWidth * 0.085f).coerceIn(1.1f, 3.0f)
        synchronized(wetEdgePaint) {
            wetEdgePaint.shader = grainShader
            wetEdgePaint.colorFilter = filter
            wetEdgePaint.strokeWidth = edgeWidth
            wetEdgePaint.alpha = (edgeAlpha * 255f).toInt().coerceIn(1, 255)
            canvas.drawPath(fillPath, wetEdgePaint)
        }
    }

    /**
     * Tek dokunuşluk sulu boya damlası/benek çizimi (organik pürüzlü dairesel yol).
     */
    fun buildOrganicDabPath(cx: Float, cy: Float, radius: Float, seed: Int): Path {
        val path = Path()
        val steps = 18
        val r = radius.coerceAtLeast(2f)
        for (i in 0 until steps) {
            val angle = (i.toFloat() / steps) * (2.0 * Math.PI)
            val wobble = 1f +
                sin(angle * 3.0 + seed * 0.37).toFloat() * 0.07f +
                cos(angle * 7.0 - seed * 0.19).toFloat() * 0.05f +
                (hash2D(i, seed) - 0.5f) * 0.08f
            val px = cx + (cos(angle) * r * wobble).toFloat()
            val py = cy + (sin(angle) * r * wobble).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }

    /**
     * 4 oktavlı periyodik (toroidal) fBm gürültü ile dikişsiz soğuk baskı sulu boya dokusu üretir.
     * - Oktav 1 (periyot 4): Geniş sulu boya pigment bulutları
     * - Oktav 2 (periyot 8): Orta boy ıslak boya dalgalanmaları
     * - Oktav 3 (periyot 16): Soğuk baskı kağıt lif öbekleri
     * - Oktav 4 (periyot 32 & 64): İnce kağıt gözenek (tooth) dokusu
     */
    private fun generateSeamlessWatercolorTile(): Bitmap {
        val bmp = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(TILE_SIZE * TILE_SIZE)

        for (y in 0 until TILE_SIZE) {
            val v = y.toFloat() / TILE_SIZE
            for (x in 0 until TILE_SIZE) {
                val u = x.toFloat() / TILE_SIZE

                val n1 = periodicValueNoise(u, v, period = 4, seed = 101)
                val n2 = periodicValueNoise(u, v, period = 8, seed = 211)
                val n3 = periodicValueNoise(u, v, period = 16, seed = 307)
                val n4 = periodicValueNoise(u, v, period = 32, seed = 409)
                val n5 = periodicValueNoise(u, v, period = 64, seed = 521)

                // Çok katmanlı organik bulut + kağıt lifi birleşimi
                val fbm = n1 * 0.36f + n2 * 0.26f + n3 * 0.18f + n4 * 0.12f + n5 * 0.08f

                // Yumuşak S-eğrisi ile bulut kontrastını doğal sulu boya karakterine oturt
                val centered = ((fbm - 0.5f) * 1.45f + 0.5f).coerceIn(0f, 1f)
                val smooth = centered * centered * (3f - 2f * centered)

                // Alpha aralığı: 0.44 (açık sulu bölgeler) .. 1.00 (yoğun pigment öbekleri)
                val alphaF = (0.44f + smooth * 0.56f).coerceIn(0f, 1f)
                val alphaByte = (alphaF * 255f).toInt().coerceIn(0, 255)

                pixels[y * TILE_SIZE + x] = (alphaByte shl 24) or 0x00FFFFFF
            }
        }

        bmp.setPixels(pixels, 0, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE)
        return bmp
    }

    private fun periodicValueNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val gx = u * period
        val gy = v * period
        val x0 = floor(gx).toInt()
        val y0 = floor(gy).toInt()
        val fx = gx - x0
        val fy = gy - y0

        // Quintic smoothstep (kenarlarda 2. türev sürekliliği — sıfır ızgara izi)
        val sx = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f)
        val sy = fy * fy * fy * (fy * (fy * 6f - 15f) + 10f)

        val ix0 = ((x0 % period) + period) % period
        val iy0 = ((y0 % period) + period) % period
        val ix1 = (ix0 + 1) % period
        val iy1 = (iy0 + 1) % period

        val v00 = hash2D(ix0, iy0 + seed * 31)
        val v10 = hash2D(ix1, iy0 + seed * 31)
        val v01 = hash2D(ix0, iy1 + seed * 31)
        val v11 = hash2D(ix1, iy1 + seed * 31)

        val top = v00 + (v10 - v00) * sx
        val bottom = v01 + (v11 - v01) * sx
        return top + (bottom - top) * sy
    }

    private fun hash2D(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }
}
