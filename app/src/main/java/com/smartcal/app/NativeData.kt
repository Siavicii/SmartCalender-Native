package com.smartcal.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Native data layer for SmartCalender (weather, city search, market, holidays).
 *
 * Threading (ANR): every function here performs blocking network I/O.
 * Callers MUST invoke them off the main thread, e.g. from
 * `withContext(Dispatchers.IO) { fetchWeather(...) }`. Never call from the
 * UI/main thread — that would freeze the UI and risk an ANR.
 *
 * Security (OWASP MASVS-NETWORK): HTTPS only (cleartext and downgrade
 * redirects are refused), bounded timeouts, bounded response size,
 * URL-encoded user input, defensive JSON parsing, no secrets and no logging
 * of response bodies.
 *
 * Dependencies: Android SDK (org.json) + java.net only.
 */

/** Minimal HTTPS GET helper. Returns the body as text, or null on any failure. */
object NativeNet {

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val MAX_REDIRECTS = 3

    // Hard cap so a hostile/broken endpoint cannot exhaust memory.
    private const val MAX_BODY_BYTES = 5 * 1024 * 1024

    private const val USER_AGENT = "SmartCalender-Native/1.0 (Android)"

    /**
     * Blocking HTTPS GET. Returns null for non-HTTPS URLs, non-2xx status,
     * oversized bodies, timeouts, and any I/O error. Redirects are followed
     * manually (max [MAX_REDIRECTS]) and only to HTTPS targets.
     * Must be called off the main thread.
     */
    fun get(url: String): String? {
        var current = url
        repeat(MAX_REDIRECTS + 1) {
            val parsed = try {
                URL(current)
            } catch (e: Exception) {
                return null
            }
            // HTTPS only: refuse cleartext and exotic schemes outright.
            if (!parsed.protocol.equals("https", ignoreCase = true)) return null

            var connection: HttpURLConnection? = null
            try {
                connection = (parsed.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false // handled manually, HTTPS-only
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                }

                when (connection.responseCode) {
                    in 200..299 -> return readBody(connection)
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location") ?: return null
                        // Resolve relative redirects, then re-validate scheme next loop.
                        current = URL(parsed, location).toString()
                    }
                    else -> return null
                }
            } catch (e: Exception) {
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null // too many redirects
    }

    private fun readBody(connection: HttpURLConnection): String? {
        if (connection.contentLengthLong > MAX_BODY_BYTES) return null
        val builder = StringBuilder()
        var totalChars = 0
        BufferedReader(
            InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)
        ).use { reader ->
            val buffer = CharArray(8_192)
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                totalChars += read
                if (totalChars > MAX_BODY_BYTES) return null
                builder.append(buffer, 0, read)
            }
        }
        return builder.toString()
    }
}

// ---------------------------------------------------------------------------
// Weather
// ---------------------------------------------------------------------------

data class DayForecast(
    val date: String,
    val code: Int,
    val max: Double,
    val min: Double,
    val rainProb: Int
)

data class WeatherInfo(
    val temp: Double,
    val feels: Double,
    val humidity: Int,
    val wind: Double,
    val code: Int,
    val isDay: Boolean,
    val daily: List<DayForecast>,
    val aqi: Int?,
    val pm25: Double?
)

/**
 * Current weather + 5-day forecast (Open-Meteo) merged with air quality.
 * AQI/PM2.5 are best-effort: if that request fails they are null while the
 * weather still returns. Returns null if the weather request itself fails.
 * Blocking — call from Dispatchers.IO.
 */
