package com.smartcal.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.*

// Native Compose recreation of the SmartCalender WEB UI (same design, layout,
// cards, navigation and labels as www/index.html + css/app.css), only the
// base is native Android instead of WebView. Skills: ui-ux-pro-max (match
// existing design system, 48dp targets), persian-rtl (RTL, fa digits, ZWNJ),
// accessibility (contentDescriptions, contrast, not color-alone: dots+labels).

val Vazirmatn = FontFamily(Font(R.font.vazirmatn_regular, FontWeight.Normal), Font(R.font.vazirmatn_bold, FontWeight.Bold))
val Shabnam = FontFamily(Font(R.font.shabnam_regular, FontWeight.Normal), Font(R.font.shabnam_bold, FontWeight.Bold))

/** Web CSS variables: --bg --card --sub --pri --txt --sec --hol --holbg --rem --grn --rad */
data class WebPalette(
    val bg: Color, val card: Color, val sub: Color, val pri: Color, val priBg: Color,
    val onPri: Color, val txt: Color, val sec: Color, val hol: Color, val holBg: Color,
    val rem: Color, val grn: Color, val brd: Color, val rad: Int, val dark: Boolean,
    val bgBrush: Brush? = null
)

fun webPalette(dark: Boolean, ui: String): WebPalette {
    // :root and [data-theme=dark] from app.css, verbatim
    var p = if (!dark) WebPalette(Color(0xFFF4F6FA), Color.White, Color(0xFFEBF0F7), Color(0xFF1B6EF3),
        Color(0x241B6EF3), Color.White, Color(0xFF111827), Color(0xFF5B6475), Color(0xFFDC2626),
        Color(0xFFFEE2E2), Color(0xFFD97706), Color(0xFF059669), Color(0x14000000), 22, false)
    else WebPalette(Color(0xFF0C0F14), Color(0xFF151A23), Color(0xFF1E2532), Color(0xFF6EA8FF),
        Color(0x296EA8FF), Color(0xFF061836), Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFFF87171),
        Color(0x26F87171), Color(0xFFFBBF24), Color(0xFF34D399), Color(0x14FFFFFF), 22, true)
    p = when (ui) {
        "glass", "ios26" -> if (!dark) p.copy(bg = Color(0xFFE0E7FF), card = Color(0xADFFFFFF), sub = Color(0x8CFFFFFF), rad = 26,
            bgBrush = Brush.linearGradient(listOf(Color(0xFFDBEAFE), Color(0xFFEDE9FE), Color(0xFFFCE7F3))))
            else p.copy(bg = Color(0xFF090D16), card = Color(0x9E181F30), sub = Color(0x8C242E46), rad = 26,
            bgBrush = Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF090D16), Color(0xFF042F2E))))
        "minimal", "paper" -> if (!dark) p.copy(bg = Color(0xFFFAFAFA), sub = Color(0xFFF3F4F6), rad = 10)
            else p.copy(bg = Color(0xFF09090B), card = Color(0xFF111113), sub = Color(0xFF18181B), rad = 10)
        "bento", "android17" -> if (!dark) p.copy(bg = Color(0xFFECEFF4), sub = Color(0xFFE5E9F0), rad = 30)
            else p.copy(bg = Color(0xFF0B0E14), card = Color(0xFF161B24), sub = Color(0xFF202734), rad = 30)
        "amoled" -> p.copy(bg = Color.Black, card = Color(0xFF0D0D0D), sub = Color(0xFF1A1A1A), txt = Color(0xFFF3F4F6), sec = Color(0xFF9CA3AF), dark = true)
        "cyber" -> p.copy(bg = Color(0xFF12001F), card = Color(0xFF220040), sub = Color(0xFF2E0052), pri = Color(0xFFE040FB), txt = Color(0xFFF3E5F5), sec = Color(0xFFCE93D8), dark = true,
            bgBrush = Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF4C1D95), Color(0xFF0E7490))))
        "glassdark" -> p.copy(bg = Color(0xFF0A0F1E), card = Color(0xFF12241A), sub = Color(0xFF1A3324), pri = Color(0xFF4ADE80), onPri = Color(0xFF052E16), txt = Color(0xFFE8F5E9), sec = Color(0xFFA7C4B0), dark = true,
            bgBrush = Brush.linearGradient(listOf(Color(0xFF0A0F1E), Color(0xFF123524))))
        "brutal" -> p.copy(bg = Color.Black, card = Color(0xFF111111), sub = Color(0xFF1A2E05), pri = Color(0xFFA3E635), onPri = Color.Black, txt = Color.White, sec = Color(0xFFD9F99D), rad = 8, dark = true)
        "warmcream", "persian" -> p.copy(bg = Color(0xFFFFF8EE), card = Color.White, sub = Color(0xFFFBEEDD), pri = Color(0xFFB5651D), txt = Color(0xFF2B2118), sec = Color(0xFF8A6D4F), dark = false)
        "matcha", "nowruz" -> p.copy(bg = Color(0xFFF4F8EC), sub = Color(0xFFE3F0D2), pri = Color(0xFF558B2F), txt = Color(0xFF223311), sec = Color(0xFF5F7350), dark = false)
        "sunset" -> p.copy(bg = Color(0xFFFFF1E6), sub = Color(0xFFFFE0CC), pri = Color(0xFFFF7043), txt = Color(0xFF3E2412), sec = Color(0xFF9C6B4F), dark = false,
            bgBrush = Brush.linearGradient(listOf(Color(0xFFFDBA74), Color(0xFFF9A8D4), Color(0xFFC4B5FD))))
        "yalda" -> p.copy(bg = Color(0xFF1A0505), card = Color(0xFF2E0A0A), sub = Color(0xFF3D1212), pri = Color(0xFFF59E0B), onPri = Color.Black, txt = Color(0xFFFFE0E0), sec = Color(0xFFE8A0A0), dark = true)
        "christmas" -> p.copy(bg = Color(0xFF0B2E1F), card = Color(0xFF123D2A), sub = Color(0xFF1A4D36), pri = Color(0xFFEF4444), txt = Color(0xFFE0F2FE), sec = Color(0xFFA7D7C5), dark = true)
        "birthday" -> p.copy(bg = Color(0xFFFFF7ED), sub = Color(0xFFFCE7F3), pri = Color(0xFFEC4899), txt = Color(0xFF3A0A1E), sec = Color(0xFF9D5C7A), dark = false)
        "nordic" -> p.copy(bg = Color(0xFFECEFF4), sub = Color(0xFFE5E9F0), pri = Color(0xFF5E81AC), txt = Color(0xFF2E3440), sec = Color(0xFF6B7686), dark = false)
        "neumorph" -> p.copy(bg = Color(0xFFF0F3F9), card = Color(0xFFF0F3F9), sub = Color(0xFFD5DAE3), rad = 26, dark = false)
        else -> p // classic
    }
    return p
}

/** UI_STYLES from web app.js, same ids/names/order */
val webUiStyles = listOf(
    "ios26" to "iOS 26 Liquid Glass", "android17" to "Android 17 Expressive",
    "classic" to "کارت مدرن (Classic)", "glass" to "شیشه‌ای شفق (Glass)",
    "minimal" to "مینیمال سوئیسی (Swiss)", "bento" to "کپسولی و بنتو (Bento)",
    "neumorph" to "نئومورفیسم برجسته", "cyber" to "نئون کهکشانی",
    "persian" to "کلاسیک ایرانی", "nordic" to "نوردیک یخی",
    "amoled" to "مشکی مطلق (AMOLED)", "matcha" to "آرامش طبیعت (Matcha)",
    "sunset" to "غروب آفتاب (Sunset)", "paper" to "کاغذی / کتابی (Paper)",
    "nowruz" to "🌸 نوروز و سال نو شمسی", "christmas" to "🎄 کریسمس و سال نو میلادی",
    "yalda" to "🍉 شب یلدا (چله)", "glassdark" to "شیشه‌ای تیره (Glass Dark)",
    "warmcream" to "روشن و گرم (Warm Cream)", "brutal" to "جسورانه (Brutal)",
    "birthday" to "🎂 جشن تولد"
)

fun tr(lang: String, fa: String, ku: String, en: String) = when (lang) { "ku" -> ku; "en" -> en; else -> fa }

class NativeMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Exactly one launcher icon: swap enabled day-alias to today
        try { IconUpdater.updateTodayIcon(this); IconUpdater.refreshStatusDateNotificationIfEnabled(this) } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        setContent { NativeApp() }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7) try { IconUpdater.refreshStatusDateNotificationIfEnabled(this) } catch (_: Exception) {}
    }
}

