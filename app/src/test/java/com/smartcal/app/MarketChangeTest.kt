package com.smartcal.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarketChangeTest {
    @Test fun validZeroChangeIsShownNotMissing() {
        val node = parseTgjuNode(JSONObject("""{"p":"253308000","d":"0","dp":"0","dt":""}"""))
        assertEquals(0.0, node.dp!!, 0.0)
        assertEquals("+0.00%", resolveMarketChange(node.dp, -1.5, approxFallback = true))
    }
    @Test fun missingNodeUsesApproxFallback() {
        assertNull(parseTgjuNode(null).dp)
        assertEquals("~-1.50%", resolveMarketChange(null, -1.5, approxFallback = true))
        assertEquals("", resolveMarketChange(null, null))
    }
    @Test fun missingFieldsAreNotZero() {
        assertNull(parseTgjuNode(JSONObject("""{"p":"1000"}""")).dp)
    }
    @Test fun nonzeroAndDerivedChangeKeepSign() {
        assertEquals(-0.32, parseTgjuNode(JSONObject("""{"p":"2949400","d":"9500","dp":"0.32","dt":"low"}""")).dp!!, 0.001)
        assertEquals("+0.02%", resolveMarketChange(0.02, null))
    }
    @Test fun firstRunNotificationStateIsHonest() {
        // Default pref ON + no permission on first run must not show ON.
        assertEquals(StatusNotifUiState.NEEDS_PERMISSION, statusNotifUiState(true, false, false))
        assertEquals(StatusNotifUiState.ON, statusNotifUiState(true, true, true))
        assertEquals(StatusNotifUiState.OFF, statusNotifUiState(false, true, true))
        assertEquals(StatusNotifUiState.NEEDS_PERMISSION, statusNotifUiState(true, true, false))
    }
    @Test fun languageSwitchRoundTripIsUniform() {
        // fa -> ku -> en -> fa: labels and digits always follow selection.
        assertEquals("بازار", tr("fa", "بازار", "بازاڕ", "Market"))
        assertEquals("بازاڕ", tr("ku", "بازار", "بازاڕ", "Market"))
        assertEquals("Market", tr("en", "بازار", "بازاڕ", "Market"))
        assertEquals("بازار", tr("fa", "بازار", "بازاڕ", "Market"))
        assertEquals("۱۴۰۵", locDigits("fa", "1405"))
        assertEquals("1405", locDigits("en", "۱۴۰۵"))
        assertEquals("۱۴۰۵", locDigits("fa", locDigits("en", "۱۴۰۵")))
        assertEquals("January", gregorianMonth("en", 1))
        assertEquals("ژانویه", gregorianMonth("fa", 1))
    }
    @Test fun approxPercentLocalizes() {
        assertEquals("~+0.00%", locPercent("en", 0.0, approx = true))
        assertEquals(true, locPercent("fa", 0.0, approx = true).contains("~+۰٫۰۰٪"))
    }
}