fun fetchWeather(lat: Double, lon: Double): WeatherInfo? {
    if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    val latStr = String.format(Locale.US, "%.6f", lat)
    val lonStr = String.format(Locale.US, "%.6f", lon)

    val weatherUrl = "https://api.open-meteo.com/v1/forecast" +
        "?latitude=$latStr&longitude=$lonStr" +
        "&current=temperature_2m,apparent_temperature,relative_humidity_2m," +
        "precipitation,weather_code,wind_speed_10m,is_day" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min," +
        "precipitation_probability_max" +
        "&forecast_days=5&timezone=auto"

    val body = NativeNet.get(weatherUrl) ?: return null
    val root = try {
        JSONObject(body)
    } catch (e: Exception) {
        return null
    }
    val current = root.optJSONObject("current") ?: return null

    val temp = current.optDouble("temperature_2m", Double.NaN)
    if (temp.isNaN()) return null

    val daily = mutableListOf<DayForecast>()
    root.optJSONObject("daily")?.let { d ->
        val dates = d.optJSONArray("time")
        val codes = d.optJSONArray("weather_code")
        val maxes = d.optJSONArray("temperature_2m_max")
        val mins = d.optJSONArray("temperature_2m_min")
        val rains = d.optJSONArray("precipitation_probability_max")
        val count = dates?.length() ?: 0
        for (i in 0 until count) {
            val date = dates?.optString(i).orEmpty()
            if (date.isEmpty()) continue
            daily += DayForecast(
                date = date,
                code = codes?.optInt(i, -1) ?: -1,
                max = maxes?.optDouble(i, Double.NaN) ?: Double.NaN,
                min = mins?.optDouble(i, Double.NaN) ?: Double.NaN,
                rainProb = rains?.optInt(i, 0) ?: 0
            )
        }
    }

    // Air quality is optional enrichment; never fail the weather for it.
    var aqi: Int? = null
    var pm25: Double? = null
    try {
        val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality" +
            "?latitude=$latStr&longitude=$lonStr&current=pm2_5,us_aqi&timezone=auto"
        val aqiBody = NativeNet.get(aqiUrl)
        if (aqiBody != null) {
            val aqiCurrent = JSONObject(aqiBody).optJSONObject("current")
            if (aqiCurrent != null) {
                val aqiValue = aqiCurrent.optDouble("us_aqi", Double.NaN)
                if (!aqiValue.isNaN()) aqi = aqiValue.roundToLong().toInt()
                val pmValue = aqiCurrent.optDouble("pm2_5", Double.NaN)
                if (!pmValue.isNaN()) pm25 = pmValue
            }
        }
    } catch (e: Exception) {
        // Keep aqi/pm25 null.
    }

    return WeatherInfo(
        temp = temp,
        feels = current.optDouble("apparent_temperature", temp),
        humidity = current.optInt("relative_humidity_2m", 0),
        wind = current.optDouble("wind_speed_10m", 0.0),
        code = current.optInt("weather_code", -1),
        isDay = current.optInt("is_day", 1) == 1,
        daily = daily,
        aqi = aqi,
        pm25 = pm25
    )
}

// ---------------------------------------------------------------------------
// City search
// ---------------------------------------------------------------------------

data class CityResult(
    val name: String,
    val lat: Double,
    val lon: Double,
    val country: String
)

/**
 * Geocoding search (Open-Meteo, Persian names). Returns up to 6 results,
 * empty list on no match or any failure. Blocking — call from Dispatchers.IO.
 */
fun searchCity(q: String): List<CityResult> {
    val query = q.trim()
    if (query.isEmpty()) return emptyList()
    val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
    val url = "https://geocoding-api.open-meteo.com/v1/search" +
        "?name=$encoded&count=6&language=fa&format=json"
    val body = NativeNet.get(url) ?: return emptyList()
    return try {
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
        buildList {
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                val lat = item.optDouble("latitude", Double.NaN)
                val lon = item.optDouble("longitude", Double.NaN)
                if (name.isEmpty() || lat.isNaN() || lon.isNaN()) continue
                val country = item.optString("country").trim()
                    .ifEmpty { item.optString("admin1").trim() }
                add(CityResult(name = name, lat = lat, lon = lon, country = country))
            }
        }
    } catch (e: Exception) {
        emptyList()
    }
}

// ---------------------------------------------------------------------------
// Market
// ---------------------------------------------------------------------------

