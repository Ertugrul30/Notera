package com.inknote.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.inknote.app.data.dao.NotePageDao
import com.inknote.app.data.dao.NotebookDao
import com.inknote.app.data.entity.NotePageEntity
import com.inknote.app.data.entity.NotebookEntity

/**
 * InkNote uygulamasının yerel Room veritabanı (v3: Görseller, gizleme bantları,
 * ses kaydı senkronizasyonu ve el yazısı arama indeksi).
 */
@Database(
    entities = [
        NotebookEntity::class,
        NotePageEntity::class
    ],
    version = InkNoteDatabase.SCHEMA_VERSION,
    exportSchema = false
)
abstract class InkNoteDatabase : RoomDatabase() {

    abstract fun notebookDao(): NotebookDao
    abstract fun notePageDao(): NotePageDao

    companion object {
        const val DATABASE_NAME = "inknote_database.db"

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE note_pages ADD COLUMN pageFormat TEXT NOT NULL DEFAULT 'INFINITE'")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN pageCount INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN layersJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN backgroundImagesJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE note_pages ADD COLUMN imagesJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN tapesJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN audioFilePath TEXT")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN recognizedIndexText TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE note_pages ADD COLUMN shapesJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN stickersJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE note_pages ADD COLUMN audioRecordingsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE note_pages ADD COLUMN deletedAt INTEGER")
            }
        }

        internal val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5
        )

        const val SCHEMA_VERSION = 5

        @Volatile
        private var INSTANCE: InkNoteDatabase? = null

        fun getInstance(context: Context): InkNoteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    InkNoteDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /** Yedekleme / Geri Yükleme öncesi veritabanı WAL dosyasını kapatır ve örneği sıfırlar. */
        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}
