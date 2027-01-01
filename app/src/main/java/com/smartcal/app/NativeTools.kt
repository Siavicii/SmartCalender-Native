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
 * Kurdish (Rojhalat / Sorani) calendar. Shares months and month lengths
 * with the Jalali calendar; year numbering is Jalali + 1321.
 */
object KurdishCalendar {
    const val YEAR_OFFSET = 1321

    val monthNamesFa: List<String> = listOf(
        "خاکەلێوە", "گوڵان", "جۆزەردان", "پووشپەڕ",
        "گەلاوێژ", "خەرمانان", "ڕەزبەر", "گەڵاڕێزان",
        "سەرماوەز", "بەفرانبار", "ڕێبەندان", "ڕەشەمێ"
    )

    val monthNamesKu: List<String> = listOf(
        "Xakelêwe", "Gulan", "Cozerdan", "Pûşperr",
        "Gelawêj", "Xermanan", "Rezber", "Gelarêzan",
        "Sermawiz", "Befranbar", "Rêbendan", "Reşemê"
    )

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

val gregorianMonthNamesKu: List<String> = listOf(
    "کانوونی دووەم", "شوبات", "ئادار", "نیسان",
    "ئایار", "حوزەیران", "تەمموز", "ئاب",
    "ئەیلوول", "تشرینی یەکەم", "تشرینی دووەم", "کانوونی یەکەم"
)

private const val FA_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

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

fun toLatinDigits(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s) {
        sb.append(
            when (c) {
                in '۰'..'۹' -> '0' + (c - '۰')
                in '٠'..'٩' -> '0' + (c - '٠')
                else -> c
            }
        )
    }
    return sb.toString()
}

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
    val done: Boolean = false,
    val category: String = "personal", // personal, work, finance, shopping, urgent
    val priority: Int = 0,             // 0 normal, 1 medium, 2 high
    val colorHex: String = "",
    val pinned: Boolean = false,
    val remindTimeStr: String = "",
    val remindDayBefore: Boolean = false
)

object NotesStore {
    private const val PREFS = "smartcal_native"
    private const val KEY_NOTES = "notes_json"

    fun load(ctx: Context): List<NoteItem> {
        val json = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NOTES, null) ?: return emptyList()
        return parseJson(json)
    }

    fun parseJson(json: String): List<NoteItem> {
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        NoteItem(
                            id = o.optLong("id", System.currentTimeMillis() + i),
                            title = o.optString("title"),
                            body = o.optString("body"),
                            dateKey = o.optString("dateKey"),
                            reminderAt = o.optLong("reminderAt", 0L),
                            done = o.optBoolean("done", false),
                            category = o.optString("category", "personal").ifBlank { "personal" },
                            priority = o.optInt("priority", 0).coerceIn(0, 2),
                            colorHex = o.optString("colorHex", ""),
                            pinned = o.optBoolean("pinned", false),
                            remindTimeStr = o.optString("remindTimeStr", ""),
                            remindDayBefore = o.optBoolean("remindDayBefore", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun toJsonArray(notes: List<NoteItem>): JSONArray {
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
                    put("category", note.category)
                    put("priority", note.priority)
                    put("colorHex", note.colorHex)
                    put("pinned", note.pinned)
                    put("remindTimeStr", note.remindTimeStr)
                    put("remindDayBefore", note.remindDayBefore)
                }
            )
        }
        return arr
    }

    fun save(ctx: Context, notes: List<NoteItem>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES, toJsonArray(notes).toString())
            .apply()
    }

    fun exportIcs(notes: List<NoteItem>): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//SmartCal Native//FA")
        for (n in notes) {
            val parts = n.dateKey.split("-")
            if (parts.size != 3) continue
            val jy = parts[0].toIntOrNull() ?: continue
            val jm = parts[1].toIntOrNull() ?: continue
            val jd = parts[2].toIntOrNull() ?: continue
            val g = JalaliHelper.jalaliToGregorian(jy, jm.coerceIn(1, 12), jd.coerceIn(1, 31))
            val dt = String.format(Locale.US, "%04d%02d%02d", g.year, g.month, g.day)
            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:smartcal-${n.id}@smartcal.app")
            sb.appendLine("DTSTART;VALUE=DATE:$dt")
            sb.appendLine("SUMMARY:${n.title.replace("\n", " ")}")
            if (n.body.isNotBlank()) {
                sb.appendLine("DESCRIPTION:${n.body.replace("\n", "\\n")}")
            }
            sb.appendLine("END:VEVENT")
        }
        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }
}

