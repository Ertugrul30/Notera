package com.inknote.app.model

import androidx.compose.runtime.Immutable

/**
 * Bir çizim vuruşunu (stroke) oluşturan tekil koordinat ve zaman noktası.
 *
 * İleride eklenecek ML Kit Digital Ink Recognition entegrasyonu için
 * (Ink.Point.create(x, y, timestamp)) her noktanın milisaniye cinsinden
 * zaman damgası ve aktif stylus basınç bilgisi eksiksiz saklanır.
 *
 * @property x Tuval üzerindeki yatay piksel koordinatı.
 * @property y Tuval üzerindeki dikey piksel koordinatı.
 * @property timestamp Noktanın kaydedildiği an (milisaniye cinsinden).
 * @property pressure Aktif kalem (stylus) basınç değeri (0.0f - 1.0f, varsayılan 1.0f).
 */
@Immutable
data class StrokePoint(
    val x: Float,
    val y: Float,
    val timestamp: Long,
    val pressure: Float = 1.0f
)