data class MarketItem(
    val label: String,          // fa label (web market.js n)
    val value: String,
    val change: String,
    val cat: String = "fx",     // "gold" | "fx" (web payload gold[]/fx[])
    val labelKu: String = label,
    val labelEn: String = label,
    val price: Double = 0.0
)

data class MarketResult(val items: List<MarketItem>, val sourceFa: String, val sourceKu: String, val sourceEn: String, val live: Boolean)

/**
 * Port of web js/market.js fetchMarket() (Siavicii/SmartCalender-Android):
 * TGJU live (call5/call4 via SmartCal proxy + direct) -> Nobitex usdt/paxg ->
 * Wallex -> Tetherland -> open.er-api + gold-api XAU/XAG -> baseline fallback.
 * Same keys, thresholds, derivations (g18 from ounce, coins from g18) and
 * labels as the web version. Blocking — call from Dispatchers.IO.
 */
private const val SMARTCAL_PROXY = "https://smartcal-proxy.siavash-hesami.workers.dev"

private fun getViaProxy(target: String): String? {
    NativeNet.get(target)?.takeIf { it.length > 150 }?.let { return it }
    val enc = URLEncoder.encode(target, StandardCharsets.UTF_8.name())
    return NativeNet.get("$SMARTCAL_PROXY/?url=$enc")?.takeIf { it.length > 150 }
}

private data class TgjuNode(val p: Double, val dp: Double)

private fun parseTgjuNode(node: JSONObject?, divBy10: Boolean = true): TgjuNode {
    if (node == null) return TgjuNode(0.0, 0.0)
    fun clean(v: Any?): Double {
        var str = v?.toString() ?: "0"
        val fa = "۰۱۲۳۴۵۶۷۸۹"; val ar = "٠١٢٣٤٥٦٧٨٩"
        str = str.map { c -> when { c in fa -> '0' + fa.indexOf(c); c in ar -> '0' + ar.indexOf(c); else -> c } }.joinToString("")
            .replace(Regex("[,%\\s٪]"), "")
        return str.toDoubleOrNull() ?: 0.0
    }
    val rawP = clean(node.opt("p"))
    val p = if (divBy10) Math.round(rawP / 10).toDouble() else Math.round(rawP).toDouble()
    var rawDp = clean(node.opt("dp"))
    val dt = node.optString("dt").lowercase()
    if (rawDp == 0.0 && rawP > 0) {
        val rawD = Math.abs(clean(node.opt("d")))
        if (rawD > 0) {
            val prevP = if (dt == "low") rawP + rawD else rawP - rawD
            if (prevP > 0) rawDp = rawD / prevP * 100
        }
    }
    val dp = when { rawDp == 0.0 -> 0.0; dt == "low" -> -Math.abs(rawDp); dt == "high" -> Math.abs(rawDp); else -> rawDp }
    return TgjuNode(p, Math.round(dp * 100) / 100.0)
}

