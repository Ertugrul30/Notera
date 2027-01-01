package com.inknote.app.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import kotlin.math.floor

/**
 * Sınırsız Tuval (`PageFormat.INFINITE`) için yakınlaştırma ve kaydırma ile uyumlu
 * sonsuz vektörel kağıt arka planı çizer.
 */
fun DrawScope.drawInfinitePaperBackground(
    paperStyle: PaperStyle,
    paperTheme: PaperTheme,
    spacingDp: Dp,
    showMarginLine: Boolean,
    transform: CanvasTransformState
) {
    drawRect(color = paperTheme.backgroundColor)
    if (paperStyle == PaperStyle.BLANK) return

    val worldSpacing = spacingDp.toPx().coerceAtLeast(16f)
    val screenSpacing = worldSpacing * transform.scale
    if (screenSpacing < 6f) return

    val lineStrokePx = (1.dp.toPx()).coerceAtLeast(1f)
    val width = size.width
    val height = size.height

    val worldLeft = -transform.offsetX / transform.scale
    val worldTop = -transform.offsetY / transform.scale
    val worldRight = (width - transform.offsetX) / transform.scale
    val worldBottom = (height - transform.offsetY) / transform.scale

    val startCol = floor(worldLeft / worldSpacing).toInt()
    val endCol = floor(worldRight / worldSpacing).toInt() + 1
    val startRow = floor(worldTop / worldSpacing).toInt()
    val endRow = floor(worldBottom / worldSpacing).toInt() + 1

    when (paperStyle) {
        PaperStyle.BLANK -> Unit

        PaperStyle.LINED -> {
            for (row in startRow..endRow) {
                val screenY = row * worldSpacing * transform.scale + transform.offsetY
                if (screenY in -2f..(height + 2f)) {
                    drawLine(
                        color = paperTheme.lineColor,
                        start = Offset(0f, screenY),
                        end = Offset(width, screenY),
                        strokeWidth = lineStrokePx
                    )
                }
            }
            if (showMarginLine) {
                val screenMarginX = 56.dp.toPx() * transform.scale + transform.offsetX
                if (screenMarginX in 0f..width) {
                    drawLine(
                        color = paperTheme.marginLineColor,
                        start = Offset(screenMarginX, 0f),
                        end = Offset(screenMarginX, height),
                        strokeWidth = 1.3.dp.toPx()
                    )
                }
            }
        }

        PaperStyle.GRID -> {
            val linePts = ArrayList<Offset>((endCol - startCol + endRow - startRow + 4).coerceAtLeast(16) * 2)
            for (col in startCol..endCol) {
                val screenX = col * worldSpacing * transform.scale + transform.offsetX
                if (screenX in -2f..(width + 2f)) {
                    linePts.add(Offset(screenX, 0f))
                    linePts.add(Offset(screenX, height))
                }
            }
            for (row in startRow..endRow) {
                val screenY = row * worldSpacing * transform.scale + transform.offsetY
                if (screenY in -2f..(height + 2f)) {
                    linePts.add(Offset(0f, screenY))
                    linePts.add(Offset(width, screenY))
                }
            }
            if (linePts.isNotEmpty()) {
                drawPoints(
                    points = linePts,
                    pointMode = PointMode.Lines,
                    color = paperTheme.lineColor,
                    strokeWidth = lineStrokePx
                )
            }
        }

        PaperStyle.DOTTED -> {
            val dotRadius = (1.4.dp.toPx() * transform.scale).coerceIn(1f, 4.5f)
            val cols = (endCol - startCol + 1).coerceAtLeast(0)
            val rows = (endRow - startRow + 1).coerceAtLeast(0)
            val dotPts = ArrayList<Offset>((cols * rows).coerceAtMost(12000))
            for (row in startRow..endRow) {
                val screenY = row * worldSpacing * transform.scale + transform.offsetY
                if (screenY !in -dotRadius..(height + dotRadius)) continue
                for (col in startCol..endCol) {
                    val screenX = col * worldSpacing * transform.scale + transform.offsetX
                    if (screenX !in -dotRadius..(width + dotRadius)) continue
                    dotPts.add(Offset(screenX, screenY))
                }
            }
            if (dotPts.isNotEmpty()) {
                drawPoints(
                    points = dotPts,
                    pointMode = PointMode.Points,
                    color = paperTheme.lineColor,
                    strokeWidth = dotRadius * 2f,
                    cap = StrokeCap.Round
                )
            }
        }

        PaperStyle.CORNELL -> {
            for (row in startRow..endRow) {
                val screenY = row * worldSpacing * transform.scale + transform.offsetY
                if (screenY in -2f..(height + 2f)) {
                    drawLine(paperTheme.lineColor, Offset(0f, screenY), Offset(width, screenY), lineStrokePx)
                }
            }
            // Dünya koordinatına kilitli Cornell kenar boşluğu çizgisi (zoom/pan ile kaymaz)
            val worldCueX = 220.dp.toPx()
            val screenCueX = worldCueX * transform.scale + transform.offsetX
            if (screenCueX in -2f..(width + 2f)) {
                drawLine(paperTheme.marginLineColor, Offset(screenCueX, 0f), Offset(screenCueX, height), 1.6.dp.toPx())
            }
        }

        PaperStyle.WEEKLY_PLANNER -> {
            // Dünya koordinatına kilitli haftalık sütun çizgileri
            val worldColW = 240.dp.toPx()
            val startPlanCol = floor(worldLeft / worldColW).toInt()
            val endPlanCol = floor(worldRight / worldColW).toInt() + 1
            for (col in startPlanCol..endPlanCol) {
                val screenX = col * worldColW * transform.scale + transform.offsetX
                if (screenX in -2f..(width + 2f)) {
                    drawLine(paperTheme.marginLineColor, Offset(screenX, 0f), Offset(screenX, height), 1.4.dp.toPx())
                }
            }
            for (row in startRow..endRow) {
                val screenY = row * worldSpacing * transform.scale + transform.offsetY
                if (screenY in -2f..(height + 2f)) {
                    drawLine(paperTheme.lineColor, Offset(0f, screenY), Offset(width, screenY), lineStrokePx)
                }
            }
        }

        PaperStyle.MUSIC_STAFF -> {
            // Dünya koordinatına kilitli 5'li porte grupları
            val worldStaffStep = worldSpacing * 0.34f
            val worldGroupGap = worldStaffStep * 8.5f
            val startGroup = floor(worldTop / worldGroupGap).toInt() - 1
            val endGroup = floor(worldBottom / worldGroupGap).toInt() + 1
            for (group in startGroup..endGroup) {
                val groupTopWorld = group * worldGroupGap
                for (s in 0 until 5) {
                    val ly = (groupTopWorld + s * worldStaffStep) * transform.scale + transform.offsetY
                    if (ly in -2f..(height + 2f)) {
                        drawLine(paperTheme.lineColor, Offset(0f, ly), Offset(width, ly), lineStrokePx)
                    }
                }
            }
        }

        PaperStyle.ISOMETRIC -> {
            // Dünya koordinatına kilitli yatay + 60° / 120° izometrik 3D ızgara
            val tan30 = 0.57735027f
            val worldDy = worldSpacing
            val worldDx = worldSpacing * 1.1547005f
            val screenDy = worldDy * transform.scale
            if (screenDy >= 6f) {
                val isoStartRow = floor(worldTop / worldDy).toInt()
                val isoEndRow = floor(worldBottom / worldDy).toInt() + 1
                for (row in isoStartRow..isoEndRow) {
                    val sy = row * worldDy * transform.scale + transform.offsetY
                    if (sy in -2f..(height + 2f)) {
                        drawLine(paperTheme.lineColor, Offset(0f, sy), Offset(width, sy), lineStrokePx)
                    }
                }
                val worldHeightSpan = (worldBottom - worldTop) * tan30
                // +60° çizgileri: x - y * tan30 = k * worldDx
                val minK1 = floor((worldLeft - worldBottom * tan30) / worldDx).toInt() - 1
                val maxK1 = floor((worldRight - worldTop * tan30) / worldDx).toInt() + 1
                for (k in minK1..maxK1) {
                    val xAtTop = (k * worldDx + worldTop * tan30) * transform.scale + transform.offsetX
                    val xAtBottom = xAtTop + worldHeightSpan * transform.scale
                    drawLine(paperTheme.lineColor, Offset(xAtTop, 0f), Offset(xAtBottom, height), lineStrokePx)
                }
                // -60° çizgileri: x + y * tan30 = k * worldDx
                val minK2 = floor((worldLeft + worldTop * tan30) / worldDx).toInt() - 1
                val maxK2 = floor((worldRight + worldBottom * tan30) / worldDx).toInt() + 1
                for (k in minK2..maxK2) {
                    val xAtTop = (k * worldDx - worldTop * tan30) * transform.scale + transform.offsetX
                    val xAtBottom = xAtTop - worldHeightSpan * transform.scale
                    drawLine(paperTheme.lineColor, Offset(xAtTop, 0f), Offset(xAtBottom, height), lineStrokePx)
                }
            }
        }

        PaperStyle.DAILY_PLANNER, PaperStyle.MEETING_NOTES -> {
            for (row in startRow..endRow) {
                val screenY = row * worldSpacing * transform.scale + transform.offsetY
                if (screenY in -2f..(height + 2f)) {
                    drawLine(paperTheme.lineColor, Offset(0f, screenY), Offset(width, screenY), lineStrokePx)
                }
            }
            val splitX = (if (paperStyle == PaperStyle.DAILY_PLANNER) 300.dp.toPx() else 260.dp.toPx()) * transform.scale + transform.offsetX
            if (splitX in -2f..(width + 2f)) {
                drawLine(paperTheme.marginLineColor, Offset(splitX, 0f), Offset(splitX, height), 1.6.dp.toPx())
            }
        }

        PaperStyle.TWO_COLUMN, PaperStyle.THREE_COLUMN -> {
            for (row in startRow..endRow) {
                val screenY = row * worldSpacing * transform.scale + transform.offsetY
                if (screenY in -2f..(height + 2f)) {
                    drawLine(paperTheme.lineColor, Offset(0f, screenY), Offset(width, screenY), lineStrokePx)
                }
            }
            val worldColStep = (if (paperStyle == PaperStyle.THREE_COLUMN) 280.dp else 420.dp).toPx()
            val sc = floor(worldLeft / worldColStep).toInt()
            val ec = floor(worldRight / worldColStep).toInt() + 1
            for (col in sc..ec) {
                val sx = col * worldColStep * transform.scale + transform.offsetX
                if (sx in -2f..(width + 2f)) {
                    drawLine(paperTheme.marginLineColor, Offset(sx, 0f), Offset(sx, height), 1.5.dp.toPx())
                }
            }
        }

        PaperStyle.CORNELL_GRID -> {
            val linePts = ArrayList<Offset>((endCol - startCol + endRow - startRow + 4).coerceAtLeast(16) * 2)
            for (col in startCol..endCol) {
                val sx = col * worldSpacing * transform.scale + transform.offsetX
                if (sx in -2f..(width + 2f)) {
                    linePts.add(Offset(sx, 0f))
                    linePts.add(Offset(sx, height))
                }
            }
            for (row in startRow..endRow) {
                val sy = row * worldSpacing * transform.scale + transform.offsetY
                if (sy in -2f..(height + 2f)) {
                    linePts.add(Offset(0f, sy))
                    linePts.add(Offset(width, sy))
                }
            }
            if (linePts.isNotEmpty()) {
                drawPoints(linePts, PointMode.Lines, paperTheme.lineColor, strokeWidth = lineStrokePx)
            }
            val cueX = 240.dp.toPx() * transform.scale + transform.offsetX
            if (cueX in -4f..(width + 4f)) {
                drawLine(paperTheme.marginLineColor, Offset(cueX, 0f), Offset(cueX, height), 2.dp.toPx())
            }
        }

        PaperStyle.ENGINEERING_GRID -> {
            val fineWorld = worldSpacing * 0.5f
            if (fineWorld * transform.scale >= 6f) {
                val sCol = floor(worldLeft / fineWorld).toInt()
                val eCol = floor(worldRight / fineWorld).toInt() + 1
                val sRow = floor(worldTop / fineWorld).toInt()
                val eRow = floor(worldBottom / fineWorld).toInt() + 1
                for (col in sCol..eCol) {
                    val sx = col * fineWorld * transform.scale + transform.offsetX
                    if (sx in -2f..(width + 2f)) {
                        val major = col % 5 == 0
                        drawLine(
                            if (major) paperTheme.marginLineColor else paperTheme.lineColor,
                            Offset(sx, 0f), Offset(sx, height),
                            if (major) lineStrokePx * 1.5f else lineStrokePx * 0.75f
                        )
                    }
                }
                for (row in sRow..eRow) {
                    val sy = row * fineWorld * transform.scale + transform.offsetY
                    if (sy in -2f..(height + 2f)) {
                        val major = row % 5 == 0
                        drawLine(
                            if (major) paperTheme.marginLineColor else paperTheme.lineColor,
                            Offset(0f, sy), Offset(width, sy),
                            if (major) lineStrokePx * 1.5f else lineStrokePx * 0.75f
                        )
                    }
                }
            }
        }
    }
}

