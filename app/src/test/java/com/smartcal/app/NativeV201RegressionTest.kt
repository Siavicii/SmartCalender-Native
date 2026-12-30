package com.smartcal.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeV201RegressionTest {

    private fun emergencyDoc(rev: Int, cancelled: String = "[]"): String = """
        {
          "_meta": {"rev": $rev},
          "cancelled": $cancelled,
          "emergency": {
            "1405-10-7": [{
              "title": "اجرای طرح زوج و فرد از درب منازل در تهران",
              "reason": "آلودگی هوا", "type": "traffic", "scope": "traffic",
              "nationwide": false, "cities": ["تهران"],
              "isHoliday": false, "source": "کارگروه اضطرار"
            }],
            "1405-10-8": [{
              "title": "تعطیلی مدارس تهران", "reason": "آلودگی هوا",
              "type": "remote", "scope": "schools", "nationwide": false,
              "cities": ["تهران"], "isHoliday": false, "source": "ایرنا"
            }]
          }
        }
    """.trimIndent()

    @Test
    fun oddEvenTrafficIsInfoOnlyNeverRemoteOrHoliday() {
        val hd = HolidayData.parse(JSONObject(emergencyDoc(3)))
        val traffic = hd.emergencyFor(1405, 10, 7, lang = "fa", userCity = "تهران")
        assertEquals(1, traffic.size)
        assertTrue(traffic[0].isTraffic)
        assertFalse(traffic[0].isRemote)
        assertFalse(traffic[0].isHoliday)
        assertTrue(traffic[0].badge.contains("محدودیت ترافیکی زوج و فرد"))
        assertFalse(traffic[0].badge.contains("غیرحضوری"))

        // Real remote school day keeps its mark.
        val remote = hd.emergencyFor(1405, 10, 8, lang = "fa", userCity = "تهران")
        assertEquals(1, remote.size)
        assertTrue(remote[0].isRemote)
    }

    @Test
    fun legacyCacheWithWrongTrafficTypeStillInfoOnly() {
        val doc = JSONObject(
            """
            {"emergency": {"1405-10-7": [{
              "title": "اجرای طرح زوج‌وفرد از درب منازل", "reason": "آلودگی هوا",
              "type": "remote", "scope": "schools", "nationwide": false,
              "cities": ["تهران"], "isHoliday": false, "source": ""
            }]}}
            """.trimIndent()
        )
        val entries = HolidayData.parse(doc).emergencyFor(1405, 10, 7, "fa", "تهران")
        assertEquals(1, entries.size)
        assertTrue(entries[0].isTraffic)
        assertFalse(entries[0].isRemote)
    }

    @Test
    fun combinedClosureAndOddEvenStaysClosure() {
        val item = RawEmergencyItem(
            title = "تعطیلی مدارس تهران و اجرای طرح زوج و فرد",
            reason = "آلودگی هوا", type = "remote", nationwide = false,
            scope = "schools", cities = listOf("تهران"),
            isHolidayFlag = false, source = ""
        )
        assertFalse(item.classify("fa").isTraffic)
    }

    @Test
    fun cancelledTombstoneRemovesClosureAndStaleRevCannotResurrect() {
        val bundled = emergencyDoc(3)
        val cachedNewer = emergencyDoc(4, cancelled = """["1405-10-8"]""")
        val resolved = HolidayData.resolveHolidayDoc(bundled, cachedNewer)
        val hd = HolidayData.parse(resolved)
        assertTrue(hd.emergencyFor(1405, 10, 8, "fa", "تهران").isEmpty())
        assertEquals(1, hd.emergencyFor(1405, 10, 7, "fa", "تهران").size)

        // Older rev as cached copy must not overwrite newer bundled doc.
        val stale = HolidayData.resolveHolidayDoc(cachedNewer, bundled)
        assertTrue(
            HolidayData.parse(stale).emergencyFor(1405, 10, 8, "fa", "تهران").isEmpty()
        )
    }

    @Test
    fun cityScopedTombstoneOnlyRemovesThatCity() {
        val doc = JSONObject(
            emergencyDoc(
                5,
                cancelled = """[{"date": "1405-10-8", "cities": ["تهران"]}]"""
            )
        )
        val hd = HolidayData.parse(doc)
        assertTrue(hd.emergencyFor(1405, 10, 8, "fa", "تهران").isEmpty())
    }

    @Test
    fun legacyDocsUnionButTombstoneStillApplies() {
        val legacy = emergencyDoc(0, cancelled = """["1405-10-8"]""")
        val resolved = HolidayData.resolveHolidayDoc(legacy, null, archiveText = null)
        val hd = HolidayData.parse(resolved)
        assertTrue(hd.emergencyFor(1405, 10, 8, "fa", "تهران").isEmpty())
        assertEquals(1, hd.emergencyFor(1405, 10, 7, "fa", "تهران").size)
    }

    @Test
    fun pinHashRoundTripAndLegacyVerify() {
        val stored = PrivacyPin.hash("1234")
        assertTrue(PrivacyPin.isHashed(stored))
        assertFalse(stored.contains("1234"))
        assertTrue(PrivacyPin.verify("1234", stored))
        assertFalse(PrivacyPin.verify("9999", stored))
        // Legacy plaintext still verifies once, for migration.
        assertTrue(PrivacyPin.verify("1234", "1234"))
        assertFalse(PrivacyPin.verify("0000", "1234"))
        assertTrue(PrivacyPin.verify("anything", ""))
    }

    @Test
    fun christmasWindowEdgesMatchWeb() {
        assertFalse(NativeCalendarLogic.isChristmasWindow(12, 23))
        assertTrue(NativeCalendarLogic.isChristmasWindow(12, 24))
        assertTrue(NativeCalendarLogic.isChristmasWindow(12, 31))
        assertTrue(NativeCalendarLogic.isChristmasWindow(1, 1))
        assertTrue(NativeCalendarLogic.isChristmasWindow(1, 2))
        assertFalse(NativeCalendarLogic.isChristmasWindow(1, 3))
    }
}
