package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.util.UUID
import kotlin.math.hypot

/**
 * Sınav ve ezber çalışması için **Çalışma Bandı (Tape / Kapatma Şeridi)**.
 * - Kapalıyken (`isRevealed = false`) altındaki formül, kelime veya cevabı örter.
 * - Tek dokunuşla açılır (`isRevealed = true`) ve yarı saydam kesikli çerçeve haline gelir.
 * - Mevcut `NotePageEntity.tapesJson` sütununa kaydedilir (0 DB migration).
 */
@Immutable
data class NoteTape(
    val id: String = UUID.randomUUID().toString(),
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val thicknessPx: Float = 44f,
    val color: Color = Color(0xFFFFCA28),
    val isRevealed: Boolean = false,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID
) {
    /** Verilen dünya koordinatı bu bandın gövdesine dokunuyor mu? */
    fun hitTest(worldX: Float, worldY: Float, extraPadPx: Float = 8f): Boolean {
        val dx = endX - startX
        val dy = endY - startY
        val lenSq = dx * dx + dy * dy
        val t = if (lenSq < 1e-4f) 0f else (((worldX - startX) * dx + (worldY - startY) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = startX + t * dx
        val projY = startY + t * dy
        val dist = hypot(worldX - projX, worldY - projY)
        return dist <= (thicknessPx * 0.55f + extraPadPx)
    }

    companion object {
        val Palette: List<Color> = listOf(
            Color(0xFFFFCA28), // Sıcak Sarı
            Color(0xFF4FC3F7), // Gökyüzü Mavisi
            Color(0xFF81C784), // Nane Yeşili
            Color(0xFFFF8A80), // Mercan Pembe
            Color(0xFFBA68C8), // Lavanta
            Color(0xFF78909C)  // Arduvaz Gri
        )
    }
}
