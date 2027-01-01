package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.util.UUID

/**
 * ML Kit Digital Ink Recognition tarafından tanınıp seçilen özel fonta dönüştürülmüş metin bloğu.
 *
 * Orijinal el yazısı vuruşlarının sınırlayıcı kutusunun (bounding box) sol üst köşesine
 * yerleştirilir; kullanıcı tarafından tıklanarak düzenlenebilir, sürüklenebilir veya silinebilir.
 *
 * @property id Metin bloğunun benzersiz kimliği.
 * @property text Tanınan (veya kullanıcının klavyeyle düzenlediği) metin.
 * @property x Tuval üzerindeki sol üst yatay piksel koordinatı.
 * @property y Tuval üzerindeki sol üst dikey piksel koordinatı.
 * @property fontSize Orijinal el yazısı yüksekliğine oranla hesaplanan sp cinsinden punto.
 * @property fontFamilyName Seçili fontun benzersiz adı ([AppFontOption.name]).
 * @property color Dönüştürülen el yazısı vuruşlarının rengi.
 */
@Immutable
data class TextEraseSegment(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val radius: Float
)

@Immutable
data class ConvertedTextBlock(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val x: Float,
    val y: Float,
    val fontSize: Float,
    val fontFamilyName: String,
    val color: Color,
    /** 0f = otomatik genişlik; > 0f = kenar tutamacıyla ayarlanmış sabit dünya genişliği (satır kırılımı). */
    val boxWidth: Float = 0f,
    /** 360° döndürme açısı (derece). */
    val rotationDegrees: Float = 0f,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    val audioTimestampMs: Long? = null,
    val audioFilePath: String? = null,
    /** Kısmi Silgi ile metnin yalnızca silginin değdiği piksellerini silmek için blok-içi silgi izleri. */
    val erasedSegments: List<TextEraseSegment> = emptyList()
) {
    companion object {
        const val MIN_FONT_SIZE_SP = 12f
        const val MAX_FONT_SIZE_SP = 96f
        const val PAGE_MARGIN_PX = 32f
        const val MIN_BOX_WIDTH_PX = 72f
        const val MIN_INITIAL_BOX_WIDTH_PX = 180f
        const val MAX_BOX_WIDTH_PX = 1800f
    }
}