class AppState(val ctx: Context) {
    val prefs = ctx.getSharedPreferences("smartcal_prefs", Context.MODE_PRIVATE)
    val np = ctx.getSharedPreferences("smartcal_native", Context.MODE_PRIVATE)
    var lang by mutableStateOf(np.getString("lang", "fa") ?: "fa")
    var themeMode by mutableStateOf(np.getString("theme_mode", "auto") ?: "auto") // auto/light/dark like web
    var uiStyle by mutableStateOf(np.getString("ui_style", "android17") ?: "android17")
    var fontName by mutableStateOf(np.getString("font", "vazirmatn") ?: "vazirmatn")
    var fontPct by mutableIntStateOf(NativeCalendarLogic.clampFontScalePct(prefs.getInt("font_scale", 0).let { if (it == 0) 100 else it }))
    fun save() {
        np.edit().putString("lang", lang).putString("theme_mode", themeMode)
            .putString("ui_style", uiStyle).putString("font", fontName).apply()
        prefs.edit().putInt("font_scale", fontPct).apply()
        try { IconUpdater.updatePreferencesAndIcon(ctx, null, lang) } catch (_: Exception) {}
    }
}

@Composable
fun NativeApp() {
    val ctx = LocalContext.current
    val st = remember { AppState(ctx) }
    val sysDark = isSystemInDarkTheme()
    val dark = when (st.themeMode) { "dark" -> true; "light" -> false; else -> sysDark }
    val pal = webPalette(dark, st.uiStyle)
    val scheme = if (pal.dark) darkColorScheme(primary = pal.pri, onPrimary = pal.onPri, background = pal.bg, surface = pal.card, onSurface = pal.txt, error = pal.hol)
        else lightColorScheme(primary = pal.pri, onPrimary = pal.onPri, background = pal.bg, surface = pal.card, onSurface = pal.txt, error = pal.hol)
    val font = if (st.fontName == "iransans") Shabnam else Vazirmatn
    MaterialTheme(colorScheme = scheme, typography = Typography().let { t ->
        Typography(
            displayLarge = t.displayLarge.copy(fontFamily = font), headlineMedium = t.headlineMedium.copy(fontFamily = font),
            titleLarge = t.titleLarge.copy(fontFamily = font), titleMedium = t.titleMedium.copy(fontFamily = font),
            bodyLarge = t.bodyLarge.copy(fontFamily = font), bodyMedium = t.bodyMedium.copy(fontFamily = font),
            bodySmall = t.bodySmall.copy(fontFamily = font), labelLarge = t.labelLarge.copy(fontFamily = font),
            labelMedium = t.labelMedium.copy(fontFamily = font), labelSmall = t.labelSmall.copy(fontFamily = font)
        )
    }) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (st.lang == "en") LayoutDirection.Ltr else LayoutDirection.Rtl,
            LocalDensity provides Density(LocalDensity.current.density, st.fontPct / 100f)
        ) {
            Box(Modifier.fillMaxSize().then(if (pal.bgBrush != null) Modifier.background(pal.bgBrush) else Modifier.background(pal.bg))) {
                Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) { Box(Modifier.fillMaxHeight().widthIn(max = 460.dp).fillMaxWidth()) { WebShell(st, pal) } }
            }
        }
    }
}

// ---- Web component primitives (.card, .ibtn, .pill, .seg, .fchip, .pbtn, .sheet) ----
@Composable
fun WebCard(pal: WebPalette, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(pal.rad.dp)).background(pal.card)
        .border(1.dp, pal.brd, RoundedCornerShape(pal.rad.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun IBnt(pal: WebPalette, text: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(12.dp))
        .background(if (primary) pal.pri else pal.card)
        .border(1.dp, if (primary) pal.pri else pal.brd, RoundedCornerShape(12.dp))
        .clickable { onClick() }.padding(horizontal = 9.dp, vertical = 6.dp)
        .semantics { contentDescription = text }, contentAlignment = Alignment.Center) {
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (primary) pal.onPri else pal.txt,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Seg(pal: WebPalette, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(11.dp)).background(pal.sub).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, o ->
            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(if (i == selected) pal.card else Color.Transparent)
                .clickable { onSelect(i) }.padding(horizontal = 10.dp, vertical = 5.dp)
                .semantics { contentDescription = o }) {
                Text(o, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (i == selected) pal.pri else pal.sec)
            }
        }
    }
}

@Composable
fun FChip(pal: WebPalette, text: String, active: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (active) pal.priBg else pal.sub)
        .border(1.dp, if (active) pal.pri else pal.brd, RoundedCornerShape(99.dp))
        .clickable { onClick() }.padding(horizontal = 11.dp, vertical = 6.dp)) {
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (active) pal.pri else pal.sec)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebSheet(pal: WebPalette, title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = pal.card, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                IBnt(pal, "✕") { onClose() }
            }
            content()
        }
    }
}

@Composable
fun WebField(pal: WebPalette, value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(value, onChange, label = { Text(label, fontSize = 12.sp) }, modifier = modifier,
        shape = RoundedCornerShape(12.dp), singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = pal.pri, unfocusedBorderColor = pal.brd,
            focusedTextColor = pal.txt, unfocusedTextColor = pal.txt, focusedLabelColor = pal.pri, unfocusedLabelColor = pal.sec,
            focusedContainerColor = pal.card, unfocusedContainerColor = pal.card))
}

// ---- Shell: .bar top + .view + .nav bottom (4 tabs like web) ----
@Composable
fun WebShell(st: AppState, pal: WebPalette) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // cal, mkt, fal, notes
    var sheet by remember { mutableStateOf<String?>(null) }
    var goTodayTick by remember { mutableIntStateOf(0) }
    val today = remember { JalaliHelper.todayJalali() }
    val notesCount = remember(tab) { NotesStore.load(ctx).size }
    Column(Modifier.fillMaxSize()) {
        // .bar
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.height(36.dp).clip(RoundedCornerShape(99.dp)).background(pal.priBg)
                .border(1.dp, pal.pri.copy(alpha = .25f), RoundedCornerShape(99.dp))
                .clickable { tab = 0; goTodayTick++ }.padding(horizontal = 11.dp)
                .semantics { contentDescription = tr(st.lang, "بازگشت به تاریخ امروز", "گەڕانەوە بۆ ئەمڕۆ", "Back to today") },
                contentAlignment = Alignment.Center) {
                Text("📅 ${tr(st.lang, "امروز", "ئەمڕۆ", "Today")} ${locNum(st.lang, today.day)} ${jalaliMonth(st.lang, today.month)}",
                    fontSize = 11.2.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri, maxLines = 1)
            }
            IBnt(pal, "🔍 ${tr(st.lang, "جستجو", "گەڕان", "Search")}", Modifier.weight(1f)) { sheet = "search" }
            IBnt(pal, "${tr(st.lang, "ابزارها", "ئامرازەکان", "Tools")} ▾", Modifier.weight(1f)) { sheet = "tools" }
            IBnt(pal, "🎨 ${tr(st.lang, "طراحی", "دیزاین", "Design")}", Modifier.weight(1f)) { sheet = "style" }
            IBnt(pal, "⚙️ ${tr(st.lang, "تنظیمات", "ڕێکخستن", "Settings")}", Modifier.weight(1f)) { sheet = "settings" }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> CalView(st, pal, goTodayTick) { sheet = it }
                1 -> MarketView(st, pal)
                2 -> FalView(st, pal)
                else -> NotesView(st, pal)
            }
        }
        // .nav
        Column(Modifier.fillMaxWidth().background(pal.card).navigationBarsPadding()) {
            HorizontalDivider(color = pal.brd)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val nav = listOf(
                    "📅" to tr(st.lang, "تقویم", "ڕۆژژمێر", "Calendar"),
                    "🪙" to tr(st.lang, "دارایی‌ها", "سامانەکان", "Assets"),
                    "✨" to tr(st.lang, "طالع و فال", "فال", "Horoscope"),
                    "📝" to tr(st.lang, "یادداشت‌ها", "تێبینییەکان", "Notes")
                )
                nav.forEachIndexed { i, (ico, label) ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (tab == i) pal.priBg else Color.Transparent)
                        .clickable { tab = i }.padding(vertical = 6.dp)
                        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                Text(ico, fontSize = 17.sp)
                                if (i == 3 && notesCount > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-4).dp)
                                    .clip(CircleShape).background(pal.hol).padding(horizontal = 4.dp)) {
                                    Text(locNum(st.lang, notesCount), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                            }
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (tab == i) pal.pri else pal.sec)
                        }
                    }
                }
            }
        }
    }
    when (sheet) {
        "style" -> StyleSheet(st, pal) { sheet = null }
        "settings" -> SettingsSheet(st, pal) { sheet = null }
        "tools" -> ToolsSheet(st, pal) { sheet = null }
        "search" -> SearchSheet(st, pal) { sheet = null }
    }
}

