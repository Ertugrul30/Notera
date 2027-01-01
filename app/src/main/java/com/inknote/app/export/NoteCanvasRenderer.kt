package com.inknote.app.export

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DashStyle
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.model.PenType
import com.inknote.app.model.StrokePoint
import com.inknote.app.ui.canvas.PathBuilder
import com.inknote.app.ui.canvas.ShapeRenderer
import com.inknote.app.ui.components.StickerVectorRenderer
import java.io.File
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Bir not sayfasının kağıt arka planını, içe aktarılan belge arka planını,
 * görünür katmanları (opaklık ve Z-Index kurallarıyla) ve özel `.ttf` fontlu metin
 * bloklarını herhangi bir Android [Canvas] üzerine vektörel kalitede çizer.
 */
object NoteCanvasRenderer {

    fun renderSinglePage(
        context: Context,
        canvas: Canvas,
        targetWidth: Int,
        targetHeight: Int,
        pageIndex: Int,
        pageFormat: PageFormat,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        paperSpacing: PaperSpacing,
        customLineSpacingDp: Float? = null,
        showMarginLine: Boolean,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        images: List<NoteImage> = emptyList(),
        shapes: List<NoteShape> = emptyList(),
        stickers: List<NoteSticker> = emptyList(),
        tapes: List<NoteTape> = emptyList(),
        layers: List<CanvasLayer>,
        backgroundImages: List<PageBackgroundImage>,
        availableFonts: List<AppFontOption>,
        transparentBackground: Boolean = false
    ) {
        val pageOriginY = if (pageFormat.isBounded) {
            pageIndex * (pageFormat.pageHeight + PageFormat.PAGE_GAP)
        } else {
            0f
        }

        val srcWidth = if (pageFormat.isBounded) {
            pageFormat.pageWidth
        } else {
            computeInfiniteWidth(sourceCanvasWidth, strokes, textBlocks)
        }
        val srcHeight = if (pageFormat.isBounded) {
            pageFormat.pageHeight
        } else {
            computeInfiniteHeight(sourceCanvasHeight, strokes, textBlocks)
        }

        val scale = min(targetWidth.toFloat() / srcWidth, targetHeight.toFloat() / srcHeight)

        // 1. Kağıt zemin ve vektörel kağıt çizgileri (Şeffaf PNG modunda atlanır)
        if (!transparentBackground) {
            val effectiveSpacingDp = customLineSpacingDp ?: paperSpacing.spacingDp.value
            drawPaper(
                canvas = canvas,
                width = targetWidth.toFloat(),
                height = targetHeight.toFloat(),
                spacingPx = effectiveSpacingDp * sourceDensity * scale,
                marginX = 56f * sourceDensity * scale,
                paperStyle = paperStyle,
                paperTheme = paperTheme,
                showMarginLine = showMarginLine,
                scale = scale * sourceDensity
            )
        }

        canvas.save()
        canvas.scale(scale, scale)
        if (pageOriginY != 0f) {
            canvas.translate(0f, -pageOriginY)
        }

        val orderedLayers = layers.ifEmpty { listOf(CanvasLayer.defaultLayer()) }
            .sortedBy { it.orderIndex }
        val typefaceCache = mutableMapOf<String, Typeface>()
        val pageBgImage = backgroundImages.firstOrNull { it.pageIndex == pageIndex }

        // 2. Katmanları sırasıyla (orderIndex) ve opaklıklarıyla çiz
        for (layer in orderedLayers) {
            if (!layer.isVisible) continue

            // İçe aktarılan belge arka plan katmanı (kompakt RGB_565 çözme -> küçük PDF boyutu)
            if (layer.isDocumentBackground && pageBgImage != null) {
                val bgFile = File(pageBgImage.imagePath)
                if (bgFile.exists()) {
                    val bgBitmap = decodeCompactExportBitmap(bgFile, maxDim = 1280)
                    if (bgBitmap != null) {
                        try {
                            val imgPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                                alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
                            }
                            canvas.drawBitmap(
                                bgBitmap,
                                null,
                                RectF(0f, pageOriginY, srcWidth, pageOriginY + srcHeight),
                                imgPaint
                            )
                        } finally {
                            bgBitmap.recycle()
                        }
                    }
                }
                continue
            }

            val layerStrokes = strokes.filter { it.layerId == layer.id }
            val layerTexts = textBlocks.filter { it.layerId == layer.id }
            val layerImages = images.filter { it.layerId == layer.id }
            val layerShapes = shapes.filter { it.layerId == layer.id }
            val layerStickers = stickers.filter { it.layerId == layer.id }
            val layerTapes = tapes.filter { it.layerId == layer.id }

            val lockedImages = layerImages.filter { it.isLocked }
            val unlockedImages = layerImages.filter { !it.isLocked }
            val maxLockedTs = lockedImages.maxOfOrNull { it.lockedAtTimestampMs } ?: 0L
            fun strokeTimestamp(stroke: DrawingStroke): Long =
                stroke.points.lastOrNull()?.timestamp ?: 0L

            // 1. Kilitli fotoğraflardan ÖNCE çizilmiş mürekkepler (fotoğrafın altında kalır)
            if (maxLockedTs > 0L) {
                for (stroke in layerStrokes) {
                    if (stroke.penType == PenType.HIGHLIGHTER && strokeTimestamp(stroke) in 1L..maxLockedTs) {
                        drawStroke(canvas, stroke, layer.opacity)
                    }
                }
                for (stroke in layerStrokes) {
                    if (stroke.penType != PenType.HIGHLIGHTER && strokeTimestamp(stroke) in 1L..maxLockedTs) {
                        drawStroke(canvas, stroke, layer.opacity)
                    }
                }
            }

            // 2. Kilitli görseller
            for (img in lockedImages) {
                drawExportImage(canvas, img, layer.opacity)
            }

            // 3. Vektörel şekiller
            for (shape in layerShapes) {
                ShapeRenderer.drawOnAndroidCanvas(canvas, shape, layer.opacity)
            }

            // 4. Kilitli fotoğraflardan SONRA çizilmiş (veya normal) mürekkepler
            for (stroke in layerStrokes) {
                val underLocked = maxLockedTs > 0L && strokeTimestamp(stroke) in 1L..maxLockedTs
                if (stroke.penType == PenType.HIGHLIGHTER && !underLocked) {
                    drawStroke(canvas, stroke, layer.opacity)
                }
            }
            for (stroke in layerStrokes) {
                val underLocked = maxLockedTs > 0L && strokeTimestamp(stroke) in 1L..maxLockedTs
                if (stroke.penType != PenType.HIGHLIGHTER && !underLocked) {
                    drawStroke(canvas, stroke, layer.opacity)
                }
            }

            // 5. Kilitsiz görseller (ekrandaki NoteImageOverlay sırasıyla birebir aynı)
            for (img in unlockedImages) {
                drawExportImage(canvas, img, layer.opacity)
            }

            // 6. Çıkartmalar (Stickers)
            for (sticker in layerStickers) {
                StickerVectorRenderer.drawNoteStickerOnPdf(context, canvas, sticker, layer.opacity)
            }

            // 7. Dönüştürülmüş özel fontlu metinler (kısmi silgi kesikleri dahil)
            for (block in layerTexts) {
                val typeface = typefaceCache.getOrPut(block.fontFamilyName) {
                    resolveTypeface(context, block.fontFamilyName, availableFonts)
                }
                drawTextBlock(canvas, block, typeface, sourceDensity, layer.opacity)
            }

            // 8. Çalışma Bantları (Tape): hem el yazısının hem fontlu metinlerin ÜSTÜNDE
            for (tape in layerTapes) {
                drawStudyTapeOnCanvas(canvas, tape, layer.opacity)
            }
        }