fun fetchMarketFull(): MarketResult {
    // LATEST_MARKET_BASELINE from web market.js (last-resort only)
    val bUsd = 268500.0; val bOunce = 3862.0
    val bust = System.currentTimeMillis().toString()

    // 1) TGJU live (web fetchTgjuLive)
    var tg: Map<String, TgjuNode>? = null
    for (host in listOf("call5", "call4")) {
        try {
            val txt = getViaProxy("https://$host.tgju.org/ajax.json?_=$bust") ?: continue
            val c = JSONObject(txt).optJSONObject("current") ?: continue
            val usd = parseTgjuNode(c.optJSONObject("price_dollar_rl"))
            val g18 = parseTgjuNode(c.optJSONObject("geram18"))
            if (usd.p >= 50000 && g18.p >= 3000000) {
                tg = mapOf(
                    "usd" to usd, "g18" to g18,
                    "eur" to parseTgjuNode(c.optJSONObject("price_eur")),
                    "gbp" to parseTgjuNode(c.optJSONObject("price_gbp")),
                    "aed" to parseTgjuNode(c.optJSONObject("price_aed")),
                    "tryP" to parseTgjuNode(c.optJSONObject("price_try")),
                    "cad" to parseTgjuNode(c.optJSONObject("price_cad")),
                    "g24" to parseTgjuNode(c.optJSONObject("geram24")),
                    "emami" to parseTgjuNode(c.optJSONObject("sekee")),
                    "nim" to parseTgjuNode(c.optJSONObject("nim")),
                    "rob" to parseTgjuNode(c.optJSONObject("rob")),
                    "ounce" to parseTgjuNode(c.optJSONObject("ons"), false),
                    "silver_g" to parseTgjuNode(c.optJSONObject("silver_999"))
                )
                break
            }
        } catch (_: Exception) {}
    }

    // 2) Iranian crypto USDT (web fetchCryptoIrStats): Nobitex -> Wallex -> Tetherland
    var usdtToman: Double? = null; var usdtChg: Double? = null; var paxgChg: Double? = null
    try {
        val txt = getViaProxy("https://api.nobitex.ir/market/stats?srcCurrency=usdt,paxg&dstCurrency=rls&_t=$bust")
        val stats = txt?.let { JSONObject(it).optJSONObject("stats") }
        stats?.optJSONObject("usdt-rls")?.let {
            val p = Math.round(it.optDouble("latest", 0.0) / 10).toDouble()
            if (p in 50000.0..900000.0) { usdtToman = p; usdtChg = it.optDouble("dayChange", Double.NaN).takeUnless { d -> d.isNaN() } }
        }
        stats?.optJSONObject("paxg-rls")?.let { paxgChg = it.optDouble("dayChange", Double.NaN).takeUnless { d -> d.isNaN() } }
    } catch (_: Exception) {}
    if (usdtToman == null) try {
        val txt = getViaProxy("https://api.wallex.ir/v1/markets")
        val u = txt?.let { JSONObject(it).optJSONObject("result")?.optJSONObject("symbols")?.optJSONObject("USDTTMN")?.optJSONObject("stats") }
        val p = u?.optString("lastPrice")?.toDoubleOrNull()?.let { Math.round(it).toDouble() }
        if (p != null && p in 50000.0..900000.0) { usdtToman = p; usdtChg = u.optString("24h_ch").toDoubleOrNull() }
    } catch (_: Exception) {}
    if (usdtToman == null) try {
        val txt = getViaProxy("https://api.tetherland.com/currencies")
        val u = txt?.let { JSONObject(it).optJSONObject("data")?.optJSONObject("currencies")?.optJSONObject("USDT") }
        val p = u?.optDouble("price", 0.0)?.let { Math.round(it).toDouble() }
        if (p != null && p in 50000.0..900000.0) { usdtToman = p; usdtChg = u.optDouble("diff24d", Double.NaN).takeUnless { d -> d.isNaN() } }
    } catch (_: Exception) {}

    // 3) Global FX + gold/silver ounce (web fetchGlobalFxAndGold)
    var ratioEur = 295400.0 / 268500; var ratioGbp = 351200.0 / 268500
    var ratioAed = 73150.0 / 268500; var ratioTry = 5365.0 / 268500; var ratioCad = 192100.0 / 268500
    var fxUpdated = false; var ounceGlobal: Double? = null; var silverOz: Double? = null
    try {
        val rates = NativeNet.get("https://open.er-api.com/v6/latest/USD")?.let { JSONObject(it).optJSONObject("rates") }
        if (rates != null) {
            fun inv(k: String): Double? = rates.optDouble(k, 0.0).takeIf { it > 0 }?.let { 1.0 / it }
            inv("EUR")?.let { ratioEur = it }; inv("GBP")?.let { ratioGbp = it }
            inv("AED")?.let { ratioAed = it }; inv("TRY")?.let { ratioTry = it }
            inv("CAD")?.let { ratioCad = it }; fxUpdated = true
        }
    } catch (_: Exception) {}
    try {
        val price = NativeNet.get("https://api.gold-api.com/price/XAU")?.let { JSONObject(it).optDouble("price", 0.0) }
        if (price != null && price > 1800) ounceGlobal = Math.round(price).toDouble()
    } catch (_: Exception) {}
    try {
        val price = NativeNet.get("https://api.gold-api.com/price/XAG")?.let { JSONObject(it).optDouble("price", 0.0) }
        if (price != null && price > 10) silverOz = Math.round(price * 100) / 100.0
    } catch (_: Exception) {}

    // 4) Compose payload exactly like web fetchMarket()
    val live: Boolean
    val srcFa: String; val srcKu: String; val srcEn: String
    val usdPrice: Double
    when {
        tg != null && tg["usd"]!!.p >= 50000 -> { usdPrice = tg["usd"]!!.p; live = true; srcFa = "TGJU زنده"; srcKu = "TGJU زیندوو"; srcEn = "TGJU live" }
        usdtToman != null -> { usdPrice = usdtToman!!; live = true; srcFa = "بازار لحظه‌ای تتر / تومان"; srcKu = "بازاڕی تێتەر"; srcEn = "USDT/Toman market" }
        else -> { usdPrice = bUsd; live = false
            srcFa = if (fxUpdated) "نرخ جهانی + آخرین نرخ آزاد" else "آخرین نرخ ثبت‌شده"
            srcKu = "دوایین نرخی تۆمارکراو"; srcEn = "Last recorded rates" }
    }
    val ouncePrice = tg?.get("ounce")?.p?.takeIf { it >= 1800 } ?: ounceGlobal ?: bOunce
    val calcG18 = Math.round((ouncePrice / 31.1035) * 0.75 * usdPrice * 0.992 / 100) * 100.0
    val g18Price = tg?.get("g18")?.p?.takeIf { it >= 3000000 } ?: calcG18
    val g24Price = tg?.get("g24")?.p?.takeIf { it >= 4000000 } ?: Math.round(g18Price * 24 / 18 / 100) * 100.0
    val emamiPrice = tg?.get("emami")?.p?.takeIf { it >= 30000000 } ?: Math.round(g18Price * 10.18 / 10000) * 10000.0
    val nimPrice = tg?.get("nim")?.p?.takeIf { it >= 15000000 } ?: Math.round(emamiPrice * 0.525 / 10000) * 10000.0
    val robPrice = tg?.get("rob")?.p?.takeIf { it >= 8000000 } ?: Math.round(emamiPrice * 0.286 / 10000) * 10000.0
    fun fxPrice(key: String, ratio: Double, roundTo: Double): Double =
        tg?.get(key)?.p?.takeIf { it >= 1000 } ?: Math.round(usdPrice * ratio / roundTo) * roundTo
    fun chg(key: String, fallback: Double?): String {
        val dp = tg?.get(key)?.dp
        return formatChange(if (dp != null && dp != 0.0) dp else fallback ?: Double.NaN)
    }
    fun toman(v: Double) = "${formatGrouped(v)} تومان"
    val items = mutableListOf(
        MarketItem("طلای ۱۸ عیار (هر گرم)", toman(g18Price), chg("g18", paxgChg), "gold", "زێڕی ١٨ عەیار (گرام)", "18K gold (gram)", g18Price),
        MarketItem("طلای ۲۴ عیار (هر گرم)", toman(g24Price), chg("g24", tg?.get("g18")?.dp ?: paxgChg), "gold", "زێڕی ٢٤ عەیار (گرام)", "24K gold (gram)", g24Price),
        MarketItem("سکه امامی (تمام)", toman(emamiPrice), chg("emami", null), "gold", "سکەی ئیمامی", "Emami coin", emamiPrice),
        MarketItem("نیم‌سکه بهار آزادی", toman(nimPrice), chg("nim", null), "gold", "نیو سکە", "Half coin", nimPrice),
        MarketItem("ربع‌سکه بهار آزادی", toman(robPrice), chg("rob", null), "gold", "چارەکە سکە", "Quarter coin", robPrice),
        MarketItem("انس جهانی طلا", "$" + formatGrouped(ouncePrice), chg("ounce", null), "gold", "ئۆنسی جیهانی زێڕ", "Gold ounce", ouncePrice)
    )
    tg?.get("silver_g")?.p?.takeIf { it > 0 }?.let {
        items += MarketItem("نقره ۹۹۹ (هر گرم)", toman(it), chg("silver_g", null), "gold", "زیوی ٩٩٩ (گرام)", "Silver 999 (gram)", it)
    }
    silverOz?.let { items += MarketItem("انس جهانی نقره", "$" + formatGrouped(it, 2), "", "gold", "ئۆنسی جیهانی زیو", "Silver ounce", it) }
    items += listOf(
        MarketItem("دلار آمریکا (بازار آزاد)", toman(usdPrice), chg("usd", usdtChg), "fx", "دۆلاری ئەمریکا", "US dollar (free market)", usdPrice),
        MarketItem("یورو اروپا (EUR)", toman(fxPrice("eur", ratioEur, 50.0)), chg("eur", null), "fx", "یۆرۆ (EUR)", "Euro (EUR)", fxPrice("eur", ratioEur, 50.0)),
        MarketItem("پوند انگلیس (GBP)", toman(fxPrice("gbp", ratioGbp, 50.0)), chg("gbp", null), "fx", "پاوەند (GBP)", "Pound (GBP)", fxPrice("gbp", ratioGbp, 50.0)),
        MarketItem("درهم امارات (AED)", toman(fxPrice("aed", ratioAed, 10.0)), chg("aed", null), "fx", "درهەم (AED)", "Dirham (AED)", fxPrice("aed", ratioAed, 10.0)),
        MarketItem("لیر ترکیه (TRY)", toman(fxPrice("tryP", ratioTry, 5.0)), chg("tryP", null), "fx", "لیرەی تورکیا (TRY)", "Turkish lira (TRY)", fxPrice("tryP", ratioTry, 5.0)),
        MarketItem("دلار کانادا (CAD)", toman(fxPrice("cad", ratioCad, 50.0)), chg("cad", null), "fx", "دۆلاری کەنەدا (CAD)", "Canadian dollar (CAD)", fxPrice("cad", ratioCad, 50.0))
    )
    return MarketResult(items, srcFa, srcKu, srcEn, live)
}

