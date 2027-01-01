package com.inknote.app.tools

import androidx.compose.ui.graphics.Color
import com.inknote.app.data.serializer.NoteContentSerializer
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PenSettings
import com.inknote.app.model.PenType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2And3FeaturesTest {

    @Test
    fun penSettingsDefaultMap_includesAllTenPenTypes() {
        val defaults = PenSettings.defaultMap()
        for (penType in PenType.entries) {
            assertNotNull("Missing default PenSettings for $penType", defaults[penType])
        }
        assertTrue(defaults.containsKey(PenType.CALLIGRAPHY))
        assertTrue(defaults.containsKey(PenType.TECHNICAL))
        assertTrue(defaults.containsKey(PenType.WATERCOLOR))
    }

    @Test
    fun noteTape_hitTestDetectsTapOnTapeAndRejectsDistantTap() {
        val tape = NoteTape(
            id = "tape_1",
            startX = 100f,
            startY = 200f,
            endX = 320f,
            endY = 200f,
            thicknessPx = 44f,
            color = Color(0xFFFFCA28),
            isRevealed = false
        )
        assertTrue("Tap on center of tape should hit", tape.hitTest(210f, 205f))
        assertFalse("Tap far away from tape must not hit", tape.hitTest(210f, 320f))
    }

    @Test
    fun noteTape_serializesAndDeserializesCleanly() {
        val tapes = listOf(
            NoteTape(id = "t1", startX = 10f, startY = 20f, endX = 200f, endY = 20f, thicknessPx = 40f, color = Color(0xFF4FC3F7), isRevealed = false),
            NoteTape(id = "t2", startX = 50f, startY = 90f, endX = 250f, endY = 95f, thicknessPx = 52f, color = Color(0xFFFF8A80), isRevealed = true)
        )
        val json = NoteContentSerializer.encodeTapes(tapes)
        val decoded = NoteContentSerializer.decodeTapes(json)
        assertEquals(2, decoded.size)
        assertEquals("t1", decoded[0].id)
        assertFalse(decoded[0].isRevealed)
        assertEquals("t2", decoded[1].id)
        assertTrue(decoded[1].isRevealed)
        assertEquals(52f, decoded[1].thicknessPx, 0.01f)
    }
}
