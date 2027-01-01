package com.smartcal.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeV203RegressionTest {

    @Test
    fun yearsHaveNoThousandSeparator() {
        assertEquals("۱۴۰۵", locYear("fa", 1405))
        assertEquals("۲۷۲۶", locYear("fa", 2726))
        assertEquals("2027", locYear("en", 2027))
        assertFalse(locYear("fa", 1405).contains('٬'))
        assertFalse(locYear("en", 2726).contains(','))
    }

    @Test
    fun percentSignOrderIsCorrect() {
        val fa = locPercent("fa", 0.43)
        assertTrue(fa.contains("+"))
        assertTrue(fa.indexOf('+') < fa.indexOf('٪'))
        assertEquals("-1.00%", locPercent("en", -1.0))
        assertEquals("+0.00%", locPercent("en", 0.0).replace("+", "+"))
    }

    @Test
    fun cityNamesLocalizeBothWays() {
        assertEquals("تهران", OccasionsCatalog.canonicalCity("Tehran"))
        assertEquals("تهران", OccasionsCatalog.translateCity("Tehran", "fa"))
        assertEquals("Tehran", OccasionsCatalog.translateCity("تهران", "en"))
        assertEquals("تاران", OccasionsCatalog.translateCity("Tehran", "ku"))
        assertEquals("تهران", OccasionsCatalog.provinceOf("Tehran"))
    }

    @Test
    fun versionComparisonDetectsNewerRelease() {
        assertTrue(compareVersions("2.0.4", "2.0.3") > 0)
        assertTrue(compareVersions("v2.1.0", "2.0.9") > 0)
        assertEquals(0, compareVersions("2.0.3", "v2.0.3"))
        assertTrue(compareVersions("2.0.2", "2.0.3") < 0)
    }

    @Test
    fun defaultCardOrderHasAllCalendarCards() {
        assertEquals(6, DEFAULT_CAL_CARDS.size)
        assertTrue(DEFAULT_CAL_CARDS.containsAll(
            listOf("weatherCard", "prayerCard", "calCard", "dayDetailCard", "countdownCard", "monthEvCard")
        ))
    }
}
