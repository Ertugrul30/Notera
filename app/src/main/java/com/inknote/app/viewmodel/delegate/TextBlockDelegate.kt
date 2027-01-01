package com.inknote.app.viewmodel.delegate

import com.inknote.app.data.preferences.GridSnapStrength
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperStyle
import kotlin.math.abs
import kotlin.math.round

/**
 * R5: Metin bloğu (TextBlock) sayfa sınırı hizalama (M1), orantılı boyutlandırma
 * ve OCR / ızgara yapışma yoğunluğu (M13) hesaplarını kapsülleyen saf, test edilebilir delegate.
 */
class TextBlockDelegate {

    data class OcrLayoutResult(
        val x: Float,
        val y: Float,
        val fontSizeSp: Float,
        val boxWidth: Float
    )

    data class TransformResult(
        val x: Float,
        val y: Float,
        val fontSize: Float,
        val boxWidth: Float
    )

    /**
     * M1: Sınırlı sayfa modlarında (A4, 16:9) metin bloğunun yatay konumunu ve sarma genişliğini
     * sayfa kenar boşlukları içinde tutar; sınırsız tuvalde makul üst sınırı uygular.
     */
    fun clampHorizontalBounds(
        x: Float,
        boxWidth: Float,
        pageFormat: PageFormat,
        minWidth: Float = ConvertedTextBlock.MIN_BOX_WIDTH_PX
    ): Pair<Float, Float> {
        val margin = ConvertedTextBlock.PAGE_MARGIN_PX
        if (!pageFormat.isBounded || pageFormat.pageWidth <= 0f) {
            val clampedW = if (boxWidth > 0f) {
                boxWidth.coerceIn(minWidth, ConvertedTextBlock.MAX_BOX_WIDTH_PX)
            } else {
                0f
            }
            return x to clampedW
        }
        val pageW = pageFormat.pageWidth
        val safeMinW = minWidth.coerceAtMost((pageW - margin * 2f).coerceAtLeast(48f))
        val maxX = (pageW - margin - safeMinW).coerceAtLeast(margin)
        val clampedX = x.coerceIn(margin, maxX)
        val maxAvailableWidth = (pageW - clampedX - margin).coerceAtLeast(safeMinW)
        val clampedW = if (boxWidth > 0f) {
            boxWidth.coerceIn(safeMinW, maxAvailableWidth)
        } else {
            maxAvailableWidth
        }
        return clampedX to clampedW
    }

    /**
     * Metin kutusu sürükle/boyutlandır dönüşümünde hem sayfa sınırı korumasını (M1)
     * hem de punto sınırlarını uygular.
     */
    fun computeTransform(
        newX: Float,
        newY: Float,
        newFontSize: Float,
        newBoxWidth: Float,
        pageFormat: PageFormat
    ): TransformResult {
        val (clampedX, clampedBoxW) = clampHorizontalBounds(
            x = newX,
            boxWidth = newBoxWidth,
            pageFormat = pageFormat
        )
        return TransformResult(
            x = clampedX,
            y = if (pageFormat.isBounded) newY.coerceAtLeast(0f) else newY,
            fontSize = newFontSize.coerceIn(
                ConvertedTextBlock.MIN_FONT_SIZE_SP,
                ConvertedTextBlock.MAX_FONT_SIZE_SP
            ),
            boxWidth = clampedBoxW
        )
    }

    /**
     * Orantılı ölçekleme yardımcısı: kutu genişliği `scaleFactor` ile değiştiğinde puntoyu da
     * aynı oranda güvenli aralık içinde ölçekler.
     */
    fun computeProportionalResize(
        block: ConvertedTextBlock,
        scaleFactor: Float,
        pageFormat: PageFormat
    ): TransformResult {
        val safeScale = scaleFactor.coerceIn(0.25f, 4.0f)
        val baseWidth = if (block.boxWidth > 0f) block.boxWidth else ConvertedTextBlock.MIN_INITIAL_BOX_WIDTH_PX
        return computeTransform(
            newX = block.x,
            newY = block.y,
            newFontSize = block.fontSize * safeScale,
            newBoxWidth = baseWidth * safeScale,
            pageFormat = pageFormat
        )
    }

