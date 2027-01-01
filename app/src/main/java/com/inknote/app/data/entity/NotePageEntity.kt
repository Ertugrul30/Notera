package com.inknote.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.inknote.app.model.PageFormat
import java.util.UUID

/**
 * Tek bir el yazısı ve not sayfasını tüm çizimleri, metin blokları, görselleri,
 * gizleme bantları, katmanları, ses kaydı ve arka plan el yazısı arama indeksiyle
 * birlikte saklayan Room tablosu (v3).
 */
@Entity(
    tableName = "note_pages",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["notebookId"])]
)
data class NotePageEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val notebookId: String,
    val title: String,
    val paperStyle: String,
    val paperTheme: String,
    val lineSpacing: Float,
    val showMarginLine: Boolean = true,
    val pageFormat: String = PageFormat.INFINITE.name,
    val pageCount: Int = 1,
    val strokesJson: String = "[]",
    val textBlocksJson: String = "[]",
    val layersJson: String = "[]",
    val backgroundImagesJson: String = "[]",
    val imagesJson: String = "[]",
    val tapesJson: String = "[]",
    val shapesJson: String = "[]",
    val stickersJson: String = "[]",
    val audioRecordingsJson: String = "[]",
    val audioFilePath: String? = null,
    val recognizedIndexText: String = "",
    val thumbnailPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    /** null = aktif not; != null = Çöp Kutusuna taşınma zamanı (epoch ms). */
    val deletedAt: Long? = null
)
