package com.smartcal.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Kurdish (Rojhalat / Sorani) calendar. It shares months and month lengths
 * with the Jalali calendar; only the year numbering differs (+1321).
 */
object KurdishCalendar {
    const val YEAR_OFFSET = 1321

    /** Month names in Kurdish (Sorani) script, Farvardin..Esfand order. */
    val monthNamesFa: List<String> = listOf(
        "خاکەلێوە", "گوڵان", "جۆزەردان", "پووشپەڕ",
        "گەلاوێژ", "خەرمانان", "ڕەزبەر", "خەزەڵوەر",
        "سەرماوەز", "بەفرانبار", "ڕێبەندان", "ڕەشەمێ"
    )

    /** Latin transliteration of [monthNamesFa], same order. */
    val monthNamesKu: List<String> = listOf(
        "Xakelêwe", "Gulan", "Cozerdan", "Pûşperr",
        "Gelawêj", "Xermanan", "Rezber", "Xezelwer",
        "Sermawiz", "Befranbar", "Rêbendan", "Reşemê"
    )

    /** Jalali (jy, jm, jd) -> Kurdish (year, month, day). */
    fun fromJalali(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> =
        Triple(jy + YEAR_OFFSET, jm, jd)
}

val jalaliMonthNames: List<String> = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر",
    "مرداد", "شهریور", "مهر", "آبان",
    "آذر", "دی", "بهمن", "اسفند"
)

val gregorianMonthNamesFa: List<String> = listOf(
    "ژانویه", "فوریه", "مارس", "آوریل",
    "مه", "ژوئن", "ژوئیه", "اوت",
    "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
)

private const val FA_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

/** Converts ASCII and Arabic-Indic digits to Persian digits; other chars pass through. */
fun faDigits(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s) {
        sb.append(
            when (c) {
                in '0'..'9' -> FA_DIGITS[c - '0']
                in '٠'..'٩' -> FA_DIGITS[c - '٠']
                else -> c
            }
        )
    }
    return sb.toString()
}

/**
 * Persian-formatted number: Persian digits, ٬ (U+066C) thousand separator,
 * ٫ (U+066B) decimal separator. Integral values render without a fraction.
 */
fun faNum(n: Number): String {
    val raw = when (n) {
        is Double, is Float -> {
            val d = n.toDouble()
            if (d == d.toLong().toDouble() && d.isFinite()) d.toLong().toString() else d.toString()
        }
        else -> n.toLong().toString()
    }
    val negative = raw.startsWith("-")
    val unsigned = if (negative) raw.substring(1) else raw
    val intPart = unsigned.substringBefore('.')
    val fracPart = unsigned.substringAfter('.', "")
    val grouped = StringBuilder()
    for ((i, c) in intPart.withIndex()) {
        if (i > 0 && (intPart.length - i) % 3 == 0) grouped.append('٬')
        grouped.append(c)
    }
    val result = buildString {
        if (negative) append('-')
        append(grouped)
        if (fracPart.isNotEmpty()) {
            append('٫')
            append(fracPart)
        }
    }
    return faDigits(result)
}

data class NoteItem(
    val id: Long,
    val title: String,
    val body: String,
    val dateKey: String,
    val reminderAt: Long,
    val done: Boolean = false
)

object NotesStore {
    private const val PREFS = "smartcal_native"
    private const val KEY_NOTES = "notes_json"

    fun load(ctx: Context): List<NoteItem> {
        val json = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NOTES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        NoteItem(
                            id = o.optLong("id"),
                            title = o.optString("title"),
                            body = o.optString("body"),
                            dateKey = o.optString("dateKey"),
                            reminderAt = o.optLong("reminderAt"),
                            done = o.optBoolean("done", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(ctx: Context, notes: List<NoteItem>) {
        val arr = JSONArray()
        for (note in notes) {
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("body", note.body)
                    put("dateKey", note.dateKey)
                    put("reminderAt", note.reminderAt)
                    put("done", note.done)
                }
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES, arr.toString())
            .apply()
    }
}

/** Stable per-note request code shared by scheduling and cancelling. */
private fun reminderReqCode(id: Long): Int {
    val code = (id and 0x7FFF_FFFFL).toInt()
    return if (code == 0) 2001 else code
}

/**
 * Schedules [note]'s reminder via the existing [AlarmReceiver], whose
 * extras are "title" / "body" / "reqCode". Its companion handles
 * AlarmManager exact-alarm permission checks (canScheduleExactAlarms on
 * API 31+, inexact fallback) and persists the alarm for boot rescheduling.
 * No-op when reminderAt is unset (<= 0) or already past.
 */
fun scheduleReminder(ctx: Context, note: NoteItem) {
    if (note.reminderAt <= System.currentTimeMillis()) return
    AlarmReceiver.scheduleAlarm(
        context = ctx,
        triggerMs = note.reminderAt,
        title = note.title.ifBlank { "یادآور Smart Cal" },
        body = note.body,
        reqCode = reminderReqCode(note.id)
    )
}

fun cancelReminder(ctx: Context, id: Long) {
    val reqCode = reminderReqCode(id)
    try {
        val intent = Intent(ctx, AlarmReceiver::class.java).apply {
            putExtra("reqCode", reqCode)
        }
        val pi = PendingIntent.getBroadcast(
            ctx, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi)
        pi.cancel()
    } catch (_: Exception) {
        // Best effort: still drop the persisted copy below.
    }
    AlarmReceiver.removeSavedAlarm(ctx, reqCode)
}

/** (Persian city name, IANA time zone) pairs for the world clock. */
val worldCities: List<Pair<String, String>> = listOf(
    "تهران" to "Asia/Tehran",
    "لندن" to "Europe/London",
    "نیویورک" to "America/New_York",
    "توکیو" to "Asia/Tokyo",
    "دبی" to "Asia/Dubai",
    "برلین" to "Europe/Berlin",
    "پاریس" to "Europe/Paris",
    "سیدنی" to "Australia/Sydney",
    "تورنتو" to "America/Toronto",
    "استانبول" to "Europe/Istanbul",
    "بغداد" to "Asia/Baghdad",
    "کابل" to "Asia/Kabul"
)

/** Current time in [zone] as Persian-digit "HH:mm" (24-hour). */
fun worldTime(zone: String): String {
    val format = SimpleDateFormat("HH:mm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone(zone)
    }
    return faDigits(format.format(Date()))
}

/** Days from today until the next Nowruz (1 Farvardin); 0 on Nowruz itself. */
fun daysUntilNowruz(): Int {
    val today = JalaliHelper.todayJalali()
    if (today.month == 1 && today.day == 1) return 0
    val nowruz = JalaliHelper.jalaliToGregorian(today.year + 1, 1, 1)
    val now = Calendar.getInstance()
    val utc = TimeZone.getTimeZone("UTC")
    val from = Calendar.getInstance(utc).apply {
        clear()
        set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH), 12, 0, 0)
    }
    val to = Calendar.getInstance(utc).apply {
        clear()
        set(nowruz.year, nowruz.month - 1, nowruz.day, 12, 0, 0)
    }
    return ((to.timeInMillis - from.timeInMillis) / 86_400_000L).toInt()
}