/** Back-compat wrapper. Blocking — call from Dispatchers.IO. */
fun fetchMarket(): List<MarketItem> = fetchMarketFull().items

/** Remote daily_fal.json refresh (web fal-bank.js syncRemoteDailyFal). */
fun fetchDailyFalOnline(): String? {
    for (url in listOf(
        "https://cdn.jsdelivr.net/gh/Siavicii/SmartCalender-Android@main/daily_fal.json",
        "https://raw.githubusercontent.com/Siavicii/SmartCalender-Android/main/daily_fal.json"
    )) {
        val body = NativeNet.get(url) ?: continue
        try { if (JSONObject(body).optJSONObject("langs") != null) return body } catch (_: Exception) {}
    }
    return null
}

// ---------------------------------------------------------------------------
// Holidays
// ---------------------------------------------------------------------------

/**
 * Raw holidays.json from the SmartCalender-Android repo via jsDelivr CDN.
 * Returns null on network failure or if the payload is not valid JSON.
 * Blocking — call from Dispatchers.IO.
 */
fun fetchHolidaysOnline(): String? {
    val body = NativeNet.get(
        "https://cdn.jsdelivr.net/gh/Siavicii/SmartCalender-Android@main/holidays.json"
    ) ?: return null
    val trimmed = body.trim()
    if (trimmed.isEmpty()) return null
    return try {
        // Validate shape before handing it to callers; accept object or array.
        if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        body
    } catch (e: Exception) {
        null
    }
}

