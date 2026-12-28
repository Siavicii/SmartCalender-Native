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
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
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
// All 7 web FONT_STACKS families (woff2 converted to TTF, same files as web)
val IbmPlex = FontFamily(Font(R.font.ibmplex_regular, FontWeight.Normal), Font(R.font.ibmplex_bold, FontWeight.Bold))
val Sahel = FontFamily(Font(R.font.sahel_regular, FontWeight.Normal), Font(R.font.sahel_bold, FontWeight.Bold))
val NotoSansAr = FontFamily(Font(R.font.notosans_regular, FontWeight.Normal), Font(R.font.notosans_bold, FontWeight.Bold))
val NotoNaskh = FontFamily(Font(R.font.notonaskh_regular, FontWeight.Normal), Font(R.font.notonaskh_bold, FontWeight.Bold))
val Cairo = FontFamily(Font(R.font.cairo_regular, FontWeight.Normal), Font(R.font.cairo_bold, FontWeight.Bold))
fun webFont(name: String) = when (name) {
    "iransans" -> Shabnam; "estedad" -> IbmPlex; "sahel" -> Sahel
    "notosans" -> NotoSansAr; "notonaskh" -> NotoNaskh; "dastkhat" -> Cairo; else -> Vazirmatn
}

/** Web CSS variables: --bg --card --sub --pri --txt --sec --hol --holbg --rem --grn --rad */
data class WebPalette(
    val bg: Color, val card: Color, val sub: Color, val pri: Color, val priBg: Color,
    val onPri: Color, val txt: Color, val sec: Color, val hol: Color, val holBg: Color,
    val rem: Color, val grn: Color, val brd: Color, val rad: Int, val dark: Boolean,
    val bgBrush: Brush? = null, val ui: String = "classic", val remBg: Color = Color(0x29F59E0B), val elev: Int = 4
)

