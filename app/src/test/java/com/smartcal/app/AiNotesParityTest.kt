package com.smartcal.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiNotesParityTest {
    private val today = JalaliHelper.JalaliDate(1405, 10, 11)

    @Test
    fun parsesAiJsonArrayLikeWeb() {
        val raw = """[{"text":"جلسه کاری","jy":1405,"jm":10,"jd":13,"time":"09:30","category":"کاری","prio":"high"}]"""
        val items = AiNoteParser.parse(raw, today)
        assertEquals(1, items.size)
        assertEquals("work", items[0].category)
        assertEquals(2, items[0].priority)
        assertEquals("09:30", items[0].time)
        assertEquals(13, items[0].jd)
    }

    @Test
    fun clampsInvalidDatesAndStripsFences() {
        val raw = "```json\n[{\"text\":\"خرید\",\"jy\":1405,\"jm\":12,\"jd\":31,\"time\":\"bad\",\"category\":\"خرید\",\"prio\":\"med\"}]\n```"
        val items = AiNoteParser.parse(raw, today)
        assertEquals(1, items.size)
        assertTrue(items[0].jd <= 29)
        assertEquals("", items[0].time)
        assertEquals("shopping", items[0].category)
    }

    @Test
    fun extractsHafezVersesFromDivanShapes() {
        val json = """[{"verse":"الا یا ایها الساقی ادر کاسا و ناولها"},{"beyt":"صلاح کار کجا و من خراب کجا"}]"""
        val verses = HafezDivan.extractVerses(json)
        assertEquals(2, verses.size)
        assertTrue(HafezDivan.offlineVerses.isNotEmpty())
    }
}
