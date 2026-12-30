package com.smartcal.app

import java.util.Calendar

/**
 * Pure calendar logic for SmartCal Native (Jalali, Kurdish, and Gregorian grids).
 *
 * Kept free of Android/Compose types so it can be unit-tested on the JVM
 * (see NativeCalendarLogicTest). Date conversion itself is delegated to [JalaliHelper].
 */
object NativeCalendarLogic {

    /** Christmas festive window, unified with web v84.19: 24 Dec through 2 Jan. */
    fun isChristmasWindow(gregorianMonth: Int, gregorianDay: Int): Boolean =
        (gregorianMonth == 12 && gregorianDay in 24..31) ||
            (gregorianMonth == 1 && gregorianDay in 1..2)

    val monthNamesFa = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    /** Week starts on Saturday in the Persian calendar. */
    val weekdayNamesFa = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

    data class DayCell(
        val jalaliDay: Int,
        val gregorianDay: Int,
        val gregorianMonth: Int,
        /** 0 = Saturday … 6 = Friday. */
        val weekdayIndex: Int,
        val isFriday: Boolean
    )

    /** Unified cell supporting Jalali, Kurdish, and Gregorian primary views. */
    data class GridCell(
        val primaryDay: Int,
        val secondaryDay: Int,
        val jy: Int,
        val jm: Int,
        val jd: Int,
        val gy: Int,
        val gm: Int,
        val gd: Int,
        /** 0 = Saturday … 6 = Friday. */
        val weekdaySatIndex: Int
    )

    /** Converts Latin digits in [value] to Persian digits; other chars pass through. */
    fun toFaDigits(value: Any): String {
        val fa = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
        return value.toString().map { c -> if (c in '0'..'9') fa[c - '0'] else c }.joinToString("")
    }

    /**
     * Column index (0 = Saturday) of the first day of the given Jalali month,
     * i.e. how many blank cells precede day 1 in a Saturday-first grid.
     */
    fun firstDayOffset(jalaliYear: Int, jalaliMonth: Int): Int {
        val g = JalaliHelper.jalaliToGregorian(jalaliYear, jalaliMonth, 1)
        val cal = Calendar.getInstance().apply {
            clear()
            set(g.year, g.month - 1, g.day, 12, 0, 0)
        }
        // Calendar: Sunday=1 … Saturday=7. Saturday-first offset: Sat=0, Sun=1, …, Fri=6.
        return cal.get(Calendar.DAY_OF_WEEK) % 7
    }

    /** Saturday-based weekday index (0 = Saturday … 6 = Friday) for a Gregorian date. */
    fun gregorianWeekdaySatIndex(gy: Int, gm: Int, gd: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(gy, gm - 1, gd, 12, 0, 0)
        }
        return cal.get(Calendar.DAY_OF_WEEK) % 7
    }

    /** All day cells of a Jalali month, in order. */
    fun monthCells(jalaliYear: Int, jalaliMonth: Int): List<DayCell> {
        val length = JalaliHelper.jalaliMonthLength(jalaliYear, jalaliMonth)
        val offset = firstDayOffset(jalaliYear, jalaliMonth)
        return (1..length).map { day ->
            val g = JalaliHelper.jalaliToGregorian(jalaliYear, jalaliMonth, day)
            val weekday = (offset + day - 1) % 7
            DayCell(
                jalaliDay = day,
                gregorianDay = g.day,
                gregorianMonth = g.month,
                weekdayIndex = weekday,
                isFriday = weekday == 6
            )
        }
    }

    /**
     * Builds a month grid for any [calType] ("jalali", "kurdish", "gregorian") and
     * configurable [firstDay] (0=Sat, 1=Sun, 2=Mon).
     * When [calType] == "gregorian", [viewYear] and [viewMonth] are Gregorian (gy, gm);
     * otherwise they are Jalali (jy, jm).
     */
    fun buildMonthGrid(
        calType: String,
        viewYear: Int,
        viewMonth: Int,
        firstDay: Int = 0
    ): Pair<Int, List<GridCell>> {
        val safeFirst = ((firstDay % 7) + 7) % 7
        return if (calType == "gregorian") {
            val len = JalaliHelper.gregorianMonthLength(viewYear, viewMonth)
            val firstSatIdx = gregorianWeekdaySatIndex(viewYear, viewMonth, 1)
            val lead = ((firstSatIdx - safeFirst) % 7 + 7) % 7
            val list = ArrayList<GridCell>(len)
            for (gd in 1..len) {
                val j = JalaliHelper.gregorianToJalali(viewYear, viewMonth, gd)
                val satIdx = (firstSatIdx + gd - 1) % 7
                list.add(
                    GridCell(
                        primaryDay = gd,
                        secondaryDay = j.day,
                        jy = j.year,
                        jm = j.month,
                        jd = j.day,
                        gy = viewYear,
                        gm = viewMonth,
                        gd = gd,
                        weekdaySatIndex = satIdx
                    )
                )
            }
            lead to list
        } else {
            val len = JalaliHelper.jalaliMonthLength(viewYear, viewMonth)
            val firstSatIdx = firstDayOffset(viewYear, viewMonth)
            val lead = ((firstSatIdx - safeFirst) % 7 + 7) % 7
            val list = ArrayList<GridCell>(len)
            for (jd in 1..len) {
                val g = JalaliHelper.jalaliToGregorian(viewYear, viewMonth, jd)
                val satIdx = (firstSatIdx + jd - 1) % 7
                list.add(
                    GridCell(
                        primaryDay = jd,
                        secondaryDay = g.day,
                        jy = viewYear,
                        jm = viewMonth,
                        jd = jd,
                        gy = g.year,
                        gm = g.month,
                        gd = g.day,
                        weekdaySatIndex = satIdx
                    )
                )
            }
            lead to list
        }
    }

    /** Previous/next month as (year, month), rolling the year at the edges. */
    fun shiftMonth(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val total = (year * 12 + (month - 1)) + delta
        val y = Math.floorDiv(total, 12)
        val m = Math.floorMod(total, 12) + 1
        return Pair(y, m)
    }

    /** Font scale is stored as a percent in the same range the WebView UI uses. */
    fun clampFontScalePct(pct: Int): Int = pct.coerceIn(90, 118)
}