private fun reminderReqCode(id: Long): Int {
    val code = (id and 0x3FFF_FFFFL).toInt()
    return if (code == 0) 2001 else code
}

private fun dayBeforeReqCode(id: Long): Int = reminderReqCode(id) or 0x4000_0000

fun scheduleReminder(ctx: Context, note: NoteItem) {
    val now = System.currentTimeMillis()
    if (note.reminderAt > now) {
        AlarmReceiver.scheduleAlarm(
            context = ctx,
            triggerMs = note.reminderAt,
            title = note.title.ifBlank { "یادآور Smart Cal" },
            body = note.body,
            reqCode = reminderReqCode(note.id)
        )
    }
    if (note.remindDayBefore) {
        val dayBeforeMs = (if (note.reminderAt > 0L) note.reminderAt else noteDateMorningMs(note.dateKey)) - 86_400_000L
        if (dayBeforeMs > now) {
            AlarmReceiver.scheduleAlarm(
                context = ctx,
                triggerMs = dayBeforeMs,
                title = "⏰ فردا: " + note.title.ifBlank { "یادآور Smart Cal" },
                body = note.body,
                reqCode = dayBeforeReqCode(note.id)
            )
        }
    }
}

private fun noteDateMorningMs(dateKey: String): Long {
    val p = dateKey.split("-")
    if (p.size != 3) return 0L
    val jy = p[0].toIntOrNull() ?: return 0L
    val jm = p[1].toIntOrNull() ?: return 0L
    val jd = p[2].toIntOrNull() ?: return 0L
    val g = JalaliHelper.jalaliToGregorian(jy, jm.coerceIn(1, 12), jd.coerceIn(1, 31))
    return Calendar.getInstance().apply {
        set(g.year, g.month - 1, g.day, 9, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

fun cancelReminder(ctx: Context, id: Long) {
    for (reqCode in listOf(reminderReqCode(id), dayBeforeReqCode(id))) {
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
        } catch (_: Exception) {}
        AlarmReceiver.removeSavedAlarm(ctx, reqCode)
    }
}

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

private val worldCityTranslations: Map<String, Pair<String, String>> = mapOf(
    "تهران" to ("تاران" to "Tehran"),
    "لندن" to ("لەندەن" to "London"),
    "نیویورک" to ("نیویۆرک" to "New York"),
    "توکیو" to ("تۆکیۆ" to "Tokyo"),
    "دبی" to ("دوبەی" to "Dubai"),
    "برلین" to ("بەرلین" to "Berlin"),
    "پاریس" to ("پاریس" to "Paris"),
    "سیدنی" to ("سیدنی" to "Sydney"),
    "تورنتو" to ("تۆرۆنتۆ" to "Toronto"),
    "استانبول" to ("ئەستەمبوڵ" to "Istanbul"),
    "بغداد" to ("بەغدا" to "Baghdad"),
    "کابل" to ("کابول" to "Kabul")
)

fun worldCityLabel(faName: String, lang: String): String = when (lang) {
    "ku" -> worldCityTranslations[faName]?.first ?: faName
    "en" -> worldCityTranslations[faName]?.second ?: faName
    else -> faName
}

fun worldTime(zone: String): String {
    val format = SimpleDateFormat("HH:mm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone(zone)
    }
    return faDigits(format.format(Date()))
}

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

val zodiacFa: List<String> = listOf(
    "حمل", "ثور", "جوزا", "سرطان",
    "اسد", "سنبله", "میزان", "عقرب",
    "قوس", "جدی", "دلو", "حوت"
)

fun dailyFalIndex(dateKey: String, count: Int): Int {
    if (count <= 0) return 0
    var hash = -3750763034362895579L
    for (c in dateKey) {
        hash = hash xor c.code.toLong()
        hash *= 1099511628211L
    }
    return ((hash % count) + count).toInt() % count
}

val jalaliMonthNamesEn = listOf("Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar", "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand")
val kurdishMonthNamesEn = listOf("Xakelêwe", "Gullan", "Cozerdan", "Pûşper", "Gelawêj", "Xermanan", "Rezber", "Gelarêzan", "Sermawez", "Befranbar", "Rêbendan", "Reşeme")
val gregorianMonthNamesEn = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
val weekdaySatFa = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه")
val weekdaySatKu = listOf("شەممە", "یەکشەممە", "دووشەممە", "سێشەممە", "چوارشەممە", "پێنجشەممە", "هەینی")
val weekdaySatEn = listOf("Saturday", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
val weekdayShortFa = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
val weekdayShortKu = listOf("ش", "ی", "د", "س", "چ", "پ", "هـ")
val weekdayShortEn = listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")
val zodiacKu = listOf("بەرخ", "گا", "دووانە", "قرژاڵ", "شێر", "کچ", "تەرازوو", "دووپشک", "کەوان", "بزن", "دۆڵچە", "ماسی")
val zodiacEn = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")

fun jalaliMonth(lang: String, m: Int): String = when (lang) {
    "ku" -> KurdishCalendar.monthNamesFa[(m - 1).coerceIn(0, 11)]
    "en" -> jalaliMonthNamesEn[(m - 1).coerceIn(0, 11)]
    else -> jalaliMonthNames[(m - 1).coerceIn(0, 11)]
}

fun kurdishMonth(lang: String, m: Int): String =
    if (lang == "en") kurdishMonthNamesEn[(m - 1).coerceIn(0, 11)] else KurdishCalendar.monthNamesFa[(m - 1).coerceIn(0, 11)]

fun gregorianMonth(lang: String, m: Int): String = when (lang) {
    "en" -> gregorianMonthNamesEn[(m - 1).coerceIn(0, 11)]
    "ku" -> gregorianMonthNamesKu[(m - 1).coerceIn(0, 11)]
    else -> gregorianMonthNamesFa[(m - 1).coerceIn(0, 11)]
}

fun weekdaySat(lang: String): List<String> = when (lang) {
    "ku" -> weekdaySatKu
    "en" -> weekdaySatEn
    else -> weekdaySatFa
}

fun weekdayShort(lang: String): List<String> = when (lang) {
    "ku" -> weekdayShortKu
    "en" -> weekdayShortEn
    else -> weekdayShortFa
}

fun zodiacName(lang: String, m: Int): String = when (lang) {
    "ku" -> zodiacKu[(m - 1).coerceIn(0, 11)]
    "en" -> zodiacEn[(m - 1).coerceIn(0, 11)]
    else -> zodiacFa[(m - 1).coerceIn(0, 11)]
}

fun locDigits(lang: String, s: String): String = if (lang == "en") toLatinDigits(s) else faDigits(s)

fun locNum(lang: String, n: Number): String {
    val fa = faNum(n)
    if (lang != "en") return fa
    val map = mapOf(
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٬' to ',', '٫' to '.'
    )
    return fa.map { map[it] ?: it }.joinToString("")
}

/** Year without thousand separators (۱۴۰۵ / 2726 / 2027), digits localized. */
fun locYear(lang: String, year: Int): String = locDigits(lang, year.toString())

/**
 * Signed percent with correct visual order in RTL and LTR:
 * fa/ku -> ‎+۰٫۴۳٪‎ rendered with the sign before the number and ٪ after it,
 * using bidi isolates so Android does not flip it to ٪۰٫۴۳+ .
 * en -> +0.43%.
 */
fun locPercent(lang: String, value: Double, decimals: Int = 2, approx: Boolean = false): String {
    val sign = if (value < 0) "-" else "+"
    val abs = kotlin.math.abs(value)
    val num = locNum(lang, (abs * 100).let { kotlin.math.round(it) / 100.0 })
    // locNum groups and localizes; ensure fixed decimals for small percents
    val fixed = if (decimals == 2) {
        val raw = String.format(java.util.Locale.US, "%.2f", abs)
        locDigits(lang, raw).replace('.', if (lang == "en") '.' else '٫')
    } else num
    val pct = if (lang == "en") "%" else "٪"
    val pre = if (approx) "~" else ""
    return if (lang == "en") "$pre$sign$fixed$pct" else "\u2066$pre$sign$fixed$pct\u2069"
}

fun localizedFontChoices(lang: String): List<Pair<String, String>> = listOf(
    "vazirmatn" to when (lang) { "en" -> "1. Vazirmatn + Inter"; "ku" -> "١. وەزیرمەتن (Vazirmatn)"; else -> "۱. وزیرمتن + اینتر (Vazirmatn)" },
    "iransans" to when (lang) { "en" -> "2. Shabnam / IRANSans"; "ku" -> "٢. شەبنەم / ئێرانسەنس"; else -> "۲. شبنم / ایران‌سنس (Shabnam)" },
    "estedad" to when (lang) { "en" -> "3. IBM Plex Sans"; "ku" -> "٣. ئای‌بی‌ئێم پلێکس"; else -> "۳. آی‌بی‌ام پلکس (IBM Plex)" },
    "sahel" to when (lang) { "en" -> "4. Sahel"; "ku" -> "٤. ساحل (Sahel)"; else -> "۴. ساحل (Sahel)" },
    "notosans" to when (lang) { "en" -> "5. Noto Sans Arabic"; "ku" -> "٥. نۆتۆ سەنس"; else -> "۵. نوتو سنس (Noto Sans)" },
    "notonaskh" to when (lang) { "en" -> "6. Noto Naskh Classic"; "ku" -> "٦. نۆتۆ نەسخی ڕەسەن"; else -> "۶. نوتو نسخ اصیل (Noto Naskh)" },
    "dastkhat" to when (lang) { "en" -> "7. Cairo & Readex"; "ku" -> "٧. کایرۆ (Cairo)"; else -> "۷. کایرو / ریدکس (Cairo)" }
)

fun localizedUiStyleName(id: String, lang: String): String = when (id) {
    "ios26" -> "iOS 26 Liquid Glass"
    "android17" -> "Android 17 Expressive"
    "classic" -> when (lang) { "en" -> "Modern Card (Classic)"; "ku" -> "کارتی مۆدێرن (Classic)"; else -> "کارت مدرن (Classic)" }
    "glass" -> when (lang) { "en" -> "Aurora Glass"; "ku" -> "شووشەیی شەفەق (Glass)"; else -> "شیشه‌ای شفق (Glass)" }
    "minimal" -> when (lang) { "en" -> "Swiss Minimal"; "ku" -> "مینیمالی سویسری"; else -> "مینیمال سوئیسی (Swiss)" }
    "bento" -> when (lang) { "en" -> "Capsule Bento"; "ku" -> "کەپسوولی و بێنتۆ"; else -> "کپسولی و بنتو (Bento)" }
    "neumorph" -> when (lang) { "en" -> "Soft Neumorphism"; "ku" -> "نیۆمۆرفیزمی نەرم"; else -> "نئومورفیسم برجسته" }
    "cyber" -> when (lang) { "en" -> "Cyber Galaxy Neon"; "ku" -> "نیۆنی گەلەئەستێرە"; else -> "نئون کهکشانی" }
    "persian" -> when (lang) { "en" -> "Persian Heritage"; "ku" -> "کلاسیکی ڕۆژهەڵاتی"; else -> "کلاسیک ایرانی" }
    "nordic" -> when (lang) { "en" -> "Nordic Frost"; "ku" -> "نۆردیکی سەهۆڵی"; else -> "نوردیک یخی" }
    "amoled" -> when (lang) { "en" -> "Pure Black (AMOLED)"; "ku" -> "ڕەشی تەواو (AMOLED)"; else -> "مشکی مطلق (AMOLED)" }
    "matcha" -> when (lang) { "en" -> "Nature Matcha"; "ku" -> "ئارامیی سروشت (Matcha)"; else -> "آرامش طبیعت (Matcha)" }
    "sunset" -> when (lang) { "en" -> "Warm Sunset"; "ku" -> "خۆرئاوابوون (Sunset)"; else -> "غروب آفتاب (Sunset)" }
    "paper" -> when (lang) { "en" -> "Book Paper"; "ku" -> "کاغەزی / کتێبی"; else -> "کاغذی / کتابی (Paper)" }
    "nowruz" -> when (lang) { "en" -> "🌸 Nowruz Spring"; "ku" -> "🌸 نەورۆز و بەهار"; else -> "🌸 نوروز و سال نو شمسی" }
    "christmas" -> when (lang) { "en" -> "🎄 Christmas & New Year"; "ku" -> "🎄 کریسمس و ساڵی نوێ"; else -> "🎄 کریسمس و سال نو میلادی" }
    "yalda" -> when (lang) { "en" -> "🍉 Yalda Night"; "ku" -> "🍉 شەوی یەڵدا (چلە)"; else -> "🍉 شب یلدا (چله)" }
    "glassdark" -> when (lang) { "en" -> "Dark Neon Glass"; "ku" -> "شووشەیی تاریک"; else -> "شیشه‌ای تیره (Glass Dark)" }
    "warmcream" -> when (lang) { "en" -> "Warm Cream"; "ku" -> "کرێمیی گەرم"; else -> "روشن و گرم (Warm Cream)" }
    "brutal" -> when (lang) { "en" -> "Neo-Brutal"; "ku" -> "بوێرانە (Brutal)"; else -> "جسورانه (Brutal)" }
    "birthday" -> when (lang) { "en" -> "🎂 Birthday Party"; "ku" -> "🎂 جەژنی لەدایکبوون"; else -> "🎂 جشن تولد" }
    else -> id
}

val DEFAULT_CAL_CARDS = listOf("weatherCard", "prayerCard", "calCard", "dayDetailCard", "countdownCard", "monthEvCard")
val DEFAULT_MKT_CARDS = listOf("mktRatesCard", "mktProCard")