fun webPalette(dark: Boolean, ui: String): WebPalette {
    // Exact CSS variables from web css/app.css: :root/[data-theme=dark] then
    // each [data-ui=...] (+ dark variant) verbatim, incl. gradients & radii.
    var p = if (!dark) WebPalette(Color(0xFFF4F6FA), Color.White, Color(0xFFEBF0F7), Color(0xFF1B6EF3),
        Color(0x241B6EF3), Color.White, Color(0xFF111827), Color(0xFF5B6475), Color(0xFFDC2626),
        Color(0xFFFEE2E2), Color(0xFFD97706), Color(0xFF059669), Color(0x14000000), 22, false, ui = ui)
    else WebPalette(Color(0xFF0C0F14), Color(0xFF151A23), Color(0xFF1E2532), Color(0xFF6EA8FF),
        Color(0x296EA8FF), Color(0xFF061836), Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFFF87171),
        Color(0x26F87171), Color(0xFFFBBF24), Color(0xFF34D399), Color(0x14FFFFFF), 22, true, ui = ui,
        remBg = Color(0x29FBBF24))
    fun grad(vararg c: Long) = Brush.linearGradient(c.map { Color(it) })
    p = when (ui) {
        "glass" -> if (!dark) p.copy(card = Color(0xADFFFFFF), sub = Color(0x8CFFFFFF), brd = Color(0xBFFFFFFF), rad = 26,
            bgBrush = grad(0xFFE0E7FF, 0xFFF3E8FF, 0xFFE0F2FE), elev = 8)
            else p.copy(card = Color(0x9E181F30), sub = Color(0x8C242E46), brd = Color(0x21FFFFFF), rad = 26,
            bgBrush = grad(0xFF1E1B4B, 0xFF090D16, 0xFF042F2E), elev = 8)
        "ios26" -> if (!dark) p.copy(card = Color(0x8FFFFFFF), sub = Color(0x6BFFFFFF), brd = Color(0xC7FFFFFF), rad = 26,
            bgBrush = grad(0xFFE0ECFF, 0xFFF1E9FF, 0xFFFCE8F3, 0xFFE6F4FE), elev = 10)
            else p.copy(card = Color(0x851C2234), sub = Color(0x702C354E), brd = Color(0x2EFFFFFF), rad = 26,
            bgBrush = grad(0xFF1C1B3A, 0xFF0A0E1A, 0xFF071926), elev = 12)
        "android17" -> if (!dark) p.copy(bg = Color(0xFFF6F7FB), card = Color.White, sub = Color(0xFFECEFF7),
            brd = Color(0x171B6EF3), rad = 28, elev = 2)
            else p.copy(bg = Color(0xFF0F1218), card = Color(0xFF171C24), sub = Color(0xFF222936),
            brd = Color(0x1F94A3B8), rad = 28, elev = 2)
        "minimal" -> if (!dark) p.copy(bg = Color(0xFFFAFAFA), sub = Color(0xFFF3F4F6), brd = Color(0x24000000), rad = 10, elev = 0)
            else p.copy(bg = Color(0xFF09090B), card = Color(0xFF111113), sub = Color(0xFF18181B), brd = Color(0x24FFFFFF), rad = 10, elev = 0)
        "bento" -> if (!dark) p.copy(bg = Color(0xFFECEFF4), sub = Color(0xFFE5E9F0), rad = 30, elev = 6)
            else p.copy(bg = Color(0xFF0B0E14), card = Color(0xFF161B24), sub = Color(0xFF202734), rad = 30, elev = 6)
        "neumorph" -> if (!dark) p.copy(bg = Color(0xFFE6E9EF), card = Color(0xFFE6E9EF), sub = Color(0xFFDCE0E8),
            brd = Color(0xA6FFFFFF), rad = 24, elev = 6)
            else p.copy(bg = Color(0xFF161920), card = Color(0xFF161920), sub = Color(0xFF1E222B),
            brd = Color(0x0DFFFFFF), rad = 24, elev = 6)
        "cyber" -> p.copy(card = Color(0xDB130E26), sub = Color(0xBF221844), brd = Color(0x6B8B5CF6), rad = 16,
            txt = Color(0xFFF8FAFC), sec = Color(0xFFA5B4FC), dark = true,
            bgBrush = grad(0xFF090514, 0xFF13092D, 0xFF071A26), elev = 10)
        "persian" -> if (!dark) p.copy(card = Color(0xFFFCF9F2), sub = Color(0xFFF1E9DA), brd = Color(0x47B4823C), rad = 20,
            bgBrush = grad(0xFFF5EFE6, 0xFFE8DFD1))
            else p.copy(card = Color(0xFF1C1712), sub = Color(0xFF292119), brd = Color(0x3DD9A05B), rad = 20,
            bgBrush = grad(0xFF14110E, 0xFF1F1913))
        "nordic" -> if (!dark) p.copy(bg = Color(0xFFE8EEF2), card = Color(0xFFF8FAFC), sub = Color(0xFFE2E8F0),
            brd = Color(0x1A0F172A), rad = 18)
            else p.copy(bg = Color(0xFF0F172A), card = Color(0xFF1E293B), sub = Color(0xFF334155), brd = Color(0x2694A3B8), rad = 18)
        "amoled" -> p.copy(bg = Color.Black, card = Color(0xFF0A0A0C), sub = Color(0xFF121216),
            brd = Color(0x1FFFFFFF), rad = 20, txt = Color.White, sec = Color(0xFF9CA3AF), dark = true, elev = 0)
        "matcha" -> if (!dark) p.copy(card = Color(0xFFFBFDF9), sub = Color(0xFFEBF2E6), brd = Color(0x293F6212), rad = 22,
            txt = Color(0xFF1A2E1A), sec = Color(0xFF4B634B), bgBrush = grad(0xFFF2F5EE, 0xFFE4ECE0))
            else p.copy(card = Color(0xFF162219), sub = Color(0xFF1E2E22), brd = Color(0x2986EFAC), rad = 22,
            txt = Color(0xFFECFDF5), sec = Color(0xFF86EFAC), bgBrush = grad(0xFF0E1510, 0xFF141F17))
        "sunset" -> if (!dark) p.copy(card = Color(0xD1FFFFFF), sub = Color(0xBFFFFFE1), brd = Color(0x2EEA580C), rad = 24,
            txt = Color(0xFF2D1610), sec = Color(0xFF7C4A3A), bgBrush = grad(0xFFFFF1EB, 0xFFFFE4D6, 0xFFF5E6FF))
            else p.copy(card = Color(0xDB24141E), sub = Color(0xC7341C2A), brd = Color(0x3DFB923C), rad = 24,
            txt = Color(0xFFFFF7ED), sec = Color(0xFFFDBA74), bgBrush = grad(0xFF1C1018, 0xFF28141E, 0xFF181026))
        "paper" -> if (!dark) p.copy(bg = Color(0xFFF5F3EE), card = Color(0xFFFCFBF8), sub = Color(0xFFEAE6DC),
            brd = Color(0xFF262626), rad = 6, txt = Color(0xFF111111), sec = Color(0xFF44403C), elev = 0)
            else p.copy(bg = Color(0xFF141413), card = Color(0xFF1C1C1A), sub = Color(0xFF262623),
            brd = Color(0xFFA8A29E), rad = 6, txt = Color(0xFFF5F5F4), sec = Color(0xFFA8A29E), elev = 0)
        "nowruz" -> if (!dark) p.copy(card = Color(0xDBFFFFFF), sub = Color(0xD1ECFDF5), brd = Color(0x4210B981), rad = 24,
            pri = Color(0xFF059669), priBg = Color(0x26059669), txt = Color(0xFF064E3B), sec = Color(0xFF047857),
            bgBrush = grad(0xFFECFDF5, 0xFFFDF2F8, 0xFFFEF9C3))
            else p.copy(card = Color(0xD60C221B), sub = Color(0xC7143228), brd = Color(0x4234D399), rad = 24,
            pri = Color(0xFF34D399), priBg = Color(0x2E34D399), txt = Color(0xFFECFDF5), sec = Color(0xFFA7F3D0),
            bgBrush = grad(0xFF062018, 0xFF1F1020, 0xFF1C1908))
        "christmas" -> if (!dark) p.copy(card = Color(0xE0FFFFFF), sub = Color(0xB8FEF2F2), brd = Color(0x3DDC2626), rad = 24,
            pri = Color(0xFFDC2626), priBg = Color(0x24DC2626), txt = Color(0xFF1E293B), sec = Color(0xFF15803D),
            bgBrush = grad(0xFFFEF2F2, 0xFFF0FDF4, 0xFFEFF6FF))
            else p.copy(card = Color(0xDB181216), sub = Color(0xCC24181C), brd = Color(0x47F87171), rad = 24,
            pri = Color(0xFFF87171), priBg = Color(0x2EF87171), txt = Color(0xFFF8FAFC), sec = Color(0xFF86EFAC),
            bgBrush = grad(0xFF1C0A0C, 0xFF081F15, 0xFF0B1324))
        "yalda" -> p.copy(card = Color(0xDB260C16), sub = Color(0xC23A1220), brd = Color(0x57F43F5E), rad = 22,
            pri = Color(0xFFFB7185), priBg = Color(0x2EFB7185), txt = Color(0xFFFFF1F2), sec = Color(0xFFFDA4AF),
            dark = true, bgBrush = grad(0xFF2A0812, 0xFF140914, 0xFF0A1F18), elev = 10)
        "birthday" -> if (!dark) p.copy(card = Color(0xDBFFFFFF), sub = Color(0xD1FAF5FF), brd = Color(0x42D946EF), rad = 26,
            pri = Color(0xFFD946EF), priBg = Color(0x26D946EF), txt = Color(0xFF3B0764), sec = Color(0xFF9333EA),
            bgBrush = grad(0xFFFDF4FF, 0xFFFFF7ED, 0xFFEFF6FF))
            else p.copy(card = Color(0xDB20102E), sub = Color(0xC7301642), brd = Color(0x4DE879F9), rad = 26,
            pri = Color(0xFFE879F9), priBg = Color(0x2EE879F9), txt = Color(0xFFFAF5FF), sec = Color(0xFFF0ABFC),
            bgBrush = grad(0xFF1F0B2E, 0xFF26121A, 0xFF111834))
        "glassdark" -> p.copy(card = Color(0x14FFFFFF), sub = Color(0x0DFFFFFF), brd = Color(0x40C6FF00), rad = 22,
            pri = Color(0xFFC6FF00), priBg = Color(0x26C6FF00), onPri = Color.Black,
            txt = Color(0xFFF8FAFC), sec = Color(0xFFA7F3D0), dark = true,
            bgBrush = grad(0xFF0A0F1E, 0xFF123524), elev = 12)
        "warmcream" -> if (!dark) p.copy(card = Color(0xFFFFFDF8), sub = Color(0xFFF7E8D4), brd = Color(0x38B45309), rad = 20,
            pri = Color(0xFFC2410C), priBg = Color(0x1FC2410C), txt = Color(0xFF3B2314), sec = Color(0xFF92600F),
            bgBrush = grad(0xFFFFF8EE, 0xFFFBEEDD))
            else p.copy(card = Color(0xE63B2314), sub = Color(0xCC503219), brd = Color(0x4DF59E0B), rad = 20,
            pri = Color(0xFFF59E0B), priBg = Color(0x29F59E0B), txt = Color(0xFFFFF7ED), sec = Color(0xFFFCD34D),
            bgBrush = grad(0xFF241407, 0xFF33200E))
        "brutal" -> p.copy(bg = Color.Black, card = Color(0xFF0A0A0A), sub = Color(0xFF161616),
            brd = Color(0xFFC6FF00), rad = 4, pri = Color(0xFFC6FF00), priBg = Color(0x2EC6FF00),
            onPri = Color.Black, txt = Color.White, sec = Color(0xFFC6FF00), dark = true, elev = 0)
        else -> p // classic: :root / dark verbatim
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

/** COLORS accent pairs (light/dark) from web app.js applyCfg */
val accentPairs = listOf(
    Color(0xFF1B6EF3) to Color(0xFF6EA8FF), Color(0xFF0D9488) to Color(0xFF2DD4BF),
    Color(0xFF7C3AED) to Color(0xFFA78BFA), Color(0xFFE11D48) to Color(0xFFFB7185),
    Color(0xFFD97706) to Color(0xFFFBBF24), Color(0xFF16A34A) to Color(0xFF4ADE80))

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
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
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
    var accent by mutableIntStateOf(np.getInt("accent", 0))
    var fontPct by mutableIntStateOf(NativeCalendarLogic.clampFontScalePct(prefs.getInt("font_scale", 0).let { if (it == 0) 100 else it }))
    fun save() {
        np.edit().putString("lang", lang).putString("theme_mode", themeMode)
            .putString("ui_style", uiStyle).putString("font", fontName).putInt("accent", accent).apply()
        prefs.edit().putInt("font_scale", fontPct).apply()
        try { IconUpdater.updatePreferencesAndIcon(ctx, null, lang) } catch (_: Exception) {}
    }
}

