package com.inknote.app.viewmodel.delegate

import androidx.compose.ui.graphics.Color
import com.inknote.app.data.preferences.GridSnapStrength
import com.inknote.app.model.CanvasAction
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.IndexedStroke
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PenType
import com.inknote.app.model.StrokePoint
import com.inknote.app.recognition.HandwritingRecognitionManager
import com.inknote.app.viewmodel.DrawingUiState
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

    private fun testStroke(
        id: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        ts: Long
    ): DrawingStroke = DrawingStroke(
        id = id,
        points = listOf(
            StrokePoint(left, top, ts, 0.5f),
            StrokePoint(right, bottom, ts + 5L, 0.5f)
        ),
        color = Color.Black,
        strokeWidth = 5f,
        penType = PenType.BALLPOINT
    )

    @Test
    fun inPlaceClusteringKeepsDifferentPositionWordsSeparateAndPreservesTurkishDots() {
        // "iyi" at (x=300, y=400) with two Turkish 'i' dots above stems
        val iyiStem1 = testStroke("iyi_i1_stem", 300f, 405f, 304f, 445f, 100L)
        val iyiDot1 = testStroke("iyi_i1_dot", 300f, 392f, 304f, 396f, 120L)
        val iyiY = testStroke("iyi_y", 316f, 405f, 338f, 455f, 140L)
        val iyiStem2 = testStroke("iyi_i2_stem", 350f, 405f, 354f, 445f, 160L)
        val iyiDot2 = testStroke("iyi_i2_dot", 350f, 392f, 354f, 396f, 180L)

        // "Naber" written indented/elsewhere at (x=460, y=540)
        val naberN = testStroke("naber_N", 460f, 540f, 488f, 588f, 300L)
        val naberA = testStroke("naber_a", 496f, 550f, 518f, 588f, 320L)
        val naberB = testStroke("naber_b", 526f, 540f, 548f, 588f, 340L)
        val naberE = testStroke("naber_e", 556f, 552f, 576f, 588f, 360L)
        val naberR = testStroke("naber_r", 584f, 550f, 602f, 588f, 380L)

        val allStrokes = listOf(
            iyiStem1, iyiDot1, iyiY, iyiStem2, iyiDot2,
            naberN, naberA, naberB, naberE, naberR
        )

        val clusters = HandwritingRecognitionManager.clusterStrokesForInPlaceConversion(allStrokes)
        assertEquals(2, clusters.size)

        val firstClusterIds = clusters[0].map { it.id }.toSet()
        val secondClusterIds = clusters[1].map { it.id }.toSet()

        // Türkçe 'i' noktaları ebeveyn "iyi" kelimesine bağlı kalmalı
        assertEquals(
            setOf("iyi_i1_stem", "iyi_i1_dot", "iyi_y", "iyi_i2_stem", "iyi_i2_dot"),
            firstClusterIds
        )
        assertEquals(
            setOf("naber_N", "naber_a", "naber_b", "naber_e", "naber_r"),
            secondClusterIds
        )

        // Her küme kendi gerçek minX koordinatını korumalı (300 vs 460)
        val firstMinX = clusters[0].minOf { s -> s.points.minOf { it.x } }
        val secondMinX = clusters[1].minOf { s -> s.points.minOf { it.x } }
        assertEquals(300f, firstMinX, 0.5f)
        assertEquals(460f, secondMinX, 0.5f)
    }

    @Test
    fun inPlaceClusteringSplitsWideHorizontalGapAndKeepsDiacriticsAttached() {
        // Aynı satırda solda "öz" (x=100..150, 'ö' noktalarıyla) ve sağda "not" (x=420..480)
        val oBody = testStroke("o_body", 100f, 200f, 124f, 240f, 10L)
        val oDot1 = testStroke("o_dot1", 104f, 188f, 108f, 192f, 20L)
        val oDot2 = testStroke("o_dot2", 116f, 188f, 120f, 192f, 30L)
        val zBody = testStroke("z_body", 132f, 202f, 154f, 240f, 40L)

        val nBody = testStroke("n_body", 420f, 202f, 444f, 240f, 60L)
        val tBody = testStroke("t_body", 452f, 198f, 474f, 240f, 70L)

        val clusters = HandwritingRecognitionManager.clusterStrokesForInPlaceConversion(
            listOf(oBody, oDot1, oDot2, zBody, nBody, tBody)
        )
        assertEquals(2, clusters.size)
        assertEquals(setOf("o_body", "o_dot1", "o_dot2", "z_body"), clusters[0].map { it.id }.toSet())
        assertEquals(setOf("n_body", "t_body"), clusters[1].map { it.id }.toSet())
    }

    @Test
    fun convertToTextBatchUndoRedoIsAtomic() {
        val s1 = testStroke("s1", 300f, 400f, 350f, 445f, 10L)
        val s2 = testStroke("s2", 460f, 540f, 560f, 588f, 20L)
        val b1 = ConvertedTextBlock(
            id = "b1",
            text = "iyi",
            x = 292f,
            y = 400f,
            fontSize = 22f,
            fontFamilyName = "SYSTEM_SANS",
            color = Color.Black
        )
        val b2 = ConvertedTextBlock(
            id = "b2",
            text = "Naber",
            x = 452f,
            y = 540f,
            fontSize = 22f,
            fontFamilyName = "SYSTEM_SANS",
            color = Color.Black
        )

        val undoRedo = UndoRedoManager()
        undoRedo.record(
            CanvasAction.ConvertToTextBatch(
                removedStrokes = listOf(IndexedStroke(0, s1), IndexedStroke(1, s2)),
                addedBlocks = listOf(b1, b2)
            )
        )

        val convertedState = DrawingUiState(
            strokes = emptyList(),
            textBlocks = listOf(b1, b2),
            selectedTextBlockId = "b2"
        )
        val undone = undoRedo.undo(convertedState)!!
        assertEquals(listOf("s1", "s2"), undone.strokes.map { it.id })
        assertTrue(undone.textBlocks.isEmpty())
        assertEquals(null, undone.selectedTextBlockId)

        val redone = undoRedo.redo(undone)!!
        assertTrue(redone.strokes.isEmpty())
        assertEquals(listOf("b1", "b2"), redone.textBlocks.map { it.id })
    }
}