@Composable
fun StyleSheet(st: AppState, pal: WebPalette, onClose: () -> Unit) {
    WebSheet(pal, "🎨 ${tr(st.lang, "طراحی، زبان، فونت و پوسته", "دیزاین و زمان و فۆنت", "Design, language, font & theme")}", onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("🌗 ${tr(st.lang, "حالت پوسته", "دۆخی ڕووکار", "Theme mode")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                Seg(pal, listOf(tr(st.lang, "خودکار", "خۆکار", "Auto"), tr(st.lang, "روز", "ڕۆژ", "Light"), tr(st.lang, "شب", "شەو", "Dark")),
                    listOf("auto", "light", "dark").indexOf(st.themeMode)) { st.themeMode = listOf("auto", "light", "dark")[it]; st.save() }
            }
            Column(Modifier.weight(1f)) {
                Text("🌐 ${tr(st.lang, "زبان برنامه", "زمانی بەرنامە", "Language")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                Seg(pal, listOf("فارسی", "کوردی", "EN"), listOf("fa", "ku", "en").indexOf(st.lang)) { st.lang = listOf("fa", "ku", "en")[it]; st.save() }
            }
        }
        Text("🔤 ${tr(st.lang, "فونت برنامه", "فۆنت", "Font")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FChip(pal, "۱. وزیرمتن (Vazirmatn)", st.fontName == "vazirmatn") { st.fontName = "vazirmatn"; st.save() }
            FChip(pal, "۲. شبنم (Shabnam)", st.fontName == "iransans") { st.fontName = "iransans"; st.save() }
        }
        Text("${tr(st.lang, "اندازه فونت", "قەبارەی فۆنت", "Font size")}: ${locNum(st.lang, st.fontPct)}٪", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Slider(value = st.fontPct.toFloat(), onValueChange = { st.fontPct = NativeCalendarLogic.clampFontScalePct(it.toInt()); st.save() },
            valueRange = 90f..118f, steps = 27, colors = SliderDefaults.colors(thumbColor = pal.pri, activeTrackColor = pal.pri))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(92, 100, 108, 116).forEach { p -> FChip(pal, locDigits(st.lang, "$p٪"), st.fontPct == p) { st.fontPct = p; st.save() } }
        }
        Text(tr(st.lang, "سبک طراحی", "ستایلی دیزاین", "UI style"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(webUiStyles.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (id, name) ->
                        val p2 = webPalette(pal.dark, id)
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p2.bg)
                            .border(if (st.uiStyle == id) 2.dp else 1.dp, if (st.uiStyle == id) pal.pri else pal.brd, RoundedCornerShape(14.dp))
                            .clickable { st.uiStyle = id; st.save() }.padding(10.dp)) {
                            Text(name, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p2.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun SettingsSheet(st: AppState, pal: WebPalette, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    WebSheet(pal, "⚙️ ${tr(st.lang, "تنظیمات، زبان و اعلان", "ڕێکخستن", "Settings")}", onClose) {
        Text("🌐 ${tr(st.lang, "زبان برنامه", "زمان", "Language")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Seg(pal, listOf("🇮🇷 فارسی", "☀️ کوردی", "🇬🇧 English"), listOf("fa", "ku", "en").indexOf(st.lang)) { st.lang = listOf("fa", "ku", "en")[it]; st.save() }
        Text("${tr(st.lang, "اندازه فونت", "قەبارەی فۆنت", "Font size")}: ${locNum(st.lang, st.fontPct)}٪ — ${tr(st.lang, "نیتیو ذخیره می‌شود و بعد از بستن کامل هم می‌ماند", "دەمێنێتەوە", "saved natively")}",
            fontSize = 12.sp, color = pal.sec)
        Slider(value = st.fontPct.toFloat(), onValueChange = { st.fontPct = NativeCalendarLogic.clampFontScalePct(it.toInt()); st.save() },
            valueRange = 90f..118f, steps = 27, colors = SliderDefaults.colors(thumbColor = pal.pri, activeTrackColor = pal.pri))
        IBnt(pal, "🔄 ${tr(st.lang, "بروزرسانی مناسبت‌ها", "نوێکردنەوەی بۆنەکان", "Update occasions")}", Modifier.fillMaxWidth()) {
            scope.launch {
                val txt = withContext(Dispatchers.IO) { fetchHolidaysOnline() }
                if (txt != null) { st.np.edit().putString("holidays_json", txt).apply(); msg = tr(st.lang, "تعطیلات به‌روز شد ✅", "نوێ کرایەوە ✅", "Updated ✅") }
                else msg = tr(st.lang, "به‌روزرسانی ناموفق بود", "سەرکەوتوو نەبوو", "Update failed")
            }
        }
        if (msg.isNotEmpty()) Text(msg, fontSize = 12.sp, color = pal.txt)
        var statusNotif by remember { mutableStateOf(IconUpdater.isStatusNotifEnabled(ctx)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("🔔 ${tr(st.lang, "تاریخ در نوار وضعیت", "ڕێکەوت لە شریتی سەرەوە", "Status Bar Date")}",
                fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
            Switch(checked = statusNotif, onCheckedChange = { v ->
                statusNotif = v; IconUpdater.setStatusNotifEnabled(ctx, v)
                if (v && Build.VERSION.SDK_INT >= 33 &&
                    ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    (ctx as? android.app.Activity)?.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
            }, colors = SwitchDefaults.colors(checkedThumbColor = pal.onPri, checkedTrackColor = pal.pri))
        }
        Text(if (statusNotif) tr(st.lang, "✅ فعال • آیکون تاریخ روز در نوار وضعیت بالای گوشی نمایش داده می‌شود", "✅ چالاکە", "✅ On • today's date shows in the status bar")
            else tr(st.lang, "غیرفعال", "ناچالاک", "Off"), fontSize = 12.sp, color = pal.sec)
        Text("📱 ${tr(st.lang, "ویجت‌های تقویم، ماه و بازار و آیکن پویای تاریخ موجودند؛ از صفحه اصلی گوشی ویجت SmartCal را اضافه کن.", "ویجێتەکان بەردەستن.", "Widgets & dynamic date icon included.")}",
            fontSize = 12.sp, color = pal.sec)
        Text("Smart Cal — ${tr(st.lang, "نسخه نیتیو با همان طراحی نسخه وب", "وەشانی نەیتیڤ", "Native build, same design as web")}", fontSize = 12.sp, color = pal.sec)
    }
}

@Composable
fun SearchSheet(st: AppState, pal: WebPalette, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val notes = remember { NotesStore.load(ctx) }
    val holidays = remember { HolidayData.load(ctx) }
    val today = remember { JalaliHelper.todayJalali() }
    WebSheet(pal, "🔍 ${tr(st.lang, "جستجوی سراسری", "گەڕانی گشتی", "Global search")}", onClose) {
        WebField(pal, q, { q = it }, tr(st.lang, "جستجو در یادداشت‌ها و تعطیلات", "بگەڕێ", "Search notes & holidays"), Modifier.fillMaxWidth())
        if (q.isNotBlank()) {
            notes.filter { it.title.contains(q) || it.body.contains(q) }.forEach {
                Text("📝 ${it.title} — ${locDigits(st.lang, it.dateKey)}", fontSize = 13.sp, color = pal.txt)
            }
            (1..12).forEach { m -> (1..31).forEach { d ->
                holidays.entriesFor(today.year, m, d).filter { it.title.contains(q) }.forEach {
                    Text("${if (it.isHoliday) "🔴" else "🟢"} ${locNum(st.lang, d)} ${jalaliMonth(st.lang, m)}: ${it.title}", fontSize = 13.sp, color = pal.txt)
                }
            } }
        }
    }
}

@Composable
fun ToolsSheet(st: AppState, pal: WebPalette, onClose: () -> Unit) {
    var tool by remember { mutableIntStateOf(0) }
    WebSheet(pal, "🧰 ${tr(st.lang, "ابزارهای تاریخ", "ئامرازەکانی بەروار", "Date tools")}", onClose) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(tr(st.lang, "مبدل و فاصله", "گۆڕین", "Converter"), tr(st.lang, "پرش به تاریخ", "بازدان", "Jump"),
                tr(st.lang, "محاسبه سن", "تەمەن", "Age"), tr(st.lang, "ساعت جهانی", "کاتژمێری جیهانی", "World clock"))
                .forEachIndexed { i, t -> FChip(pal, t, tool == i) { tool = i } }
        }
        when (tool) {
            0, 1, 2 -> ConverterTool(st, pal, ageMode = tool == 2)
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                worldCities.forEach { (name, zone) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, fontSize = 13.sp, color = pal.txt)
                        Text(locDigits(st.lang, worldTime(zone)), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    }
                }
            }
        }
    }
}

@Composable
fun ConverterTool(st: AppState, pal: WebPalette, ageMode: Boolean = false) {
    var jy by remember { mutableStateOf("1405") }; var jm by remember { mutableStateOf("10") }; var jd by remember { mutableStateOf("7") }
    var result by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WebField(pal, jy, { jy = it.filter { c -> c.isDigit() } }, tr(st.lang, "سال شمسی", "ساڵ", "Year"), Modifier.weight(1f))
        WebField(pal, jm, { jm = it.filter { c -> c.isDigit() } }, tr(st.lang, "ماه", "مانگ", "Month"), Modifier.weight(1f))
        WebField(pal, jd, { jd = it.filter { c -> c.isDigit() } }, tr(st.lang, "روز", "ڕۆژ", "Day"), Modifier.weight(1f))
    }
    IBnt(pal, if (ageMode) tr(st.lang, "محاسبه سن دقیق", "تەمەن", "Calculate age") else tr(st.lang, "تبدیل", "بگۆڕە", "Convert"),
        Modifier.fillMaxWidth(), primary = true) {
        val y = jy.toIntOrNull(); val m = jm.toIntOrNull()?.coerceIn(1, 12); val d = jd.toIntOrNull()?.coerceIn(1, 31)
        result = if (y == null || m == null || d == null) "—" else if (ageMode) {
            val t = JalaliHelper.todayJalali(); var age = t.year - y
            if (t.month < m || (t.month == m && t.day < d)) age--
            "${locNum(st.lang, age)} ${tr(st.lang, "سال", "ساڵ", "years")}"
        } else {
            val g = JalaliHelper.jalaliToGregorian(y, m, d); val ku = KurdishCalendar.fromJalali(y, m, d)
            "${locNum(st.lang, g.day)} ${gregorianMonth(st.lang, g.month)} ${locNum(st.lang, g.year)} • ${locNum(st.lang, ku.third)} ${kurdishMonth(st.lang, ku.second)} ${locNum(st.lang, ku.first)}"
        }
    }
    if (result.isNotEmpty()) Text(result, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = pal.pri, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

// ---- Holidays data (bundled + online cache, same holidays.json as web) ----
data class HolidayEntry(val title: String, val isHoliday: Boolean, val emergency: Boolean = false)
class HolidayData(private val regular: Map<Int, Map<String, List<HolidayEntry>>>, private val emergency: Map<String, List<HolidayEntry>>) {
    fun entriesFor(y: Int, m: Int, d: Int) = regular[y]?.get("$m-$d").orEmpty() + emergency["$y-$m-$d"].orEmpty()
    fun emergencyFor(y: Int, m: Int, d: Int) = emergency["$y-$m-$d"].orEmpty()
    companion object {
        fun load(ctx: Context): HolidayData {
            val cached = ctx.getSharedPreferences("smartcal_native", Context.MODE_PRIVATE).getString("holidays_json", null)
            val text = cached ?: try { ctx.assets.open("www/holidays.json").bufferedReader(Charsets.UTF_8).use { it.readText() } } catch (_: Exception) { "{}" }
            return try { parse(JSONObject(text)) } catch (_: Exception) { HolidayData(emptyMap(), emptyMap()) }
        }
        fun parse(root: JSONObject): HolidayData {
            val regular = mutableMapOf<Int, Map<String, List<HolidayEntry>>>()
            root.keys().forEach { key ->
                val year = key.toIntOrNull() ?: return@forEach
                val yo = root.optJSONObject(key) ?: return@forEach
                val byDay = mutableMapOf<String, List<HolidayEntry>>()
                yo.keys().forEach { dk ->
                    val arr = yo.optJSONArray(dk) ?: return@forEach
                    val list = (0 until arr.length()).mapNotNull { i ->
                        val p = arr.optJSONArray(i) ?: return@mapNotNull null
                        p.optString(0).takeIf { it.isNotBlank() }?.let { HolidayEntry(it, p.optInt(1, 0) == 1) }
                    }
                    if (list.isNotEmpty()) byDay[dk] = list
                }
                regular[year] = byDay
            }
            val emg = mutableMapOf<String, List<HolidayEntry>>()
            root.optJSONObject("emergency")?.let { eo ->
                eo.keys().forEach { k ->
                    val arr = eo.optJSONArray(k) ?: return@forEach
                    val list = (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        o.optString("title").takeIf { it.isNotBlank() }?.let { HolidayEntry(it, o.optBoolean("isHoliday", false), emergency = true) }
                    }
                    if (list.isNotEmpty()) emg[k] = list
                }
            }
            return HolidayData(regular, emg)
        }
    }
}

/** Approx prayer/sun times for Tehran (solar calc), like web prayer card. */
fun sunTimes(lang: String = "fa", lat: Double = 35.6892, lon: Double = 51.3890): List<Pair<String, String>> {
    val cal = Calendar.getInstance()
    val n = cal.get(Calendar.DAY_OF_YEAR).toDouble()
    val decl = -23.44 * cos(Math.toRadians(360.0 / 365 * (n + 10)))
    val latR = Math.toRadians(lat); val declR = Math.toRadians(decl)
    val cosH = (-sin(Math.toRadians(0.833)) - sin(latR) * sin(declR)) / (cos(latR) * cos(declR))
    val h = Math.toDegrees(acos(cosH.coerceIn(-1.0, 1.0))) / 15.0
    val tz = 3.5; val noon = 12 + tz - lon / 15.0
    fun fmt(t: Double): String { val hh = floor(t).toInt(); val mm = ((t - hh) * 60).roundToInt(); return locDigits(lang, "%d:%02d".format(hh, mm)) }
    val sunrise = noon - h; val sunset = noon + h
    val names = when (lang) {
        "ku" -> listOf("بانگی بەیانی", "هەڵاتنی خۆر", "بانگی نیوەڕۆ", "ئاوابوونی خۆر", "بانگی مەغریب", "نیوەشەوی شەرعی")
        "en" -> listOf("Fajr", "Sunrise", "Dhuhr", "Sunset", "Maghrib", "Midnight")
        else -> listOf("اذان صبح", "طلوع آفتاب", "اذان ظهر", "غروب آفتاب", "اذان مغرب", "نیمه‌شب شرعی")
    }
    return listOf(names[0] to fmt(sunrise - 1.35), names[1] to fmt(sunrise), names[2] to fmt(noon),
        names[3] to fmt(sunset), names[4] to fmt(sunset + 0.35), names[5] to fmt((sunset + 24 + (sunrise - 1.35)) / 2 - 12))
}

@Composable
fun CalView(st: AppState, pal: WebPalette, goTodayTick: Int, openSheet: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var holidays by remember { mutableStateOf(HolidayData.load(ctx)) }
    val today = remember { JalaliHelper.todayJalali() }
    var year by remember { mutableIntStateOf(today.year) }
    var month by remember { mutableIntStateOf(today.month) }
    var selected by remember { mutableIntStateOf(today.day) }
    var modeYear by remember { mutableStateOf(false) }
    var calType by remember { mutableIntStateOf(0) } // 0 jalali 1 kurdish 2 gregorian (cycle btn)
    var fullscreen by remember { mutableStateOf(false) }
    var refreshMsg by remember { mutableStateOf("") }
    LaunchedEffect(goTodayTick) { if (goTodayTick > 0) { year = today.year; month = today.month; selected = today.day } }
    val notes = remember { NotesStore.load(ctx) }
    val noteDays = notes.map { it.dateKey }.toSet()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
        if (!fullscreen) {
            item { WeatherCard(st, pal) }
            item {
                // .prayer-card
                WebCard(pal) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("🕌 ${tr(st.lang, "اوقات شرعی امروز", "کاتەکانی نوێژ", "Prayer times")}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        Text("📍 ${st.np.getString("city", "تهران")}", fontSize = 12.sp, color = pal.sec)
                    }
                    sunTimes(st.lang).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { (name, time) ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(pal.sub)
                                    .border(1.dp, pal.brd, RoundedCornerShape(12.dp)).padding(vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(name, fontSize = 11.5.sp, color = pal.sec)
                                    Text(time, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
                                }
                            }
                        }
                    }
                }
            }
            val emgToday = holidays.emergencyFor(today.year, today.month, today.day)
            if (emgToday.isNotEmpty()) item {
                // .top-emg-banner
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.holBg)
                    .border(1.dp, pal.hol.copy(alpha = .4f), RoundedCornerShape(16.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    emgToday.forEach { e ->
                        Text("⚠️ ${e.title}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.hol)
                        Text(tr(st.lang, "محدودیت ترافیکی", "سنووردارکردنی هاتوچۆ", "Traffic restriction"), fontSize = 11.5.sp, color = pal.sec)
                    }
                }
            }
        }
        // .card.cal-card
        item {
            WebCard(pal) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Seg(pal, listOf(tr(st.lang, "ماهانه", "مانگانە", "Monthly"), tr(st.lang, "سالانه", "ساڵانە", "Yearly")),
                        if (modeYear) 1 else 0) { modeYear = it == 1 }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        IBnt(pal, "📅⇄") { calType = (calType + 1) % 3 }
                        IBnt(pal, "↩ ${tr(st.lang, "برو به امروز", "بڕۆ بۆ ئەمڕۆ", "Go to today")}", primary = true) {
                            year = today.year; month = today.month; selected = today.day
                        }
                        IBnt(pal, "⛶ ${tr(st.lang, "تمام‌صفحه", "تەواو", "Full")}") { fullscreen = !fullscreen }
                    }
                }
                // .mhead
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IBnt(pal, "›") { if (modeYear) year-- else { val (y, m) = NativeCalendarLogic.shiftMonth(year, month, -1); year = y; month = m } }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val title = when (calType) {
                            1 -> "${kurdishMonth(st.lang, month)} ${locNum(st.lang, year + 1321)}"
                            2 -> { val g = JalaliHelper.jalaliToGregorian(year, month, 1); "${gregorianMonth(st.lang, g.month)} ${locNum(st.lang, g.year)}" }
                            else -> "${jalaliMonth(st.lang, month)} ${locNum(st.lang, year)}"
                        }
                        Text(if (modeYear) locNum(st.lang, year) else title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        val g1 = JalaliHelper.jalaliToGregorian(year, month, 1)
                        Text("${gregorianMonth(st.lang, g1.month)} ${locNum(st.lang, g1.year)} • ${kurdishMonth(st.lang, month)} ${locNum(st.lang, year + 1321)}",
                            fontSize = 12.sp, color = pal.sec)
                    }
                    IBnt(pal, "‹") { if (modeYear) year++ else { val (y, m) = NativeCalendarLogic.shiftMonth(year, month, 1); year = y; month = m } }
                }
                if (modeYear) {
                    (1..12).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { m ->
                                Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (m == month) pal.priBg else pal.sub)
                                    .clickable { month = m; modeYear = false }.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center) {
                                    Text(jalaliMonth(st.lang, m), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                        color = if (m == month) pal.pri else pal.txt)
                                }
                            }
                        }
                    }
                } else {
                    // .grid weekday letters ش ی د س چ پ ج
                    Row(Modifier.fillMaxWidth()) {
                        weekdayShort(st.lang).forEachIndexed { i, n ->
                            Text(n, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold, color = if (i == 6) pal.hol else pal.sec)
                        }
                    }
                    val cells = NativeCalendarLogic.monthCells(year, month)
                    val offset = NativeCalendarLogic.firstDayOffset(year, month)
                    val slots: List<NativeCalendarLogic.DayCell?> = List(offset) { null } + cells
                    slots.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { cell ->
                                Box(Modifier.weight(1f)) {
                                    if (cell != null) {
                                        val isToday = year == today.year && month == today.month && cell.jalaliDay == today.day
                                        val isSel = cell.jalaliDay == selected
                                        val entries = holidays.entriesFor(year, month, cell.jalaliDay)
                                        val isHol = entries.any { it.isHoliday } || cell.isFriday
                                        val isRem = entries.any { it.emergency }
                                        val bg = when { isSel -> pal.pri; isHol && entries.any { it.isHoliday } -> pal.holBg; isRem -> pal.rem.copy(alpha = .16f); else -> Color.Transparent }
                                        val fg = when { isSel -> pal.onPri; isHol -> pal.hol; isRem -> pal.rem; else -> pal.txt }
                                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(11.dp))
                                            .background(bg)
                                            .border(if (isToday && !isSel) 1.5.dp else 0.dp, if (isToday) pal.pri else Color.Transparent, RoundedCornerShape(11.dp))
                                            .clickable { selected = cell.jalaliDay }.padding(vertical = 3.dp)
                                            .semantics { contentDescription = "${cell.jalaliDay} ${jalaliMonth(st.lang, month)}" },
                                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                            Text(locNum(st.lang, cell.jalaliDay), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = fg)
                                            Text(locNum(st.lang, cell.gregorianDay), fontSize = 10.sp, color = fg.copy(alpha = .65f))
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                if (entries.any { it.isHoliday }) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSel) pal.onPri else pal.hol))
                                                if (entries.any { !it.isHoliday }) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSel) pal.onPri else pal.grn))
                                                if ("$year-$month-${cell.jalaliDay}" in noteDays) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSel) pal.onPri else pal.rem))
                                            }
                                        }
                                    } else Spacer(Modifier.height(48.dp))
                                }
                            }
                            repeat(7 - week.size) { Box(Modifier.weight(1f)) { Spacer(Modifier.height(48.dp)) } }
                        }
                    }
                    // .cal-legend
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf(pal.hol to tr(st.lang, "تعطیل", "پشوو", "Holiday"), pal.rem to tr(st.lang, "غیرحضوری", "ناچەستە", "Remote"),
                            pal.rem to tr(st.lang, "یادداشت", "تێبینی", "Note"), pal.grn to tr(st.lang, "مناسبت", "بۆنە", "Occasion")).forEach { (c, t) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(c))
                                Text(t, fontSize = 11.sp, color = pal.sec)
                            }
                        }
                    }
                }
            }
        }
        if (!fullscreen) {
            // day detail card
            item {
                val entries = holidays.entriesFor(year, month, selected)
                val g = JalaliHelper.jalaliToGregorian(year, month, selected)
                val ku = KurdishCalendar.fromJalali(year, month, selected)
                val wd = weekdaySat(st.lang)[(NativeCalendarLogic.firstDayOffset(year, month) + selected - 1) % 7]
                WebCard(pal) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("$wd ${locNum(st.lang, selected)} ${jalaliMonth(st.lang, month)} ${locNum(st.lang, year)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IBnt(pal, "📋 ${tr(st.lang, "شمسی", "هەتاوی", "Jalali")}") {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("date", "$selected ${jalaliMonth(st.lang, month)} $year"))
                            }
                            IBnt(pal, "📤 ${tr(st.lang, "اشتراک", "هاوبەش", "Share")}") {
                                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "$wd ${locNum(st.lang, selected)} ${jalaliMonth(st.lang, month)} ${locNum(st.lang, year)}" + entries.joinToString("") { "\n" + it.title }) }
                                ctx.startActivity(Intent.createChooser(send, tr(st.lang, "اشتراک‌گذاری", "هاوبەشکردن", "Share")))
                            }
                        }
                    }
                    Text("${locNum(st.lang, ku.third)} ${kurdishMonth(st.lang, ku.second)} ${locNum(st.lang, ku.first)} • ${locNum(st.lang, g.day)} ${gregorianMonth(st.lang, g.month)} ${locNum(st.lang, g.year)}",
                        fontSize = 12.5.sp, color = pal.sec)
                    if (entries.isEmpty()) Text(tr(st.lang, "مناسبتی ثبت نشده است.", "هیچ بۆنەیەک نییە.", "No occasion."), fontSize = 13.sp, color = pal.sec)
                    entries.forEach { e ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(if (e.isHoliday) pal.hol else pal.grn))
                            Text(e.title, fontSize = 13.sp, color = if (e.isHoliday) pal.hol else pal.txt)
                            if (e.emergency) Text(tr(st.lang, "محدودیت ترافیکی", "سنووردارکردن", "Traffic"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.rem)
                        }
                    }
                    notes.filter { it.dateKey == "$year-$month-$selected" }.forEach { Text("📝 ${it.title}", fontSize = 13.sp, color = pal.txt) }
                }
            }
            // countdown card
            item {
                WebCard(pal) {
                    Text("⏳ ${tr(st.lang, "روزشمار رویدادها و مناسبت‌های پیش‌رو", "ژماردنەوە", "Upcoming countdowns")}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    Text(tr(st.lang, "شمارش معکوس هوشمند تا تعطیلات، نوروز و هدف‌های شخصی شما", "بۆ پشوو و نەورۆز", "Countdown to holidays & Nowruz"), fontSize = 11.5.sp, color = pal.sec)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.sub).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🌸 ${tr(st.lang, "نوروز", "نەورۆز", "Nowruz")}", fontSize = 12.sp, color = pal.sec)
                            Text("${locNum(st.lang, daysUntilNowruz())} ${tr(st.lang, "روز", "ڕۆژ", "days")}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
                        }
                        val nextHol = (0..60).firstNotNullOfOrNull { add ->
                            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, add) }
                            val j = JalaliHelper.gregorianToJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
                            holidays.entriesFor(j.year, j.month, j.day).firstOrNull { it.isHoliday }?.let { add to it.title }
                        }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.sub).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🔴 ${tr(st.lang, "تعطیلی بعدی", "پشووی داهاتوو", "Next holiday")}", fontSize = 12.sp, color = pal.sec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (nextHol != null) "${locNum(st.lang, nextHol.first)} ${tr(st.lang, "روز", "ڕۆژ", "days")}" else "—",
                                fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = pal.hol)
                            if (nextHol != null) Text(nextHol.second, fontSize = 11.sp, color = pal.sec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            // month events card
            item {
                WebCard(pal) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(st.lang, "مناسبت‌ها و تعطیلات این ماه", "بۆنەکانی ئەم مانگە", "This month's occasions"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            IBnt(pal, "🌐 ${tr(st.lang, "تشخیص کشور", "وڵات", "Country")}") { refreshMsg = tr(st.lang, "کشور: ایران 🇮🇷", "ئێران", "Iran") }
                            IBnt(pal, "🔄 ${tr(st.lang, "بروزرسانی مناسبت‌ها", "نوێکردنەوە", "Update")}") {
                                scope.launch {
                                    val txt = withContext(Dispatchers.IO) { fetchHolidaysOnline() }
                                    if (txt != null) { st.np.edit().putString("holidays_json", txt).apply(); holidays = HolidayData.load(ctx); refreshMsg = tr(st.lang, "به‌روز شد ✅", "نوێ کرایەوە ✅", "Updated ✅") }
                                    else refreshMsg = tr(st.lang, "ناموفق بود", "سەرکەوتوو نەبوو", "Failed")
                                }
                            }
                        }
                    }
                    if (refreshMsg.isNotEmpty()) Text(refreshMsg, fontSize = 11.5.sp, color = pal.sec)
                    val monthEntries = (1..JalaliHelper.jalaliMonthLength(year, month)).flatMap { d ->
                        holidays.entriesFor(year, month, d).map { d to it }
                    }
                    if (monthEntries.isEmpty()) Text(tr(st.lang, "مناسبتی نیست.", "نییە.", "None."), fontSize = 13.sp, color = pal.sec)
                    monthEntries.forEach { (d, e) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.sub)
                            .clickable { selected = d }.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${locNum(st.lang, d)} ${jalaliMonth(st.lang, month)}", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                color = if (e.isHoliday) pal.hol else pal.pri)
                            Text(e.title, fontSize = 12.5.sp, color = pal.txt, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeatherCard(st: AppState, pal: WebPalette) {
    val ctx = LocalContext.current
    var city by remember { mutableStateOf(st.np.getString("city", "تهران") ?: "تهران") }
    var lat by remember { mutableDoubleStateOf(st.np.getFloat("lat", 35.6892f).toDouble()) }
    var lon by remember { mutableDoubleStateOf(st.np.getFloat("lon", 51.3890f).toDouble()) }
    var info by remember { mutableStateOf<WeatherInfo?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<CityResult>>(emptyList()) }
    val scope = rememberCoroutineScope()
    fun load() { scope.launch { info = withContext(Dispatchers.IO) { fetchWeather(lat, lon) } } }
    LaunchedEffect(Unit) { load() }
    // .w-card gradient card -> sub
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(pal.rad.dp))
        .background(Brush.linearGradient(listOf(pal.card, pal.sub)))
        .border(1.dp, pal.brd, RoundedCornerShape(pal.rad.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(when { info == null -> "⛅"; info!!.code == 0 -> "☀️"; info!!.code in 1..3 -> "⛅"; info!!.code in 51..67 -> "🌧️"; info!!.code in 71..77 -> "❄️"; info!!.code >= 95 -> "⛈️"; else -> "🌤️" }, fontSize = 30.sp)
                Column {
                    Text(city, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    Text(info?.let { weatherLabel(it.code, st.lang) } ?: tr(st.lang, "در حال دریافت وضعیت هوا...", "چاوەڕوان بە...", "Loading weather..."),
                        fontSize = 12.sp, color = pal.sec)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(info?.let { "${locNum(st.lang, it.temp.roundToInt())}°" } ?: "--°", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
                Text(info?.daily?.firstOrNull()?.let { "${locNum(st.lang, it.min.roundToInt())}° / ${locNum(st.lang, it.max.roundToInt())}°" } ?: "--° / --°",
                    fontSize = 12.sp, color = pal.sec)
            }
        }
        // AQI bar
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.card)
            .border(1.dp, pal.brd, RoundedCornerShape(12.dp)).clickable { expanded = !expanded }.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("🌿 ${tr(st.lang, "شاخص کیفیت هوا (AQI)", "کوالێتی هەوا", "Air quality (AQI)")}: ${info?.aqi?.let { locNum(st.lang, it) } ?: "--"}",
                fontSize = 12.sp, color = pal.txt)
            Text(info?.aqi?.let { aqiLabel(it, st.lang) } ?: tr(st.lang, "در حال بررسی...", "پشکنین...", "Checking..."),
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.pri)
        }
        if (expanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WebField(pal, query, { query = it }, tr(st.lang, "جستجوی شهر", "گەڕانی شار", "Search city"), Modifier.weight(1f))
                IBnt(pal, "📍 ${tr(st.lang, "شهر", "شار", "City")}") {
                    scope.launch { results = withContext(Dispatchers.IO) { searchCity(query) } }
                }
            }
            results.forEach { r ->
                IBnt(pal, "${r.name} — ${r.country}", Modifier.fillMaxWidth()) {
                    city = r.name; lat = r.lat; lon = r.lon; results = emptyList()
                    st.np.edit().putString("city", r.name).putFloat("lat", r.lat.toFloat()).putFloat("lon", r.lon.toFloat()).apply(); load()
                }
            }
            info?.let { w ->
                Text("💨 ${locNum(st.lang, w.wind.roundToInt())} km/h • 🌡️ ${tr(st.lang, "دمای حسی", "هەست", "Feels")} ${locNum(st.lang, w.feels.roundToInt())}° • 💧 ${tr(st.lang, "رطوبت", "شێ", "Humidity")} ${locNum(st.lang, w.humidity)}٪",
                    fontSize = 12.sp, color = pal.sec)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    w.daily.take(5).forEach { d ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(pal.card).padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(locDigits(st.lang, d.date.substring(5)), fontSize = 11.sp, color = pal.sec)
                            Text("${locNum(st.lang, d.min.roundToInt())}°/${locNum(st.lang, d.max.roundToInt())}°", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                            Text("🌧${locNum(st.lang, d.rainProb)}٪", fontSize = 11.sp, color = pal.sec)
                        }
                    }
                }
            }
        }
        IBnt(pal, if (expanded) tr(st.lang, "بستن جزئیات", "داخستن", "Close details") else tr(st.lang, "جزئیات بیشتر و پیش‌بینی", "وردەکاری زیاتر", "More details & forecast"),
            Modifier.fillMaxWidth()) { expanded = !expanded }
    }
}