@Composable
fun NativeApp() {
    val ctx = LocalContext.current
    val st = remember { AppState(ctx) }
    val sysDark = isSystemInDarkTheme()
    val darkOnly = st.uiStyle in listOf("cyber", "amoled", "yalda", "glassdark", "brutal")
    val dark = darkOnly || when (st.themeMode) { "dark" -> true; "light" -> false; else -> sysDark }
    val festive = st.uiStyle in listOf("nowruz", "christmas", "yalda", "birthday")
    val accent = accentPairs[st.accent.coerceIn(0, 5)].let { if (dark) it.second else it.first }
    val pal = webPalette(dark, st.uiStyle).let { if (festive) it else it.copy(pri = accent, priBg = accent.copy(alpha = 0.15f)) }
    val scheme = if (pal.dark) darkColorScheme(primary = pal.pri, onPrimary = pal.onPri, background = pal.bg, surface = pal.card, onSurface = pal.txt, error = pal.hol)
        else lightColorScheme(primary = pal.pri, onPrimary = pal.onPri, background = pal.bg, surface = pal.card, onSurface = pal.txt, error = pal.hol)
    val font = webFont(st.fontName)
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
                // #smartSplash: bg, gap15, emblem 76 rad22 #1F2B3B, title 18.5/800,
                // sub 12/600 sec, bar 82x3.5; hide after 180ms, fade .32s scale1.02
                var splash by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) { delay(650); splash = false }
                AnimatedVisibility(splash, exit = fadeOut(tween(320)) + scaleOut(tween(320), targetScale = 1.02f)) {
                    Column(Modifier.fillMaxSize()
                        .then(if (pal.bgBrush != null) Modifier.background(pal.bgBrush) else Modifier.background(pal.bg)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(15.dp, Alignment.CenterVertically)) {
                        Box(Modifier.size(76.dp).shadow(14.dp, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp)).background(Color(0xFF1F2B3B)),
                            contentAlignment = Alignment.Center) {
                            WebSvgIcon(WebIcon.CALENDAR, Color.White, 46.dp)
                        }
                        Text(tr(st.lang, "تقویم هوشمند • Smart Cal", "ڕۆژژمێری زیرەک • Smart Cal", "Smart Cal"),
                            fontSize = 18.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
                        Text(tr(st.lang, "تقویم هوشمند جامع", "ڕۆژژمێری زیرەکی گشتی", "Smart All-in-One Calendar"),
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.sec,
                            modifier = Modifier.offset(y = (-9).dp))
                        val slide = rememberInfiniteTransition(label = "splashBar")
                        val slideX by slide.animateFloat(-36f, 82f,
                            infiniteRepeatable(tween(850, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f))), label = "slide")
                        Box(Modifier.width(82.dp).height(3.5.dp).clip(RoundedCornerShape(99.dp))
                            .background(Color(0x3864748B))) {
                            Box(Modifier.offset(x = slideX.dp).width(36.dp).fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp)).background(pal.pri))
                        }
                    }
                }
            }
        }
    }
}