/**
 * Sınırlı sayfa formatları (`A4_PORTRAIT`, `WIDESCREEN_16_9`) için dünya koordinatlarında
 * gölgeli bir sayfa kartı ve içindeki kağıt çizgilerini çizer.
 */
fun DrawScope.drawBoundedPagePaper(
    pageTop: Float,
    pageWidth: Float,
    pageHeight: Float,
    paperStyle: PaperStyle,
    paperTheme: PaperTheme,
    spacingPx: Float,
    marginOffsetPx: Float,
    showMarginLine: Boolean,
    zoomScale: Float = 1f
) {
    // Yumuşak kart gölgesi
    drawRoundRect(
        color = Color.Black.copy(alpha = if (paperTheme.isDark) 0.45f else 0.12f),
        topLeft = Offset(6f, pageTop + 10f),
        size = Size(pageWidth, pageHeight),
        cornerRadius = CornerRadius(6f, 6f)
    )

    // Kağıt zemini
    drawRect(
        color = paperTheme.backgroundColor,
        topLeft = Offset(0f, pageTop),
        size = Size(pageWidth, pageHeight)
    )

    if (paperStyle == PaperStyle.BLANK) return

    val safeSpacing = spacingPx.coerceAtLeast(16f)
    val safeZoom = zoomScale.coerceAtLeast(0.25f)
    // Yüksek yakınlaştırmada (%800–%1000) kağıt çizgilerinin kalın gri şeritlere dönüşmesini engelle
    val lineStrokePx = 1.8f.coerceAtMost(1.8f / safeZoom)
    val marginStrokePx = 2.4f.coerceAtMost(2.4f / safeZoom)
    val mediumStrokePx = 2.2f.coerceAtMost(2.2f / safeZoom)
    val thinAccentStrokePx = 2.0f.coerceAtMost(2.0f / safeZoom)
    val cornellGridStrokePx = 2.6f.coerceAtMost(2.6f / safeZoom)
    val heavyStrokePx = 3.0f.coerceAtMost(2.8f / safeZoom)

    clipRect(
        left = 0f,
        top = pageTop,
        right = pageWidth,
        bottom = pageTop + pageHeight
    ) {
        when (paperStyle) {
            PaperStyle.BLANK -> Unit
            PaperStyle.LINED -> {
                val linePts = ArrayList<Offset>(((pageHeight / safeSpacing).toInt() + 2) * 2)
                var y = pageTop + safeSpacing
                while (y < pageTop + pageHeight) {
                    linePts.add(Offset(0f, y))
                    linePts.add(Offset(pageWidth, y))
                    y += safeSpacing
                }
                if (linePts.isNotEmpty()) {
                    drawPoints(
                        points = linePts,
                        pointMode = PointMode.Lines,
                        color = paperTheme.lineColor,
                        strokeWidth = lineStrokePx
                    )
                }
                if (showMarginLine && marginOffsetPx < pageWidth) {
                    drawLine(
                        color = paperTheme.marginLineColor,
                        start = Offset(marginOffsetPx, pageTop),
                        end = Offset(marginOffsetPx, pageTop + pageHeight),
                        strokeWidth = marginStrokePx
                    )
                }
            }
            PaperStyle.GRID -> {
                val estLines = ((pageWidth / safeSpacing).toInt() + (pageHeight / safeSpacing).toInt() + 4) * 2
                val linePts = ArrayList<Offset>(estLines)
                var x = safeSpacing
                while (x < pageWidth) {
                    linePts.add(Offset(x, pageTop))
                    linePts.add(Offset(x, pageTop + pageHeight))
                    x += safeSpacing
                }
                var y = pageTop + safeSpacing
                while (y < pageTop + pageHeight) {
                    linePts.add(Offset(0f, y))
                    linePts.add(Offset(pageWidth, y))
                    y += safeSpacing
                }
                if (linePts.isNotEmpty()) {
                    drawPoints(
                        points = linePts,
                        pointMode = PointMode.Lines,
                        color = paperTheme.lineColor,
                        strokeWidth = lineStrokePx
                    )
                }
            }
            PaperStyle.DOTTED -> {
                val dotRadius = 2.6f.coerceAtMost(2.8f / safeZoom)
                val estDots = ((pageWidth / safeSpacing).toInt() + 1) * ((pageHeight / safeSpacing).toInt() + 1)
                val dotPts = ArrayList<Offset>(estDots.coerceAtMost(12000))
                var y = pageTop + safeSpacing
                while (y < pageTop + pageHeight) {
                    var x = safeSpacing
                    while (x < pageWidth) {
                        dotPts.add(Offset(x, y))
                        x += safeSpacing
                    }
                    y += safeSpacing
                }
                if (dotPts.isNotEmpty()) {
                    drawPoints(
                        points = dotPts,
                        pointMode = PointMode.Points,
                        color = paperTheme.lineColor,
                        strokeWidth = dotRadius * 2f,
                        cap = StrokeCap.Round
                    )
                }
            }

            PaperStyle.CORNELL -> {
                val headerBottom = pageTop + pageHeight * 0.11f
                val summaryTop = pageTop + pageHeight * 0.84f
                val cueRight = pageWidth * 0.28f
                // Ana not satırları (başlık ile özet arasında)
                var y = headerBottom + safeSpacing
                while (y < summaryTop) {
                    drawLine(paperTheme.lineColor, Offset(0f, y), Offset(pageWidth, y), lineStrokePx)
                    y += safeSpacing
                }
                // Özet satırları
                y = summaryTop + safeSpacing
                while (y < pageTop + pageHeight) {
                    drawLine(paperTheme.lineColor, Offset(0f, y), Offset(pageWidth, y), lineStrokePx)
                    y += safeSpacing
                }
                // Cornell bölme çizgileri (Başlık altı, İpucu sütunu, Özet üstü)
                drawLine(paperTheme.marginLineColor, Offset(0f, headerBottom), Offset(pageWidth, headerBottom), heavyStrokePx)
                drawLine(paperTheme.marginLineColor, Offset(cueRight, headerBottom), Offset(cueRight, summaryTop), heavyStrokePx)
                drawLine(paperTheme.marginLineColor, Offset(0f, summaryTop), Offset(pageWidth, summaryTop), heavyStrokePx)
            }

            PaperStyle.WEEKLY_PLANNER -> {
                val pad = pageWidth * 0.04f
                val headerH = pageHeight * 0.08f
                val gridTop = pageTop + headerH
                val gridH = pageHeight - headerH - pad
                val colW = (pageWidth - pad * 2f) / 2f
                val rowH = gridH / 4f
                // Üst başlık ayracı
                drawLine(paperTheme.marginLineColor, Offset(pad, gridTop), Offset(pageWidth - pad, gridTop), heavyStrokePx)
                // 2 sütun × 4 satır (7 gün + Notlar kutusu)
                for (r in 0..4) {
                    val ry = gridTop + r * rowH
                    drawLine(paperTheme.marginLineColor, Offset(pad, ry), Offset(pageWidth - pad, ry), marginStrokePx)
                }
                for (c in 0..2) {
                    val cx = pad + c * colW
                    drawLine(paperTheme.marginLineColor, Offset(cx, gridTop), Offset(cx, gridTop + gridH), marginStrokePx)
                }
                // Her kutu içi ince satır çizgileri
                for (r in 0 until 4) {
                    var ly = gridTop + r * rowH + safeSpacing * 1.4f
                    val boxBottom = gridTop + (r + 1) * rowH - 8f
                    while (ly < boxBottom) {
                        drawLine(paperTheme.lineColor, Offset(pad + 10f, ly), Offset(pageWidth - pad - 10f, ly), lineStrokePx)
                        ly += safeSpacing
                    }
                }
            }

            PaperStyle.MUSIC_STAFF -> {
                val padX = pageWidth * 0.055f
                val staffStep = (safeSpacing * 0.36f).coerceIn(10f, 22f)
                val groupGap = staffStep * 8.5f
                var y = pageTop + safeSpacing * 2.2f
                while (y + staffStep * 4f < pageTop + pageHeight - safeSpacing) {
                    for (s in 0 until 5) {
                        val ly = y + s * staffStep
                        drawLine(paperTheme.lineColor, Offset(padX, ly), Offset(pageWidth - padX, ly), thinAccentStrokePx)
                    }
                    // Sol/sağ ölçü başı-sonu dikey çubukları
                    drawLine(paperTheme.marginLineColor, Offset(padX, y), Offset(padX, y + staffStep * 4f), marginStrokePx)
                    drawLine(paperTheme.marginLineColor, Offset(pageWidth - padX, y), Offset(pageWidth - padX, y + staffStep * 4f), marginStrokePx)
                    y += groupGap
                }
            }

            PaperStyle.ISOMETRIC -> {
                val tan30 = 0.57735027f
                val dx = safeSpacing * 1.1547f
                var x = -pageHeight * tan30
                while (x < pageWidth + pageHeight * tan30) {
                    drawLine(
                        paperTheme.lineColor,
                        Offset(x, pageTop),
                        Offset(x + pageHeight * tan30, pageTop + pageHeight),
                        lineStrokePx
                    )
                    drawLine(
                        paperTheme.lineColor,
                        Offset(x, pageTop),
                        Offset(x - pageHeight * tan30, pageTop + pageHeight),
                        lineStrokePx
                    )
                    x += dx
                }
                var y = pageTop + safeSpacing
                while (y < pageTop + pageHeight) {
                    drawLine(paperTheme.lineColor, Offset(0f, y), Offset(pageWidth, y), lineStrokePx)
                    y += safeSpacing
                }
            }

            PaperStyle.DAILY_PLANNER -> {
                val headerY = pageTop + pageHeight * 0.11f
                drawLine(paperTheme.marginLineColor, Offset(0f, headerY), Offset(pageWidth, headerY), marginStrokePx)
                val splitX = pageWidth * 0.36f
                drawLine(paperTheme.marginLineColor, Offset(splitX, headerY), Offset(splitX, pageTop + pageHeight), thinAccentStrokePx)
                var y = headerY + safeSpacing
                while (y < pageTop + pageHeight) {
                    drawLine(paperTheme.lineColor, Offset(0f, y), Offset(pageWidth, y), lineStrokePx)
                    y += safeSpacing
                }
            }

            PaperStyle.MEETING_NOTES -> {
                val headerY = pageTop + pageHeight * 0.14f
                val actionY = pageTop + pageHeight * 0.80f
                drawLine(paperTheme.marginLineColor, Offset(0f, headerY), Offset(pageWidth, headerY), marginStrokePx)
                drawLine(paperTheme.marginLineColor, Offset(0f, actionY), Offset(pageWidth, actionY), marginStrokePx)
                var y = headerY + safeSpacing
                while (y < pageTop + pageHeight) {
                    drawLine(paperTheme.lineColor, Offset(0f, y), Offset(pageWidth, y), lineStrokePx)
                    y += safeSpacing
                }
            }

            PaperStyle.TWO_COLUMN -> {
                val midX = pageWidth * 0.5f
                drawLine(paperTheme.marginLineColor, Offset(midX, pageTop), Offset(midX, pageTop + pageHeight), mediumStrokePx)
                var y = pageTop + safeSpacing
                while (y < pageTop + pageHeight) {
                    drawLine(paperTheme.lineColor, Offset(0f, y), Offset(pageWidth, y), lineStrokePx)
                    y += safeSpacing
                }
            }

            PaperStyle.THREE_COLUMN -> {
                val col1 = pageWidth / 3f
                val col2 = pageWidth * (2f / 3f)
                drawLine(paperTheme.marginLineColor, Offset(col1, pageTop), Offset(col1, pageTop + pageHeight), mediumStrokePx)
                drawLine(paperTheme.marginLineColor, Offset(col2, pageTop), Offset(col2, pageTop + pageHeight), mediumStrokePx)
                var y = pageTop + safeSpacing
                while (y < pageTop + pageHeight) {
                    drawLine(paperTheme.lineColor, Offset(0f, y), Offset(pageWidth, y), lineStrokePx)
                    y += safeSpacing
                }
            }

            PaperStyle.CORNELL_GRID -> {
                val headerY = pageTop + pageHeight * 0.11f
                val summaryY = pageTop + pageHeight * 0.82f
                val cueX = pageWidth * 0.28f
                val estLines = ((pageWidth / safeSpacing).toInt() + (pageHeight / safeSpacing).toInt() + 4) * 2
                val linePts = ArrayList<Offset>(estLines)
                var x = safeSpacing
                while (x < pageWidth) {
                    linePts.add(Offset(x, headerY))
                    linePts.add(Offset(x, summaryY))
                    x += safeSpacing
                }
                var y = headerY + safeSpacing
                while (y < summaryY) {
                    linePts.add(Offset(0f, y))
                    linePts.add(Offset(pageWidth, y))
                    y += safeSpacing
                }
                if (linePts.isNotEmpty()) {
                    drawPoints(linePts, PointMode.Lines, paperTheme.lineColor, strokeWidth = lineStrokePx)
                }
                drawLine(paperTheme.marginLineColor, Offset(0f, headerY), Offset(pageWidth, headerY), cornellGridStrokePx)
                drawLine(paperTheme.marginLineColor, Offset(0f, summaryY), Offset(pageWidth, summaryY), cornellGridStrokePx)
                drawLine(paperTheme.marginLineColor, Offset(cueX, headerY), Offset(cueX, summaryY), cornellGridStrokePx)
            }

            PaperStyle.ENGINEERING_GRID -> {
                val fine = (safeSpacing * 0.5f).coerceAtLeast(10f)
                var col = 1
                var x = fine
                while (x < pageWidth) {
                    val major = col % 5 == 0
                    drawLine(
                        if (major) paperTheme.marginLineColor else paperTheme.lineColor,
                        Offset(x, pageTop), Offset(x, pageTop + pageHeight),
                        if (major) thinAccentStrokePx else lineStrokePx * 0.75f
                    )
                    x += fine; col++
                }
                var row = 1
                var y = pageTop + fine
                while (y < pageTop + pageHeight) {
                    val major = row % 5 == 0
                    drawLine(
                        if (major) paperTheme.marginLineColor else paperTheme.lineColor,
                        Offset(0f, y), Offset(pageWidth, y),
                        if (major) thinAccentStrokePx else lineStrokePx * 0.75f
                    )
                    y += fine; row++
                }
            }
        }
    }
}
