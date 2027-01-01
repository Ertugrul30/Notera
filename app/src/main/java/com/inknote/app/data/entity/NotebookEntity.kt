package com.inknote.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Kullanıcının not sayfalarını grupladığı Defter / Klasör tablosu.
 *
 * @property id Defterin benzersiz kimliği.
 * @property title Defter adı (örn. "Genel", "Ders Notları", "Kişisel").
 * @property coverColorHex Kapak rengi HEX kodu (örn. "#1A3A6E").
 * @property createdAt Oluşturulma zaman damgası (milisaniye).
 */
@Entity(tableName = "notebooks")
data class NotebookEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val coverColorHex: String = "#1A3A6E",
    val createdAt: Long = System.currentTimeMillis()
)