// ---- Web component primitives (.card, .ibtn, .pill, .seg, .fchip, .pbtn, .sheet) ----
@Composable
fun WebCard(pal: WebPalette, modifier: Modifier = Modifier, pad: Int = 15, content: @Composable ColumnScope.() -> Unit) {
    // .card calFadeUp .4s ease both (y10->0, opacity 0->1)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val fade by animateFloatAsState(if (shown) 1f else 0f, tween(400), label = "cardFade")
    Column(modifier.fillMaxWidth().graphicsLayer { alpha = fade; translationY = (1f - fade) * 10f }.shadow(pal.elev.dp, RoundedCornerShape(pal.rad.dp))
        .clip(RoundedCornerShape(pal.rad.dp)).background(pal.card)
        .border(if (pal.ui == "brutal") 2.dp else 1.dp, pal.brd, RoundedCornerShape(pal.rad.dp)).padding(pad.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun IBnt(pal: WebPalette, text: String, modifier: Modifier = Modifier, primary: Boolean = false,
         icon: WebIcon? = null, bar: Boolean = false, onClick: () -> Unit) {
    // .ibtn: h32 pad0/8 rad11 fs11.5 w700 gap4; .bar .ibtn h36 pad0/7 rad12 fs10.8
    // ios26: rad999; android17: rad16 bg sub no border; bento rad18; minimal rad7
    val rad = when (pal.ui) { "ios26" -> 999; "android17" -> 16; "bento" -> 18; "minimal" -> 7; else -> if (bar) 12 else 11 }
    val bg = when { primary -> pal.pri; pal.ui == "android17" -> pal.sub; else -> pal.card }
    val fg = if (primary) pal.onPri else pal.txt
    Row(modifier.height(if (bar) 36.dp else 32.dp).clip(RoundedCornerShape(rad.dp)).background(bg)
        .then(if (pal.ui == "android17" && !primary) Modifier else Modifier.border(1.dp, if (primary) pal.pri else pal.brd, RoundedCornerShape(rad.dp)))
        .clickable { onClick() }.padding(horizontal = if (bar) 7.dp else 8.dp)
        .semantics { contentDescription = text },
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) WebSvgIcon(icon, fg, if (bar) 14.dp else 15.dp)
        if (text.isNotEmpty()) Text(text, fontSize = if (bar) 10.8.sp else 11.5.sp, fontWeight = FontWeight.Bold, color = fg,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Seg(pal: WebPalette, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // .seg pad3 rad11 gap2; button pad4/10 rad8 fs12 w700; act card/pri
    // ios26/android17: rad999; android17 act = pri/onpri
    val pill = pal.ui in listOf("ios26", "android17")
    Row(Modifier.clip(RoundedCornerShape(if (pill) 999.dp else 11.dp)).background(pal.sub)
        .then(if (pal.ui == "ios26") Modifier.border(1.dp, pal.brd, RoundedCornerShape(999.dp)) else Modifier)
        .padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, o ->
            val act = i == selected
            val bg = when { !act -> Color.Transparent; pal.ui == "android17" -> pal.pri; else -> pal.card }
            val fg = when { !act -> pal.sec; pal.ui == "android17" -> pal.onPri; else -> pal.pri }
            Box(Modifier.clip(RoundedCornerShape(if (pill) 999.dp else 8.dp)).background(bg)
                .clickable { onSelect(i) }.padding(horizontal = 10.dp, vertical = 4.dp)
                .semantics { contentDescription = o }) {
                Text(o, fontSize = 12.sp, fontWeight = if (pal.ui == "android17") FontWeight.ExtraBold else FontWeight.Bold, color = fg)
            }
        }
    }
}

@Composable
fun FChip(pal: WebPalette, text: String, active: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (active) pal.pri else pal.sub)
        .border(1.dp, if (active) pal.pri else pal.brd, RoundedCornerShape(99.dp))
        .clickable { onClick() }.padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) pal.onPri else pal.sec)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebSheet(pal: WebPalette, title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = pal.card, shape = RoundedCornerShape(topStart = (when (pal.ui) { "ios26" -> 34; "android17" -> 32; else -> 24 }).dp, topEnd = (when (pal.ui) { "ios26" -> 34; "android17" -> 32; else -> 24 }).dp), dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (pal.ui in listOf("ios26", "android17")) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(if (pal.ui == "ios26") 40.dp else 36.dp).height(if (pal.ui == "ios26") 5.dp else 4.dp)
                    .clip(RoundedCornerShape(99.dp)).background(pal.sec.copy(alpha = .4f)))
            }
            Column {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt, modifier = Modifier.weight(1f))
                    IBnt(pal, "", icon = WebIcon.X) { onClose() }
                }
                HorizontalDivider(color = pal.brd)
            }
            content()
        }
    }
}

