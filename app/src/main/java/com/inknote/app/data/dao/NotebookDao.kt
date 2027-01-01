package com.inknote.app.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.inknote.app.data.entity.NotebookEntity
import kotlinx.coroutines.flow.Flow

/**
 * Defter / Klasör tablosu için Room veri erişim arayüzü (DAO).
 */
@Dao
interface NotebookDao {

    @Query("SELECT * FROM notebooks ORDER BY createdAt ASC")
    fun observeAllNotebooks(): Flow<List<NotebookEntity>>

    @Query("SELECT COUNT(*) FROM notebooks")
    suspend fun getNotebookCount(): Int

    @Query("SELECT * FROM notebooks ORDER BY createdAt ASC LIMIT 1")
    suspend fun getFirstNotebook(): NotebookEntity?

    @Upsert
    suspend fun upsertNotebook(notebook: NotebookEntity)

    @Query("DELETE FROM notebooks WHERE id = :notebookId")
    suspend fun deleteNotebookById(notebookId: String)
}
