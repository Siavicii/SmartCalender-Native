package com.smartcal.app

import android.util.Log

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class CustomCountdown(
    val id: Long,
    val title: String,
    val emoji: String,
    val jy: Int,
    val jm: Int,
    val jd: Int,
    val createdEpochDay: Long
)

data class PortfolioHolding(
    val ico: String,
    val qty: Double
)

data class PriceAlertItem(
    val id: Long,
    val ico: String,
    val targetPrice: Double,
    val above: Boolean
)

data class RecurringReminderItem(
    val id: Long,
    val title: String,
    val amountToman: Long,
    val freq: String, // "monthly" | "weekly" | "yearly"
    val day: Int,
    val month: Int = 1
)

data class HabitItem(
    val id: Long,
    val emoji: String,
    val titleFa: String,
    val titleKu: String = titleFa,
    val titleEn: String = titleFa,
    val completedDays: Set<String> = emptySet()
) {
    fun title(lang: String): String = when (lang) {
        "ku" -> titleKu
        "en" -> titleEn
        else -> titleFa
    }
}

class SmartCalViewModel(application: Application) : AndroidViewModel(application) {
    private val appCtx: Context = application.applicationContext
    private val prefs = appCtx.getSharedPreferences("smartcal_prefs", Context.MODE_PRIVATE)
    private val np = appCtx.getSharedPreferences("smartcal_native", Context.MODE_PRIVATE)
    private val soundEngine = OfflineSoundEngine()

    // --- Core Appearance & Localization ---
    var lang by mutableStateOf(np.getString("lang", "fa") ?: "fa")
        private set
    var themeMode by mutableStateOf(np.getString("theme_mode", "auto") ?: "auto")
        private set
    var uiStyle by mutableStateOf(np.getString("ui_style", "android17") ?: "android17")
        private set
    var fontName by mutableStateOf(np.getString("font", "vazirmatn") ?: "vazirmatn")
        private set
    var accent by mutableIntStateOf(np.getInt("accent", 0).coerceIn(0, 5))
        private set
    var fontPct by mutableIntStateOf(
        NativeCalendarLogic.clampFontScalePct(prefs.getInt("font_scale", 0).let { if (it == 0) 100 else it })
    )
        private set

    // --- Calendar & Atmosphere Settings ---
    var calType by mutableStateOf(np.getString("cal_type", "jalali") ?: "jalali") // jalali, kurdish, gregorian
        private set
    var firstDay by mutableIntStateOf(np.getInt("first_day", 0).coerceIn(0, 6)) // 0=Sat, 1=Sun, 2=Mon
        private set
    var weekends by mutableStateOf(loadWeekendSet())
        private set
    var showG by mutableStateOf(np.getBoolean("show_g", true))
        private set
    var showW by mutableStateOf(np.getBoolean("show_w", true))
        private set
    var showPrayer by mutableStateOf(np.getBoolean("show_prayer", true))
        private set
    var autoAtm by mutableStateOf(np.getBoolean("auto_atm", true))
        private set
    var autoFestive by mutableStateOf(np.getBoolean("auto_festive", true))
        private set
    var systemSync by mutableStateOf(np.getBoolean("system_sync", false))
        private set
    var hapticEnabled by mutableStateOf(np.getBoolean("haptic", true).also { Haptics.enabled = it })
        private set
    var showWorldDays by mutableStateOf(np.getBoolean("show_world_days", true))
        private set
    var showOccasions by mutableStateOf(np.getBoolean("show_occasions", true))
        private set
    var countryCode by mutableStateOf(np.getString("country_code", "IR") ?: "IR")
        private set
    var waqiToken by mutableStateOf(
        SecureSecretStore.get(appCtx, "waqi_token")
            .ifBlank { np.getString("waqi_token", "") ?: "" }
    )
        private set

    // --- AI notes (web ai-notes.js parity): user's own Gemini key / Worker ---
    var aiEndpoint by mutableStateOf(np.getString("ai_notes_endpoint", "") ?: "")
        private set
    var aiApiKey by mutableStateOf(SecureSecretStore.get(appCtx, "ai_notes_key"))
        private set
    var aiBusy by mutableStateOf(false)
        private set
    var aiStatus by mutableStateOf("")
        private set
    var hafezVerses by mutableStateOf<List<String>>(emptyList())
        private set

    // --- Privacy PIN Lock ---
    // Only a salted PBKDF2 hash is kept (see PrivacyPin); a legacy plaintext
    // value from <= v2.0.0 is migrated to a hash on first successful unlock.
    private var privacyPinHash: String = np.getString("privacy_pin", "") ?: ""
    var hasPrivacyPin by mutableStateOf(privacyPinHash.isNotEmpty())
        private set
    var isPinUnlocked by mutableStateOf(privacyPinHash.isEmpty())
        private set

    // --- Calendar Navigation State ---
    val todayJalali: JalaliHelper.JalaliDate = JalaliHelper.todayJalali()
    val todayGregorian: JalaliHelper.GregorianDate =
        JalaliHelper.jalaliToGregorian(todayJalali.year, todayJalali.month, todayJalali.day)

    var selJy by mutableIntStateOf(todayJalali.year)
        private set
    var selJm by mutableIntStateOf(todayJalali.month)
        private set
    var selJd by mutableIntStateOf(todayJalali.day)
        private set
    var viewYear by mutableIntStateOf(if (calType == "gregorian") todayGregorian.year else todayJalali.year)
        private set
    var viewMonth by mutableIntStateOf(if (calType == "gregorian") todayGregorian.month else todayJalali.month)
        private set
    var calModeYear by mutableStateOf(false)
        private set
    var fullscreenCal by mutableStateOf(false)
        private set

    // --- Card reordering (web card-tools.js parity, persisted) ---
    var cardOrderCal: List<String>
        get() = SmartCalExtras.cardOrderCal
        private set(v) { SmartCalExtras.cardOrderCal = v }
    var cardOrderMkt: List<String>
        get() = SmartCalExtras.cardOrderMkt
        private set(v) { SmartCalExtras.cardOrderMkt = v }
    var layoutEditMode: Boolean
        get() = SmartCalExtras.layoutEditMode
        private set(v) { SmartCalExtras.layoutEditMode = v }

