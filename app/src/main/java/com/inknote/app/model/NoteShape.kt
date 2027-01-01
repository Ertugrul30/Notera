package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Şekil Ekleme Aracı (Shape Tool) için desteklenen vektörel şekil türleri.
 */
enum class ShapeType(val label: String) {
    LINE("Çizgi"),
    ARROW_SINGLE("Ok"),
    ARROW_DOUBLE("Çift Ok"),
    RECTANGLE("Dikdörtgen"),
    ROUNDED_RECT("Yuvarlak Kutu"),
    ELLIPSE("Daire / Elips"),
    TRIANGLE("Üçgen"),
    RIGHT_TRIANGLE("Dik Üçgen"),
    DIAMOND("Baklava"),
    PENTAGON("Beşgen"),
    HEXAGON("Altıgen"),
    PARALLELOGRAM("Paralelkenar"),
    TRAPEZOID("Yamuk"),
    STAR("Yıldız"),
    SPEECH_BUBBLE("Konuşma"),
    CUBE_3D("3B Küp"),
    CYLINDER_3D("3B Silindir"),
    CONE_3D("3B Koni"),
    PYRAMID_3D("3B Piramit"),
    COORDINATE_XY("Koordinat"),
    TABLE_3X4("Tablo 3×4"),
    TABLE_4X4("Tablo 4×4");

    val supportsFill: Boolean
        get() = this != LINE && this != ARROW_SINGLE && this != ARROW_DOUBLE &&
            this != COORDINATE_XY && this != TABLE_3X4 && this != TABLE_4X4
}

/**
 * Şekil aracının aktif çizim ayarları.
 */
@Immutable
data class ShapeSettings(
    val type: ShapeType = ShapeType.RECTANGLE,
    val color: Color = Color(0xFF1A3A6E),
    val strokeWidth: Float = 5f,
    val isDashed: Boolean = false,
    val isFilled: Boolean = false,
    val fillAlpha: Float = 0.20f
)

/**
 * Tuvale eklenen, taşınabilen, boyutlandırılabilen, Room'a kaydedilen ve
 * PDF'e vektörel olarak aktarılan şekil öğesi.
 */
@Immutable
data class NoteShape(
    val id: String = UUID.randomUUID().toString(),
    val type: ShapeType,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val color: Color,
    val strokeWidth: Float = 5f,
    val isDashed: Boolean = false,
    val isFilled: Boolean = false,
    val fillAlpha: Float = 0.20f,
    val rotationDegrees: Float = 0f,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID
) {
    val left: Float get() = min(startX, endX)
    val top: Float get() = min(startY, endY)
    val right: Float get() = max(startX, endX)
    val bottom: Float get() = max(startY, endY)
    val centerX: Float get() = (startX + endX) * 0.5f
    val centerY: Float get() = (startY + endY) * 0.5f
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val bounds: Rect get() = Rect(left, top, right, bottom)
}
