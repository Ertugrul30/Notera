package com.inknote.app.viewmodel.delegate

import androidx.compose.ui.graphics.Color
import com.inknote.app.data.preferences.GridSnapStrength
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * R7: TextBlockDelegate birim testleri — sayfa sınırı taşma koruması (M1),
 * orantılı ölçekleme ve ızgara yapışma yoğunluğu (M13).
 */
class TextBlockDelegateTest {

    private val delegate = TextBlockDelegate()

    @Test
    fun boundedPageClampsOverflowingRightAndLeftPositions() {
        val pageFormat = PageFormat.A4_PORTRAIT
        val margin = ConvertedTextBlock.PAGE_MARGIN_PX

        // Sol kenar taşması -> margin'e sabitlenir
        val (leftX, leftW) = delegate.clampHorizontalBounds(
            x = -200f,
            boxWidth = 400f,
            pageFormat = pageFormat
        )
        assertEquals(margin, leftX, 0.01f)
        assertTrue(leftX + leftW <= pageFormat.pageWidth - margin + 0.01f)

        // Sağ kenar taşması -> sayfa içine çekilir ve genişlik sığdırılır
        val (rightX, rightW) = delegate.clampHorizontalBounds(
            x = pageFormat.pageWidth + 500f,
            boxWidth = 600f,
            pageFormat = pageFormat
        )
        assertTrue(rightX >= margin)
        assertTrue(rightX + rightW <= pageFormat.pageWidth - margin + 0.01f)
    }

    @Test
    fun infiniteCanvasAllowsFreeXAndClampsMaxWidth() {
        val (x, w) = delegate.clampHorizontalBounds(
            x = -450f,
            boxWidth = 9999f,
            pageFormat = PageFormat.INFINITE
        )
        assertEquals(-450f, x, 0.01f)
        assertEquals(ConvertedTextBlock.MAX_BOX_WIDTH_PX, w, 0.01f)
    }

    @Test
    fun proportionalResizeScalesFontAndWidthWithinPageBounds() {
        val block = ConvertedTextBlock(
            id = "b1",
            text = "Test",
            x = 100f,
            y = 120f,
            fontSize = 20f,
            fontFamilyName = "SYSTEM_SANS",
            color = Color.Black,
            boxWidth = 300f
        )

        val resized = delegate.computeProportionalResize(
            block = block,
            scaleFactor = 1.5f,
            pageFormat = PageFormat.A4_PORTRAIT
        )
        assertEquals(30f, resized.fontSize, 0.01f)
        assertEquals(450f, resized.boxWidth, 0.01f)

        // Aşırı büyük ölçeklemede punto MAX_FONT_SIZE_SP sınırını aşmaz ve kutu sayfadan taşmaz
        val huge = delegate.computeProportionalResize(
            block = block,
            scaleFactor = 10f,
            pageFormat = PageFormat.A4_PORTRAIT
        )
        assertTrue(huge.fontSize <= ConvertedTextBlock.MAX_FONT_SIZE_SP)
        assertTrue(huge.x + huge.boxWidth <= PageFormat.A4_PORTRAIT.pageWidth - ConvertedTextBlock.PAGE_MARGIN_PX + 0.01f)
    }

    @Test
    fun gridSnapStrengthControlsOcrVerticalAlignmentAndFontSize() {
        // Satır aralığı = 32dp * density 2.0 = 64px; en yakın satır çizgisi y = 320px
        val density = 2f
        val spacingDp = 32f
        // maxY = 304 -> en yakın çizgi 320'ye uzaklık = 16px (0.25 * spacingWorldPx <= 0.30)
        val weak = delegate.computeOcrPlacement(
            recognizedText = "Notera",
            minX = 80f,
            minY = 260f,
            maxY = 304f,
            strokeHeights = listOf(44f),
            dominantLayerId = CanvasLayer.DEFAULT_LAYER_ID,
            existingBlocks = emptyList(),
            pageFormat = PageFormat.A4_PORTRAIT,
            paperStyle = PaperStyle.LINED,
            customLineSpacingDp = spacingDp,
            gridSnapStrength = GridSnapStrength.WEAK,
            useAutoFontSize = true,
            manualFontSizeSp = 22f,
            screenDensity = density
        )

        val standard = delegate.computeOcrPlacement(
            recognizedText = "Notera",
            minX = 80f,
            minY = 260f,
            maxY = 304f,
            strokeHeights = listOf(44f),
            dominantLayerId = CanvasLayer.DEFAULT_LAYER_ID,
            existingBlocks = emptyList(),
            pageFormat = PageFormat.A4_PORTRAIT,
            paperStyle = PaperStyle.LINED,
            customLineSpacingDp = spacingDp,
            gridSnapStrength = GridSnapStrength.STANDARD,
            useAutoFontSize = true,
            manualFontSizeSp = 22f,
            screenDensity = density
        )

        val strong = delegate.computeOcrPlacement(
            recognizedText = "Notera",
            minX = 80f,
            minY = 260f,
            maxY = 304f,
            strokeHeights = listOf(44f),
            dominantLayerId = CanvasLayer.DEFAULT_LAYER_ID,
            existingBlocks = emptyList(),
            pageFormat = PageFormat.A4_PORTRAIT,
            paperStyle = PaperStyle.LINED,
            customLineSpacingDp = spacingDp,
            gridSnapStrength = GridSnapStrength.STRONG,
            useAutoFontSize = true,
            manualFontSizeSp = 22f,
            screenDensity = density
        )

        // STRONG modunda otomatik punto satır aralığının %62'sine sabitlenir (32 * 0.62 = 19.84sp)
        assertEquals(spacingDp * 0.62f, strong.fontSizeSp, 0.05f)
        // WEAK ve STANDARD aynı puntoyu korur ama STANDARD çizgiye daha tam oturur
        assertEquals(weak.fontSizeSp, standard.fontSizeSp, 0.01f)
        assertTrue(abs(standard.y - weak.y) > 0.5f)
    }
}
