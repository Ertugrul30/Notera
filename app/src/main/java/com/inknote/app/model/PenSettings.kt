package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Her kalem tipinin ([PenType]) bağımsız olarak hafızada tuttuğu renk, kalınlık ve
 * kaleme özel davranış ayarları.
 */
@Immutable
data class PenSettings(
    val color: Color,
    val strokeWidth: Float,
    // Tükenmez
    val stabilization: Float = 0.35f,
    // Dolma
    val pressureSensitivity: Float = 0.65f,
    // Akışkan Kalem (FLUID)
    val fluidTaper: Float = 0.70f,
    val fluidSmoothness: Float = 0.55f,
    // Kurşun Kalem
    val textureDensity: Float = 0.65f,
    // Fosforlu Kalem
    val highlighterAlpha: Float = 0.35f,
    val highlighterRoundCap: Boolean = false,
    val highlighterStraightLine: Boolean = false,
    val highlighterAutoStraighten: Boolean = false,
    // Çizgi Kalemi (DASHED_LINE)
    val dashStyle: DashStyle = DashStyle.DASHED,
    val dashGapFactor: Float = 1.0f,
    val dashStraightLine: Boolean = false,
    val horizontalLock: Boolean = false,
    val waveAmplitude: Float = 1.0f,
    val waveLength: Float = 1.0f,
    // Lazer Kalem (LASER)
    val laserMode: LaserMode = LaserMode.TRAIL,
    val laserFadeSeconds: Float = 1.0f,
    val laserTrailEnabled: Boolean = true,
    val laserFadeDurationSec: Float = 1.0f
) {
    companion object {
        fun defaultMap(): Map<PenType, PenSettings> = mapOf(
            PenType.BALLPOINT to PenSettings(
                color = PenColorOption.BLACK.color,
                strokeWidth = PenType.BALLPOINT.defaultWidthPx,
                stabilization = 0.35f
            ),
            PenType.FOUNTAIN to PenSettings(
                color = PenColorOption.NAVY.color,
                strokeWidth = PenType.FOUNTAIN.defaultWidthPx,
                pressureSensitivity = 0.65f
            ),
            PenType.FLUID to PenSettings(
                color = PenColorOption.BLACK.color,
                strokeWidth = PenType.FLUID.defaultWidthPx,
                fluidTaper = 0.70f,
                fluidSmoothness = 0.55f
            ),
            PenType.CALLIGRAPHY to PenSettings(
                color = PenColorOption.BLACK.color,
                strokeWidth = PenType.CALLIGRAPHY.defaultWidthPx,
                pressureSensitivity = 0.55f
            ),
            PenType.TECHNICAL to PenSettings(
                color = PenColorOption.BLACK.color,
                strokeWidth = PenType.TECHNICAL.defaultWidthPx,
                stabilization = 0.50f
            ),
            PenType.WATERCOLOR to PenSettings(
                color = Color(0xFF2DD4BF),
                strokeWidth = PenType.WATERCOLOR.defaultWidthPx,
                highlighterAlpha = 0.56f,
                pressureSensitivity = 0.65f
            ),
            PenType.PENCIL to PenSettings(
                color = Color(0xFF3E3E42),
                strokeWidth = PenType.PENCIL.defaultWidthPx,
                textureDensity = 0.65f
            ),
            PenType.HIGHLIGHTER to PenSettings(
                color = HighlighterColorOption.YELLOW.color,
                strokeWidth = PenType.HIGHLIGHTER.defaultWidthPx,
                highlighterAlpha = 0.35f,
                highlighterRoundCap = false,
                highlighterStraightLine = false,
                highlighterAutoStraighten = false
            ),
            PenType.DASHED_LINE to PenSettings(
                color = PenColorOption.NAVY.color,
                strokeWidth = PenType.DASHED_LINE.defaultWidthPx,
                dashStyle = DashStyle.DASHED,
                dashGapFactor = 1.0f,
                dashStraightLine = false,
                horizontalLock = false,
                waveAmplitude = 1.0f,
                waveLength = 1.0f
            ),
            PenType.LASER to PenSettings(
                color = LaserColorOption.RED.color,
                strokeWidth = PenType.LASER.defaultWidthPx,
                laserMode = LaserMode.TRAIL,
                laserFadeSeconds = 1.0f,
                laserTrailEnabled = true,
                laserFadeDurationSec = 1.0f
            )
        )
    }
}
