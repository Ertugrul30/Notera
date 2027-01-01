package com.inknote.app.model

import androidx.compose.runtime.Immutable
import java.util.UUID

/**
 * Tuval üzerindeki tek bir çizim/belge katmanı (Layer).
 *
 * @property id Katmanın benzersiz kimliği.
 * @property name Katman adı (örn. "Katman 1", "Belge Arka Planı", "Çizimler").
 * @property isVisible Katmanın tuvalde ve PDF çıktısında görünüp görünmeyeceği.
 * @property opacity Katman opaklığı (`0.1f..1.0f`).
 * @property isLocked Kilitliyse katmana yeni çizim eklenemez ve içindeki öğeler silinemez.
 * @property orderIndex Katman çizim sırası (küçük değer altta, büyük değer üstte çizilir).
 * @property isDocumentBackground İçe aktarılan PDF/Office belgelerinin kilitli arka plan katmanı mı?
 */
@Immutable
data class CanvasLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isVisible: Boolean = true,
    val opacity: Float = 1.0f,
    val isLocked: Boolean = false,
    val orderIndex: Int = 0,
    val isDocumentBackground: Boolean = false
) {
    companion object {
        const val DEFAULT_LAYER_ID = "default_layer"
        const val DOCUMENT_BG_LAYER_ID = "document_bg_layer"

        fun defaultLayer(): CanvasLayer = CanvasLayer(
            id = DEFAULT_LAYER_ID,
            name = "Katman 1",
            isVisible = true,
            opacity = 1.0f,
            isLocked = false,
            orderIndex = 0,
            isDocumentBackground = false
        )

        fun documentBackgroundLayer(): CanvasLayer = CanvasLayer(
            id = DOCUMENT_BG_LAYER_ID,
            name = "Belge Arka Planı",
            isVisible = true,
            opacity = 1.0f,
            isLocked = true,
            orderIndex = 0,
            isDocumentBackground = true
        )
    }
}

/**
 * İçe aktarılan PDF / DOCX / XLSX / PPTX belgesinin belirli bir sayfasına ait
 * yerel arka plan görseli referansı.
 */
@Immutable
data class PageBackgroundImage(
    val pageIndex: Int,
    val imagePath: String
)
