package com.inknote.app.data.serializer

import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PenType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Eski sürümlerde (V1.0 / V1.1 / V1.2) kaydedilen notların yeni sürümlerde
 * veri kaybı olmadan açılmasını garanti altına alan geriye dönük uyumluluk testleri.
 */
class BackwardCompatibilityTest {

    @Test
    fun legacyPlainStrokesJson_decodesWithRemovedAndUnknownPenTypes() {
        val legacyJson = """
            [
              {
                "id": "old_1",
                "points": [{"x": 10.0, "y": 20.0, "timestamp": 1000, "pressure": 0.5}],
                "colorArgb": -16777216,
                "strokeWidth": 6.0,
                "penType": "CALLIGRAPHY",
                "unknownFutureField": "ignored"
              },
              {
                "id": "old_2",
                "points": [{"x": 30.0, "y": 40.0, "timestamp": 1001, "pressure": 0.7}],
                "colorArgb": -65536,
                "strokeWidth": 4.5,
                "penType": "TECHNICAL"
              },
              {
                "id": "future_or_removed",
                "points": [{"x": 50.0, "y": 60.0, "timestamp": 1002, "pressure": 0.6}],
                "colorArgb": -16776961,
                "strokeWidth": 8.0,
                "penType": "SUPER_OLD_DELETED_PEN"
              }
            ]
        """.trimIndent()

        val strokes = NoteContentSerializer.decodeStrokes(legacyJson)
        assertEquals(3, strokes.size)
        assertEquals(PenType.CALLIGRAPHY, strokes[0].penType)
        assertEquals(PenType.TECHNICAL, strokes[1].penType)
        assertEquals(PenType.BALLPOINT, strokes[2].penType)
    }

    @Test
    fun legacyNoteImagesJson_withoutLockFields_decodesCleanly() {
        val legacyImagesJson = """
            [
              {
                "id": "img_v10",
                "filePath": "/storage/emulated/0/notera_photo.jpg",
                "centerX": 300.0,
                "centerY": 400.0,
                "width": 250.0,
                "height": 180.0,
                "legacyExtra": 123
              }
            ]
        """.trimIndent()

        val images = NoteContentSerializer.decodeImages(legacyImagesJson)
        assertEquals(1, images.size)
        assertEquals("img_v10", images[0].id)
        assertFalse(images[0].isLocked)
        assertEquals(0L, images[0].lockedAtTimestampMs)
    }

    @Test
    fun legacyPaperStyles_remainSupportedForOldNotes() {
        val legacyNames = listOf(
            "BLANK", "LINED", "GRID", "DOTTED", "CORNELL",
            "WEEKLY_PLANNER", "MUSIC_STAFF", "ISOMETRIC",
            "DAILY_PLANNER", "MEETING_NOTES", "TWO_COLUMN",
            "THREE_COLUMN", "CORNELL_GRID", "ENGINEERING_GRID"
        )
        for (name in legacyNames) {
            val resolved = PaperStyle.entries.firstOrNull { it.name == name }
            assertTrue("Legacy PaperStyle $name must remain decodable", resolved != null)
        }
    }
}