    /**
     * M13: OCR sonucu oluşan metin bloğunun satır taban çizgisi hizalamasını, aynı satırdaki
     * komşu bloğa oturtmayı ve Çizgili/Kareli/Noktalı kağıtta Yapışma Yoğunluğuna
     * (Zayıf / Standart / Güçlü) göre ızgara kilitlemesini hesaplar.
     */
    fun computeOcrPlacement(
        recognizedText: String,
        minX: Float,
        minY: Float,
        maxY: Float,
        strokeHeights: List<Float>,
        dominantLayerId: String,
        existingBlocks: List<ConvertedTextBlock>,
        pageFormat: PageFormat,
        paperStyle: PaperStyle,
        customLineSpacingDp: Float,
        gridSnapStrength: GridSnapStrength,
        useAutoFontSize: Boolean,
        manualFontSizeSp: Float,
        screenDensity: Float
    ): OcrLayoutResult {
        val density = screenDensity.coerceAtLeast(0.5f)
        val boxHeightPx = (maxY - minY).coerceAtLeast(28f)
        val lineCount = recognizedText.count { it == '\n' } + 1
        val medianStrokeH = if (strokeHeights.isNotEmpty()) {
            strokeHeights.sorted()[strokeHeights.size / 2]
        } else {
            boxHeightPx / lineCount
        }
        val effectiveLinePx = ((boxHeightPx / lineCount) * 0.55f + medianStrokeH * 0.45f).coerceAtLeast(22f)
        val perLineHeightDp = effectiveLinePx / density
        val computedFontSizeSp = if (useAutoFontSize) {
            (perLineHeightDp * 0.68f).coerceIn(16f, 48f)
        } else {
            manualFontSizeSp
        }

        val renderedLineHWorld = computedFontSizeSp * density * 1.20f
        val totalTextHWorld = renderedLineHWorld * lineCount
        val padOffsetY = 2f * density
        var finalFontSizeSp = computedFontSizeSp
        var alignedY = (maxY - totalTextHWorld * 0.90f - padOffsetY).coerceAtLeast(minY - padOffsetY)

        val sameLineNeighbor = existingBlocks.lastOrNull { existing ->
            existing.layerId == dominantLayerId &&
                abs(existing.y - alignedY) <= renderedLineHWorld * 0.85f &&
                minX >= existing.x - 40f &&
                minX <= existing.x + 650f
        }
        if (sameLineNeighbor != null) {
            alignedY = sameLineNeighbor.y
            if (useAutoFontSize) {
                finalFontSizeSp = sameLineNeighbor.fontSize
            }
        } else {
            val spacingWorldPx = customLineSpacingDp * density
            val supportsLineSnap = paperStyle == PaperStyle.LINED ||
                paperStyle == PaperStyle.GRID ||
                paperStyle == PaperStyle.DOTTED ||
                paperStyle == PaperStyle.CORNELL ||
                paperStyle == PaperStyle.CORNELL_GRID ||
                paperStyle == PaperStyle.ENGINEERING_GRID
            if (supportsLineSnap && spacingWorldPx > 8f) {
                val targetBaselineY = maxY
                val nearestLineY = round(targetBaselineY / spacingWorldPx) * spacingWorldPx
                val distToLine = abs(targetBaselineY - nearestLineY)

                when (gridSnapStrength) {
                    GridSnapStrength.WEAK -> {
                        if (distToLine <= spacingWorldPx * 0.30f) {
                            val snappedY = nearestLineY - totalTextHWorld * 0.86f - padOffsetY
                            alignedY = alignedY + (snappedY - alignedY) * 0.60f
                        }
                    }
                    GridSnapStrength.STANDARD -> {
                        if (distToLine <= spacingWorldPx * 0.55f) {
                            alignedY = nearestLineY - totalTextHWorld * 0.86f - padOffsetY
                        }
                    }
                    GridSnapStrength.STRONG -> {
                        if (useAutoFontSize) {
                            finalFontSizeSp = (customLineSpacingDp * 0.62f).coerceIn(14f, 48f)
                        }
                        val snappedLineHWorld = finalFontSizeSp * density * 1.20f
                        val snappedTotalHWorld = snappedLineHWorld * lineCount
                        alignedY = nearestLineY - snappedTotalHWorld * 0.86f - padOffsetY
                    }
                }
            }
        }

        val rawX = (minX - 4f * density).coerceAtLeast(0f)
        val (clampedX, clampedBoxWidth) = clampHorizontalBounds(
            x = rawX,
            boxWidth = 0f,
            pageFormat = pageFormat,
            minWidth = ConvertedTextBlock.MIN_INITIAL_BOX_WIDTH_PX
        )

        return OcrLayoutResult(
            x = clampedX,
            y = alignedY.coerceAtLeast(0f),
            fontSizeSp = finalFontSizeSp,
            boxWidth = clampedBoxWidth
        )
    }
}
