package com.inknote.app.model

import androidx.compose.runtime.Immutable
import java.util.UUID

/**
 * Bir not sayfasına ait tek bir ses kaydı öğesi (Audio Recordings Listesi için).
 */
@Immutable
data class AudioRecordingItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)