// ---------------------------------------------------------------------------
// Persian labels
// ---------------------------------------------------------------------------

/** Persian label for an Open-Meteo / WMO weather code. */
fun weatherLabelFa(code: Int): String = when (code) {
    0 -> "آفتابی"
    1 -> "عمدتاً صاف"
    2 -> "نیمه‌ابری"
    3 -> "ابری"
    45, 48 -> "مه"
    51, 53, 55 -> "نم‌نم باران"
    56, 57 -> "نم‌نم یخ‌زده"
    61 -> "باران خفیف"
    63 -> "باران"
    65 -> "باران شدید"
    66, 67 -> "باران یخ‌زده"
    71 -> "برف خفیف"
    73 -> "برف"
    75 -> "برف شدید"
    77 -> "دانه‌های برف"
    80 -> "رگبار خفیف"
    81 -> "رگبار باران"
    82 -> "رگبار شدید"
    85, 86 -> "رگبار برف"
    95 -> "رعدوبرق"
    96, 99 -> "رعدوبرق با تگرگ"
    else -> "نامشخص"
}

/** Persian label for a US AQI value. */
fun aqiLabelFa(aqi: Int): String = when {
    aqi < 0 -> "نامشخص"
    aqi <= 50 -> "خوب"
    aqi <= 100 -> "متوسط"
    aqi <= 150 -> "ناسالم برای گروه‌های حساس"
    aqi <= 200 -> "ناسالم"
    aqi <= 300 -> "بسیار ناسالم"
    else -> "خطرناک"
}

