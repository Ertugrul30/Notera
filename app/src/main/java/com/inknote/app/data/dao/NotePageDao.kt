package com.inknote.app.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.inknote.app.data.entity.NotePageEntity
import kotlinx.coroutines.flow.Flow

/**
 * Not sayfaları tablosu için Room veri erişim arayüzü (DAO).
 *
 * Liste sorguları (Ana Sayfa / Çöp Kutusu / Defter içi) Android SQLite'ın 2 MB CursorWindow
 * sınırını aşmamak için ağır JSON sütunlarını (özellikle `strokesJson`) yüklemez;
 * yalnızca kart önizlemesi ve rozetler için gereken hafif alanları döndürür.
 */
@Dao
interface NotePageDao {

    @Query(
        """
        SELECT
            id, notebookId, title, paperStyle, paperTheme, lineSpacing, showMarginLine,
            pageFormat, pageCount,
            '[]' AS strokesJson,
            CASE WHEN length(textBlocksJson) > 65536 OR textBlocksJson LIKE '@file:%' THEN '[]' ELSE textBlocksJson END AS textBlocksJson,
            '[]' AS layersJson,
            CASE WHEN backgroundImagesJson != '[]' AND backgroundImagesJson != '' THEN '[1]' ELSE '[]' END AS backgroundImagesJson,
            CASE WHEN imagesJson != '[]' AND imagesJson != '' THEN '[1]' ELSE '[]' END AS imagesJson,
            '[]' AS tapesJson,
            '[]' AS shapesJson,
            '[]' AS stickersJson,
            CASE WHEN audioRecordingsJson != '[]' AND audioRecordingsJson != '' THEN '[1]' ELSE '[]' END AS audioRecordingsJson,
            audioFilePath, recognizedIndexText, thumbnailPath, updatedAt, deletedAt
        FROM note_pages
        WHERE deletedAt IS NULL
        ORDER BY updatedAt DESC
        """
    )
    fun observeAllNotes(): Flow<List<NotePageEntity>>

    @Query(
        """
        SELECT
            id, notebookId, title, paperStyle, paperTheme, lineSpacing, showMarginLine,
            pageFormat, pageCount,
            '[]' AS strokesJson,
            '[]' AS textBlocksJson,
            '[]' AS layersJson,
            CASE WHEN backgroundImagesJson != '[]' AND backgroundImagesJson != '' THEN '[1]' ELSE '[]' END AS backgroundImagesJson,
            CASE WHEN imagesJson != '[]' AND imagesJson != '' THEN '[1]' ELSE '[]' END AS imagesJson,
            '[]' AS tapesJson,
            '[]' AS shapesJson,
            '[]' AS stickersJson,
            CASE WHEN audioRecordingsJson != '[]' AND audioRecordingsJson != '' THEN '[1]' ELSE '[]' END AS audioRecordingsJson,
            audioFilePath, recognizedIndexText, thumbnailPath, updatedAt, deletedAt
        FROM note_pages
        WHERE deletedAt IS NOT NULL
        ORDER BY deletedAt DESC
        """
    )
    fun observeTrashedNotes(): Flow<List<NotePageEntity>>

    @Query(
        """
        SELECT
            id, notebookId, title, paperStyle, paperTheme, lineSpacing, showMarginLine,
            pageFormat, pageCount,
            '[]' AS strokesJson,
            CASE WHEN length(textBlocksJson) > 65536 OR textBlocksJson LIKE '@file:%' THEN '[]' ELSE textBlocksJson END AS textBlocksJson,
            '[]' AS layersJson,
            CASE WHEN backgroundImagesJson != '[]' AND backgroundImagesJson != '' THEN '[1]' ELSE '[]' END AS backgroundImagesJson,
            CASE WHEN imagesJson != '[]' AND imagesJson != '' THEN '[1]' ELSE '[]' END AS imagesJson,
            '[]' AS tapesJson,
            '[]' AS shapesJson,
            '[]' AS stickersJson,
            CASE WHEN audioRecordingsJson != '[]' AND audioRecordingsJson != '' THEN '[1]' ELSE '[]' END AS audioRecordingsJson,
            audioFilePath, recognizedIndexText, thumbnailPath, updatedAt, deletedAt
        FROM note_pages
        WHERE notebookId = :notebookId AND deletedAt IS NULL
        ORDER BY updatedAt DESC
        """
    )
    fun observeNotesByNotebook(notebookId: String): Flow<List<NotePageEntity>>

