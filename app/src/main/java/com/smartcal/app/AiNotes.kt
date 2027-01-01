package com.smartcal.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * User secrets (Gemini API key, WAQI token) encrypted at rest with an
 * Android Keystore AES-GCM key. No key is ever baked into the APK and the
 * plaintext never lands in SharedPreferences or backup exports.
 */
object SecureSecretStore {
    private const val PREFS = "smartcal_secrets"
    private const val KEY_ALIAS = "smartcal_secret_key"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun put(ctx: Context, name: String, value: String) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (value.isBlank()) {
            prefs.edit().remove(name).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ct = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val stored = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ct, Base64.NO_WRAP)
        prefs.edit().putString(name, stored).apply()
    }

    fun get(ctx: Context, name: String): String {
        val stored = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(name, null) ?: return ""
        return try {
            val (ivB64, ctB64) = stored.split(":", limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, key(),
                GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(ctB64, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }
}

data class AiParsedNote(
    val text: String,
    val jy: Int, val jm: Int, val jd: Int,
    val time: String,
    val category: String, // personal|work|finance|shopping|urgent
    val priority: Int     // 0 normal, 1 medium, 2 high
)

/** Pure parser for the AI JSON reply (web ai-notes.js parity), unit-testable. */
object AiNoteParser {
    fun parse(raw: String, today: JalaliHelper.JalaliDate): List<AiParsedNote> {
        val cleaned = raw.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        val arr = try {
            JSONArray(cleaned)
        } catch (_: Exception) {
            try {
                JSONArray().put(JSONObject(cleaned))
            } catch (_: Exception) {
                return emptyList()
            }
        }
        val catMap = mapOf(
            "شخصی" to "personal", "کاری" to "work", "مالی" to "finance",
            "خرید" to "shopping", "مهم" to "urgent",
            "personal" to "personal", "work" to "work", "finance" to "finance",
            "shopping" to "shopping", "urgent" to "urgent"
        )
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val text = o.optString("text").trim()
                if (text.isEmpty()) continue
                val jy = o.optInt("jy", today.year).takeIf { it in 1300..1500 } ?: today.year
                val jm = o.optInt("jm", today.month).coerceIn(1, 12)
                val jd = o.optInt("jd", today.day)
                    .coerceIn(1, JalaliHelper.jalaliMonthLength(jy, jm))
                val tm = o.optString("time").trim()
                    .takeIf { Regex("""\d{2}:\d{2}""").matches(it) } ?: ""
                val prio = when (o.optString("prio").lowercase()) {
                    "high" -> 2
                    "med", "medium" -> 1
                    else -> 0
                }
                add(
                    AiParsedNote(
                        text, jy, jm, jd, tm,
                        catMap[o.optString("category").trim()] ?: "personal", prio
                    )
                )
            }
        }
    }
}

/**
 * AI notes connection exactly like the web versions: the user's own Gemini
 * API key or Cloudflare Worker URL, stored only on the phone (key encrypted).
 */
object AiNotesClient {
    private val FALLBACK_MODELS =
        listOf("gemini-2.5-flash-lite", "gemini-2.5-flash", "gemini-2.0-flash")

    class AiException(val code: String) : Exception(code)

    private fun postJson(
        url: String,
        body: JSONObject,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15_000
    ): Pair<Int, String> {
        val parsed = URL(url)
        require(parsed.protocol.equals("https", ignoreCase = true)) { "HTTPS only" }
        val conn = (parsed.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return code to text.take(512 * 1024)
        } finally {
            conn.disconnect()
        }
    }

