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
 * Native data layer for SmartCalender (weather, IP geolocation, city search, market, holidays).
 *
 * Threading (ANR): every function here performs blocking network I/O.
 * Callers MUST invoke them off the main thread (`Dispatchers.IO`).
 *
 * Security (OWASP MASVS-NETWORK): HTTPS only (cleartext and downgrade
 * redirects are refused), bounded timeouts, bounded response size,
 * URL-encoded user input, defensive JSON parsing.
 */
object NativeNet {

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val MAX_REDIRECTS = 3
    private const val MAX_BODY_BYTES = 5 * 1024 * 1024
    private const val USER_AGENT = "SmartCalender-Native/2.0 (Android)"

    fun get(url: String): String? {
        var current = url
        repeat(MAX_REDIRECTS + 1) {
            val parsed = try {
                URL(current)
            } catch (_: Exception) {
                return null
            }
            if (!parsed.protocol.equals("https", ignoreCase = true)) return null

            var connection: HttpURLConnection? = null
            try {
                connection = (parsed.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                }

                when (connection.responseCode) {
                    in 200..299 -> return readBody(connection)
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location") ?: return null
                        current = URL(parsed, location).toString()
                    }
                    else -> return null
                }
            } catch (_: Exception) {
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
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
// Zero-permission IP Geolocation ("مکان من" / Country Auto-Detect)
// ---------------------------------------------------------------------------

data class IpLocationResult(
    val city: String,
    val countryCode: String,
    val countryName: String,
    val lat: Double,
    val lon: Double,
    val region: String = ""
)

fun detectLocationByIp(): IpLocationResult? {
    try {
        val body = NativeNet.get("https://ipwho.is/?lang=fa")
        if (body != null) {
            val o = JSONObject(body)
            if (o.optBoolean("success", true)) {
                val lat = o.optDouble("latitude", Double.NaN)
                val lon = o.optDouble("longitude", Double.NaN)
                val city = o.optString("city").trim()
                val cc = o.optString("country_code").trim().uppercase(Locale.US)
                val cn = o.optString("country").trim()
                if (!lat.isNaN() && !lon.isNaN() && city.isNotEmpty()) {
                    return IpLocationResult(city, cc.ifEmpty { "IR" }, cn, lat, lon, o.optString("region").trim())
                }
            }
        }
    } catch (_: Exception) {}

    try {
        val body = NativeNet.get("https://get.geojs.io/v1/ip/geo.json")
        if (body != null) {
            val o = JSONObject(body)
            val lat = o.optString("latitude").toDoubleOrNull()
            val lon = o.optString("longitude").toDoubleOrNull()
            val city = o.optString("city").trim()
            val cc = o.optString("country_code").trim().uppercase(Locale.US)
            val cn = o.optString("country").trim()
            if (lat != null && lon != null && city.isNotEmpty()) {
                return IpLocationResult(city, cc.ifEmpty { "IR" }, cn, lat, lon, o.optString("region").trim())
            }
        }
    } catch (_: Exception) {}
    return null
}

/**
 * Reverse-geocode coordinates to a district/area name in Persian
 * (web location.js parity: Nominatim with accept-language=fa).
 * Returns e.g. "ولنجک" for north Tehran, or "" when unavailable.
 */
fun reverseGeocodeArea(lat: Double, lon: Double): String {
    return try {
        val latStr = String.format(Locale.US, "%.6f", lat)
        val lonStr = String.format(Locale.US, "%.6f", lon)
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2" +
            "&lat=$latStr&lon=$lonStr&zoom=14&accept-language=fa,en"
        val body = NativeNet.get(url) ?: return ""
        val addr = JSONObject(body).optJSONObject("address") ?: return ""
        listOf("suburb", "neighbourhood", "city_district", "district", "town", "village")
            .firstNotNullOfOrNull { k -> addr.optString(k).trim().takeIf { it.isNotEmpty() } }
            ?: ""
    } catch (_: Exception) {
        ""
    }
}

// ---------------------------------------------------------------------------
// Weather + UV + Sunrise/Sunset + AQI (Open-Meteo + optional WAQI token)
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
    val pm25: Double?,
    val uvMax: Double = 0.0,
    val rainProbToday: Int = 0,
    val sunrise: String = "",
    val sunset: String = "",
    val observedAt: String = "",
    val aqiSource: String = ""
)

fun fetchWeather(lat: Double, lon: Double, waqiToken: String = ""): WeatherInfo? {
    if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    val latStr = String.format(Locale.US, "%.6f", lat)
    val lonStr = String.format(Locale.US, "%.6f", lon)

    val weatherUrl = "https://api.open-meteo.com/v1/forecast" +
        "?latitude=$latStr&longitude=$lonStr" +
        "&current=temperature_2m,apparent_temperature,relative_humidity_2m," +
        "precipitation,weather_code,wind_speed_10m,is_day" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min," +
        "precipitation_probability_max,uv_index_max,sunrise,sunset" +
        "&forecast_days=6&timezone=auto"

    val body = NativeNet.get(weatherUrl) ?: return null
    val root = try {
        JSONObject(body)
    } catch (_: Exception) {
        return null
    }
    val current = root.optJSONObject("current") ?: return null
    val temp = current.optDouble("temperature_2m", Double.NaN)
    if (temp.isNaN()) return null

    val daily = mutableListOf<DayForecast>()
    var uvMax = 0.0
    var rainProbToday = 0
    var sunriseStr = ""
    var sunsetStr = ""
    root.optJSONObject("daily")?.let { d ->
        val dates = d.optJSONArray("time")
        val codes = d.optJSONArray("weather_code")
        val maxes = d.optJSONArray("temperature_2m_max")
        val mins = d.optJSONArray("temperature_2m_min")
        val rains = d.optJSONArray("precipitation_probability_max")
        val uvs = d.optJSONArray("uv_index_max")
        val rises = d.optJSONArray("sunrise")
        val sets = d.optJSONArray("sunset")
        val count = dates?.length() ?: 0
        if (count > 0) {
            val u0 = uvs?.optDouble(0, 0.0) ?: 0.0
            if (!u0.isNaN()) uvMax = u0
            rainProbToday = rains?.optInt(0, 0) ?: 0
            sunriseStr = rises?.optString(0).orEmpty().substringAfter('T', "")
            sunsetStr = sets?.optString(0).orEmpty().substringAfter('T', "")
        }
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

    var aqi: Int? = null
    var pm25: Double? = null
    var aqiSource = ""
    val cleanToken = waqiToken.trim()
    if (cleanToken.isNotEmpty()) {
        try {
            val encTok = URLEncoder.encode(cleanToken, StandardCharsets.UTF_8.name())
            val waqiBody = NativeNet.get("https://api.waqi.info/feed/geo:$latStr;$lonStr/?token=$encTok")
            if (waqiBody != null) {
                val wo = JSONObject(waqiBody)
                if (wo.optString("status") == "ok") {
                    val data = wo.optJSONObject("data")
                    val v = data?.optInt("aqi", -1) ?: -1
                    if (v >= 0) {
                        aqi = v
                        val station = data?.optJSONObject("city")?.optString("name")?.trim().orEmpty()
                        aqiSource = if (station.isNotEmpty()) "WAQI • $station" else "WAQI"
                        val pm = data?.optJSONObject("iaqi")?.optJSONObject("pm25")
                            ?.optDouble("v", Double.NaN) ?: Double.NaN
                        if (!pm.isNaN()) pm25 = pm
                    }
                }
            }
        } catch (_: Exception) {}
    }
    if (aqi == null) {
        try {
            val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=$latStr&longitude=$lonStr&current=pm2_5,us_aqi&timezone=auto"
            val aqiBody = NativeNet.get(aqiUrl)
            if (aqiBody != null) {
                val aqiCurrent = JSONObject(aqiBody).optJSONObject("current")
                if (aqiCurrent != null) {
                    val aqiValue = aqiCurrent.optDouble("us_aqi", Double.NaN)
                    if (!aqiValue.isNaN()) { aqi = aqiValue.roundToLong().toInt(); aqiSource = "Open-Meteo CAMS" }
                    val pmValue = aqiCurrent.optDouble("pm2_5", Double.NaN)
                    if (!pmValue.isNaN()) pm25 = pmValue
                }
            }
        } catch (_: Exception) {}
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
        pm25 = pm25,
        uvMax = uvMax,
        rainProbToday = rainProbToday,
        sunrise = sunriseStr,
        sunset = sunsetStr,
        observedAt = current.optString("time").substringAfter('T', ""),
        aqiSource = aqiSource
    )
}

// ---------------------------------------------------------------------------
// City search
// ---------------------------------------------------------------------------

data class CityResult(
    val name: String,
    val lat: Double,
    val lon: Double,
    val country: String,
    val region: String = ""
)

fun searchCity(q: String, lang: String = "fa"): List<CityResult> {
    val query = q.trim()
    if (query.isEmpty()) return emptyList()
    val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
    val apiLang = if (lang == "en") "en" else "fa"
    val url = "https://geocoding-api.open-meteo.com/v1/search" +
        "?name=$encoded&count=8&language=$apiLang&format=json"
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
                val region = item.optString("admin1").trim()
                add(CityResult(name = name, lat = lat, lon = lon, country = country.ifEmpty { region }, region = region))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

// ---------------------------------------------------------------------------
// Market
// ---------------------------------------------------------------------------

data class MarketItem(
    val label: String,
    val value: String,
    val change: String,
    val cat: String = "fx",
    val labelKu: String = label,
    val labelEn: String = label,
    val price: Double = 0.0,
    val ico: String = ""
) {
    fun displayName(lang: String): String = when (lang) {
        "ku" -> labelKu
        "en" -> labelEn
        else -> label
    }
}

data class MarketResult(
    val items: List<MarketItem>,
    val sourceFa: String,
    val sourceKu: String,
    val sourceEn: String,
    val live: Boolean,
    val updatedAtMs: Long = System.currentTimeMillis()
)

private const val SMARTCAL_PROXY = "https://smartcal-proxy.siavash-hesami.workers.dev"

private fun getViaProxy(target: String): String? {
    NativeNet.get(target)?.takeIf { it.length > 150 }?.let { return it }
    val enc = URLEncoder.encode(target, StandardCharsets.UTF_8.name())
    return NativeNet.get("$SMARTCAL_PROXY/?url=$enc")?.takeIf { it.length > 150 }
}

internal data class TgjuNode(val p: Double, val dp: Double?)

internal fun resolveMarketChange(dp: Double?, fallback: Double?, approxFallback: Boolean = false): String =
    formatChange(dp ?: fallback ?: Double.NaN, approx = dp == null && approxFallback)

internal fun parseTgjuNode(node: JSONObject?, divBy10: Boolean = true): TgjuNode {
    if (node == null) return TgjuNode(0.0, null)
    fun clean(v: Any?): Double {
        var str = v?.toString() ?: "0"
        val fa = "۰۱۲۳۴۵۶۷۸۹"; val ar = "٠١٢٣٤٥٦٧٨٩"
        str = str.map { c -> when { c in fa -> '0' + fa.indexOf(c); c in ar -> '0' + ar.indexOf(c); else -> c } }.joinToString("")
            .replace(Regex("[,%\\s٪]"), "")
        return str.toDoubleOrNull() ?: 0.0
    }
    val rawP = clean(node.opt("p"))
    val p = if (divBy10) Math.round(rawP / 10).toDouble() else Math.round(rawP).toDouble()
    val hasDp = node.has("dp") && !node.isNull("dp")
    val hasD = node.has("d") && !node.isNull("d")
    var rawDp: Double? = if (hasDp) clean(node.opt("dp")) else null
    val dt = node.optString("dt").lowercase()
    if ((rawDp == null || rawDp == 0.0) && hasD && rawP > 0) {
        val rawD = Math.abs(clean(node.opt("d")))
        if (rawD > 0) {
            val prevP = if (dt == "low") rawP + rawD else rawP - rawD
            if (prevP > 0) rawDp = rawD / prevP * 100
        }
    }
    // Valid node with dp=0/d=0 means "no recorded change" -> 0.00%, not missing.
    // Missing node/fields (or no valid price) stays null so fallback can apply.
    val dp: Double? = when {
        rawP <= 0 -> null
        rawDp == null && !hasD -> null
        rawDp == null || rawDp == 0.0 -> 0.0
        dt == "low" -> -Math.abs(rawDp)
        dt == "high" -> Math.abs(rawDp)
        else -> rawDp
    }
    return TgjuNode(p, dp?.let { Math.round(it * 100) / 100.0 })
}

fun fetchMarketFull(): MarketResult {
    val bUsd = 268500.0; val bOunce = 3862.0
    val bust = System.currentTimeMillis().toString()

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

    val live: Boolean
    val srcFa: String; val srcKu: String; val srcEn: String
    val usdPrice: Double
    when {
        tg != null && tg["usd"]!!.p >= 50000 -> { usdPrice = tg["usd"]!!.p; live = true; srcFa = "TGJU زنده"; srcKu = "TGJU زیندوو"; srcEn = "TGJU live" }
        usdtToman != null -> { usdPrice = usdtToman!!; live = true; srcFa = "بازار لحظه‌ای تتر / تومان"; srcKu = "بازاڕی تێتەر"; srcEn = "USDT/Toman market" }
        else -> {
            usdPrice = bUsd; live = false
            srcFa = if (fxUpdated) "نرخ جهانی + آخرین نرخ آزاد" else "آخرین نرخ ثبت‌شده"
            srcKu = "دوایین نرخی تۆمارکراو"; srcEn = "Last recorded rates"
        }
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
    fun chg(key: String, fallback: Double?, approxFallback: Boolean = false): String =
        resolveMarketChange(tg?.get(key)?.dp, fallback, approxFallback)
    fun toman(v: Double) = "${formatGrouped(v)} تومان"

    val eurP = fxPrice("eur", ratioEur, 50.0)
    val gbpP = fxPrice("gbp", ratioGbp, 50.0)
    val aedP = fxPrice("aed", ratioAed, 10.0)
    val tryPr = fxPrice("tryP", ratioTry, 5.0)
    val cadP = fxPrice("cad", ratioCad, 50.0)

    val items = mutableListOf(
        MarketItem("طلای ۱۸ عیار (هر گرم)", toman(g18Price), chg("g18", paxgChg, approxFallback = true), "gold", "زێڕی ١٨ عەیار (گرام)", "18K gold (gram)", g18Price, "g18"),
        MarketItem("طلای ۲۴ عیار (هر گرم)", toman(g24Price), chg("g24", tg?.get("g18")?.dp ?: paxgChg, approxFallback = true), "gold", "زێڕی ٢٤ عەیار (گرام)", "24K gold (gram)", g24Price, "g24"),
        MarketItem("سکه امامی (تمام)", toman(emamiPrice), chg("emami", tg?.get("g18")?.dp ?: paxgChg, approxFallback = true), "gold", "سکەی ئیمامی", "Emami coin", emamiPrice, "emami"),
        MarketItem("نیم‌سکه بهار آزادی", toman(nimPrice), chg("nim", tg?.get("g18")?.dp ?: paxgChg, approxFallback = true), "gold", "نیو سکە", "Half coin", nimPrice, "nim"),
        MarketItem("ربع‌سکه بهار آزادی", toman(robPrice), chg("rob", tg?.get("g18")?.dp ?: paxgChg, approxFallback = true), "gold", "چارەکە سکە", "Quarter coin", robPrice, "rob"),
        MarketItem("انس جهانی طلا", "$" + formatGrouped(ouncePrice), chg("ounce", null), "gold", "ئۆنسی جیهانی زێڕ", "Gold ounce", ouncePrice, "ounce")
    )
    tg?.get("silver_g")?.p?.takeIf { it > 0 }?.let {
        items += MarketItem("نقره ۹۹۹ (هر گرم)", toman(it), chg("silver_g", null), "gold", "زیوی ٩٩٩ (گرام)", "Silver 999 (gram)", it, "silver_g")
    }
    silverOz?.let { items += MarketItem("انس جهانی نقره", "$" + formatGrouped(it, 2), "", "gold", "ئۆنسی جیهانی زیو", "Silver ounce", it, "silver_oz") }
    items += listOf(
        MarketItem("دلار آمریکا (بازار آزاد)", toman(usdPrice), chg("usd", usdtChg, approxFallback = true), "fx", "دۆلاری ئەمریکا", "US dollar (free market)", usdPrice, "usd"),
        MarketItem("یورو اروپا (EUR)", toman(eurP), chg("eur", tg?.get("usd")?.dp ?: usdtChg, approxFallback = true), "fx", "یۆرۆ (EUR)", "Euro (EUR)", eurP, "eur"),
        MarketItem("پوند انگلیس (GBP)", toman(gbpP), chg("gbp", tg?.get("usd")?.dp ?: usdtChg, approxFallback = true), "fx", "پاوەند (GBP)", "Pound (GBP)", gbpP, "gbp"),
        MarketItem("درهم امارات (AED)", toman(aedP), chg("aed", tg?.get("usd")?.dp ?: usdtChg, approxFallback = true), "fx", "درهەم (AED)", "Dirham (AED)", aedP, "aed"),
        MarketItem("لیر ترکیه (TRY)", toman(tryPr), chg("tryP", tg?.get("usd")?.dp ?: usdtChg, approxFallback = true), "fx", "لیرەی تورکیا (TRY)", "Turkish lira (TRY)", tryPr, "tryP"),
        MarketItem("دلار کانادا (CAD)", toman(cadP), chg("cad", tg?.get("usd")?.dp ?: usdtChg, approxFallback = true), "fx", "دۆلاری کەنەدا (CAD)", "Canadian dollar (CAD)", cadP, "cad")
    )
    return MarketResult(items, srcFa, srcKu, srcEn, live)
}

fun fetchMarket(): List<MarketItem> = fetchMarketFull().items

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

fun fetchHolidaysOnline(): String? {
    for (url in listOf(
        "https://cdn.jsdelivr.net/gh/Siavicii/SmartCalender-Android@main/holidays.json",
        "https://raw.githubusercontent.com/Siavicii/SmartCalender-Android/main/holidays.json"
    )) {
        val body = NativeNet.get(url) ?: continue
        val trimmed = body.trim()
        if (trimmed.isEmpty()) continue
        try {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
            return body
        } catch (_: Exception) {}
    }
    return null
}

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

fun aqiLabelFa(aqi: Int): String = when {
    aqi < 0 -> "نامشخص"
    aqi <= 50 -> "خوب"
    aqi <= 100 -> "متوسط"
    aqi <= 150 -> "ناسالم برای گروه‌های حساس"
    aqi <= 200 -> "ناسالم"
    aqi <= 300 -> "بسیار ناسالم"
    else -> "خطرناک"
}

fun formatGrouped(value: Double, decimals: Int = 0): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    return if (decimals <= 0) {
        String.format(Locale.US, "%,d", value.roundToLong())
    } else {
        String.format(Locale.US, "%,.${decimals}f", value)
    }
}

internal fun formatChange(change: Double, approx: Boolean = false): String {
    if (change.isNaN() || change.isInfinite()) return ""
    val v = if (change == 0.0) 0.0 else change
    return (if (approx) "~" else "") + String.format(Locale.US, "%+.2f%%", v)
}

fun weatherLabel(code: Int, lang: String): String = when (lang) {
    "en" -> when (code) {
        0 -> "Sunny"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"; 61 -> "Light rain"; 63 -> "Rain"; 65 -> "Heavy rain"; 71 -> "Light snow"; 73 -> "Snow"
        75 -> "Heavy snow"; 80, 81, 82 -> "Showers"; 95, 96, 99 -> "Thunderstorm"; else -> "Unknown"
    }
    "ku" -> when (code) {
        0 -> "هەتاوی"; 1 -> "زۆربەی ڕوون"; 2 -> "کەمێک هەور"; 3 -> "هەور"; 45, 48 -> "تەم"
        51, 53, 55 -> "نمەباران"; 61 -> "بارانی سووک"; 63 -> "باران"; 65 -> "بارانی قورس"; 71 -> "بەفری سووک"; 73 -> "بەفر"
        75 -> "بەفری قورس"; 80, 81, 82 -> "ڕەشەبا"; 95, 96, 99 -> "هەورەبرووسکە"; else -> "نەناسراو"
    }
    else -> weatherLabelFa(code)
}

fun aqiLabel(aqi: Int, lang: String): String = when (lang) {
    "en" -> when { aqi < 0 -> "Unknown"; aqi <= 50 -> "Good"; aqi <= 100 -> "Moderate"; aqi <= 150 -> "Sensitive groups"; aqi <= 200 -> "Unhealthy"; aqi <= 300 -> "Very unhealthy"; else -> "Hazardous" }
    "ku" -> when { aqi < 0 -> "نەناسراو"; aqi <= 50 -> "باش"; aqi <= 100 -> "مامناوەند"; aqi <= 150 -> "هەستیار"; aqi <= 200 -> "خراپ"; aqi <= 300 -> "زۆر خراپ"; else -> "مەترسیدار" }
    else -> aqiLabelFa(aqi)
}

fun weatherEmoji(code: Int, isDay: Boolean = true): String = when {
    code == 0 -> if (isDay) "☀️" else "🌙"
    code == 1 -> if (isDay) "🌤️" else "🌙"
    code == 2 -> "⛅"
    code == 3 -> "☁️"
    code in 45..48 -> "🌫️"
    code in 51..67 -> "🌧️"
    code in 71..77 -> "❄️"
    code in 80..82 -> "🌦️"
    code in 85..86 -> "🌨️"
    code >= 95 -> "⛈️"
    else -> "⛅"
}


// ---------------------------------------------------------------------------
// In-app update check (GitHub Releases of Siavicii/SmartCalender-Native)
// ---------------------------------------------------------------------------

data class UpdateInfo(
    val version: String,
    val releaseUrl: String,
    val apkUrl: String
)

/** Compare dotted versions; returns >0 when [a] is newer than [b]. */
fun compareVersions(a: String, b: String): Int {
    fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V")
        .split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
    val pa = parts(a); val pb = parts(b)
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val d = (pa.getOrElse(i) { 0 }) - (pb.getOrElse(i) { 0 })
        if (d != 0) return d
    }
    return 0
}

/**
 * Latest GitHub release, or null on any network/parse failure (silent).
 * Blocking I/O: call off the main thread.
 */
fun fetchLatestRelease(): UpdateInfo? {
    return try {
        val body = NativeNet.get(
            "https://api.github.com/repos/Siavicii/SmartCalender-Native/releases/latest"
        ) ?: return null
        val o = JSONObject(body)
        val tag = o.optString("tag_name").trim()
        if (tag.isEmpty()) return null
        val html = o.optString("html_url").trim()
            .ifEmpty { "https://github.com/Siavicii/SmartCalender-Native/releases/latest" }
        var apk = ""
        val assets = o.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apk = a.optString("browser_download_url").trim()
                    break
                }
            }
        }
        UpdateInfo(tag.removePrefix("v"), html, apk)
    } catch (_: Exception) {
        null
    }
}
