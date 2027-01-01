package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import java.util.UUID

/**
 * Tuvale eklenen fotoğrafın merkez tabanlı dünya koordinatlı temiz veri modeli.
 */
@Immutable
data class NoteImage(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val rotationDegrees: Float = 0f,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    /** Kilitli fotoğraflar mürekkep katmanının altında sabitlenir; üzerlerine doğrudan yazı yazılabilir. */
    val isLocked: Boolean = false,
    /** Fotoğrafın kilitlendiği an (ms): bu andan ÖNCE yazılmış vuruşlar fotoğrafın altında, SONRA yazılanlar üstünde kalır. */
    val lockedAtTimestampMs: Long = 0L
) {
    val left: Float get() = centerX - width * 0.5f
    val top: Float get() = centerY - height * 0.5f
    val right: Float get() = centerX + width * 0.5f
    val bottom: Float get() = centerY + height * 0.5f
    val bounds: Rect get() = Rect(left, top, right, bottom)
}