    /** Returns reply text to model name. Throws AiException with a stable code. */
    fun callPrompt(endpoint: String, apiKey: String, prompt: String, rawText: String): Pair<String, String> {
        if (endpoint.isNotBlank()) {
            val (code, body) = try {
                postJson(
                    endpoint.trim(),
                    JSONObject().apply {
                        put("prompt", prompt)
                        put("text", rawText)
                        put("apiKey", apiKey)
                    }
                )
            } catch (e: Exception) {
                throw AiException("NETWORK_ERR")
            }
            if (code !in 200..299) throw AiException("WORKER_HTTP_$code")
            val data = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
            val text = data.optString("result").ifBlank { data.optString("text") }
                .ifBlank {
                    data.optJSONArray("candidates")?.optJSONObject(0)
                        ?.optJSONObject("content")?.optJSONArray("parts")
                        ?.optJSONObject(0)?.optString("text") ?: ""
                }
                .ifBlank { body }
            return text to "Cloudflare Worker"
        }
        if (apiKey.isBlank()) throw AiException("NO_KEY")
        var lastErr = ""
        var sawQuota = false
        for (model in FALLBACK_MODELS) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            val payload = JSONObject().apply {
                put(
                    "contents", JSONArray().put(
                        JSONObject().put(
                            "parts", JSONArray().put(
                                JSONObject().put("text", "$prompt\n\nUser input: $rawText")
                            )
                        )
                    )
                )
                put(
                    "generationConfig", JSONObject().apply {
                        put("temperature", 0.1)
                        put("responseMimeType", "application/json")
                    }
                )
            }
            val (code, body) = try {
                postJson(url, payload, mapOf("x-goog-api-key" to apiKey), 14_000)
            } catch (e: Exception) {
                throw AiException("NETWORK_ERR")
            }
            if (code in 200..299) {
                val text = try {
                    JSONObject(body).optJSONArray("candidates")?.optJSONObject(0)
                        ?.optJSONObject("content")?.optJSONArray("parts")
                        ?.optJSONObject(0)?.optString("text") ?: ""
                } catch (_: Exception) {
                    ""
                }
                if (text.isNotBlank()) return text to model
            } else {
                val err = try {
                    JSONObject(body).optJSONObject("error")?.optString("message") ?: ""
                } catch (_: Exception) {
                    ""
                }
                lastErr = "HTTP $code"
                when {
                    Regex("location is not supported|user location|region", RegexOption.IGNORE_CASE)
                        .containsMatchIn(err) -> throw AiException("GEO_BLOCK")
                    code in listOf(400, 401, 403) &&
                        Regex("api key not valid|api_key_invalid", RegexOption.IGNORE_CASE)
                            .containsMatchIn(err) -> throw AiException("BAD_KEY")
                    code == 429 || Regex("quota|resource_exhausted", RegexOption.IGNORE_CASE)
                        .containsMatchIn(err) -> sawQuota = true
                }
            }
        }
        throw AiException(if (sawQuota) "QUOTA_EXCEEDED" else lastErr.ifBlank { "GEMINI_FAILED" })
    }

    fun systemPrompt(today: JalaliHelper.JalaliDate, weekdayFa: String): String {
        val g = JalaliHelper.jalaliToGregorian(today.year, today.month, today.day)
        return """
            You are a Persian/Kurdish/English smart calendar assistant. Today is Jalali ${today.year}/${today.month}/${today.day} ($weekdayFa), Gregorian ${g.year}-${g.month}-${g.day}.
            Parse the user's note into a JSON array of 1 or more calendar tasks.
            Rules:
            - Each item MUST be: {"text":"clean task text (use '- item' lines if checklist)","jy":number,"jm":number,"jd":number,"time":"HH:MM or empty string","category":"شخصی|کاری|مالی|خرید|مهم","prio":"normal|med|high"}
            - Handle relative dates (e.g. دو هفته دیگه، ۳ روز دیگر، از فردا تا پنجشنبه، شنبه آینده) accurately in Jalali calendar.
            - Return ONLY raw valid JSON array, no markdown fences.
        """.trimIndent()
    }
}

/**
 * Full Hafez divan like the web version: fetched from public GitHub mirrors,
 * cached on the phone, with the built-in verse bank as offline fallback.
 */
object HafezDivan {
    private const val PREFS = "smartcal_native"
    private const val KEY_CACHE = "hafez_divan_v1"
    private val URLS = listOf(
        "https://cdn.jsdelivr.net/gh/amnghd/hafez@master/hafez.json",
        "https://raw.githubusercontent.com/amnghd/hafez/master/hafez.json",
        "https://cdn.jsdelivr.net/gh/mhpo/Hafez@master/hafez.json",
        "https://raw.githubusercontent.com/mhpo/Hafez/master/hafez.json"
    )

    val offlineVerses = listOf(
        "الا یا ایها الساقی ادر کاسا و ناولها / که عشق آسان نمود اول ولی افتاد مشکل‌ها",
        "صلاح کار کجا و من خراب کجا / ببین تفاوت ره کز کجاست تا به کجا",
        "دوش وقت سحر از غصه نجاتم دادند / و اندر آن ظلمت شب آب حیاتم دادند",
        "یوسف گمگشته بازآید به کنعان غم مخور / کلبه احزان شود روزی گلستان غم مخور",
        "حافظا علم و ادب ورز که در مجلس شاه / هر که را نیست ادب لایق صحبت نشود",
        "رسید مژده که ایام غم نخواهد ماند / چنان نماند و چنین نیز هم نخواهد ماند",
        "در ازل پرتو حسنت ز تجلی دم زد / عشق پیدا شد و آتش به همه عالم زد",
        "ساقیا برخیز و درده جام را / خاک بر سر کن غم ایام را"
    )

    /** Extracts verse strings from the known divan JSON shapes. Pure/testable. */
    fun extractVerses(json: String): List<String> {
        val out = mutableListOf<String>()
        fun walk(node: Any?, depth: Int) {
            if (depth > 6 || out.size >= 2000) return
            when (node) {
                is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i), depth + 1)
                is JSONObject -> {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = node.opt(k)
                        if (v is String && k.lowercase() in
                            listOf("verse", "beyt", "text", "poem", "content", "mesra", "line")
                        ) {
                            if (v.isNotBlank()) out.add(v.trim())
                        } else {
                            walk(v, depth + 1)
                        }
                    }
                }
                is String -> if (node.length in 10..400 && node.any { it in '\u0600'..'\u06FF' }) {
                    out.add(node.trim())
                }
            }
        }
        try {
            walk(JSONArray(json), 0)
        } catch (_: Exception) {
            try {
                walk(JSONObject(json), 0)
            } catch (_: Exception) {
                return emptyList()
            }
        }
        return out.distinct()
    }

    fun loadCached(ctx: Context): List<String> {
        val cached = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CACHE, null) ?: return emptyList()
        return extractVerses(cached)
    }

    /** Blocking network fetch; call off the main thread. Returns verses or empty. */
    fun fetchAndCache(ctx: Context): List<String> {
        for (url in URLS) {
            val body = NativeNet.get(url) ?: continue
            val verses = extractVerses(body)
            if (verses.size >= 50) {
                try {
                    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().putString(KEY_CACHE, body).apply()
                } catch (_: Exception) {
                }
                return verses
            }
        }
        return emptyList()
    }
}