/** Persian zodiac names indexed by Jalali month (Farvardin = حمل .. Esfand = حوت). */
val zodiacFa: List<String> = listOf(
    "حمل", "ثور", "جوزا", "سرطان",
    "اسد", "سنبله", "میزان", "عقرب",
    "قوس", "جدی", "دلو", "حوت"
)

/**
 * Deterministic daily-fal index in [0, count) for a date key
 * (e.g. "1405-10-07"): FNV-1a hash, stable across runs and devices.
 * Returns 0 when count <= 0.
 */
fun dailyFalIndex(dateKey: String, count: Int): Int {
    if (count <= 0) return 0
    var hash = -3750763034362895579L // FNV-1a 64-bit offset basis
    for (c in dateKey) {
        hash = hash xor c.code.toLong()
        hash *= 1099511628211L // FNV prime
    }
    return ((hash % count) + count).toInt() % count
}


// ---- Localized name tables (verbatim from web js/i18n-data.js) ----
val jalaliMonthNamesEn = listOf("Farvardin","Ordibehesht","Khordad","Tir","Mordad","Shahrivar","Mehr","Aban","Azar","Dey","Bahman","Esfand")
val kurdishMonthNamesEn = listOf("Xakelêwe","Gullan","Cozerdan","Pûşper","Gelawêj","Xermanan","Rezber","Gelarêzan","Sermawez","Befranbar","Rêbendan","Reşeme")
val gregorianMonthNamesEn = listOf("January","February","March","April","May","June","July","August","September","October","November","December")
val weekdaySatFa = listOf("شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنج‌شنبه","جمعه")
val weekdaySatKu = listOf("شەممە","یەکشەممە","دووشەممە","سێشەممە","چوارشەممە","پێنجشەممە","هەینی")
val weekdaySatEn = listOf("Saturday","Sunday","Monday","Tuesday","Wednesday","Thursday","Friday")
val weekdayShortFa = listOf("ش","ی","د","س","چ","پ","ج")
val weekdayShortKu = listOf("ش","ی","د","س","چ","پ","هـ")
val weekdayShortEn = listOf("Sat","Sun","Mon","Tue","Wed","Thu","Fri")
val zodiacKu = listOf("بەرخ","گا","دووانە","قرژاڵ","شێر","کچ","تەرازوو","دووپشک","کەوان","بزن","دۆڵچە","ماسی")
val zodiacEn = listOf("Aries","Taurus","Gemini","Cancer","Leo","Virgo","Libra","Scorpio","Sagittarius","Capricorn","Aquarius","Pisces")

fun jalaliMonth(lang: String, m: Int) = when (lang) { "ku" -> KurdishCalendar.monthNamesFa[m-1]; "en" -> jalaliMonthNamesEn[m-1]; else -> jalaliMonthNames[m-1] }
fun kurdishMonth(lang: String, m: Int) = if (lang == "en") kurdishMonthNamesEn[m-1] else KurdishCalendar.monthNamesFa[m-1]
fun gregorianMonth(lang: String, m: Int) = if (lang == "en") gregorianMonthNamesEn[m-1] else gregorianMonthNamesFa[m-1]
fun weekdaySat(lang: String) = when (lang) { "ku" -> weekdaySatKu; "en" -> weekdaySatEn; else -> weekdaySatFa }
fun weekdayShort(lang: String) = when (lang) { "ku" -> weekdayShortKu; "en" -> weekdayShortEn; else -> weekdayShortFa }
fun zodiacName(lang: String, m: Int) = when (lang) { "ku" -> zodiacKu[m-1]; "en" -> zodiacEn[m-1]; else -> zodiacFa[m-1] }
/** Digits per language: fa/ku Persian digits, en Latin (web fa() behavior). */
fun locDigits(lang: String, s: String) = if (lang == "en") s else faDigits(s)
fun locNum(lang: String, n: Number): String {
    val fa = faNum(n)
    if (lang != "en") return fa
    val map = mapOf('۰' to '0','۱' to '1','۲' to '2','۳' to '3','۴' to '4','۵' to '5','۶' to '6','۷' to '7','۸' to '8','۹' to '9','٬' to ',','٫' to '.')
    return fa.map { map[it] ?: it }.joinToString("")
}