        canvas.restore()
    }

    private fun computeInfiniteWidth(
        sourceWidth: Float,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>
    ): Float {
        var maxX = if (sourceWidth > 100f) sourceWidth else 1080f
        for (s in strokes) {
            if (s.bounds.right + 32f > maxX) maxX = s.bounds.right + 32f
        }
        for (t in textBlocks) {
            if (t.x + 240f > maxX) maxX = t.x + 240f
        }
        return maxX
    }

    private fun computeInfiniteHeight(
        sourceHeight: Float,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>
    ): Float {
        var maxY = if (sourceHeight > 100f) sourceHeight else 1528f
        for (s in strokes) {
            if (s.bounds.bottom + 32f > maxY) maxY = s.bounds.bottom + 32f
        }
        for (t in textBlocks) {
            if (t.y + 120f > maxY) maxY = t.y + 120f
        }
        return maxY
    }

    private fun drawPaper(
        canvas: Canvas,
        width: Float,
        height: Float,
        spacingPx: Float,
        marginX: Float,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        showMarginLine: Boolean,
        scale: Float
    ) {
        val bgPaint = Paint().apply {
            color = paperTheme.backgroundColor.toArgb()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        if (paperStyle == PaperStyle.BLANK) return

        val safeSpacing = max(spacingPx, 10f)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paperTheme.lineColor.toArgb()
            strokeWidth = max(1f, 0.9f * scale)
            style = Paint.Style.STROKE
        }

        when (paperStyle) {
            PaperStyle.BLANK -> Unit
            PaperStyle.LINED -> {
                var y = safeSpacing
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += safeSpacing
                }
                if (showMarginLine && marginX < width) {
                    val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = paperTheme.marginLineColor.toArgb()
                        strokeWidth = max(1.2f, 1.2f * scale)
                    }
                    canvas.drawLine(marginX, 0f, marginX, height, marginPaint)
                }
            }
            PaperStyle.GRID -> {
                var x = safeSpacing
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, linePaint)
                    x += safeSpacing
                }
                var y = safeSpacing
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += safeSpacing
                }
            }
            PaperStyle.DOTTED -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = paperTheme.lineColor.toArgb()
                    style = Paint.Style.FILL
                }
                val dotRadius = max(1.2f, 1.3f * scale)
                var y = safeSpacing
                while (y < height) {
                    var x = safeSpacing
                    while (x < width) {
                        canvas.drawCircle(x, y, dotRadius, dotPaint)
                        x += safeSpacing
                    }
                    y += safeSpacing
                }
            }
            PaperStyle.CORNELL -> {
                val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = paperTheme.marginLineColor.toArgb()
                    strokeWidth = max(1.5f, 1.4f * scale)
                }
                val headerBottom = height * 0.11f
                val summaryTop = height * 0.84f
                val cueRight = width * 0.28f
                var y = headerBottom + safeSpacing
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += safeSpacing
                }
                canvas.drawLine(0f, headerBottom, width, headerBottom, marginPaint)
                canvas.drawLine(cueRight, headerBottom, cueRight, summaryTop, marginPaint)
                canvas.drawLine(0f, summaryTop, width, summaryTop, marginPaint)
            }
            PaperStyle.WEEKLY_PLANNER -> {
                val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = paperTheme.marginLineColor.toArgb()
                    strokeWidth = max(1.4f, 1.3f * scale)
                }
                val pad = width * 0.04f
                val gridTop = height * 0.08f
                val gridH = height - gridTop - pad
                val colW = (width - pad * 2f) / 2f
                val rowH = gridH / 4f
                for (r in 0..4) {
                    val ry = gridTop + r * rowH
                    canvas.drawLine(pad, ry, width - pad, ry, marginPaint)
                }
                for (c in 0..2) {
                    val cx = pad + c * colW
                    canvas.drawLine(cx, gridTop, cx, gridTop + gridH, marginPaint)
                }
            }
            PaperStyle.MUSIC_STAFF -> {
                val padX = width * 0.055f
                val staffStep = (safeSpacing * 0.36f).coerceIn(8f, 22f)
                val groupGap = staffStep * 8.5f
                var y = safeSpacing * 2f
                while (y + staffStep * 4f < height - safeSpacing) {
                    for (s in 0 until 5) {
                        val ly = y + s * staffStep
                        canvas.drawLine(padX, ly, width - padX, ly, linePaint)
                    }
                    y += groupGap
                }
            }
            PaperStyle.ISOMETRIC -> {
                val tan30 = 0.57735027f
                val dx = safeSpacing * 1.1547f
                var x = -height * tan30
                while (x < width + height * tan30) {
                    canvas.drawLine(x, 0f, x + height * tan30, height, linePaint)
                    canvas.drawLine(x, 0f, x - height * tan30, height, linePaint)
                    x += dx
                }
                var y = safeSpacing
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += safeSpacing
                }
            }
            PaperStyle.DAILY_PLANNER, PaperStyle.MEETING_NOTES, PaperStyle.TWO_COLUMN, PaperStyle.THREE_COLUMN -> {
                val mPaint = Paint(linePaint).apply { strokeWidth = 2.4f }
                when (paperStyle) {
                    PaperStyle.TWO_COLUMN -> {
                        canvas.drawLine(width * 0.5f, 0f, width * 0.5f, height, mPaint)
                    }
                    PaperStyle.THREE_COLUMN -> {
                        canvas.drawLine(width / 3f, 0f, width / 3f, height, mPaint)
                        canvas.drawLine(width * (2f / 3f), 0f, width * (2f / 3f), height, mPaint)
                    }
                    else -> {
                        val hy = height * 0.12f
                        canvas.drawLine(0f, hy, width, hy, mPaint)
                        if (paperStyle == PaperStyle.DAILY_PLANNER) {
                            canvas.drawLine(width * 0.36f, hy, width * 0.36f, height, mPaint)
                        } else {
                            canvas.drawLine(0f, height * 0.80f, width, height * 0.80f, mPaint)
                        }
                    }
                }
                var y = safeSpacing
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += safeSpacing
                }
            }
            PaperStyle.CORNELL_GRID -> {
                val mPaint = Paint(linePaint).apply { strokeWidth = 2.6f }
                val headerY = height * 0.11f
                val summaryY = height * 0.82f
                val cueX = width * 0.28f
                var x = safeSpacing
                while (x < width) {
                    canvas.drawLine(x, headerY, x, summaryY, linePaint)
                    x += safeSpacing
                }
                var y = headerY + safeSpacing
                while (y < summaryY) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += safeSpacing
                }
                canvas.drawLine(0f, headerY, width, headerY, mPaint)
                canvas.drawLine(0f, summaryY, width, summaryY, mPaint)
                canvas.drawLine(cueX, headerY, cueX, summaryY, mPaint)
            }
            PaperStyle.ENGINEERING_GRID -> {
                val mPaint = Paint(linePaint).apply { strokeWidth = 2.0f }
                val fine = (safeSpacing * 0.5f).coerceAtLeast(10f)
                var x = fine
                var c = 1
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, if (c % 5 == 0) mPaint else linePaint)
                    x += fine; c++
                }
                var y = fine
                var r = 1
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, if (r % 5 == 0) mPaint else linePaint)
                    y += fine; r++
                }
            }
        }
    }

    private fun drawStroke(canvas: Canvas, stroke: DrawingStroke, layerOpacity: Float) {
        val points = stroke.points
        if (points.isEmpty()) return

        val baseArgb = stroke.color.toArgb()
        val colorAlphaFactor = (AndroidColor.alpha(baseArgb) / 255f) * layerOpacity

        if (points.size == 1) {
            val p = points[0]
            val alpha = when (stroke.penType) {
                PenType.HIGHLIGHTER -> (PathBuilder.HIGHLIGHTER_ALPHA * colorAlphaFactor * 255).toInt()
                PenType.PENCIL -> ((0.24f + p.pressure.coerceIn(0f, 1f) * 0.56f) * colorAlphaFactor * 255).toInt()
                else -> (colorAlphaFactor * 255).toInt()
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(baseArgb, alpha)
                style = Paint.Style.FILL
            }
            canvas.drawCircle(p.x, p.y, stroke.strokeWidth * 0.5f, dotPaint)
            return
        }

        when (stroke.penType) {
            PenType.BALLPOINT -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseArgb, (colorAlphaFactor * 255).toInt())
                    strokeWidth = stroke.strokeWidth
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(buildAndroidSmoothPath(points), paint)
            }

            PenType.HIGHLIGHTER -> {
                val hlAlpha = (stroke.opacity.coerceIn(0.12f, 0.65f) * layerOpacity * 255).toInt()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseArgb, hlAlpha)
                    strokeWidth = stroke.strokeWidth
                    style = Paint.Style.STROKE
                    strokeCap = if (stroke.isRoundCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(buildAndroidSmoothPath(points), paint)
            }

            PenType.FOUNTAIN -> {
                val smoothPts = PathBuilder.subdivideCatmullRom(points, maxOutPoints = 720)
                val n = smoothPts.size
                val cumLen = FloatArray(n)
                var totalLen = 0f
                for (i in 1 until n) {
                    totalLen += hypot(smoothPts[i].x - smoothPts[i - 1].x, smoothPts[i].y - smoothPts[i - 1].y)
                    cumLen[i] = totalLen
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseArgb, (colorAlphaFactor * 255).toInt())
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val taper = stroke.taperFactor.coerceIn(0f, 1f)
                val startZone = min(totalLen * 0.14f, stroke.strokeWidth * 2.6f).coerceAtLeast(1f)
                val endZone = min(totalLen * 0.18f, stroke.strokeWidth * 3.2f).coerceAtLeast(1f)
                var smoothedPressure = smoothPts[0].pressure.coerceIn(0.05f, 1f)
                var smoothedSpeed = 0.30f
                var smoothedWidth = stroke.strokeWidth * (0.58f - taper * 0.16f).coerceAtLeast(0.32f)
                var startX = smoothPts[0].x
                var startY = smoothPts[0].y
                val segPath = Path()

                for (i in 1 until n) {
                    val prev = smoothPts[i - 1]
                    val curr = smoothPts[i]
                    val distance = hypot(curr.x - prev.x, curr.y - prev.y)
                    val dtMs = (curr.timestamp - prev.timestamp).coerceAtLeast(1L)
                    val rawSpeed = ((distance / dtMs.toFloat()) / 2.2f).coerceIn(0f, 1f)
                    smoothedSpeed = smoothedSpeed * 0.74f + rawSpeed * 0.26f
                    smoothedPressure = smoothedPressure * 0.72f + curr.pressure.coerceIn(0.05f, 1f) * 0.28f

                    val s = cumLen[i]
                    val startEase = if (totalLen > 2f && s < startZone) {
                        kotlin.math.sin(((s / startZone).coerceIn(0f, 1f) * (kotlin.math.PI * 0.5))).toFloat()
                    } else 1f
                    val rem = totalLen - s
                    val endEase = if (totalLen > 2f && rem < endZone) {
                        kotlin.math.sin(((rem / endZone).coerceIn(0f, 1f) * (kotlin.math.PI * 0.5))).toFloat()
                    } else 1f
                    val effectiveTaper = (0.35f + taper * 0.65f).coerceIn(0.25f, 1f)
                    val taperMult = (1f - effectiveTaper * 0.62f) +
                        (effectiveTaper * 0.62f) * min(0.38f + 0.62f * startEase, 0.26f + 0.74f * endEase)

                    val velocityFactor = 1.32f - smoothedSpeed * 0.80f
                    val pressureFactor = 0.58f + smoothedPressure * 0.80f
                    val targetWidth = (stroke.strokeWidth * (velocityFactor * 0.55f + pressureFactor * 0.45f) * taperMult)
                        .coerceIn(stroke.strokeWidth * 0.18f, stroke.strokeWidth * 1.65f)
                    smoothedWidth = smoothedWidth * 0.68f + targetWidth * 0.32f

                    val endX = if (i == smoothPts.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
                    val endY = if (i == smoothPts.lastIndex) curr.y else (prev.y + curr.y) * 0.5f

                    segPath.reset()
                    segPath.moveTo(startX, startY)
                    segPath.quadTo(prev.x, prev.y, endX, endY)
                    paint.strokeWidth = smoothedWidth
                    canvas.drawPath(segPath, paint)

                    startX = endX
                    startY = endY
                }
            }

            PenType.DASHED_LINE -> {
                if (stroke.dashStyle == DashStyle.WAVY || stroke.dashStyle == DashStyle.ZIGZAG) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = applyAlpha(baseArgb, (colorAlphaFactor * 255).toInt())
                        strokeWidth = stroke.strokeWidth
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    val wavePath = if (stroke.dashStyle == DashStyle.WAVY) {
                        PathBuilder.buildAndroidWavyPath(points, stroke.strokeWidth, stroke.waveAmplitude, stroke.waveLength)
                    } else {
                        PathBuilder.buildAndroidZigzagPath(points, stroke.strokeWidth, stroke.waveAmplitude, stroke.waveLength)
                    }
                    canvas.drawPath(wavePath, paint)
                } else {
                    val intervals = PathBuilder.buildDashIntervals(stroke.strokeWidth, stroke.dashStyle, stroke.dashGapFactor)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = applyAlpha(baseArgb, (colorAlphaFactor * 255).toInt())
                        strokeWidth = stroke.strokeWidth
                        style = Paint.Style.STROKE
                        strokeCap = if (stroke.dashStyle == DashStyle.DASHED) Paint.Cap.BUTT else Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        pathEffect = DashPathEffect(intervals, 0f)
                    }
                    canvas.drawPath(buildAndroidSmoothPath(points), paint)
                }
            }

            PenType.FLUID -> {
                val smoothPts = PathBuilder.subdivideCatmullRom(points, maxOutPoints = 720)
                val n = smoothPts.size
                val cumLen = FloatArray(n)
                var totalLen = 0f
                for (i in 1 until n) {
                    totalLen += hypot(smoothPts[i].x - smoothPts[i - 1].x, smoothPts[i].y - smoothPts[i - 1].y)
                    cumLen[i] = totalLen
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseArgb, (colorAlphaFactor * 255).toInt())
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val taper = stroke.taperFactor.coerceIn(0f, 1f)
                val startZone = min(totalLen * 0.20f, stroke.strokeWidth * 3.4f).coerceAtLeast(1f)
                val endZone = min(totalLen * 0.26f, stroke.strokeWidth * 4.2f).coerceAtLeast(1f)
                var smoothedPressure = smoothPts[0].pressure.coerceIn(0.05f, 1f)
                var smoothedSpeed = 0.30f
                var smoothedWidth = stroke.strokeWidth * (1f - taper * 0.84f).coerceAtLeast(0.14f)
                var startX = smoothPts[0].x
                var startY = smoothPts[0].y
                val segPath = Path()

                for (i in 1 until n) {
                    val prev = smoothPts[i - 1]
                    val curr = smoothPts[i]
                    val s = cumLen[i]
                    val startRamp = if (totalLen > 2f && s < startZone) {
                        kotlin.math.sin(((s / startZone).coerceIn(0f, 1f) * (kotlin.math.PI * 0.5))).toFloat()
                    } else 1f
                    val rem = totalLen - s
                    val endRamp = if (totalLen > 2f && rem < endZone) {
                        kotlin.math.sin(((rem / endZone).coerceIn(0f, 1f) * (kotlin.math.PI * 0.5))).toFloat()
                    } else 1f
                    val taperMult = (1f - taper) + taper * (0.10f + 0.90f * min(startRamp, endRamp))

                    val dist = hypot(curr.x - prev.x, curr.y - prev.y)
                    val dtMs = (curr.timestamp - prev.timestamp).coerceAtLeast(1L)
                    val rawSpeed = ((dist / dtMs.toFloat()) / 2.4f).coerceIn(0f, 1f)
                    smoothedSpeed = smoothedSpeed * 0.72f + rawSpeed * 0.28f
                    smoothedPressure = smoothedPressure * 0.70f + curr.pressure.coerceIn(0.05f, 1f) * 0.30f
                    val dyn = (1.28f - smoothedSpeed * 0.58f) * (0.68f + smoothedPressure * 0.52f)
                    val targetW = (stroke.strokeWidth * dyn * taperMult)
                        .coerceIn(stroke.strokeWidth * 0.10f, stroke.strokeWidth * 1.85f)
                    smoothedWidth = smoothedWidth * 0.64f + targetW * 0.36f

                    val endX = if (i == smoothPts.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
                    val endY = if (i == smoothPts.lastIndex) curr.y else (prev.y + curr.y) * 0.5f

                    segPath.reset()
                    segPath.moveTo(startX, startY)
                    segPath.quadTo(prev.x, prev.y, endX, endY)
                    paint.strokeWidth = smoothedWidth
                    canvas.drawPath(segPath, paint)

                    startX = endX
                    startY = endY
                }
            }

            PenType.LASER -> Unit

            PenType.TECHNICAL -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.MITER
                    color = applyAlpha(baseArgb, (colorAlphaFactor * 255).toInt())
                    strokeWidth = stroke.strokeWidth
                }
                canvas.drawPath(buildAndroidSmoothPath(points), paint)
            }

            PenType.WATERCOLOR -> {
                val ribbonPath = com.inknote.app.ui.canvas.PathBuilder.buildWatercolorRibbonPath(
                    points = points,
                    baseWidth = stroke.strokeWidth,
                    seed = stroke.id.hashCode(),
                    pressureSensitivity = stroke.pressureSensitivity
                )
                com.inknote.app.ui.canvas.WatercolorTextureEngine.drawWatercolorPathArgb(
                    canvas = canvas,
                    fillPath = ribbonPath,
                    colorArgb = baseArgb,
                    strokeWidth = stroke.strokeWidth,
                    opacity = stroke.opacity.coerceIn(0.15f, 0.85f),
                    alphaMultiplier = colorAlphaFactor,
                    isDarkPaper = false
                )
            }

            PenType.CALLIGRAPHY -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.SQUARE
                    strokeJoin = Paint.Join.BEVEL
                    color = applyAlpha(baseArgb, (colorAlphaFactor * 255).toInt())
                }
                val nibRad = Math.toRadians(40.0)
                var startX = points[0].x
                var startY = points[0].y
                var smoothedW = stroke.strokeWidth * 0.7f
                val segPath = Path()
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val ang = kotlin.math.atan2((curr.y - prev.y).toDouble(), (curr.x - prev.x).toDouble())
                    val nibF = kotlin.math.abs(kotlin.math.sin(ang - nibRad)).toFloat()
                    val targetW = (stroke.strokeWidth * (0.28f + 1.02f * nibF)).coerceIn(stroke.strokeWidth * 0.22f, stroke.strokeWidth * 1.45f)
                    smoothedW = smoothedW * 0.58f + targetW * 0.42f
                    val endX = if (i == points.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
                    val endY = if (i == points.lastIndex) curr.y else (prev.y + curr.y) * 0.5f
                    segPath.reset()
                    segPath.moveTo(startX, startY)
                    segPath.quadTo(prev.x, prev.y, endX, endY)
                    paint.strokeWidth = smoothedW
                    canvas.drawPath(segPath, paint)
                    startX = endX
                    startY = endY
                }
            }

            PenType.PENCIL -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                var smoothedAlpha = 0.24f + points[0].pressure.coerceIn(0f, 1f) * 0.52f
                var startX = points[0].x
                var startY = points[0].y
                val segPath = Path()

                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val pressure = curr.pressure.coerceIn(0f, 1f)
                    smoothedAlpha = smoothedAlpha * 0.65f + (0.20f + pressure * 0.58f) * 0.35f

                    val endX = if (i == points.lastIndex) curr.x else (prev.x + curr.x) * 0.5f
                    val endY = if (i == points.lastIndex) curr.y else (prev.y + curr.y) * 0.5f

                    segPath.reset()
                    segPath.moveTo(startX, startY)
                    segPath.quadTo(prev.x, prev.y, endX, endY)
                    paint.color = applyAlpha(baseArgb, (smoothedAlpha * colorAlphaFactor * 255).toInt())
                    paint.strokeWidth = stroke.strokeWidth * (0.82f + pressure * 0.28f)
                    canvas.drawPath(segPath, paint)

                    startX = endX
                    startY = endY
                }
            }
        }
    }

    private fun decodeCompactExportBitmap(file: File, maxDim: Int): android.graphics.Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while ((bounds.outWidth / sample) > maxDim || (bounds.outHeight / sample) > maxDim) {
            sample *= 2
        }
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
        )
    }.getOrNull()

    private fun buildAndroidSmoothPath(points: List<StrokePoint>): Path {
        val path = Path()
        val first = points[0]
        path.moveTo(first.x, first.y)

        if (points.size == 2) {
            path.lineTo(points[1].x, points[1].y)
            return path
        }

        var prev = first
        for (i in 1 until points.size) {
            val curr = points[i]
            val midX = (prev.x + curr.x) * 0.5f
            val midY = (prev.y + curr.y) * 0.5f
            path.quadTo(prev.x, prev.y, midX, midY)
            prev = curr
        }

        val last = points.last()
        path.lineTo(last.x, last.y)
        return path
    }

    private fun drawTextBlock(
        canvas: Canvas,
        block: ConvertedTextBlock,
        typeface: Typeface,
        sourceDensity: Float,
        layerOpacity: Float
    ) {
        val textSizePx = block.fontSize * sourceDensity
        val baseArgb = block.color.toArgb()
        val alpha = ((AndroidColor.alpha(baseArgb) / 255f) * layerOpacity * 255).toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(baseArgb, alpha)
            textSize = textSizePx
            this.typeface = typeface
        }

        val fontMetrics = paint.fontMetrics
        val lineHeight = textSizePx * 1.22f
        val lines = wrapLinesForPdf(block.text, paint, block.boxWidth)
        val totalHeight = (lines.size.coerceAtLeast(1) * lineHeight)
        val measuredWidth = if (block.boxWidth > 0f) {
            block.boxWidth
        } else {
            lines.maxOfOrNull { paint.measureText(it) } ?: 120f
        }

        canvas.save()
        if (block.rotationDegrees != 0f) {
            val cx = block.x + measuredWidth * 0.5f
            val cy = block.y + totalHeight * 0.5f
            canvas.rotate(block.rotationDegrees, cx, cy)
        }
        val hasErased = block.erasedSegments.isNotEmpty()
        val layerSave = if (hasErased) {
            canvas.saveLayer(
                RectF(block.x - 48f, block.y - 48f, block.x + measuredWidth + 48f, block.y + totalHeight + 48f),
                null
            )
        } else -1

        val startBaselineY = block.y - fontMetrics.ascent
        lines.forEachIndexed { lineIndex, line ->
            canvas.drawText(line, block.x, startBaselineY + lineIndex * lineHeight, paint)
        }

        if (hasErased) {
            val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            for (seg in block.erasedSegments) {
                val sx = block.x + seg.fromX
                val sy = block.y + seg.fromY
                val ex = block.x + seg.toX
                val ey = block.y + seg.toY
                val strokeW = (seg.radius * 2f).coerceIn(3f, 44f)
                clearPaint.strokeWidth = strokeW
                if (hypot(ex - sx, ey - sy) < 1f) {
                    clearPaint.style = Paint.Style.FILL
                    canvas.drawCircle(sx, sy, strokeW * 0.5f, clearPaint)
                    clearPaint.style = Paint.Style.STROKE
                } else {
                    canvas.drawLine(sx, sy, ex, ey, clearPaint)
                }
            }
            canvas.restoreToCount(layerSave)
        }
        canvas.restore()
    }

    private fun drawExportImage(canvas: Canvas, img: NoteImage, layerOpacity: Float) {
        val imgFile = File(img.filePath)
        if (!imgFile.exists()) return
        val bmp = decodeCompactExportBitmap(imgFile, maxDim = 1100) ?: return
        try {
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (layerOpacity * 255).toInt().coerceIn(0, 255)
            }
            canvas.save()
            canvas.translate(img.centerX, img.centerY)
            canvas.rotate(img.rotationDegrees)
            canvas.drawBitmap(
                bmp,
                null,
                RectF(-img.width * 0.5f, -img.height * 0.5f, img.width * 0.5f, img.height * 0.5f),
                imgPaint
            )
            canvas.restore()
        } finally {
            bmp.recycle()
        }
    }

    private fun drawStudyTapeOnCanvas(canvas: Canvas, tape: NoteTape, layerOpacity: Float) {
        val dx = tape.endX - tape.startX
        val dy = tape.endY - tape.startY
        val len = hypot(dx, dy).coerceAtLeast(18f)
        val angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val halfH = tape.thicknessPx * 0.5f
        val rect = RectF(0f, -halfH, len, halfH)
        val radius = (tape.thicknessPx * 0.18f).coerceAtMost(10f)
        val baseArgb = tape.color.toArgb()

        canvas.save()
        canvas.translate(tape.startX, tape.startY)
        canvas.rotate(angleDeg)
        if (tape.isRevealed) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(baseArgb, (0.14f * layerOpacity * 255).toInt())
                style = Paint.Style.FILL
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(baseArgb, (0.75f * layerOpacity * 255).toInt())
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        } else {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(baseArgb, (0.96f * layerOpacity * 255).toInt())
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(AndroidColor.BLACK, (0.16f * layerOpacity * 255).toInt())
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
        }
        canvas.restore()
    }

    private fun wrapLinesForPdf(text: String, paint: Paint, maxWidth: Float): List<String> {
        val rawLines = text.split('\n')
        if (maxWidth <= 20f) return rawLines
        val wrapped = mutableListOf<String>()
        for (raw in rawLines) {
            if (raw.isEmpty()) {
                wrapped.add("")
                continue
            }
            val words = raw.split(' ')
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                    current = StringBuilder(candidate)
                } else {
                    wrapped.add(current.toString())
                    current = StringBuilder(word)
                }
            }
            if (current.isNotEmpty()) wrapped.add(current.toString())
        }
        return wrapped
    }

    private fun resolveTypeface(
        context: Context,
        fontFamilyName: String,
        availableFonts: List<AppFontOption>
    ): Typeface {
        val option = availableFonts.firstOrNull { it.name == fontFamilyName }
            ?: AppFontOption.BuiltInFonts.firstOrNull { it.name == fontFamilyName }

        if (option?.fontResId != null) {
            return runCatching {
                ResourcesCompat.getFont(context, option.fontResId)
            }.getOrNull() ?: Typeface.DEFAULT
        }

        if (option?.customFilePath != null) {
            val file = File(option.customFilePath)
            if (file.exists()) {
                return runCatching { Typeface.createFromFile(file) }.getOrDefault(Typeface.DEFAULT)
            }
        }

        return Typeface.DEFAULT
    }

    private fun applyAlpha(argb: Int, alpha: Int): Int {
        return AndroidColor.argb(
            alpha.coerceIn(0, 255),
            AndroidColor.red(argb),
            AndroidColor.green(argb),
            AndroidColor.blue(argb)
        )
    }
}
