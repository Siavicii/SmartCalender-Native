package com.smartcal.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class OccasionsAndToolsParityTest {

    @Test
    fun fixedSolarKurdishAndWorldOccasionsArePresentAndTranslated() {
        val data = HolidayData(emptyMap(), emptyMap())

        // 1 Farvardin -> Nowruz official holiday
        val nowruzFa = data.entriesFor(1405, 1, 1, lang = "fa")
        assertTrue(nowruzFa.any { it.isHoliday && it.rawTitleFa.contains("نوروز") })

        val nowruzEn = data.entriesFor(1405, 1, 1, lang = "en")
        assertTrue(nowruzEn.any { it.isHoliday && it.title.contains("Nowruz", ignoreCase = true) })

        // 30 Azar -> Yalda Night
        val yaldaKu = data.entriesFor(1405, 9, 30, lang = "ku", calType = "kurdish")
        assertTrue(yaldaKu.any { it.title.contains("یەڵدا") || it.title.contains("یەلدا") })

        // 13 Farvardin -> Sizdah Bedar official holiday
        val sizdah = data.entriesFor(1405, 1, 13, lang = "fa")
        assertTrue(sizdah.any { it.isHoliday })
    }

    @Test
    fun emergencyClosuresParseRealReasonBadgeAndCityFilter() {
        val root = JSONObject(
            """
            {
              "emergency": {
                "1405-10-07": [
                  {
                    "title": "غیرحضوری شدن مدارس تهران",
                    "reason": "آلودگی شدید هوا",
                    "type": "remote",
                    "nationwide": false,
                    "scope": "schools",
                    "cities": ["تهران"],
                    "isHoliday": false,
                    "source": "ایرنا"
                  }
                ]
              }
            }
            """.trimIndent()
        )
        val hd = HolidayData.parse(root)
        val tehranEmg = hd.emergencyFor(1405, 10, 7, lang = "fa", userCity = "تهران")
        assertEquals(1, tehranEmg.size)
        assertTrue(tehranEmg[0].isRemote)
        assertFalse(tehranEmg[0].isHoliday)
        assertEquals("آلودگی شدید هوا", tehranEmg[0].reason)
        assertEquals("ایرنا", tehranEmg[0].source)

        val enEmg = hd.emergencyFor(1405, 10, 7, lang = "en", userCity = "تهران")
        assertTrue(enEmg[0].reason.contains("pollution", ignoreCase = true))

        // Unrelated city does not falsely show Tehran-only school closure
        val shirazEmg = hd.emergencyFor(1405, 10, 7, lang = "fa", userCity = "شیراز")
        assertTrue(shirazEmg.isEmpty())
    }

    @Test
    fun buildMonthGridSupportsGregorianKurdishAndFirstDayOffsets() {
        // December 2026 has 31 days; Dec 1 2026 is Tuesday (satIdx = 3)
        val (leadSat, gregCells) = NativeCalendarLogic.buildMonthGrid("gregorian", 2026, 12, firstDay = 0)
        assertEquals(3, leadSat)
        assertEquals(31, gregCells.size)
        assertEquals(1, gregCells.first().primaryDay)
        assertEquals(10, gregCells.first().secondaryDay) // 1 Dec 2026 = 10 Azar 1405

        // Monday-first (firstDay = 2): Tuesday is column 1
        val (leadMon, _) = NativeCalendarLogic.buildMonthGrid("gregorian", 2026, 12, firstDay = 2)
        assertEquals(1, leadMon)
    }

    @Test
    fun prayerTimesAreValidAndNeverOverflowMinutes() {
        for (doy in listOf(1, 80, 172, 266, 355)) {
            val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_YEAR, doy) }
            val times = PrayerTimeCalculator.calculate("en", 35.6892, 51.3890, "Tehran", cal)
            assertEquals(6, times.size)
            for ((name, hhmm) in times) {
                assertTrue("$name -> $hhmm", hhmm.matches(Regex("[0-2][0-9]:[0-5][0-9]")))
            }
        }
    }

    @Test
    fun exactAgeChineseZodiacAndNumberToWordsWorkAcrossLanguages() {
        val today = JalaliHelper.JalaliDate(1405, 10, 7)
        val stats = ExactAgeCalculator.calculate(1375, 1, 15, today)
        assertNotNull(stats)
        assertEquals(30, stats!!.years)
        assertEquals(8, stats.months)
        assertEquals(22, stats.days)
        assertTrue(stats.totalDays > 10_900L)

        // 1399 -> 2020 -> Rat
        assertEquals("Rat", ChineseZodiac.forJalaliYear(1399).label("en"))
        // 1403 -> 2024 -> Dragon
        assertEquals("اژدها", ChineseZodiac.forJalaliYear(1403).label("fa"))

        assertEquals("دویست و پنجاه هزار", NumberToWords.convert(250_000L, "fa"))
        assertEquals("two hundred fifty thousand", NumberToWords.convert(250_000L, "en"))
        assertTrue(NumberToWords.convert(250_000L, "ku").contains("هەزار"))
    }
}