    // --- In-app update check ---
    var updateInfo: UpdateInfo?
        get() = SmartCalExtras.updateInfo
        private set(v) { SmartCalExtras.updateInfo = v }
    var updateChecking: Boolean
        get() = SmartCalExtras.updateChecking
        private set(v) { SmartCalExtras.updateChecking = v }
    var updateDismissedVersion: String
        get() = SmartCalExtras.updateDismissedVersion
        private set(v) { SmartCalExtras.updateDismissedVersion = v }

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    fun checkForUpdate(manual: Boolean) {
        if (updateChecking) return
        updateChecking = true
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { fetchLatestRelease() }
            updateChecking = false
            np.edit().putLong("update_last_check_ms", System.currentTimeMillis()).apply()
            if (info != null && compareVersions(info.version, currentVersion) > 0) {
                updateInfo = info
                if (manual) {
                    showToast(
                        tr(lang, "نسخه جدید", "وەشانی نوێ", "New version") +
                            " v" + locDigits(lang, info.version) + " ✨"
                    )
                }
            } else {
                updateInfo = null
                if (manual) {
                    showToast(
                        if (info == null)
                            tr(lang, "بررسی بروزرسانی ممکن نشد؛ اینترنت را چک کن", "پشکنین سەرنەکەوت", "Update check failed; check your connection")
                        else
                            tr(lang, "برنامه به‌روز است ✅", "ئەپەکە نوێیە ✅", "You are up to date ✅") +
                                " v" + locDigits(lang, currentVersion)
                    )
                }
            }
        }
    }

    fun dismissUpdate() {
        updateInfo?.let {
            updateDismissedVersion = it.version
            np.edit().putString("update_dismissed", it.version).apply()
        }
        updateInfo = null
    }

    private fun maybeAutoCheckUpdate() {
        val last = np.getLong("update_last_check_ms", 0L)
        if (System.currentTimeMillis() - last > 24L * 3600_000L) {
            checkForUpdate(manual = false)
        }
    }

    private fun initExtras() {
        if (SmartCalExtras.initialized) return
        SmartCalExtras.initialized = true
        SmartCalExtras.cardOrderCal = loadCardOrder("cal", DEFAULT_CAL_CARDS)
        SmartCalExtras.cardOrderMkt = loadCardOrder("mkt", DEFAULT_MKT_CARDS)
        SmartCalExtras.updateDismissedVersion = np.getString("update_dismissed", "") ?: ""
        SmartCalExtras.region = np.getString("region", "") ?: ""
        maybeAutoCheckUpdate()
    }

    private fun loadCardOrder(group: String, defaults: List<String>): List<String> {
        val saved = np.getString("card_order_$group", null)
            ?.split(",")?.map { it.trim() }?.filter { it in defaults }
            .orEmpty()
        return (saved + defaults.filter { it !in saved }).distinct()
    }

    fun updateLayoutEditMode(on: Boolean) { layoutEditMode = on }

    fun moveCard(group: String, id: String, dir: Int) {
        val current = if (group == "mkt") cardOrderMkt else cardOrderCal
        val idx = current.indexOf(id)
        val target = idx + dir
        if (idx < 0 || target !in current.indices) return
        val next = current.toMutableList().apply {
            removeAt(idx); add(target, id)
        }
        if (group == "mkt") cardOrderMkt = next else cardOrderCal = next
        np.edit().putString("card_order_$group", next.joinToString(",")).apply()
    }

    fun resetCardOrder() {
        cardOrderCal = DEFAULT_CAL_CARDS
        cardOrderMkt = DEFAULT_MKT_CARDS
        np.edit().remove("card_order_cal").remove("card_order_mkt").apply()
    }
    var monthAnimDir by mutableIntStateOf(1)
        private set

    // --- Data Stores (loaded off main thread) ---
    var holidayData by mutableStateOf(HolidayData(emptyMap(), emptyMap()))
        private set
    var holidaysReady by mutableStateOf(false)
        private set
    var notes by mutableStateOf<List<NoteItem>>(emptyList())
        private set
    var customCountdowns by mutableStateOf<List<CustomCountdown>>(emptyList())
        private set
    var recurringItems by mutableStateOf<List<RecurringReminderItem>>(emptyList())
        private set
    var habits by mutableStateOf<List<HabitItem>>(emptyList())
        private set

    // --- Weather & City State ---
    var city by mutableStateOf(
        OccasionsCatalog.canonicalCity(np.getString("city", "تهران") ?: "تهران")
    )
        private set
    var region: String
        get() = SmartCalExtras.region
        private set(v) { SmartCalExtras.region = v }
    var lat by mutableDoubleStateOf(np.getFloat("lat", 35.6892f).toDouble())
        private set
    var lon by mutableDoubleStateOf(np.getFloat("lon", 51.3890f).toDouble())
        private set
    var savedCities by mutableStateOf<List<PresetCity>>(emptyList())
        private set
    var weatherInfo by mutableStateOf<WeatherInfo?>(null)
        private set
    var weatherLoading by mutableStateOf(false)
        private set

    // --- Market & Pro Suite State ---
    var marketItems by mutableStateOf<List<MarketItem>>(emptyList())
        private set
    var marketSourceFa by mutableStateOf("")
        private set
    var marketSourceKu by mutableStateOf("")
        private set
    var marketSourceEn by mutableStateOf("")
        private set
    var marketLive by mutableStateOf(false)
        private set
    var marketLoading by mutableStateOf(false)
        private set
    var marketUpdatedAtMs: Long
        get() = SmartCalExtras.marketUpdatedAtMs
        private set(v) { SmartCalExtras.marketUpdatedAtMs = v }
    var watchlistIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var portfolio by mutableStateOf<List<PortfolioHolding>>(emptyList())
        private set
    var priceAlerts by mutableStateOf<List<PriceAlertItem>>(emptyList())
        private set

    // --- Horoscope & Birthdate State ---
    var birthDay by mutableIntStateOf(np.getInt("b_day", todayJalali.day).coerceIn(1, 31))
        private set
    var birthMonth by mutableIntStateOf(np.getInt("b_mon", todayJalali.month).coerceIn(1, 12))
        private set
    var birthYear by mutableIntStateOf(np.getInt("b_year", 1375).coerceIn(1300, todayJalali.year))
        private set
    var hasSavedBirth by mutableStateOf(np.contains("b_year"))
        private set
    var dailyFalText by mutableStateOf<String?>(null)
        private set
    var falNonce by mutableIntStateOf(0)
        private set

    // --- Pomodoro Timer & Ambient Sound State (Survives tab switch & rotation!) ---
    var pomoPresetMin by mutableIntStateOf(25)
        private set
    var pomoRemainingSec by mutableIntStateOf(25 * 60)
        private set
    var pomoRunning by mutableStateOf(false)
        private set
    var pomoCompletedToday by mutableIntStateOf(loadPomoCompletedToday())
        private set
    var ambientSound by mutableStateOf("off") // "off", "rain", "waves", "brown"
        private set
    private var pomoEndTimestampMs: Long = 0L
    private var pomoTickerJob: Job? = null

    // --- Toast & Haptics ---
    var toastMessage by mutableStateOf<String?>(null)
        private set
    private var toastJob: Job? = null
    private var lastHapticMs by mutableLongStateOf(0L)

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val loadedHol = HolidayData.load(appCtx)
                val loadedNotes = NotesStore.load(appCtx)
                val loadedFal = np.getString("daily_fal_json", null) ?: try {
                    appCtx.assets.open("www/daily_fal.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                } catch (_: Exception) { null }
                val loadedCountdowns = loadCountdownsFromPrefs()
                val loadedPortfolio = loadPortfolioFromPrefs()
                val loadedAlerts = loadPriceAlertsFromPrefs()
                val loadedWatchlist = (np.getStringSet("watchlist_icos", null) ?: setOf("usd", "g18", "emami")).toSet()
                val loadedRecurring = loadRecurringFromPrefs()
                val loadedHabits = loadHabitsFromPrefs()
                val loadedCustomCities = loadCustomCitiesFromPrefs()

                withContext(Dispatchers.Main) {
                    holidayData = loadedHol
                    holidaysReady = true
                    notes = loadedNotes
                    dailyFalText = loadedFal
                    customCountdowns = loadedCountdowns
                    portfolio = loadedPortfolio
                    priceAlerts = loadedAlerts
                    watchlistIds = loadedWatchlist
                    recurringItems = loadedRecurring
                    habits = loadedHabits
                    savedCities = loadedCustomCities
                }
            }
            syncWidgetsAndIcon(deferIcon = true)
            launch { refreshWeather() }
            initExtras()
            launch { refreshMarket() }
            launch { refreshDailyFalSilently() }
            launch { refreshHolidaysSilently() }
        }
    }

    override fun onCleared() {
        soundEngine.stop()
        super.onCleared()
    }

    // --- Toast & Haptic Helpers ---
    fun showToast(msg: String) {
        if (msg.isBlank()) return
        toastJob?.cancel()
        toastMessage = msg
        toastJob = viewModelScope.launch {
            delay(2800L)
            toastMessage = null
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        toastMessage = null
    }

    fun haptic(view: View?, heavy: Boolean = false) {
        if (!hapticEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastHapticMs < 32L) return
        lastHapticMs = now
        Haptics.enabled = hapticEnabled
        Haptics.tick(appCtx, view, heavy)
    }

    // --- Privacy PIN ---
    fun unlockWithPin(candidate: String): Boolean {
        if (PrivacyPin.verify(candidate, privacyPinHash)) {
            if (privacyPinHash.isNotEmpty() && !PrivacyPin.isHashed(privacyPinHash)) {
                privacyPinHash = PrivacyPin.hash(candidate)
                np.edit().putString("privacy_pin", privacyPinHash).apply()
            }
            isPinUnlocked = true
            return true
        }
        return false
    }

    fun updatePrivacyPin(newPin: String) {
        val clean = newPin.filter { it.isDigit() }.take(4)
        privacyPinHash = if (clean.length == 4) PrivacyPin.hash(clean) else ""
        hasPrivacyPin = privacyPinHash.isNotEmpty()
        isPinUnlocked = true
        np.edit().putString("privacy_pin", privacyPinHash).apply()
    }

    /** Re-lock when the app leaves the foreground (called from onStop). */
    fun lockPin() {
        if (hasPrivacyPin) isPinUnlocked = false
    }

    // --- Style & Preferences Mutations ---
    fun updateLang(newLang: String) {
        if (newLang !in listOf("fa", "ku", "en")) return
        lang = newLang
        // Auto-sync primary calendar when user switches language (matching web autoSyncCalLang)
        val syncedCal = when (newLang) {
            "ku" -> "kurdish"
            "en" -> "gregorian"
            else -> "jalali"
        }
        setCalTypeInternal(syncedCal)
        persistCorePrefs(deferIcon = false)
        // Clear stale-language surfaces and refetch language-dependent data.
        toastJob?.cancel(); toastMessage = null
        refreshWeather()
        refreshMarket()
        viewModelScope.launch { refreshDailyFalSilently() }
        syncWidgetsAndIcon(deferIcon = false)
    }

    fun updateThemeMode(mode: String) {
        themeMode = mode
        // Manual choice wins over Material You sync, which otherwise
        // silently overrides theme mode and accent.
        if (systemSync) {
            systemSync = false
            np.edit().putBoolean("system_sync", false).apply()
        }
        persistCorePrefs(deferIcon = true)
    }

    fun updateUiStyle(style: String) {
        // Explicit manual choice wins over the automatic festive theme
        // (web v84.19 parity); other design controls must not touch it.
        uiStyle = style
        autoFestive = false
        np.edit().putBoolean("auto_festive", false).apply()
        persistCorePrefs(deferIcon = true)
    }

    fun updateFontName(name: String) {
        fontName = name
        persistCorePrefs(deferIcon = true)
    }

    fun updateAccent(idx: Int) {
        accent = idx.coerceIn(0, 5)
        if (systemSync) {
            systemSync = false
            np.edit().putBoolean("system_sync", false).apply()
        }
        persistCorePrefs(deferIcon = true)
    }

    fun updateFontPct(pct: Int) {
        fontPct = NativeCalendarLogic.clampFontScalePct(pct)
        prefs.edit().putInt("font_scale", fontPct).apply()
    }

    fun updateCalType(newType: String) {
        setCalTypeInternal(newType)
        persistCorePrefs(deferIcon = false)
    }

    fun cycleCalType() {
        val order = listOf("jalali", "kurdish", "gregorian")
        val next = order[(order.indexOf(calType).coerceAtLeast(0) + 1) % order.size]
        updateCalType(next)
        val toastLabel = when (next) {
            "kurdish" -> tr(lang, "تقویم کوردی فعال شد", "ڕۆژژمێری کوردی چالاک کرا", "Kurdish calendar active")
            "gregorian" -> tr(lang, "تقویم میلادی فعال شد", "ڕۆژژمێری زایینی چالاک کرا", "Gregorian calendar active")
            else -> tr(lang, "تقویم شمسی فعال شد", "ڕۆژژمێری هەتاوی چالاک کرا", "Jalali calendar active")
        }
        showToast(toastLabel)
    }

    private fun setCalTypeInternal(newType: String) {
        if (newType !in listOf("jalali", "kurdish", "gregorian")) return
        calType = newType
        if (newType == "gregorian") {
            val g = JalaliHelper.jalaliToGregorian(selJy, selJm, selJd)
            viewYear = g.year
            viewMonth = g.month
        } else {
            viewYear = selJy
            viewMonth = selJm
        }
    }

    fun updateFirstDay(dayIdx: Int) {
        firstDay = dayIdx.coerceIn(0, 6)
        np.edit().putInt("first_day", firstDay).apply()
        syncWidgetsAndIcon(deferIcon = true)
    }

    fun toggleWeekendDay(dayIdx: Int) {
        val next = if (dayIdx in weekends) {
            if (weekends.size > 1) weekends - dayIdx else weekends
        } else {
            weekends + dayIdx
        }
        weekends = next
        np.edit().putString("weekends_csv", next.sorted().joinToString(",")).apply()
        syncWidgetsAndIcon(deferIcon = true)
    }

    fun updateToggles(
        newShowG: Boolean = showG,
        newShowW: Boolean = showW,
        newShowPrayer: Boolean = showPrayer,
        newAutoAtm: Boolean = autoAtm,
        newAutoFestive: Boolean = autoFestive,
        newSystemSync: Boolean = systemSync,
        newHaptic: Boolean = hapticEnabled,
        newShowWorldDays: Boolean = showWorldDays,
        newShowOccasions: Boolean = showOccasions
    ) {
        showG = newShowG
        showW = newShowW
        showPrayer = newShowPrayer
        autoAtm = newAutoAtm
        autoFestive = newAutoFestive
        systemSync = newSystemSync
        hapticEnabled = newHaptic
        Haptics.enabled = newHaptic
        showWorldDays = newShowWorldDays
        showOccasions = newShowOccasions
        np.edit()
            .putBoolean("show_g", showG)
            .putBoolean("show_w", showW)
            .putBoolean("show_prayer", showPrayer)
            .putBoolean("auto_atm", autoAtm)
            .putBoolean("auto_festive", autoFestive)
            .putBoolean("system_sync", systemSync)
            .putBoolean("haptic", hapticEnabled)
            .putBoolean("show_world_days", showWorldDays)
            .putBoolean("show_occasions", showOccasions)
            .apply()
        syncWidgetsAndIcon(deferIcon = true)
    }

    fun updateCountryCode(code: String) {
        countryCode = code
        np.edit().putString("country_code", code).apply()
        syncWidgetsAndIcon(deferIcon = true)
    }

    fun updateWaqiToken(token: String) {
        waqiToken = token.trim()
        SecureSecretStore.put(appCtx, "waqi_token", waqiToken)
        np.edit().remove("waqi_token").apply()
        refreshWeather()
    }

    fun saveAiNotesCfg(endpoint: String, apiKey: String) {
        aiEndpoint = endpoint.trim()
        aiApiKey = apiKey.trim()
        np.edit().putString("ai_notes_endpoint", aiEndpoint).apply()
        SecureSecretStore.put(appCtx, "ai_notes_key", aiApiKey)
    }

    private fun aiErrorText(code: String): String = when (code) {
        "GEO_BLOCK" -> tr(lang, "دسترسی مستقیم به Gemini از IP ایران مسدود است (VPN یا Cloudflare Worker لازم است)", "دەستگەیشتن بە Gemini سنووردارە (VPN پێویستە)", "Gemini is geo-restricted here (VPN or Worker needed)")
        "BAD_KEY" -> tr(lang, "کلید Gemini API نامعتبر است", "کلیلی Gemini نادروستە", "Invalid Gemini API key")
        "QUOTA_EXCEEDED" -> tr(lang, "سهمیه رایگان Gemini تمام شده، کمی بعد تلاش کنید", "کۆتای Gemini تەواو بووە", "Gemini free quota exceeded")
        "NETWORK_ERR" -> tr(lang, "پاسخی از سرور AI دریافت نشد (اینترنت/VPN یا Worker را بررسی کنید)", "وەڵامی AI نەهات", "Could not reach AI server (check internet/VPN/Worker)")
        "NO_KEY" -> tr(lang, "ابتدا کلید Gemini API یا لینک Worker را وارد کنید", "سەرەتا کلیلی AI بنووسە", "Enter a Gemini API key or Worker URL first")
        else -> tr(lang, "خطای اتصال به هوش مصنوعی ($code)", "هەڵەی AI ($code)", "AI error ($code)")
    }

    fun testAiNotesConnection() {
        if (aiEndpoint.isBlank() && aiApiKey.isBlank()) {
            aiStatus = "⚠️ " + aiErrorText("NO_KEY")
            return
        }
        aiBusy = true
        aiStatus = tr(lang, "🔄 در حال بررسی اتصال AI...", "🔄 پشکنینی AI...", "🔄 Testing AI connection...")
        viewModelScope.launch {
            try {
                val (_, model) = withContext(Dispatchers.IO) {
                    AiNotesClient.callPrompt(aiEndpoint, aiApiKey, "Return ONLY valid JSON: {\"ok\":true}", "ping")
                }
                aiStatus = tr(lang, "✅ اتصال برقرار شد! مدل فعال: $model", "✅ پەیوەندی سەرکەوتوو بوو ($model)", "✅ Connected! Active model: $model")
            } catch (e: AiNotesClient.AiException) {
                aiStatus = "❌ " + aiErrorText(e.code)
            } catch (_: Exception) {
                aiStatus = "❌ " + aiErrorText("NETWORK_ERR")
            } finally {
                aiBusy = false
            }
        }
    }

    /** ✨ AI quick note: parse with AI, fall back to offline save on any error. */
    fun addQuickNoteAI(rawText: String, onDone: () -> Unit) {
        val raw = rawText.trim()
        if (raw.isEmpty() || aiBusy) return
        if (aiEndpoint.isBlank() && aiApiKey.isBlank()) {
            showToast(tr(lang, "برای ✨ AI از تنظیمات کلید Gemini یا لینک Worker را وارد کنید؛ آفلاین ثبت شد", "بۆ ✨ AI کلیلی Gemini بنووسە", "Configure Gemini/Worker in Settings for ✨ AI; saved offline"))
            saveOrUpdateNote(
                NoteItem(System.currentTimeMillis(), raw, "", "${todayJalali.year}-${todayJalali.month}-${todayJalali.day}", 0L),
                isEdit = false
            )
            onDone()
            return
        }
        aiBusy = true
        viewModelScope.launch {
            try {
                val wd = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
                val g = JalaliHelper.jalaliToGregorian(todayJalali.year, todayJalali.month, todayJalali.day)
                val cal = java.util.Calendar.getInstance().apply { set(g.year, g.month - 1, g.day) }
                val wdFa = wd[(cal.get(java.util.Calendar.DAY_OF_WEEK) + 1) % 7]
                val (text, _) = withContext(Dispatchers.IO) {
                    AiNotesClient.callPrompt(
                        aiEndpoint, aiApiKey,
                        AiNotesClient.systemPrompt(todayJalali, wdFa), raw
                    )
                }
                val items = AiNoteParser.parse(text, todayJalali)
                if (items.isEmpty()) throw AiNotesClient.AiException("EMPTY")
                items.forEachIndexed { i, it ->
                    val reminderAt = if (it.time.isNotBlank()) {
                        val gg = JalaliHelper.jalaliToGregorian(it.jy, it.jm, it.jd)
                        val parts = it.time.split(":")
                        java.util.Calendar.getInstance().apply {
                            set(gg.year, gg.month - 1, gg.day, parts[0].toInt(), parts[1].toInt(), 0)
                            set(java.util.Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    } else 0L
                    saveOrUpdateNote(
                        NoteItem(
                            id = System.currentTimeMillis() + i,
                            title = it.text, body = "",
                            dateKey = "${it.jy}-${it.jm}-${it.jd}",
                            reminderAt = reminderAt,
                            category = it.category, priority = it.priority,
                            pinned = it.priority == 2 || it.category == "finance",
                            remindTimeStr = it.time
                        ),
                        isEdit = false
                    )
                }
                showToast(tr(lang, "✨ ${items.size} یادداشت با هوش مصنوعی ثبت شد", "✨ ${items.size} تێبینی بە AI تۆمار کرا", "✨ ${items.size} note(s) added with AI"))
                onDone()
            } catch (e: AiNotesClient.AiException) {
                showToast("⚠️ " + aiErrorText(e.code) + tr(lang, "؛ آفلاین ثبت شد", "", "; saved offline"))
                saveOrUpdateNote(
                    NoteItem(System.currentTimeMillis(), raw, "", "${todayJalali.year}-${todayJalali.month}-${todayJalali.day}", 0L),
                    isEdit = false
                )
                onDone()
            } catch (_: Exception) {
                showToast("⚠️ " + aiErrorText("NETWORK_ERR"))
            } finally {
                aiBusy = false
            }
        }
    }

    fun loadHafezDivan() {
        if (hafezVerses.isNotEmpty()) return
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { HafezDivan.loadCached(appCtx) }
            if (cached.isNotEmpty()) hafezVerses = cached
            val fresh = withContext(Dispatchers.IO) { HafezDivan.fetchAndCache(appCtx) }
            if (fresh.isNotEmpty()) hafezVerses = fresh
        }
    }

    private fun persistCorePrefs(deferIcon: Boolean) {
        np.edit()
            .putString("lang", lang)
            .putString("theme_mode", themeMode)
            .putString("ui_style", uiStyle)
            .putString("font", fontName)
            .putInt("accent", accent)
            .putString("cal_type", calType)
            .putInt("first_day", firstDay)
            .putString("weekends_csv", weekends.sorted().joinToString(","))
            .apply()
        prefs.edit().putInt("font_scale", fontPct).apply()
        syncWidgetsAndIcon(deferIcon = deferIcon)
    }

    // --- Effective Festive Style Helper ---
    fun effectiveUiStyle(): String {
        if (!autoFestive) return uiStyle
        if (hasSavedBirth && todayJalali.month == birthMonth && todayJalali.day == birthDay) return "birthday"
        if (todayJalali.month == 1 && todayJalali.day in 1..13) return "nowruz"
        if ((todayJalali.month == 9 && todayJalali.day == 30) || (todayJalali.month == 10 && todayJalali.day == 1)) return "yalda"
        if (NativeCalendarLogic.isChristmasWindow(todayGregorian.month, todayGregorian.day)) return "christmas"
        return uiStyle
    }

    // --- Calendar Navigation ---
    fun isViewingToday(): Boolean {
        val sameSel = selJy == todayJalali.year && selJm == todayJalali.month && selJd == todayJalali.day
        val sameMonth = if (calType == "gregorian") {
            viewYear == todayGregorian.year && viewMonth == todayGregorian.month
        } else {
            viewYear == todayJalali.year && viewMonth == todayJalali.month
        }
        return sameSel && sameMonth && !calModeYear
    }

    fun goToday() {
        monthAnimDir = -1
        selJy = todayJalali.year
        selJm = todayJalali.month
        selJd = todayJalali.day
        calModeYear = false
        if (calType == "gregorian") {
            viewYear = todayGregorian.year
            viewMonth = todayGregorian.month
        } else {
            viewYear = todayJalali.year
            viewMonth = todayJalali.month
        }
    }

    fun selectGridCell(cell: NativeCalendarLogic.GridCell) {
        selJy = cell.jy
        selJm = cell.jm
        selJd = cell.jd
    }

    fun jumpToJalali(jy: Int, jm: Int, jd: Int) {
        val safeM = jm.coerceIn(1, 12)
        val safeD = jd.coerceIn(1, JalaliHelper.jalaliMonthLength(jy, safeM))
        selJy = jy
        selJm = safeM
        selJd = safeD
        calModeYear = false
        if (calType == "gregorian") {
            val g = JalaliHelper.jalaliToGregorian(jy, safeM, safeD)
            viewYear = g.year
            viewMonth = g.month
        } else {
            viewYear = jy
            viewMonth = safeM
        }
    }

    fun shiftCalendarPeriod(delta: Int) {
        monthAnimDir = if (delta >= 0) 1 else -1
        if (calModeYear) {
            viewYear += delta
        } else {
            val (ny, nm) = NativeCalendarLogic.shiftMonth(viewYear, viewMonth, delta)
            viewYear = ny
            viewMonth = nm
            if (calType == "gregorian") {
                val j = JalaliHelper.gregorianToJalali(ny, nm, 1)
                selJy = j.year; selJm = j.month; selJd = j.day
            } else {
                val maxD = JalaliHelper.jalaliMonthLength(ny, nm)
                selJy = ny; selJm = nm; selJd = selJd.coerceAtMost(maxD)
            }
        }
    }

    fun setCalendarModeYear(yearMode: Boolean) {
        calModeYear = yearMode
    }

    fun pickMonthFromYearView(m: Int) {
        viewMonth = m.coerceIn(1, 12)
        if (calType != "gregorian") {
            selJy = viewYear
            selJm = viewMonth
            selJd = selJd.coerceAtMost(JalaliHelper.jalaliMonthLength(viewYear, viewMonth))
        } else {
            val j = JalaliHelper.gregorianToJalali(viewYear, viewMonth, 1)
            selJy = j.year; selJm = j.month; selJd = j.day
        }
        calModeYear = false
    }

    fun setFullscreen(fs: Boolean) {
        fullscreenCal = fs
    }

    // --- Occasions & Holidays ---
    fun entriesForDay(jy: Int, jm: Int, jd: Int): List<OccasionEntry> =
        holidayData.entriesFor(
            y = jy,
            m = jm,
            d = jd,
            lang = lang,
            calType = calType,
            userCity = city,
            showWorldDays = showWorldDays,
            showOccasions = showOccasions,
            countryCode = countryCode
        )

    fun emergencyForToday(): List<OccasionEntry> =
        holidayData.emergencyFor(todayJalali.year, todayJalali.month, todayJalali.day, lang, city)

    fun refreshHolidaysOnline(onDone: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val txt = fetchHolidaysOnline() ?: return@withContext false
                HolidayData.mergeAndSaveOnlineHolidays(appCtx, txt)
                val reloaded = HolidayData.load(appCtx)
                withContext(Dispatchers.Main) { holidayData = reloaded }
                true
            }
            if (ok) syncWidgetsAndIcon(deferIcon = true)
            onDone?.invoke(ok)
        }
    }

    private suspend fun refreshHolidaysSilently() {
        withContext(Dispatchers.IO) {
            val lastSync = np.getLong("hol_last_sync_ms", 0L)
            if (System.currentTimeMillis() - lastSync < 6 * 3600_000L) return@withContext
            val txt = fetchHolidaysOnline() ?: return@withContext
            HolidayData.mergeAndSaveOnlineHolidays(appCtx, txt)
            np.edit().putLong("hol_last_sync_ms", System.currentTimeMillis()).apply()
            val reloaded = HolidayData.load(appCtx)
            withContext(Dispatchers.Main) { holidayData = reloaded }
        }
    }

    // --- Weather & Location ---
    fun refreshWeather() {
        if (weatherLoading) return
        weatherLoading = true
        val targetLat = lat
        val targetLon = lon
        val tok = waqiToken
        viewModelScope.launch {
            val w = withContext(Dispatchers.IO) { fetchWeather(targetLat, targetLon, tok) }
            if (w != null) weatherInfo = w
            weatherLoading = false
        }
    }

    fun selectCity(
        rawName: String,
        newLat: Double,
        newLon: Double,
        saveCustom: Boolean = false,
        newRegion: String = ""
    ) {
        val name = OccasionsCatalog.canonicalCity(rawName)
        city = name
        region = newRegion.ifBlank { OccasionsCatalog.provinceOf(name) ?: "" }
        lat = newLat
        lon = newLon
        np.edit()
            .putString("city", name)
            .putString("region", region)
            .putFloat("lat", newLat.toFloat())
            .putFloat("lon", newLon.toFloat())
            .apply()
        if (saveCustom && OccasionsCatalog.presetCities.none { it.nameFa == name } && savedCities.none { it.nameFa == name }) {
            val updated = savedCities + PresetCity(name, OccasionsCatalog.translateCity(name, "en"), newLat, newLon)
            savedCities = updated
            saveCustomCitiesToPrefs(updated)
        }
        refreshWeather()
    }

    fun detectMyLocationAndCountry(updateCityToo: Boolean = true) {
        viewModelScope.launch {
            showToast(tr(lang, "در حال تشخیص مکان از شبکه...", "دۆزینەوەی شوێن...", "Detecting location..."))
            val geo = withContext(Dispatchers.IO) {
                val g = detectLocationByIp()
                if (g != null && updateCityToo) {
                    val area = reverseGeocodeArea(g.lat, g.lon)
                    if (area.isNotBlank()) g.copy(region = area) else g
                } else g
            }
            if (geo != null) {
                if (OccasionsCatalog.countries.any { it.code == geo.countryCode }) {
                    updateCountryCode(geo.countryCode)
                }
                if (updateCityToo) {
                    selectCity(geo.city, geo.lat, geo.lon, saveCustom = true, newRegion = geo.region)
                }
                showToast("📍 ${OccasionsCatalog.translateCity(geo.city, lang)} (${geo.countryCode}) ✅")
            } else {
                showToast(tr(lang, "تشخیص خودکار مکان ناموفق بود", "سەرکەوتوو نەبوو", "Location detection failed"))
            }
        }
    }

    // --- Custom Countdowns ---
    fun addCustomCountdown(title: String, emoji: String, jy: Int, jm: Int, jd: Int) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val safeM = jm.coerceIn(1, 12)
        val safeD = jd.coerceIn(1, JalaliHelper.jalaliMonthLength(jy, safeM))
        val item = CustomCountdown(
            id = System.currentTimeMillis(),
            title = cleanTitle,
            emoji = emoji.ifBlank { "🎯" },
            jy = jy,
            jm = safeM,
            jd = safeD,
            createdEpochDay = System.currentTimeMillis() / 86_400_000L
        )
        customCountdowns = customCountdowns + item
        saveCountdownsToPrefs(customCountdowns)
    }

    fun removeCustomCountdown(id: Long) {
        customCountdowns = customCountdowns.filterNot { it.id == id }
        saveCountdownsToPrefs(customCountdowns)
    }

    // --- Market & Pro Suite ---
    fun marketSourceLabel(): String = when (lang) {
        "ku" -> marketSourceKu
        "en" -> marketSourceEn
        else -> marketSourceFa
    }

    fun refreshMarket() {
        if (marketLoading) return
        marketLoading = true
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { fetchMarketFull() }
            marketItems = res.items
            marketSourceFa = res.sourceFa
            marketSourceKu = res.sourceKu
            marketSourceEn = res.sourceEn
            marketLive = res.live
            marketUpdatedAtMs = res.updatedAtMs
            marketLoading = false
            checkTriggeredPriceAlerts(res.items)
            syncMarketWidget()
        }
    }

    fun toggleWatchlist(ico: String) {
        if (ico.isBlank()) return
        watchlistIds = if (ico in watchlistIds) watchlistIds - ico else watchlistIds + ico
        np.edit().putStringSet("watchlist_icos", watchlistIds).apply()
        syncMarketWidget()
    }

    fun addPortfolioHolding(ico: String, qty: Double) {
        if (ico.isBlank() || qty <= 0.0 || qty.isNaN()) return
        val existing = portfolio.firstOrNull { it.ico == ico }
        portfolio = if (existing != null) {
            portfolio.map { if (it.ico == ico) it.copy(qty = it.qty + qty) else it }
        } else {
            portfolio + PortfolioHolding(ico, qty)
        }
        savePortfolioToPrefs(portfolio)
    }

    fun removePortfolioHolding(ico: String) {
        portfolio = portfolio.filterNot { it.ico == ico }
        savePortfolioToPrefs(portfolio)
    }

    fun addPriceAlert(ico: String, targetPrice: Double, above: Boolean) {
        if (ico.isBlank() || targetPrice <= 0.0) return
        val item = PriceAlertItem(System.currentTimeMillis(), ico, targetPrice, above)
        priceAlerts = priceAlerts + item
        savePriceAlertsToPrefs(priceAlerts)
    }

    fun removePriceAlert(id: Long) {
        priceAlerts = priceAlerts.filterNot { it.id == id }
        savePriceAlertsToPrefs(priceAlerts)
    }

    private fun checkTriggeredPriceAlerts(items: List<MarketItem>) {
        if (priceAlerts.isEmpty()) return
        val byIco = items.associateBy { it.ico }
        for (al in priceAlerts) {
            val m = byIco[al.ico] ?: continue
            if (m.price <= 0) continue
            val hit = if (al.above) m.price >= al.targetPrice else m.price <= al.targetPrice
            if (hit) {
                showToast("🔔 ${m.displayName(lang)}: ${locDigits(lang, m.value)}")
                break
            }
        }
    }

    // --- Birthdate & Horoscope ---
    fun saveBirthDate(day: Int, month: Int, year: Int) {
        val safeM = month.coerceIn(1, 12)
        val safeY = year.coerceIn(1300, todayJalali.year)
        val safeD = day.coerceIn(1, JalaliHelper.jalaliMonthLength(safeY, safeM))
        birthDay = safeD
        birthMonth = safeM
        birthYear = safeY
        hasSavedBirth = true
        np.edit()
            .putInt("b_day", safeD)
            .putInt("b_mon", safeM)
            .putInt("b_year", safeY)
            .apply()
        showToast(tr(lang, "تاریخ تولد ثبت شد 🎂", "لەدایکبوون تۆمار کرا 🎂", "Birthdate saved 🎂"))
    }

    fun nextFalReading() {
        falNonce++
    }

    private suspend fun refreshDailyFalSilently() {
        val txt = withContext(Dispatchers.IO) { fetchDailyFalOnline() }
        if (txt != null) {
            np.edit().putString("daily_fal_json", txt).apply()
            dailyFalText = txt
        }
    }

    // --- Notes, Checklists, Recurring & Habits ---
    fun saveOrUpdateNote(note: NoteItem, isEdit: Boolean) {
        if (isEdit) {
            cancelReminder(appCtx, note.id)
            notes = notes.map { if (it.id == note.id) note else it }
        } else {
            notes = notes + note
        }
        viewModelScope.launch(Dispatchers.IO) { NotesStore.save(appCtx, notes) }
        scheduleReminder(appCtx, note)
        syncWidgetsAndIcon(deferIcon = true)
    }

    fun toggleNoteDone(id: Long) {
        notes = notes.map { if (it.id == id) it.copy(done = !it.done) else it }
        viewModelScope.launch(Dispatchers.IO) { NotesStore.save(appCtx, notes) }
        syncWidgetsAndIcon(deferIcon = true)
    }

    fun toggleNotePinned(id: Long) {
        notes = notes.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }
        viewModelScope.launch(Dispatchers.IO) { NotesStore.save(appCtx, notes) }
    }

    fun toggleNoteChecklistLine(id: Long, lineIndex: Int) {
        val target = notes.firstOrNull { it.id == id } ?: return
        val lines = target.body.lines().toMutableList()
        if (lineIndex !in lines.indices) return
        val ln = lines[lineIndex]
        lines[lineIndex] = when {
            ln.trimStart().startsWith("- [x] ", ignoreCase = true) -> ln.replaceFirst(Regex("- \\[[xX]] "), "- [ ] ")
            ln.trimStart().startsWith("- [ ] ") -> ln.replaceFirst("- [ ] ", "- [x] ")
            ln.trimStart().startsWith("- ") -> ln.replaceFirst("- ", "- [x] ")
            else -> ln
        }
        val updated = target.copy(body = lines.joinToString("\n"))
        notes = notes.map { if (it.id == id) updated else it }
        viewModelScope.launch(Dispatchers.IO) { NotesStore.save(appCtx, notes) }
    }

    fun deleteNote(id: Long) {
        notes = notes.filterNot { it.id == id }
        cancelReminder(appCtx, id)
        viewModelScope.launch(Dispatchers.IO) { NotesStore.save(appCtx, notes) }
        syncWidgetsAndIcon(deferIcon = true)
    }

    fun addRecurringReminder(title: String, amountToman: Long, freq: String, day: Int, month: Int = 1) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val item = RecurringReminderItem(
            id = System.currentTimeMillis(),
            title = clean,
            amountToman = amountToman.coerceAtLeast(0L),
            freq = freq,
            day = day.coerceIn(1, 31),
            month = month.coerceIn(1, 12)
        )
        recurringItems = recurringItems + item
        saveRecurringToPrefs(recurringItems)
    }

    fun removeRecurringReminder(id: Long) {
        recurringItems = recurringItems.filterNot { it.id == id }
        saveRecurringToPrefs(recurringItems)
    }

    fun addHabit(emoji: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val item = HabitItem(
            id = System.currentTimeMillis(),
            emoji = emoji.ifBlank { "🔥" },
            titleFa = clean
        )
        habits = habits + item
        saveHabitsToPrefs(habits)
    }

    fun toggleHabitDay(habitId: Long, dateKey: String) {
        habits = habits.map { h ->
            if (h.id != habitId) h
            else {
                val next = if (dateKey in h.completedDays) h.completedDays - dateKey else h.completedDays + dateKey
                h.copy(completedDays = next)
            }
        }
        saveHabitsToPrefs(habits)
    }

    fun removeHabit(habitId: Long) {
        habits = habits.filterNot { it.id == habitId }
        saveHabitsToPrefs(habits)
    }

    // --- Pomodoro & Offline Ambient Soundscape ---
    fun selectPomodoroPreset(minutes: Int) {
        pomoRunning = false
        pomoTickerJob?.cancel()
        pomoPresetMin = minutes
        pomoRemainingSec = minutes * 60
        if (ambientSound != "off") soundEngine.setMode("off")
    }

    fun togglePomodoro() {
        if (pomoRunning) {
            pomoRunning = false
            pomoTickerJob?.cancel()
            soundEngine.setMode("off")
        } else {
            if (pomoRemainingSec <= 0) pomoRemainingSec = pomoPresetMin * 60
            pomoRunning = true
            pomoEndTimestampMs = System.currentTimeMillis() + pomoRemainingSec * 1000L
            if (ambientSound != "off") soundEngine.setMode(ambientSound)
            startPomoTicker()
        }
    }

    fun resetPomodoro() {
        pomoRunning = false
        pomoTickerJob?.cancel()
        pomoRemainingSec = pomoPresetMin * 60
        soundEngine.setMode("off")
    }

    fun setAmbientSoundMode(mode: String) {
        ambientSound = mode
        if (pomoRunning) {
            soundEngine.setMode(mode)
        } else if (mode != "off") {
            // Allow previewing / listening even when timer is paused, or toggle off cleanly
            soundEngine.setMode(mode)
        } else {
            soundEngine.setMode("off")
        }
    }

    private fun startPomoTicker() {
        pomoTickerJob?.cancel()
        pomoTickerJob = viewModelScope.launch {
            while (pomoRunning) {
                val remMs = pomoEndTimestampMs - System.currentTimeMillis()
                if (remMs <= 0L) {
                    pomoRemainingSec = 0
                    pomoRunning = false
                    soundEngine.setMode("off")
                    recordPomodoroCompletion()
                    notifyPomodoroDone()
                    break
                } else {
                    pomoRemainingSec = ((remMs + 999L) / 1000L).toInt()
                    delay(500L)
                }
            }
        }
    }

    private fun loadPomoCompletedToday(): Int {
        val tk = "${JalaliHelper.todayJalali().year}-${JalaliHelper.todayJalali().month}-${JalaliHelper.todayJalali().day}"
        return if (np.getString("pomo_day_key", "") == tk) np.getInt("pomo_day_count", 0) else 0
    }

    private fun recordPomodoroCompletion() {
        val tk = "${todayJalali.year}-${todayJalali.month}-${todayJalali.day}"
        val next = loadPomoCompletedToday() + 1
        pomoCompletedToday = next
        np.edit().putString("pomo_day_key", tk).putInt("pomo_day_count", next).apply()
        showToast(tr(lang, "🎉 جلسه تمرکز با موفقیت کامل شد!", "🎉 دانیشتنی تەرکیز تەواو بوو!", "🎉 Focus session complete!"))
    }

    private fun notifyPomodoroDone() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        try {
            val chId = "smartcal_pomodoro_done"
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(chId, "تایمر تمرکز پومودورو", NotificationManager.IMPORTANCE_HIGH)
                )
            }
            val n = NotificationCompat.Builder(appCtx, chId)
                .setSmallIcon(R.drawable.ic_stat_calendar)
                .setContentTitle(tr(lang, "⏱️ پایان جلسه تمرکز", "⏱️ کۆتایی تەرکیز", "⏱️ Focus Session Complete"))
                .setContentText(tr(lang, "خسته نباشی! زمان استراحت کوتاه است.", "دەستخۆش! کاتی پشووە.", "Great job! Time for a short break."))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            nm.notify(8801, n)
        } catch (e: Exception) { Log.w("SmartCal", "SmartCalViewModel.kt operation failed", e) }
    }

    // --- Backup, Restore & Reset ---
    fun exportFullBackupJson(): String {
        val root = JSONObject()
        root.put("version", BuildConfig.VERSION_NAME)
        root.put("lang", lang)
        root.put("themeMode", themeMode)
        root.put("uiStyle", uiStyle)
        root.put("fontName", fontName)
        root.put("accent", accent)
        root.put("fontPct", fontPct)
        root.put("calType", calType)
        root.put("firstDay", firstDay)
        root.put("weekends", JSONArray().apply { weekends.sorted().forEach { put(it) } })
        root.put("city", city)
        root.put("lat", lat)
        root.put("lon", lon)
        if (hasSavedBirth) {
            root.put("birthYear", birthYear)
            root.put("birthMonth", birthMonth)
            root.put("birthDay", birthDay)
        }
        root.put("notes", NotesStore.toJsonArray(notes))
        root.put("portfolio", JSONArray(np.getString("portfolio_json", "[]") ?: "[]"))
        root.put("priceAlerts", JSONArray(np.getString("price_alerts_json", "[]") ?: "[]"))
        root.put("countdowns", JSONArray(np.getString("countdowns_json", "[]") ?: "[]"))
        root.put("recurring", JSONArray(np.getString("recurring_json", "[]") ?: "[]"))
        root.put("habits", JSONArray(np.getString("habits_json", "[]") ?: "[]"))
        return root.toString(2)
    }

    private data class ParsedBackup(
        val lang: String?, val themeMode: String?, val uiStyle: String?,
        val fontName: String?, val accent: Int?, val fontPct: Int?,
        val calType: String?, val firstDay: Int?, val weekends: Set<Int>?,
        val city: String?, val lat: Double?, val lon: Double?,
        val birth: Triple<Int, Int, Int>?,
        val arrays: Map<String, JSONArray>
    )

    /** Validate everything before touching any state; null = reject whole import. */
    private fun validateBackup(root: JSONObject): ParsedBackup? {
        fun optEnum(key: String, allowed: List<String>): String? {
            if (!root.has(key) || root.isNull(key)) return null
            val v = root.opt(key) as? String ?: throw IllegalArgumentException(key)
            if (v !in allowed) throw IllegalArgumentException(key)
            return v
        }
        fun optInt(key: String, range: IntRange): Int? {
            if (!root.has(key) || root.isNull(key)) return null
            val v = root.opt(key) as? Number ?: throw IllegalArgumentException(key)
            val i = v.toInt()
            if (v.toDouble() != i.toDouble() || i !in range) throw IllegalArgumentException(key)
            return i
        }
        fun optDouble(key: String, range: ClosedFloatingPointRange<Double>): Double? {
            if (!root.has(key) || root.isNull(key)) return null
            val v = (root.opt(key) as? Number)?.toDouble() ?: throw IllegalArgumentException(key)
            if (!v.isFinite() || v !in range) throw IllegalArgumentException(key)
            return v
        }
        return try {
            val cityRaw = if (root.has("city") && !root.isNull("city")) {
                val c = root.opt("city") as? String ?: throw IllegalArgumentException("city")
                val clean = c.trim()
                if (clean.isEmpty() || clean.length > 80 || clean.any { it == '<' || it == '>' }) {
                    throw IllegalArgumentException("city")
                }
                clean
            } else null
            val weekendsParsed = if (root.has("weekends") && !root.isNull("weekends")) {
                val arr = root.opt("weekends") as? JSONArray ?: throw IllegalArgumentException("weekends")
                val set = buildSet {
                    for (i in 0 until arr.length()) {
                        val d = (arr.opt(i) as? Number)?.toInt() ?: throw IllegalArgumentException("weekends")
                        if (d !in 0..6) throw IllegalArgumentException("weekends")
                        add(d)
                    }
                }
                if (set.isEmpty()) throw IllegalArgumentException("weekends")
                set
            } else null
            val birth = if (root.has("birthYear")) {
                val by = optInt("birthYear", 1300..todayJalali.year) ?: throw IllegalArgumentException("birthYear")
                val bm = optInt("birthMonth", 1..12) ?: 1
                val bd = optInt("birthDay", 1..31) ?: 1
                if (bd > JalaliHelper.jalaliMonthLength(by, bm)) throw IllegalArgumentException("birthDay")
                Triple(bd, bm, by)
            } else null
            val arrays = HashMap<String, JSONArray>()
            for (key in listOf("notes", "portfolio", "priceAlerts", "countdowns", "recurring", "habits")) {
                if (root.has(key) && !root.isNull(key)) {
                    val arr = root.opt(key) as? JSONArray ?: throw IllegalArgumentException(key)
                    for (i in 0 until arr.length()) {
                        if (arr.opt(i) !is JSONObject) throw IllegalArgumentException(key)
                    }
                    arrays[key] = arr
                }
            }
            ParsedBackup(
                lang = optEnum("lang", listOf("fa", "ku", "en")),
                themeMode = optEnum("themeMode", listOf("auto", "light", "dark")),
                uiStyle = optEnum("uiStyle", webUiStyleIds),
                fontName = optEnum(
                    "fontName",
                    listOf("vazirmatn", "iransans", "estedad", "sahel", "notosans", "notonaskh", "dastkhat")
                ),
                accent = optInt("accent", 0..5),
                fontPct = optInt("fontPct", 50..200),
                calType = optEnum("calType", listOf("jalali", "kurdish", "gregorian")),
                firstDay = optInt("firstDay", 0..6),
                weekends = weekendsParsed,
                city = cityRaw,
                lat = optDouble("lat", -90.0..90.0),
                lon = optDouble("lon", -180.0..180.0),
                birth = birth,
                arrays = arrays
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun applyParsedBackup(b: ParsedBackup) {
        b.lang?.let { lang = it }
        b.themeMode?.let { themeMode = it }
        b.uiStyle?.let { uiStyle = it }
        b.fontName?.let { fontName = it }
        b.accent?.let { accent = it }
        b.fontPct?.let { fontPct = NativeCalendarLogic.clampFontScalePct(it) }
        b.calType?.let { setCalTypeInternal(it) }
        b.firstDay?.let { firstDay = it }
        b.weekends?.let { weekends = it }
        if (b.city != null || b.lat != null || b.lon != null) {
            city = b.city ?: city
            lat = b.lat ?: lat
            lon = b.lon ?: lon
            np.edit().putString("city", city).putFloat("lat", lat.toFloat())
                .putFloat("lon", lon.toFloat()).apply()
        }
        b.birth?.let { (d, m, y) -> saveBirthDate(d, m, y) }
        b.arrays["notes"]?.let { arr ->
            notes = NotesStore.parseJson(arr.toString())
            NotesStore.save(appCtx, notes)
        }
        val editor = np.edit()
        b.arrays["portfolio"]?.let { editor.putString("portfolio_json", it.toString()) }
        b.arrays["priceAlerts"]?.let { editor.putString("price_alerts_json", it.toString()) }
        b.arrays["countdowns"]?.let { editor.putString("countdowns_json", it.toString()) }
        b.arrays["recurring"]?.let { editor.putString("recurring_json", it.toString()) }
        b.arrays["habits"]?.let { editor.putString("habits_json", it.toString()) }
        editor.apply()
        if (b.arrays.containsKey("portfolio")) portfolio = loadPortfolioFromPrefs()
        if (b.arrays.containsKey("priceAlerts")) priceAlerts = loadPriceAlertsFromPrefs()
        if (b.arrays.containsKey("countdowns")) customCountdowns = loadCountdownsFromPrefs()
        if (b.arrays.containsKey("recurring")) recurringItems = loadRecurringFromPrefs()
        if (b.arrays.containsKey("habits")) habits = loadHabitsFromPrefs()
        persistCorePrefs(deferIcon = false)
    }

    fun importFullBackupJson(rawJson: String): Boolean {
        val root = try { JSONObject(rawJson.trim()) } catch (_: Exception) { return false }
        val parsed = validateBackup(root) ?: return false
        // Safety snapshot of current state before applying anything.
        val snapshot = try { exportFullBackupJson() } catch (_: Exception) { null }
        if (snapshot != null) {
            np.edit().putString("backup_safety_snapshot", snapshot)
                .putLong("backup_safety_snapshot_ms", System.currentTimeMillis()).apply()
        }
        return try {
            applyParsedBackup(parsed)
            refreshWeather()
            true
        } catch (_: Exception) {
            // All-or-nothing: restore the snapshot on any mid-import failure.
            if (snapshot != null) {
                try {
                    validateBackup(JSONObject(snapshot))?.let { applyParsedBackup(it) }
                } catch (e: Exception) { Log.w("SmartCal", "SmartCalViewModel.kt operation failed", e) }
            }
            false
        }
    }

    fun resetPreferencesToDefault() {
        lang = "fa"
        themeMode = "auto"
        uiStyle = "android17"
        fontName = "vazirmatn"
        accent = 0
        fontPct = 100
        setCalTypeInternal("jalali")
        firstDay = 0
        weekends = setOf(6)
        updateToggles(
            newShowG = true,
            newShowW = true,
            newShowPrayer = true,
            newAutoAtm = true,
            newAutoFestive = true,
            newSystemSync = false,
            newHaptic = true,
            newShowWorldDays = true,
            newShowOccasions = true
        )
        persistCorePrefs(deferIcon = false)
        showToast(tr(lang, "تنظیمات به حالت پیش‌فرض بازگشت ✅", "گەڕایەوە سەر بنەڕەت ✅", "Reset to defaults ✅"))
    }

    // --- 3-Widget + Dynamic Icon Synchronization ---
    fun syncWidgetsAndIcon(deferIcon: Boolean) {
        val currentLang = lang
        val currentCal = calType
        val currentStyle = effectiveUiStyle()
        val currentThemeMode = themeMode
        val accentHex = String.format(
            Locale.US,
            "#%06X",
            0xFFFFFF and listOf(0x1B6EF3, 0x0D9488, 0x7C3AED, 0xE11D48, 0xD97706, 0x16A34A)[accent.coerceIn(0, 5)]
        )
        val fd = firstDay
        val wknds = weekends
        val curNotes = notes
        val curHolidays = holidayData
        val curCity = city
        val curCountry = countryCode
        val curWorld = showWorldDays
        val curOcc = showOccasions

        viewModelScope.launch(Dispatchers.Default) {
            try {
                IconUpdater.updatePreferencesAndIcon(appCtx, currentCal, currentLang, deferIconSwitch = deferIcon)
            } catch (e: Exception) { Log.w("SmartCal", "SmartCalViewModel.kt operation failed", e) }

            try {
                SmartCalWidgetProvider.saveTheme(appCtx, currentStyle, currentThemeMode, accentHex, currentCal, currentLang)
            } catch (e: Exception) { Log.w("SmartCal", "SmartCalViewModel.kt operation failed", e) }

            if (holidaysReady) {
                try {
                    val isGreg = currentCal == "gregorian" || currentLang == "en"
                    val holArr = JSONArray()
                    val remArr = JSONArray()
                    val evArr = JSONArray()
                    val noteArr = JSONArray()
                    val noteDaySet = curNotes.mapTo(HashSet()) { it.dateKey }

                    if (isGreg) {
                        val baseGy = Calendar.getInstance().get(Calendar.YEAR)
                        for (gy in (baseGy - 1)..(baseGy + 1)) {
                            for (gm in 1..12) {
                                val dim = JalaliHelper.gregorianMonthLength(gy, gm)
                                for (gd in 1..dim) {
                                    val j = JalaliHelper.gregorianToJalali(gy, gm, gd)
                                    val evs = curHolidays.entriesFor(j.year, j.month, j.day, currentLang, currentCal, curCity, curWorld, curOcc, curCountry)
                                    val k = "$gy-$gm-$gd"
                                    val hasH = evs.any { it.isHoliday }
                                    val hasR = !hasH && evs.any { it.isRemote }
                                    if (hasH) holArr.put(k)
                                    if (hasR) remArr.put(k)
                                    if (evs.any { !it.isTraffic }) evArr.put(k)
                                    if ("${j.year}-${j.month}-${j.day}" in noteDaySet) noteArr.put(k)
                                }
                            }
                        }
                    } else {
                        val baseJy = todayJalali.year
                        for (jy in (baseJy - 1)..(baseJy + 1)) {
                            for (jm in 1..12) {
                                val dim = JalaliHelper.jalaliMonthLength(jy, jm)
                                for (jd in 1..dim) {
                                    val evs = curHolidays.entriesFor(jy, jm, jd, currentLang, currentCal, curCity, curWorld, curOcc, curCountry)
                                    val k = "$jy-$jm-$jd"
                                    val hasH = evs.any { it.isHoliday }
                                    val hasR = !hasH && evs.any { it.isRemote }
                                    if (hasH) holArr.put(k)
                                    if (hasR) remArr.put(k)
                                    if (evs.any { !it.isTraffic }) evArr.put(k)
                                    if (k in noteDaySet) noteArr.put(k)
                                }
                            }
                        }
                    }

                    val syncObj = JSONObject().apply {
                        put("firstDay", fd)
                        put("weekends", JSONArray().apply { wknds.sorted().forEach { put(it) } })
                        put("holidays", holArr)
                        put("remotes", remArr)
                        put("events", evArr)
                        put("notes", noteArr)
                    }
                    SmartCalMonthWidgetProvider.saveCalendarSync(appCtx, syncObj.toString())
                } catch (e: Exception) { Log.w("SmartCal", "SmartCalViewModel.kt operation failed", e) }
            }
            syncMarketWidget()
        }
    }

    private fun syncMarketWidget() {
        try {
            val items = marketItems
            val prioritized = items.sortedByDescending { it.ico in watchlistIds }.take(4)
            val ratesArr = JSONArray()
            for (m in prioritized) {
                ratesArr.put(
                    JSONObject().apply {
                        put("n", m.displayName(lang))
                        put("p", locDigits(lang, if (lang == "en") m.value.replace("تومان", "Toman") else m.value))
                        put("c", locDigits(lang, m.change.ifBlank { "0%" }))
                    }
                )
            }
            val tk = "${todayJalali.year}-${todayJalali.month}-${todayJalali.day}"
            val openToday = notes.filter { it.dateKey == tk && !it.done }
            val payload = JSONObject().apply {
                put("rates", ratesArr)
                put("taskCount", openToday.size)
                put("firstTask", openToday.firstOrNull()?.title.orEmpty())
            }
            SmartCalMarketWidgetProvider.saveMarketData(appCtx, payload.toString())
        } catch (e: Exception) { Log.w("SmartCal", "SmartCalViewModel.kt operation failed", e) }
    }

    // --- Prefs Serialization Helpers ---
    private fun loadWeekendSet(): Set<Int> {
        val csv = np.getString("weekends_csv", "6") ?: "6"
        val parsed = csv.split(",").mapNotNull { it.trim().toIntOrNull()?.takeIf { d -> d in 0..6 } }.toSet()
        return parsed.ifEmpty { setOf(6) }
    }

    private fun loadCountdownsFromPrefs(): List<CustomCountdown> {
        val raw = np.getString("countdowns_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        CustomCountdown(
                            id = o.optLong("id"),
                            title = o.optString("title"),
                            emoji = o.optString("emoji", "🎯"),
                            jy = o.optInt("jy", todayJalali.year),
                            jm = o.optInt("jm", 1),
                            jd = o.optInt("jd", 1),
                            createdEpochDay = o.optLong("createdEpochDay", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun saveCountdownsToPrefs(list: List<CustomCountdown>) {
        val arr = JSONArray()
        for (c in list) {
            arr.put(
                JSONObject().apply {
                    put("id", c.id); put("title", c.title); put("emoji", c.emoji)
                    put("jy", c.jy); put("jm", c.jm); put("jd", c.jd)
                    put("createdEpochDay", c.createdEpochDay)
                }
            )
        }
        np.edit().putString("countdowns_json", arr.toString()).apply()
    }

    private fun loadPortfolioFromPrefs(): List<PortfolioHolding> {
        val raw = np.getString("portfolio_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val ico = o.optString("ico")
                    val qty = o.optDouble("qty", 0.0)
                    if (ico.isNotBlank() && qty > 0) add(PortfolioHolding(ico, qty))
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun savePortfolioToPrefs(list: List<PortfolioHolding>) {
        val arr = JSONArray()
        for (p in list) arr.put(JSONObject().apply { put("ico", p.ico); put("qty", p.qty) })
        np.edit().putString("portfolio_json", arr.toString()).apply()
    }

    private fun loadPriceAlertsFromPrefs(): List<PriceAlertItem> {
        val raw = np.getString("price_alerts_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        PriceAlertItem(
                            id = o.optLong("id"),
                            ico = o.optString("ico"),
                            targetPrice = o.optDouble("targetPrice", 0.0),
                            above = o.optBoolean("above", true)
                        )
                    )
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun savePriceAlertsToPrefs(list: List<PriceAlertItem>) {
        val arr = JSONArray()
        for (a in list) {
            arr.put(JSONObject().apply { put("id", a.id); put("ico", a.ico); put("targetPrice", a.targetPrice); put("above", a.above) })
        }
        np.edit().putString("price_alerts_json", arr.toString()).apply()
    }

    private fun loadRecurringFromPrefs(): List<RecurringReminderItem> {
        val raw = np.getString("recurring_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        RecurringReminderItem(
                            id = o.optLong("id"),
                            title = o.optString("title"),
                            amountToman = o.optLong("amountToman", 0L),
                            freq = o.optString("freq", "monthly"),
                            day = o.optInt("day", 1),
                            month = o.optInt("month", 1)
                        )
                    )
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun saveRecurringToPrefs(list: List<RecurringReminderItem>) {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject().apply {
                    put("id", r.id); put("title", r.title); put("amountToman", r.amountToman)
                    put("freq", r.freq); put("day", r.day); put("month", r.month)
                }
            )
        }
        np.edit().putString("recurring_json", arr.toString()).apply()
    }

    private fun loadHabitsFromPrefs(): List<HabitItem> {
        val raw = np.getString("habits_json", null)
        if (raw != null) {
            try {
                val arr = JSONArray(raw)
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val daysArr = o.optJSONArray("days")
                        val days = buildSet {
                            if (daysArr != null) {
                                for (j in 0 until daysArr.length()) add(daysArr.optString(j))
                            }
                        }
                        add(
                            HabitItem(
                                id = o.optLong("id", i + 1L),
                                emoji = o.optString("emoji", "🔥"),
                                titleFa = o.optString("titleFa"),
                                titleKu = o.optString("titleKu", o.optString("titleFa")),
                                titleEn = o.optString("titleEn", o.optString("titleFa")),
                                completedDays = days
                            )
                        )
                    }
                }
                if (parsed.isNotEmpty()) return parsed
            } catch (e: Exception) { Log.w("SmartCal", "SmartCalViewModel.kt operation failed", e) }
        }

        // Migrate legacy v1.3 single habit if present, plus seed default trilingual habits matching PWA/Android
        val legacyTitle = np.getString("habit", "")?.trim().orEmpty()
        val legacyDays = np.getStringSet("habit_days", emptySet())?.toSet().orEmpty()
        val defaults = mutableListOf(
            HabitItem(101L, "💧", "نوشیدن ۸ لیوان آب", "خواردنەوەی ٨ پەرداخ ئاو", "Drink 8 glasses of water"),
            HabitItem(102L, "📚", "۲۰ دقیقه مطالعه", "٢٠ خولەک خوێندنەوە", "20 min daily reading"),
            HabitItem(103L, "🚶", "پیاده‌روی و تحرک روزانه", "پیاسە و جووڵەی ڕۆژانە", "Daily walk & exercise")
        )
        if (legacyTitle.isNotEmpty() || legacyDays.isNotEmpty()) {
            defaults.add(0, HabitItem(100L, "⭐", legacyTitle.ifEmpty { "عادت روزانه من" }, completedDays = legacyDays))
        }
        return defaults
    }

    private fun saveHabitsToPrefs(list: List<HabitItem>) {
        val arr = JSONArray()
        for (h in list) {
            arr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("emoji", h.emoji)
                    put("titleFa", h.titleFa)
                    put("titleKu", h.titleKu)
                    put("titleEn", h.titleEn)
                    put("days", JSONArray().apply { h.completedDays.forEach { put(it) } })
                }
            )
        }
        np.edit().putString("habits_json", arr.toString()).apply()
    }

    private fun loadCustomCitiesFromPrefs(): List<PresetCity> {
        val raw = np.getString("custom_cities_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val n = o.optString("name")
                    val la = o.optDouble("lat", Double.NaN)
                    val lo = o.optDouble("lon", Double.NaN)
                    if (n.isNotBlank() && !la.isNaN() && !lo.isNaN()) {
                        add(PresetCity(n, n, la, lo))
                    }
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun saveCustomCitiesToPrefs(list: List<PresetCity>) {
        val arr = JSONArray()
        for (c in list) arr.put(JSONObject().apply { put("name", c.nameFa); put("lat", c.lat); put("lon", c.lon) })
        np.edit().putString("custom_cities_json", arr.toString()).apply()
    }
}


