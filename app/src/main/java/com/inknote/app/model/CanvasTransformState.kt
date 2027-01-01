package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import kotlin.math.min

/**
 * Samsung Notes tarzı sayfa konumlandırma ve kaydırma (Zoom: `fitWidth..5.0x`, Pan) dönüşüm durumu:
 * - Sayfa ekran genişliğine sığıyorsa yatay eksende **daima tam ortada kilitli** kalır (sağa sola savrulmaz).
 * - Yakınlaştırıldığında sayfanın sol/sağ kenarları ekran sınırlarına kilitlenir (boşluğa kaçmaz).
 * - İlk sayfa üst araç çubuğunun altına, son sayfa ekranın altına kilitlenir (sayfa ekrandan kaybolmaz).
 */
@Immutable
data class CanvasTransformState(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
) {
    /** Ekran piksel koordinatını tuvalin dünya koordinatına dönüştürür (ters dönüşüm). */
    fun screenToWorld(screen: Offset): Offset = Offset(
        x = (screen.x - offsetX) / scale,
        y = (screen.y - offsetY) / scale
    )

    /** Dünya koordinatını ekrandaki piksel koordinatına dönüştürür. */
    fun worldToScreen(world: Offset): Offset = Offset(
        x = world.x * scale + offsetX,
        y = world.y * scale + offsetY
    )

    /**
     * İki parmaklı yakınlaştırma ve kaydırma hareketini odak noktası ([centroid])
     * etrafında uygular ve Samsung Notes sınır kurallarına göre hizalar.
     */
    fun applyGesture(
        centroid: Offset,
        panChange: Offset,
        zoomChange: Float,
        pageFormat: PageFormat = PageFormat.INFINITE,
        pageCount: Int = 1,
        viewportWidth: Float = 0f,
        viewportHeight: Float = 0f,
        topInsetPx: Float = 160f,
        density: Float = 2.5f,
        freePaperMove: Boolean = false
    ): CanvasTransformState {
        val minScale = computeMinScale(pageFormat, viewportWidth, viewportHeight, topInsetPx, density)
        val newScale = (scale * zoomChange).coerceIn(minScale, MAX_SCALE)
        val actualZoom = newScale / scale
        val rawOffsetX = centroid.x - (centroid.x - offsetX) * actualZoom + panChange.x
        val rawOffsetY = centroid.y - (centroid.y - offsetY) * actualZoom + panChange.y

        return CanvasTransformState(
            scale = newScale,
            offsetX = rawOffsetX,
            offsetY = rawOffsetY
        ).clampToDocumentBounds(
            pageFormat = pageFormat,
            pageCount = pageCount,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            topInsetPx = topInsetPx,
            density = density,
            freePaperMove = freePaperMove
        )
    }

    /**
     * Sınır ve ortalama kilidi:
     * - `freePaperMove == true` ise kağıt ekranın her köşesine/ortasına serbestçe taşınabilir.
     * - `freePaperMove == false` ise sayfa yatayda ortalı ve kenarlara hizalı kayar.
     */
    fun clampToDocumentBounds(
        pageFormat: PageFormat,
        pageCount: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        topInsetPx: Float,
        density: Float,
        freePaperMove: Boolean = false
    ): CanvasTransformState {
        if (viewportWidth <= 0f || viewportHeight <= 0f) return this

        if (!pageFormat.isBounded) {
            return copy(
                scale = scale.coerceIn(MIN_SCALE, MAX_SCALE)
            )
        }

        val hPad = 16f * density
        val bottomMargin = 24f * density
        val minScale = computeMinScale(pageFormat, viewportWidth, viewportHeight, topInsetPx, density)
        val clampedScale = scale.coerceIn(minScale, MAX_SCALE)

        val scaledPageW = pageFormat.pageWidth * clampedScale
        val safePages = pageCount.coerceAtLeast(1)
        val totalDocHeight = safePages * pageFormat.pageHeight + (safePages - 1) * PageFormat.PAGE_GAP
        val scaledDocH = totalDocHeight * clampedScale

        if (freePaperMove) {
            // Kağıdı Serbestçe Taşı: Her yöne ekranın %72'si kadar esnek kaydırma alanı
            val freeMarginX = viewportWidth * 0.72f
            val freeMarginY = viewportHeight * 0.72f
            val minX = viewportWidth - scaledPageW - freeMarginX
            val maxX = freeMarginX
            val minY = viewportHeight - scaledDocH - freeMarginY
            val maxY = topInsetPx + freeMarginY
            return CanvasTransformState(
                scale = clampedScale,
                offsetX = offsetX.coerceIn(minX, maxX),
                offsetY = offsetY.coerceIn(minY, maxY)
            )
        }

        val clampedX = if (scaledPageW + hPad * 2f <= viewportWidth) {
            (viewportWidth - scaledPageW) * 0.5f
        } else {
            val minX = viewportWidth - scaledPageW - hPad
            val maxX = hPad
            offsetX.coerceIn(minX, maxX)
        }

        val availableH = (viewportHeight - topInsetPx - bottomMargin).coerceAtLeast(100f)

        val clampedY = if (scaledDocH <= availableH) {
            topInsetPx
        } else {
            val maxY = topInsetPx
            val minY = viewportHeight - scaledDocH - bottomMargin
            offsetY.coerceIn(minY, maxY)
        }

        return CanvasTransformState(
            scale = clampedScale,
            offsetX = clampedX,
            offsetY = clampedY
        )
    }

    companion object {
        const val MIN_SCALE = 0.35f
        const val MAX_SCALE = 5.0f

        fun computeFitScale(
            pageFormat: PageFormat,
            viewportWidth: Float,
            viewportHeight: Float,
            topInsetPx: Float = 160f,
            density: Float = 2.5f
        ): Float {
            if (!pageFormat.isBounded || viewportWidth <= 0f || viewportHeight <= 0f) return 1f
            val hPad = 16f * density
            val bottomMargin = 24f * density
            val availableWidth = (viewportWidth - hPad * 2f).coerceAtLeast(100f)
            val availableHeight = (viewportHeight - topInsetPx - bottomMargin).coerceAtLeast(100f)
            val fitW = availableWidth / pageFormat.pageWidth
            val fitH = availableHeight / pageFormat.pageHeight
            return min(fitW, fitH).coerceIn(0.35f, 1.8f)
        }

        private fun computeMinScale(
            pageFormat: PageFormat,
            viewportWidth: Float,
            viewportHeight: Float,
            topInsetPx: Float,
            density: Float
        ): Float {
            if (!pageFormat.isBounded || viewportWidth <= 0f || viewportHeight <= 0f) return MIN_SCALE
            val fit = computeFitScale(pageFormat, viewportWidth, viewportHeight, topInsetPx, density)
            return (fit * 0.85f).coerceIn(0.30f, 1.0f)
        }

        /**
         * Başlangıç görünümü:
         * - Geniş ekran/tabletlerde sayfa genişliği ekrana sığıyorsa doğrudan **%100 (`scale = 1.0f`)**
         *   ile açılır ve yatayda ortalanır (üst araç çubuğunun hemen altından başlar).
         * - Dar telefon ekranlarında sayfa genişliğini ekrana sığdırır.
         */
        fun fitPageToViewport(
            pageFormat: PageFormat,
            viewportWidth: Float,
            viewportHeight: Float,
            topInsetPx: Float = 160f,
            density: Float = 2.5f
        ): CanvasTransformState {
            if (!pageFormat.isBounded || viewportWidth <= 0f || viewportHeight <= 0f) {
                return CanvasTransformState()
            }
            val hPad = 16f * density
            val availableWidth = (viewportWidth - hPad * 2f).coerceAtLeast(100f)
            val fitW = availableWidth / pageFormat.pageWidth
            val initialScale = if (fitW >= 1f) 1f else fitW.coerceIn(0.35f, 1f)
            val centeredX = (viewportWidth - pageFormat.pageWidth * initialScale) * 0.5f
            return CanvasTransformState(
                scale = initialScale,
                offsetX = centeredX,
                offsetY = topInsetPx
            )
        }
    }
}
