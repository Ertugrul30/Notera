package com.inknote.app.data

import androidx.sqlite.db.SupportSQLiteDatabase
import com.inknote.app.data.entity.NotePageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * R1: Room veritabanı migration zinciri (1 -> 2 -> 3 -> 4 -> 5) bütünlük testleri.
 * Gelecekte sürüm artırıldığında eksik migration veya kolon uyumsuzluğunu erkenden yakalar.
 */
class MigrationIntegrityTest {

    private fun recordSqlStatements(block: (SupportSQLiteDatabase) -> Unit): List<String> {
        val statements = mutableListOf<String>()
        val proxy = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty() && args[0] is String) {
                statements += args[0] as String
            }
            when (method.returnType) {
                java.lang.Boolean.TYPE -> false
                java.lang.Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase
        block(proxy)
        return statements
    }

    @Test
    fun migrationChainCoversVersion1ToCurrentWithoutGaps() {
        val migrations = InkNoteDatabase.ALL_MIGRATIONS
        assertTrue("En az bir migration tanımlı olmalıdır", migrations.isNotEmpty())
        assertEquals(1, migrations.first().startVersion)
        assertEquals(InkNoteDatabase.SCHEMA_VERSION, migrations.last().endVersion)
        assertEquals(InkNoteDatabase.SCHEMA_VERSION - 1, migrations.size)

        for (i in 0 until migrations.lastIndex) {
            assertEquals(
                "Migration zincirinde boşluk var: ${migrations[i].endVersion} != ${migrations[i + 1].startVersion}",
                migrations[i].endVersion,
                migrations[i + 1].startVersion
            )
        }
    }

    @Test
    fun allMigratedColumnsExistInNotePageEntityAndAreNonDestructive() {
        val entityFields = NotePageEntity::class.java.declaredFields.map { it.name }.toSet()
        val addedColumns = mutableListOf<String>()
        val alterRegex = Regex(
            pattern = """ALTER\s+TABLE\s+note_pages\s+ADD\s+COLUMN\s+([A-Za-z_][A-Za-z0-9_]*)\s+""",
            option = RegexOption.IGNORE_CASE
        )

        for (migration in InkNoteDatabase.ALL_MIGRATIONS) {
            val sqls = recordSqlStatements { db -> migration.migrate(db) }
            assertTrue("Migration ${migration.startVersion}->${migration.endVersion} boş olamaz", sqls.isNotEmpty())
            for (sql in sqls) {
                val upper = sql.uppercase()
                assertFalse("Yıkıcı SQL tespit edildi: $sql", upper.contains("DROP TABLE"))
                assertFalse("Yıkıcı SQL tespit edildi: $sql", upper.contains("DELETE FROM"))

                val match = alterRegex.find(sql)
                assertTrue("Beklenen ALTER TABLE ADD COLUMN formatı: $sql", match != null)
                val columnName = match!!.groupValues[1]
                assertTrue(
                    "Migration ile eklenen '$columnName' kolonu NotePageEntity içinde bulunamadı",
                    columnName in entityFields
                )
                addedColumns += columnName
            }
        }

        // Aynı kolonun iki kez eklenmediğini doğrula
        assertEquals(
            "Aynı kolon birden fazla migration içinde eklenemez",
            addedColumns.size,
            addedColumns.toSet().size
        )

        // Kritik v2..v5 kolonlarının tamamının kapsandığını doğrula
        val expectedColumns = setOf(
            "pageFormat",
            "pageCount",
            "layersJson",
            "backgroundImagesJson",
            "imagesJson",
            "tapesJson",
            "audioFilePath",
            "recognizedIndexText",
            "shapesJson",
            "stickersJson",
            "audioRecordingsJson",
            "deletedAt"
        )
        assertEquals(expectedColumns, addedColumns.toSet())
    }
}