// ---- Market view (دارایی‌ها) ----
@Composable
fun MarketView(st: AppState, pal: WebPalette) {
    var items by remember { mutableStateOf<List<MarketItem>>(emptyList()) }
    var mktSource by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var cat by remember { mutableIntStateOf(0) }
    var convAmt by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun load() { loading = true; scope.launch { val r = withContext(Dispatchers.IO) { fetchMarketFull() }; items = r.items; mktSource = tr(st.lang, r.sourceFa, r.sourceKu, r.sourceEn); loading = false } }
    LaunchedEffect(Unit) { load() }
    val metals = items.filter { it.cat == "gold" }
    val fx = items.filter { it.cat == "fx" }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            WebCard(pal) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("💰 ${tr(st.lang, "نرخ لحظه‌ای طلا، سکه و ارز", "نرخی زێڕ و دراو", "Gold, coin & currency rates")}",
                            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        Text(if (loading) tr(st.lang, "در حال اتصال به پایگاه داده نرخ لحظه‌ای...", "پەیوەندی...", "Connecting...")
                            else tr(st.lang, "نرخ‌ها به تومان", "نرخەکان بە تومان", "Prices in Toman") + if (mktSource.isNotEmpty()) " • $mktSource" else "", fontSize = 12.sp, color = pal.sec)
                    }
                    IBnt(pal, "🔄 ${tr(st.lang, "بروزرسانی", "نوێکردنەوە", "Refresh")}") { load() }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(tr(st.lang, "همه", "هەموو", "All"), tr(st.lang, "طلا و فلزات", "زێڕ", "Metals"), tr(st.lang, "ارزها", "دراوەکان", "Currencies"))
                        .forEachIndexed { i, t -> FChip(pal, t, cat == i) { cat = i } }
                }
                if (loading) CircularProgressIndicator(color = pal.pri)
                if (!loading && items.isEmpty()) Text(tr(st.lang, "دریافت قیمت‌ها ناموفق بود", "سەرکەوتوو نەبوو", "Market fetch failed"), fontSize = 13.sp, color = pal.hol)
                if (cat != 2 && metals.isNotEmpty()) {
                    Text("🪙 ${tr(st.lang, "بازار طلا، نقره و سکه", "بازاڕی زێڕ", "Gold, silver & coin")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                    metals.forEach { MarketRow(st, pal, it) }
                }
                if (cat != 1 && fx.isNotEmpty()) {
                    Text("💵 ${tr(st.lang, "نرخ ارزهای خارجی (تومان)", "نرخی دراو", "Foreign currency (Toman)")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                    fx.forEach { MarketRow(st, pal, it) }
                }
                // pro suite converter
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.sub)
                    .border(1.dp, pal.brd, RoundedCornerShape(16.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("💼 ${tr(st.lang, "ابزارهای حرفه‌ای دارایی — مبدل نرخ", "ئامرازەکان", "Pro tools — converter")}",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    WebField(pal, convAmt, { convAmt = it.filter { c -> c.isDigit() || c == '.' } },
                        tr(st.lang, "مبلغ (تومان)", "بڕ", "Amount (Toman)"), Modifier.fillMaxWidth())
                    val usdt = items.firstOrNull { it.cat == "fx" }?.price?.takeIf { it > 0 }
                    val amt = convAmt.toDoubleOrNull()
                    Text(if (amt != null && usdt != null && usdt > 0) "≈ ${locNum(st.lang, (amt / usdt * 100).roundToInt() / 100.0)} USDT" else "--",
                        fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
fun MarketRow(st: AppState, pal: WebPalette, m: MarketItem) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.sub).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(tr(st.lang, m.label, m.labelKu, m.labelEn), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
        Column(horizontalAlignment = Alignment.End) {
            Text(locDigits(st.lang, if (st.lang == "en") m.value.replace("تومان", "Toman") else m.value), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
            if (m.change.isNotBlank()) Text(locDigits(st.lang, m.change), fontSize = 11.5.sp,
                color = if (m.change.contains("-")) pal.hol else pal.grn)
        }
    }
}

// ---- Fal view (طالع و فال) — port of web horoscope.js + fal-bank.js ----
@Composable
fun FalView(st: AppState, pal: WebPalette) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { JalaliHelper.todayJalali() }
    var bDayTxt by remember { mutableStateOf(st.np.getInt("b_day", today.day).toString()) }
    var bMonTxt by remember { mutableStateOf(st.np.getInt("b_mon", today.month).toString()) }
    var bYearTxt by remember { mutableStateOf(st.np.getInt("b_year", 1370).toString()) }
    var saved by remember { mutableStateOf(st.np.contains("b_year")) }
    var nonce by remember { mutableIntStateOf(0) } // web "new reading" unseen pick
    var remoteTick by remember { mutableIntStateOf(0) }
    val bDay = bDayTxt.toIntOrNull()?.coerceIn(1, 31) ?: today.day
    val bMon = bMonTxt.toIntOrNull()?.coerceIn(1, 12) ?: today.month
    val bYear = bYearTxt.toIntOrNull() ?: 1370
    // web syncRemoteDailyFal: refresh daily_fal.json from repo in background
    LaunchedEffect(Unit) {
        val txt = withContext(Dispatchers.IO) { fetchDailyFalOnline() }
        if (txt != null) { st.np.edit().putString("daily_fal_json", txt).apply(); remoteTick++ }
    }
    val fal = remember(bMon, saved, st.lang, nonce, remoteTick) {
        try {
            val cached = st.np.getString("daily_fal_json", null)
            val text = cached ?: ctx.assets.open("www/daily_fal.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val langs = JSONObject(text).optJSONObject("langs")
            val arr = langs?.optJSONObject(st.lang)?.optJSONArray("${bMon - 1}")
                ?: langs?.optJSONObject("fa")?.optJSONArray("${bMon - 1}")
            if (arr != null && arr.length() > 0) {
                val base = dailyFalIndex("${today.year}-${today.month}-${today.day}-${bMon}", arr.length())
                arr.optJSONObject((base + nonce) % arr.length())
            } else null
        } catch (_: Exception) { null }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            WebCard(pal) {
                Text("🔮 ${tr(st.lang, "طالع‌بینی و فال روزانه", "فالی ڕۆژانە", "Daily horoscope & fal")}",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                Text(tr(st.lang, "بر اساس تاریخ تولد و انرژی امروز", "بەپێی لەدایکبوون و وزەی ئەمڕۆ", "Based on birthdate & today's energy"),
                    fontSize = 12.sp, color = pal.sec)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(pal.sub).padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🎂 ${tr(st.lang, "تاریخ تولد شما (شمسی):", "ڕۆژی لەدایکبوون (هەتاوی):", "Your birthdate (Jalali):")}",
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.pri)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WebField(pal, bDayTxt, { bDayTxt = it.filter { c -> c.isDigit() }.take(2) },
                            tr(st.lang, "روز", "ڕۆژ", "Day"), Modifier.weight(1f))
                        WebField(pal, bMonTxt, { bMonTxt = it.filter { c -> c.isDigit() }.take(2) },
                            tr(st.lang, "ماه", "مانگ", "Month"), Modifier.weight(1f))
                        WebField(pal, bYearTxt, { bYearTxt = it.filter { c -> c.isDigit() }.take(4) },
                            tr(st.lang, "سال", "ساڵ", "Year"), Modifier.weight(1f))
                    }
                    IBnt(pal, "✨ ${tr(st.lang, "ثبت تاریخ تولد و مشاهده طالع روزانه", "تۆمار بکە و فال ببینە", "Save & view horoscope")}",
                        Modifier.fillMaxWidth(), primary = true) {
                        st.np.edit().putInt("b_day", bDay).putInt("b_mon", bMon).putInt("b_year", bYear).apply(); saved = true
                    }
                }
                if (!saved) Text("🎂 ${tr(st.lang, "برای نمایش روزشمار تولد، سن دقیق و طالع شخصی، تاریخ تولد خود را بالا انتخاب و ثبت کنید.", "بۆ پیشاندانی ڕۆژژمێری لەدایکبوون، ڕێکەوتی لەدایکبوونت لە سەرەوە تۆمار بکە.", "Select and save your birth date above to unlock your personalized horoscope.")}",
                    fontSize = 11.5.sp, color = pal.sec)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.priBg).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(zodiacName(st.lang, bMon), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
                        Text(jalaliMonth(st.lang, bMon), fontSize = 12.sp, color = pal.sec)
                    }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.sub).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🎂 ${locNum(st.lang, bDay)} ${jalaliMonth(st.lang, bMon)} ${locNum(st.lang, bYear)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        val age = today.year - bYear - if (today.month < bMon || (today.month == bMon && today.day < bDay)) 1 else 0
                        Text("${locNum(st.lang, age)} ${tr(st.lang, "سال", "ساڵ", "years")}", fontSize = 12.sp, color = pal.sec)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("🌟 ${tr(st.lang, "طالع روزانه شما", "طالع و بەختی ئەمڕۆت", "Your Daily Horoscope")}",
                        fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = pal.pri)
                    IBnt(pal, "🔄 ${tr(st.lang, "فال جدید", "فالی نوێ", "New reading")}") { nonce++ }
                }
                if (fal == null) Text(tr(st.lang, "فالی پیدا نشد.", "نەدۆزرایەوە.", "No fal."), fontSize = 13.sp, color = pal.sec)
                else {
                    listOf(
                        Triple("general", "🌟", tr(st.lang, "طالع عمومی امروز", "بەختی گشتی ئەمڕۆ", "General")),
                        Triple("work", "💼", tr(st.lang, "کار و امور مالی", "کار و دارایی", "Work & money")),
                        Triple("emotion", "❤️", tr(st.lang, "عشق و روابط عاطفی", "خۆشەویستی و پەیوەندی", "Love & relationships"))
                    ).forEach { (k, ico, label) ->
                        if (fal.optString(k).isNotBlank())
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.sub).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("$ico $label", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
                                Text(fal.optString(k), fontSize = 13.sp, color = pal.txt, lineHeight = 22.sp)
                            }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.priBg).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr(st.lang, "عدد شانس", "ژمارەی بەخت", "Lucky number"), fontSize = 12.sp, color = pal.sec)
                            Text(locDigits(st.lang, fal.optString("lucky_num")), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
                        }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.sub).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr(st.lang, "رنگ شانس", "ڕەنگی بەخت", "Lucky color"), fontSize = 12.sp, color = pal.sec)
                            Text(fal.optString("lucky_color"), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
                        }
                    }
                }
            }
        }
    }
}