// ---------------------------------------------------------------------------
// Private formatting helpers
// ---------------------------------------------------------------------------

/** "1234567.89" -> "1,234,568" (decimals = 0) or "1,234,567.89" (decimals = 2). */
private fun formatGrouped(value: Double, decimals: Int = 0): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    return if (decimals <= 0) {
        String.format(Locale.US, "%,d", value.roundToLong())
    } else {
        String.format(Locale.US, "%,.${decimals}f", value)
    }
}

/** Signed percent change, e.g. "+1.23%" / "-0.45%"; empty when unknown. */
private fun formatChange(change: Double): String {
    if (change.isNaN() || change.isInfinite()) return ""
    return String.format(Locale.US, "%+.2f%%", change)
}


fun weatherLabel(code: Int, lang: String): String = when (lang) {
    "en" -> when (code) { 0 -> "Sunny"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog";
        51, 53, 55 -> "Drizzle"; 61 -> "Light rain"; 63 -> "Rain"; 65 -> "Heavy rain"; 71 -> "Light snow"; 73 -> "Snow";
        75 -> "Heavy snow"; 80, 81, 82 -> "Showers"; 95, 96, 99 -> "Thunderstorm"; else -> "Unknown" }
    "ku" -> when (code) { 0 -> "هەتاوی"; 1 -> "زۆربەی ڕوون"; 2 -> "کەمێک هەور"; 3 -> "هەور"; 45, 48 -> "تەم";
        51, 53, 55 -> "نمەباران"; 61 -> "بارانی سووک"; 63 -> "باران"; 65 -> "بارانی قورس"; 71 -> "بەفری سووک"; 73 -> "بەفر";
        75 -> "بەفری قورس"; 80, 81, 82 -> "ڕەشەبا"; 95, 96, 99 -> "هەورەبرووسکە"; else -> "نەناسراو" }
    else -> weatherLabelFa(code)
}
fun aqiLabel(aqi: Int, lang: String): String = when (lang) {
    "en" -> when { aqi < 0 -> "Unknown"; aqi <= 50 -> "Good"; aqi <= 100 -> "Moderate"; aqi <= 150 -> "Unhealthy for sensitive groups"; aqi <= 200 -> "Unhealthy"; aqi <= 300 -> "Very unhealthy"; else -> "Hazardous" }
    "ku" -> when { aqi < 0 -> "نەناسراو"; aqi <= 50 -> "باش"; aqi <= 100 -> "مامناوەند"; aqi <= 150 -> "خراپ بۆ گرووپە هەستیارەکان"; aqi <= 200 -> "خراپ"; aqi <= 300 -> "زۆر خراپ"; else -> "مەترسیدار" }
    else -> aqiLabelFa(aqi)
}