    @Query("SELECT * FROM note_pages WHERE id = :noteId LIMIT 1")
    suspend fun getNoteById(noteId: String): NotePageEntity?

    /**
     * 2 MB sınırını aşmış eski bir notu parçalı kurtarabilmek için yalnızca hafif üst veriyi okur.
     */
    @Query(
        """
        SELECT
            id, notebookId, title, paperStyle, paperTheme, lineSpacing, showMarginLine,
            pageFormat, pageCount,
            '[]' AS strokesJson,
            '[]' AS textBlocksJson,
            CASE WHEN length(layersJson) > 524288 THEN '[]' ELSE layersJson END AS layersJson,
            CASE WHEN length(backgroundImagesJson) > 524288 THEN '[]' ELSE backgroundImagesJson END AS backgroundImagesJson,
            CASE WHEN length(imagesJson) > 524288 THEN '[]' ELSE imagesJson END AS imagesJson,
            '[]' AS tapesJson,
            CASE WHEN length(shapesJson) > 524288 THEN '[]' ELSE shapesJson END AS shapesJson,
            CASE WHEN length(stickersJson) > 524288 THEN '[]' ELSE stickersJson END AS stickersJson,
            CASE WHEN length(audioRecordingsJson) > 524288 THEN '[]' ELSE audioRecordingsJson END AS audioRecordingsJson,
            audioFilePath, recognizedIndexText, thumbnailPath, updatedAt, deletedAt
        FROM note_pages
        WHERE id = :noteId
        LIMIT 1
        """
    )
    suspend fun getNoteMetadataById(noteId: String): NotePageEntity?

    @Query("SELECT length(strokesJson) FROM note_pages WHERE id = :noteId LIMIT 1")
    suspend fun getStrokesJsonLength(noteId: String): Int?

    @Query("SELECT substr(strokesJson, :startPos, :chunkSize) FROM note_pages WHERE id = :noteId LIMIT 1")
    suspend fun getStrokesJsonChunk(noteId: String, startPos: Int, chunkSize: Int): String?

    @Query("UPDATE note_pages SET strokesJson = :strokesRef WHERE id = :noteId")
    suspend fun updateStrokesJson(noteId: String, strokesRef: String)

    @Query("SELECT length(textBlocksJson) FROM note_pages WHERE id = :noteId LIMIT 1")
    suspend fun getTextBlocksJsonLength(noteId: String): Int?

    @Query("SELECT substr(textBlocksJson, :startPos, :chunkSize) FROM note_pages WHERE id = :noteId LIMIT 1")
    suspend fun getTextBlocksJsonChunk(noteId: String, startPos: Int, chunkSize: Int): String?

    @Query("UPDATE note_pages SET textBlocksJson = :textBlocksRef WHERE id = :noteId")
    suspend fun updateTextBlocksJson(noteId: String, textBlocksRef: String)

    @Upsert
    suspend fun upsertNote(note: NotePageEntity)

    @Query("UPDATE note_pages SET recognizedIndexText = :indexText WHERE id = :noteId")
    suspend fun updateRecognizedIndexText(noteId: String, indexText: String)

    @Query("UPDATE note_pages SET deletedAt = :deletedAt WHERE id = :noteId")
    suspend fun moveNoteToTrash(noteId: String, deletedAt: Long)

    @Query("UPDATE note_pages SET deletedAt = NULL WHERE id = :noteId")
    suspend fun restoreNoteFromTrash(noteId: String)

    @Query("SELECT id FROM note_pages WHERE deletedAt IS NOT NULL AND deletedAt < :cutoffMs")
    suspend fun getExpiredTrashedNoteIds(cutoffMs: Long): List<String>

    @Query("SELECT id FROM note_pages WHERE deletedAt IS NOT NULL")
    suspend fun getAllTrashedNoteIds(): List<String>

    @Query("DELETE FROM note_pages WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: String)
}