// ---- Notes view (یادداشت‌ها) — web notes studio: add/edit/delete/done/reminder ----
@Composable
fun NotesView(st: AppState, pal: WebPalette) {
    val ctx = LocalContext.current
    var notes by remember { mutableStateOf(NotesStore.load(ctx)) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var remindHours by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var msg by remember { mutableStateOf("") }
    val today = remember { JalaliHelper.todayJalali() }
    var nDayTxt by remember { mutableStateOf(today.day.toString()) }
    var nMonTxt by remember { mutableStateOf(today.month.toString()) }
    var nYearTxt by remember { mutableStateOf(today.year.toString()) }
    var pomodoroLeft by remember { mutableIntStateOf(25 * 60) }
    var pomodoroRunning by remember { mutableStateOf(false) }
    LaunchedEffect(pomodoroRunning) {
        while (pomodoroRunning && pomodoroLeft > 0) { delay(1000); pomodoroLeft-- }
        if (pomodoroLeft == 0) pomodoroRunning = false
    }
    var habit by remember { mutableStateOf(st.np.getString("habit", "") ?: "") }
    var habitDone by remember { mutableStateOf(st.np.getStringSet("habit_days", emptySet()) ?: emptySet()) }
    val todayKey = "${today.year}-${today.month}-${today.day}"
    fun persist() { NotesStore.save(ctx, notes) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            WebCard(pal) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("📒 ${tr(st.lang, "استودیو هوشمند یادداشت و وظایف", "ستۆدیۆی زیرەکی تێبینی و ئەرکەکان", "Smart Notes & Tasks Studio")}",
                            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        Text(tr(st.lang, "مدیریت پیشرفته یادداشت‌ها، چک‌لیست‌ها و یادآورها", "بەڕێوەبردنی تێبینی و بیرخستنەوەکان", "Notes, checklists & reminders"),
                            fontSize = 12.sp, color = pal.sec)
                    }
                    IBnt(pal, "➕ ${tr(st.lang, "یادداشت جدید", "تێبینی نوێ", "New Note")}", primary = true) {
                        editingId = null; title = ""; body = ""; remindHours = ""; msg = ""
                        nDayTxt = today.day.toString(); nMonTxt = today.month.toString(); nYearTxt = today.year.toString()
                    }
                }
                WebField(pal, search, { search = it }, "🔍 ${tr(st.lang, "جستجو در یادداشت‌ها...", "گەڕان لە تێبینییەکان...", "Search notes...")}", Modifier.fillMaxWidth())
                Text("🗂️ ${tr(st.lang, "لیست یادداشت‌ها و چک‌لیست‌ها", "لیستی تێبینییەکان و چێکلیست", "Notes & Checklists")} (${locNum(st.lang, notes.size)})",
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                notes.reversed().filter { search.isBlank() || it.title.contains(search) || it.body.contains(search) }.forEach { n ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.sub).padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = n.done, onCheckedChange = { v ->
                            notes = notes.map { if (it.id == n.id) it.copy(done = v) else it }; persist()
                        }, colors = CheckboxDefaults.colors(checkedColor = pal.pri))
                        Column(Modifier.weight(1f)) {
                            Text(n.title, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                color = if (n.done) pal.sec else pal.txt)
                            if (n.body.isNotBlank()) Text(n.body, fontSize = 12.sp, color = pal.sec)
                            Text(locDigits(st.lang, n.dateKey) + if (n.reminderAt > 0) " ⏰" else "", fontSize = 11.sp, color = pal.sec)
                        }
                        IBnt(pal, "✏️") {
                            editingId = n.id; title = n.title; body = n.body
                            val parts = n.dateKey.split("-")
                            if (parts.size == 3) { nYearTxt = parts[0]; nMonTxt = parts[1]; nDayTxt = parts[2] }
                            msg = tr(st.lang, "در حال ویرایش…", "دەستکاری دەکەیت…", "Editing…")
                        }
                        IBnt(pal, "🗑") { notes = notes - n; persist(); cancelReminder(ctx, n.id)
                            if (editingId == n.id) editingId = null }
                    }
                }
                if (notes.isEmpty()) Text(tr(st.lang, "هنوز یادداشتی ثبت نشده است.", "هێشتا تێبینییەک نییە.", "No notes yet."),
                    fontSize = 13.sp, color = pal.sec)
                // add / edit form
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.sub)
                    .border(1.dp, pal.brd, RoundedCornerShape(16.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (editingId == null) "➕ ${tr(st.lang, "یادداشت جدید", "تێبینی نوێ", "New Note")}"
                        else "✏️ ${tr(st.lang, "ویرایش یادداشت", "دەستکاری تێبینی", "Edit note")}",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    WebField(pal, title, { title = it }, tr(st.lang, "عنوان (تولد، قرار…)", "ناونیشان", "Title"), Modifier.fillMaxWidth())
                    OutlinedTextField(body, { body = it }, label = { Text(tr(st.lang, "متن یادداشت", "دەقی تێبینی", "Note text"), fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = pal.pri, unfocusedBorderColor = pal.brd,
                            focusedTextColor = pal.txt, unfocusedTextColor = pal.txt, focusedLabelColor = pal.pri,
                            unfocusedLabelColor = pal.sec, focusedContainerColor = pal.card, unfocusedContainerColor = pal.card))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WebField(pal, nDayTxt, { nDayTxt = it.filter { c -> c.isDigit() }.take(2) }, tr(st.lang, "روز", "ڕۆژ", "Day"), Modifier.weight(1f))
                        WebField(pal, nMonTxt, { nMonTxt = it.filter { c -> c.isDigit() }.take(2) }, tr(st.lang, "ماه", "مانگ", "Month"), Modifier.weight(1f))
                        WebField(pal, nYearTxt, { nYearTxt = it.filter { c -> c.isDigit() }.take(4) }, tr(st.lang, "سال", "ساڵ", "Year"), Modifier.weight(1f))
                    }
                    WebField(pal, remindHours, { remindHours = it.filter { c -> c.isDigit() } },
                        tr(st.lang, "یادآوری چند ساعت دیگر؟ (اختیاری)", "بیرخستنەوە دوای چەند کاتژمێر؟", "Remind in hours (optional)"), Modifier.fillMaxWidth())
                    if (msg.isNotEmpty()) Text(msg, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.pri)
                    IBnt(pal, "💾 ${if (editingId == null) tr(st.lang, "ثبت یادداشت", "تۆمارکردن", "Save note") else tr(st.lang, "ذخیره ویرایش", "هەڵگرتن", "Save changes")}",
                        Modifier.fillMaxWidth(), primary = true) {
                        if (title.isBlank() && body.isBlank()) {
                            msg = tr(st.lang, "عنوان یا متن یادداشت را بنویس", "ناونیشان یان دەق بنووسە", "Write a title or text first")
                        } else {
                            val d = nDayTxt.toIntOrNull()?.coerceIn(1, 31) ?: today.day
                            val m = nMonTxt.toIntOrNull()?.coerceIn(1, 12) ?: today.month
                            val y = nYearTxt.toIntOrNull() ?: today.year
                            val hrs = remindHours.toLongOrNull()
                            val reminderAt = if (hrs != null && hrs > 0) System.currentTimeMillis() + hrs * 3600_000 else 0L
                            val noteTitle = title.trim().ifBlank { body.trim().take(40) }
                            val eid = editingId
                            if (eid == null) {
                                val note = NoteItem(System.currentTimeMillis(), noteTitle, body.trim(), "$y-$m-$d", reminderAt)
                                notes = notes + note; persist(); scheduleReminder(ctx, note)
                            } else {
                                cancelReminder(ctx, eid)
                                notes = notes.map { if (it.id == eid) it.copy(title = noteTitle, body = body.trim(),
                                    dateKey = "$y-$m-$d", reminderAt = reminderAt) else it }
                                persist(); notes.firstOrNull { it.id == eid }?.let { scheduleReminder(ctx, it) }
                            }
                            editingId = null; title = ""; body = ""; remindHours = ""
                            msg = tr(st.lang, "ثبت شد ✅", "تۆمار کرا ✅", "Saved ✅")
                        }
                    }
                }
                // focus & habit studio (inside notes view like web)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.sub)
                    .border(1.dp, pal.brd, RoundedCornerShape(16.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("⏱️ ${tr(st.lang, "استودیو تمرکز پومودورو و عادت‌های روزانه", "تەرکیز و خووەکان", "Focus & habits studio")}",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    Text(locDigits(st.lang, "%02d:%02d".format(pomodoroLeft / 60, pomodoroLeft % 60)),
                        fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FChip(pal, "🎯 ${locNum(st.lang, 25)}", pomodoroLeft == 25 * 60) { pomodoroLeft = 25 * 60 }
                        FChip(pal, "☕ ${locNum(st.lang, 5)}", pomodoroLeft == 5 * 60) { pomodoroLeft = 5 * 60 }
                        FChip(pal, "🌿 ${locNum(st.lang, 15)}", pomodoroLeft == 15 * 60) { pomodoroLeft = 15 * 60 }
                        IBnt(pal, if (pomodoroRunning) "⏸ ${tr(st.lang, "توقف", "بوەستە", "Pause")}" else "▶ ${tr(st.lang, "شروع تمرکز", "دەستپێبکە", "Start")}",
                            Modifier.weight(1f), primary = true) { pomodoroRunning = !pomodoroRunning }
                    }
                    WebField(pal, habit, { habit = it; st.np.edit().putString("habit", it).apply() },
                        tr(st.lang, "عادت روزانه من", "خووەکەم", "My daily habit"), Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = todayKey in habitDone, onCheckedChange = { done ->
                            habitDone = if (done) habitDone + todayKey else habitDone - todayKey
                            st.np.edit().putStringSet("habit_days", habitDone).apply()
                        }, colors = CheckboxDefaults.colors(checkedColor = pal.pri))
                        Text("🔥 ${tr(st.lang, "امروز انجام شد", "ئەمڕۆ کرا", "Done today")} • ${locNum(st.lang, habitDone.size)} ${tr(st.lang, "روز", "ڕۆژ", "days")}",
                            fontSize = 13.sp, color = pal.txt)
                    }
                }
            }
        }
    }
}