@Composable
fun WebField(pal: WebPalette, value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(value, onChange, label = { Text(label, fontSize = 12.sp) }, modifier = modifier,
        shape = RoundedCornerShape(11.dp), singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = pal.pri, unfocusedBorderColor = pal.brd,
            focusedTextColor = pal.txt, unfocusedTextColor = pal.txt, focusedLabelColor = pal.pri, unfocusedLabelColor = pal.sec,
            focusedContainerColor = pal.sub, unfocusedContainerColor = pal.sub))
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
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.height(36.dp).clip(RoundedCornerShape((if (pal.ui == "android17") 16 else 99).dp)).background(pal.priBg)
                .then(if (pal.ui == "android17") Modifier else Modifier.border(1.dp, pal.pri.copy(alpha = .22f), RoundedCornerShape(99.dp)))
                .clickable { tab = 0; goTodayTick++ }.padding(horizontal = 11.dp)
                .semantics { contentDescription = tr(st.lang, "بازگشت به تاریخ امروز", "گەڕانەوە بۆ ئەمڕۆ", "Back to today") },
                contentAlignment = Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    WebSvgIcon(WebIcon.CALENDAR_DOT, pal.pri, 14.dp)
                    Text("${tr(st.lang, "امروز", "ئەمڕۆ", "Today")} ${locNum(st.lang, today.day)} ${jalaliMonth(st.lang, today.month)}",
                        fontSize = 11.2.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri, maxLines = 1)
                }
            }
            IBnt(pal, tr(st.lang, "جستجو", "گەڕان", "Search"), Modifier.weight(1f), icon = WebIcon.SEARCH, bar = true) { sheet = "search" }
            IBnt(pal, tr(st.lang, "ابزارها", "ئامرازەکان", "Tools"), Modifier.weight(1f), icon = WebIcon.REPEAT, bar = true) { sheet = "tools" }
            IBnt(pal, tr(st.lang, "طراحی", "دیزاین", "Design"), Modifier.weight(1f), icon = WebIcon.PALETTE, bar = true) { sheet = "style" }
            IBnt(pal, tr(st.lang, "تنظیمات", "ڕێکخستن", "Settings"), Modifier.weight(1f), icon = WebIcon.SETTINGS, bar = true) { sheet = "settings" }
        }
        AnimatedContent(tab, Modifier.weight(1f).padding(top = 12.dp),
            transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(220)) { 7 }) togetherWith fadeOut(tween(120)) },
            label = "tab") { tab -> when (tab) {
                0 -> CalView(st, pal, goTodayTick) { sheet = it }
                1 -> MarketView(st, pal)
                2 -> FalView(st, pal)
                else -> NotesView(st, pal)
            } }
        // .nav floating liquid-glass pill (v72 overrides): left/right14 bottom10,
        // maxW432, pad5, rad999, card82%, border txt11%, sliding active pill
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.widthIn(max = 432.dp).fillMaxWidth()
                .shadow(12.dp, RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp)).background(pal.card.copy(alpha = .82f))
                .border(1.dp, pal.txt.copy(alpha = .11f), RoundedCornerShape(999.dp)).padding(5.dp)) {
                val itemW = maxWidth / 4
                val pillX by animateDpAsState(itemW * (if (st.lang == "en") tab else 3 - tab),
                    tween(360, easing = CubicBezierEasing(0.22f, 1.16f, 0.36f, 1f)), label = "navPill")
                Box(Modifier.offset(x = pillX).width(itemW).height(52.dp)
                    .clip(RoundedCornerShape(999.dp)).background(pal.pri.copy(alpha = .16f))
                    .border(1.dp, pal.pri.copy(alpha = .26f), RoundedCornerShape(999.dp)))
                Row(Modifier.fillMaxWidth()) {
                    val nav = listOf(
                        WebIcon.CALENDAR to tr(st.lang, "تقویم", "ڕۆژژمێر", "Calendar"),
                        WebIcon.COINS to tr(st.lang, "دارایی‌ها", "سامانەکان", "Assets"),
                        WebIcon.SPARKLE to tr(st.lang, "طالع و فال", "فال", "Horoscope"),
                        WebIcon.NOTE to tr(st.lang, "یادداشت‌ها", "تێبینییەکان", "Notes")
                    )
                    nav.forEachIndexed { i, (ico, label) ->
                        val act = tab == i
                        val fg = if (act) pal.pri else pal.sec
                        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(999.dp))
                            .clickable { tab = i }
                            .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box {
                                    // android17: icon in 48x28 pri-bg pill when active
                                    if (pal.ui == "android17") Box(Modifier.width(48.dp).height(28.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (act) pal.priBg else Color.Transparent),
                                        contentAlignment = Alignment.Center) { WebSvgIcon(ico, fg, 20.dp) }
                                    else WebSvgIcon(ico, fg, 20.dp,
                                        Modifier.graphicsLayer { if (act) { translationY = -1f; scaleX = 1.06f; scaleY = 1.06f } })
                                    if (i == 3 && notesCount > 0) Box(Modifier.align(Alignment.TopEnd)
                                        .offset(x = 14.dp, y = (-2).dp).heightIn(min = 16.dp).widthIn(min = 16.dp)
                                        .clip(RoundedCornerShape(999.dp)).background(pal.hol)
                                        .padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                        Text(locNum(st.lang, notesCount), fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold, color = Color.White)
                                    }
                                }
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fg)
                            }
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
    WebSheet(pal, "${tr(st.lang, "طراحی، زبان، فونت و پوسته", "دیزاین و زمان و فۆنت", "Design, language, font & theme")}", onClose) {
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
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "vazirmatn" to "۱. وزیرمتن + اینتر (Vazirmatn)",
                "iransans" to "۲. شبنم / ایران‌سنس (Shabnam & IRANSans)",
                "estedad" to "۳. آی‌بی‌ام پلکس (IBM Plex Sans Arabic)",
                "sahel" to "۴. ساحل (Sahel)",
                "notosans" to "۵. نوتو سنس (Noto Sans Arabic)",
                "notonaskh" to "۶. نوتو نسخ اصیل (Noto Naskh)",
                "dastkhat" to "۷. کایرو / ریدکس (Cairo & Readex Pro)"
            ).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (id, label) ->
                        Box(Modifier.weight(1f)) { FChip(pal, label, st.fontName == id) { st.fontName = id; st.save() } }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Text("${tr(st.lang, "اندازه فونت", "قەبارەی فۆنت", "Font size")}: ${locNum(st.lang, st.fontPct)}٪", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Slider(value = st.fontPct.toFloat(), onValueChange = { st.fontPct = NativeCalendarLogic.clampFontScalePct(it.toInt()); st.save() },
            valueRange = 90f..118f, steps = 27, colors = SliderDefaults.colors(thumbColor = pal.pri, activeTrackColor = pal.pri))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(92, 100, 108, 116).forEach { p -> FChip(pal, locDigits(st.lang, "$p٪"), st.fontPct == p) { st.fontPct = p; st.save() } }
        }
        Text(tr(st.lang, "رنگ تأکیدی", "ڕەنگی سەرەکی", "Accent color"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            accentPairs.forEachIndexed { i, pair ->
                val c = if (pal.dark) pair.second else pair.first
                Box(Modifier.size(32.dp).clip(CircleShape).background(c)
                    .border(if (st.accent == i) 2.dp else 0.dp, if (st.accent == i) pal.txt else Color.Transparent, CircleShape)
                    .clickable { st.accent = i; st.save() }
                    .semantics { contentDescription = "accent $i" })
            }
        }
        Text(tr(st.lang, "سبک طراحی", "ستایلی دیزاین", "UI style"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(webUiStyles.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (id, name) ->
                        val p2 = webPalette(pal.dark, id)
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(if (st.uiStyle == id) pal.priBg else pal.sub)
                            .border(2.dp, if (st.uiStyle == id) pal.pri else Color.Transparent, RoundedCornerShape(16.dp))
                            .clickable { st.uiStyle = id; st.save() }.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(10.dp))
                                .background(p2.bgBrush ?: Brush.linearGradient(listOf(p2.bg, p2.sub)))
                                .border(1.dp, pal.brd, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically) {
                                listOf(p2.pri, p2.hol, p2.grn).forEach { c ->
                                    Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(c))
                                }
                            }
                            Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    WebSheet(pal, "${tr(st.lang, "تنظیمات، زبان و اعلان", "ڕێکخستن", "Settings")}", onClose) {
        Text("🌐 ${tr(st.lang, "زبان برنامه", "زمان", "Language")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Seg(pal, listOf("🇮🇷 فارسی", "☀️ کوردی", "🇬🇧 English"), listOf("fa", "ku", "en").indexOf(st.lang)) { st.lang = listOf("fa", "ku", "en")[it]; st.save() }
        Text("${tr(st.lang, "اندازه فونت", "قەبارەی فۆنت", "Font size")}: ${locNum(st.lang, st.fontPct)}٪ — ${tr(st.lang, "نیتیو ذخیره می‌شود و بعد از بستن کامل هم می‌ماند", "دەمێنێتەوە", "saved natively")}",
            fontSize = 12.sp, color = pal.sec)
        Slider(value = st.fontPct.toFloat(), onValueChange = { st.fontPct = NativeCalendarLogic.clampFontScalePct(it.toInt()); st.save() },
            valueRange = 90f..118f, steps = 27, colors = SliderDefaults.colors(thumbColor = pal.pri, activeTrackColor = pal.pri))
        IBnt(pal, tr(st.lang, "بروزرسانی مناسبت‌ها", "نوێکردنەوەی بۆنەکان", "Update occasions"), Modifier.fillMaxWidth(), icon = WebIcon.REFRESH) {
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
    WebSheet(pal, "${tr(st.lang, "جستجوی سراسری", "گەڕانی گشتی", "Global search")}", onClose) {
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
    WebSheet(pal, "${tr(st.lang, "ابزارهای تاریخ", "ئامرازەکانی بەروار", "Date tools")}", onClose) {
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
            // todayBriefingBar: pad8/12 rad14 card/brd, chips pad2/8 rad99 sub 11.5/700
            val todayNotes = notes.count { it.dateKey == "${today.year}-${today.month}-${today.day}" && !it.done }
            val todayHol = holidays.entriesFor(today.year, today.month, today.day)
            if (todayNotes > 0 || todayHol.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth().shadow(pal.elev.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp)).background(pal.card)
                    .border(1.dp, pal.brd, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (todayNotes > 0) Box(Modifier.clip(RoundedCornerShape(99.dp)).background(pal.priBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("📝 ${locNum(st.lang, todayNotes)} ${tr(st.lang, "یادداشت باز امروز", "تێبینی کراوەی ئەمڕۆ", "open note(s) today")}",
                            fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = pal.pri)
                    }
                    todayHol.take(2).forEach { e ->
                        Box(Modifier.clip(RoundedCornerShape(99.dp))
                            .background(if (e.isHoliday) pal.holBg else pal.sub)
                            .padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(e.title, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                                color = if (e.isHoliday) pal.hol else pal.sec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item { WeatherCard(st, pal) }
            item {
                // .prayer-card
                WebCard(pal) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("🕌 ${tr(st.lang, "اوقات شرعی امروز", "کاتەکانی نوێژ", "Prayer times")}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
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
        // .card.cal-card padding 11 12
        item {
            WebCard(pal, pad = 12) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Seg(pal, listOf(tr(st.lang, "ماهانه", "مانگانە", "Monthly"), tr(st.lang, "سالانه", "ساڵانە", "Yearly")),
                        if (modeYear) 1 else 0) { modeYear = it == 1 }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        IBnt(pal, "", icon = WebIcon.CYCLE_CAL) { calType = (calType + 1) % 3 }
                        IBnt(pal, tr(st.lang, "برو به امروز", "بڕۆ بۆ ئەمڕۆ", "Go to today"), primary = true, icon = WebIcon.UNDO) {
                            year = today.year; month = today.month; selected = today.day
                        }
                        IBnt(pal, tr(st.lang, "تمام‌صفحه", "تەواو", "Full"), icon = WebIcon.EXPAND) { fullscreen = !fullscreen }
                    }
                }
                // .mhead
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IBnt(pal, "", icon = WebIcon.CHEV_RIGHT) { if (modeYear) year-- else { val (y, m) = NativeCalendarLogic.shiftMonth(year, month, -1); year = y; month = m } }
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
                    IBnt(pal, "", icon = WebIcon.CHEV_LEFT) { if (modeYear) year++ else { val (y, m) = NativeCalendarLogic.shiftMonth(year, month, 1); year = y; month = m } }
                }
                if (modeYear) {
                    // .yr-grid 3col gap8, .yr-m sub rad14 pad8/6, title12/700 pri, mini 11.5
                    (1..12).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { m ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.sub)
                                    .border(1.5.dp, if (m == month) pal.pri else Color.Transparent, RoundedCornerShape(14.dp))
                                    .clickable { month = m; modeYear = false }
                                    .padding(horizontal = 6.dp, vertical = 8.dp)) {
                                    Text(jalaliMonth(st.lang, m), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                        color = pal.pri, textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp))
                                    val off = NativeCalendarLogic.firstDayOffset(year, m)
                                    val days = NativeCalendarLogic.monthCells(year, m)
                                    (List(off) { null } + days).chunked(7).forEach { wk ->
                                        Row(Modifier.fillMaxWidth()) {
                                            wk.forEach { c ->
                                                val isT = c != null && year == today.year && m == today.month && c.jalaliDay == today.day
                                                val hol = c != null && (c.isFriday || holidays.entriesFor(year, m, c.jalaliDay).any { it.isHoliday })
                                                val rem = c != null && holidays.entriesFor(year, m, c.jalaliDay).any { it.emergency }
                                                Box(Modifier.weight(1f).clip(RoundedCornerShape(3.dp))
                                                    .background(if (isT) pal.pri else Color.Transparent)
                                                    .padding(vertical = 1.5.dp), contentAlignment = Alignment.Center) {
                                                    if (c != null) Text(locNum(st.lang, c.jalaliDay), fontSize = 11.5.sp,
                                                        fontWeight = if (hol || rem || isT) FontWeight.Bold else FontWeight.Normal,
                                                        color = when { isT -> pal.onPri; hol -> pal.hol; rem -> pal.rem; else -> pal.txt })
                                                }
                                            }
                                            repeat(7 - wk.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // .grid weekday letters ش ی د س چ پ ج
                    Row(Modifier.fillMaxWidth()) {
                        weekdayShort(st.lang).forEachIndexed { i, n ->
                            Text(n, Modifier.weight(1f).padding(bottom = 4.dp), textAlign = TextAlign.Center, fontSize = 12.sp,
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
                                        // .day states: hol holbg/hol, rem rembg/rem, tod border pri, sel pri/onpri
                                        val bg = when { isSel -> pal.pri; isHol -> pal.holBg; isRem -> pal.remBg
                                            isToday && pal.ui == "ios26" -> pal.priBg; else -> Color.Transparent }
                                        val fg = when { isSel -> pal.onPri; isHol -> pal.hol; isRem -> pal.rem; else -> pal.txt }
                                        val dayRad = when {
                                            isToday || isSel -> 14 // #days .day.tod/.sel !important
                                            pal.ui == "minimal" -> 6; pal.ui == "bento" -> 99
                                            pal.ui in listOf("ios26", "android17") -> 14; else -> 11 }
                                        Box(Modifier.fillMaxWidth().heightIn(min = 42.dp)
                                            .clip(RoundedCornerShape(dayRad.dp)).background(bg)
                                            .border(when { isToday -> 1.5.dp; pal.ui == "minimal" -> 1.dp; else -> 0.dp },
                                                when { isToday -> pal.pri; pal.ui == "minimal" && isHol -> pal.hol
                                                    pal.ui == "minimal" && isRem -> pal.rem; else -> pal.brd },
                                                RoundedCornerShape(dayRad.dp))
                                            .clickable { selected = cell.jalaliDay }
                                            .padding(start = 1.dp, end = 1.dp, top = 3.dp, bottom = 6.dp)
                                            .semantics { contentDescription = "${cell.jalaliDay} ${jalaliMonth(st.lang, month)}" },
                                            contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(locNum(st.lang, cell.jalaliDay), fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold, color = fg, lineHeight = 15.4.sp)
                                                Text(locNum(st.lang, cell.gregorianDay), fontSize = 11.5.sp,
                                                    color = fg.copy(alpha = .78f), lineHeight = 11.5.sp)
                                            }
                                            // .dots absolute bottom3 gap2.5, exact shapes/fixed colors
                                            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 0.dp),
                                                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                if (entries.any { !it.isHoliday && !it.emergency })
                                                    Box(Modifier.size(5.dp).graphicsLayer { rotationZ = 45f }
                                                        .clip(RoundedCornerShape(1.dp))
                                                        .background(if (isSel) Color(0xFFDDD6FE) else Color(0xFF7C3AED)))
                                                if (entries.any { it.isHoliday })
                                                    Box(Modifier.size(6.dp).clip(CircleShape)
                                                        .background(if (isSel) Color(0xFFFECACA) else Color(0xFFDC2626)))
                                                if (isRem)
                                                    Box(Modifier.width(7.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                                                        .background(if (isSel) Color(0xFFFDE68A) else Color(0xFFD97706)))
                                                if ("$year-$month-${cell.jalaliDay}" in noteDays)
                                                    Box(Modifier.size(5.dp).clip(CircleShape)
                                                        .background(if (isSel) Color(0xFFA7F3D0) else Color(0xFF059669)))
                                            }
                                        }
                                    } else Spacer(Modifier.height(42.dp))
                                }
                            }
                            repeat(7 - week.size) { Box(Modifier.weight(1f)) { Spacer(Modifier.height(42.dp)) } }
                        }
                    }
                    // .cal-legend: margin-top8 pad-top7 dashed, 11.5/600 sec gap12
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        HorizontalDivider(color = pal.brd)
                        Row(Modifier.fillMaxWidth().padding(top = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFDC2626)))
                                Text(tr(st.lang, "تعطیل", "پشوو", "Holiday"), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.sec)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.width(12.dp).height(5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFD97706)))
                                Text(tr(st.lang, "غیرحضوری", "ناچەستە", "Remote"), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.sec)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF059669)))
                                Text(tr(st.lang, "یادداشت", "تێبینی", "Note"), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.sec)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(5.dp).graphicsLayer { rotationZ = 45f }.clip(RoundedCornerShape(1.dp)).background(Color(0xFF7C3AED)))
                                Text(tr(st.lang, "مناسبت", "بۆنە", "Occasion"), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.sec)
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
                            IBnt(pal, tr(st.lang, "شمسی", "هەتاوی", "Jalali"), icon = WebIcon.COPY) {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("date", "$selected ${jalaliMonth(st.lang, month)} $year"))
                            }
                            IBnt(pal, tr(st.lang, "اشتراک", "هاوبەش", "Share"), icon = WebIcon.SHARE) {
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
                            IBnt(pal, tr(st.lang, "تشخیص کشور", "وڵات", "Country"), icon = WebIcon.GLOBE) { refreshMsg = tr(st.lang, "کشور: ایران 🇮🇷", "ئێران", "Iran") }
                            IBnt(pal, tr(st.lang, "بروزرسانی مناسبت‌ها", "نوێکردنەوە", "Update"), icon = WebIcon.REFRESH) {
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
        .border(if (pal.ui == "brutal") 2.dp else 1.dp, pal.brd, RoundedCornerShape(pal.rad.dp)).padding(start = 15.dp, end = 15.dp, top = 13.dp, bottom = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(pal.priBg),
                    contentAlignment = Alignment.Center) {
                    Text(when { info == null -> "⛅"; info!!.code == 0 -> "☀️"; info!!.code in 1..3 -> "⛅"; info!!.code in 51..67 -> "🌧️"; info!!.code in 71..77 -> "❄️"; info!!.code >= 95 -> "⛈️"; else -> "🌤️" }, fontSize = 26.sp)
                }
                Column {
                    Text(city, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    Text(info?.let { weatherLabel(it.code, st.lang) } ?: tr(st.lang, "در حال دریافت وضعیت هوا...", "چاوەڕوان بە...", "Loading weather..."),
                        fontSize = 12.sp, color = pal.sec)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(info?.let { "${locNum(st.lang, it.temp.roundToInt())}°" } ?: "--°", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = pal.pri, lineHeight = 25.sp)
                Text(info?.daily?.firstOrNull()?.let { "${locNum(st.lang, it.min.roundToInt())}° / ${locNum(st.lang, it.max.roundToInt())}°" } ?: "--° / --°",
                    fontSize = 11.5.sp, color = pal.sec)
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
                    IBnt(pal, tr(st.lang, "بروزرسانی", "نوێکردنەوە", "Refresh"), icon = WebIcon.REFRESH) { load() }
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
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape((when (pal.ui) { "ios26" -> 18; "android17" -> 20; "minimal" -> 7; "bento" -> 18; else -> 14 }).dp)).background(pal.sub).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(tr(st.lang, m.label, m.labelKu, m.labelEn), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
        Column(horizontalAlignment = Alignment.End) {
            Text(locDigits(st.lang, if (st.lang == "en") m.value.replace("تومان", "Toman") else m.value), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = pal.pri)
            if (m.change.isNotBlank()) Text(locDigits(st.lang, m.change), fontSize = 12.sp, fontWeight = FontWeight.Bold,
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
                    IBnt(pal, tr(st.lang, "ثبت تاریخ تولد و مشاهده طالع روزانه", "تۆمار بکە و فال ببینە", "Save & view horoscope"),
                        Modifier.fillMaxWidth(), primary = true, icon = WebIcon.SPARKLE) {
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
                    IBnt(pal, tr(st.lang, "فال جدید", "فالی نوێ", "New reading"), icon = WebIcon.REFRESH) { nonce++ }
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
                    IBnt(pal, tr(st.lang, "یادداشت جدید", "تێبینی نوێ", "New Note"), primary = true, icon = WebIcon.PLUS) {
                        editingId = null; title = ""; body = ""; remindHours = ""; msg = ""
                        nDayTxt = today.day.toString(); nMonTxt = today.month.toString(); nYearTxt = today.year.toString()
                    }
                }
                WebField(pal, search, { search = it }, "🔍 ${tr(st.lang, "جستجو در یادداشت‌ها...", "گەڕان لە تێبینییەکان...", "Search notes...")}", Modifier.fillMaxWidth())
                Text("🗂️ ${tr(st.lang, "لیست یادداشت‌ها و چک‌لیست‌ها", "لیستی تێبینییەکان و چێکلیست", "Notes & Checklists")} (${locNum(st.lang, notes.size)})",
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                notes.reversed().filter { search.isBlank() || it.title.contains(search) || it.body.contains(search) }.forEach { n ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(pal.sub).border(1.dp, pal.brd, RoundedCornerShape(15.dp)).padding(horizontal = 12.dp, vertical = 11.dp),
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
                        IBnt(pal, "", icon = WebIcon.EDIT) {
                            editingId = n.id; title = n.title; body = n.body
                            val parts = n.dateKey.split("-")
                            if (parts.size == 3) { nYearTxt = parts[0]; nMonTxt = parts[1]; nDayTxt = parts[2] }
                            msg = tr(st.lang, "در حال ویرایش…", "دەستکاری دەکەیت…", "Editing…")
                        }
                        IBnt(pal, "", icon = WebIcon.TRASH) { notes = notes - n; persist(); cancelReminder(ctx, n.id)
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
