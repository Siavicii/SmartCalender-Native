package com.smartcal.app

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

// ===========================================================================
// 1. Style & Appearance Sheet (Scrollable + All Web Toggles & 21 Themes)
// ===========================================================================

@Composable
fun StyleSheetModal(vm: SmartCalViewModel, pal: WebPalette, onClose: () -> Unit) {
    WebSheet(
        pal = pal,
        title = tr(vm.lang, "طراحی، زبان، فونت و پوسته", "دیزاین و زمان و فۆنت", "Design, Language, Font & Theme"),
        onClose = onClose
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("🌗 ${tr(vm.lang, "حالت پوسته", "دۆخی ڕووکار", "Theme Mode")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                Seg(
                    pal = pal,
                    options = listOf(
                        tr(vm.lang, "خودکار", "خۆکار", "Auto"),
                        tr(vm.lang, "روز", "ڕۆژ", "Light"),
                        tr(vm.lang, "شب", "شەو", "Dark")
                    ),
                    selected = listOf("auto", "light", "dark").indexOf(vm.themeMode).coerceAtLeast(0)
                ) { vm.updateThemeMode(listOf("auto", "light", "dark")[it]) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("🌐 ${tr(vm.lang, "زبان برنامه", "زمان", "Language")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
                Seg(
                    pal = pal,
                    options = listOf("فارسی", "کوردی", "EN"),
                    selected = listOf("fa", "ku", "en").indexOf(vm.lang).coerceAtLeast(0)
                ) { vm.updateLang(listOf("fa", "ku", "en")[it]) }
            }
        }

        // Primary Calendar Selector
        Text("📅 ${tr(vm.lang, "تقویم اصلی برنامه", "ڕۆژژمێری سەرەکی", "Primary Calendar")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Seg(
            pal = pal,
            options = listOf(
                tr(vm.lang, "شمسی (جلالی)", "هەتاوی", "Jalali"),
                tr(vm.lang, "کوردی", "کوردی", "Kurdish"),
                tr(vm.lang, "میلادی", "زایینی", "Gregorian")
            ),
            selected = listOf("jalali", "kurdish", "gregorian").indexOf(vm.calType).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth()
        ) { vm.updateCalType(listOf("jalali", "kurdish", "gregorian")[it]) }

        // Smart Visual & Atmosphere Toggles matching PWA/Android
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(pal.sub)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CompactSwitchRow(
                pal = pal,
                label = "🎨 ${tr(vm.lang, "هماهنگی با رنگ و تم گوشی (Material You)", "هاوتاکردن لەگەڵ ڕەنگی مۆبایل", "Sync with Device Wallpaper (Material You)")}",
                checked = vm.systemSync
            ) { vm.updateToggles(newSystemSync = it) }

            CompactSwitchRow(
                pal = pal,
                label = "🌦️ ${tr(vm.lang, "تطبیق زنده انیمیشن با آب‌وهوا و فصل", "ئەنیمەیشنی کەشوهەوا و وەرز", "Live Weather & Season Atmosphere")}",
                checked = vm.autoAtm
            ) { vm.updateToggles(newAutoAtm = it) }

            CompactSwitchRow(
                pal = pal,
                label = "🎉 ${tr(vm.lang, "تم مناسبتی خودکار (نوروز، یلدا، تولد...)", "ڕووکاری بۆنەکان بە خۆکاری", "Auto Festive Occasion Theme")}",
                checked = vm.autoFestive
            ) { vm.updateToggles(newAutoFestive = it) }

            CompactSwitchRow(
                pal = pal,
                label = "🔢 ${tr(vm.lang, "نمایش تاریخ فرعی در خانه‌های تقویم", "پیشاندانی بەرواری لاوەکی", "Show Secondary Date in Cells")}",
                checked = vm.showG
            ) { vm.updateToggles(newShowG = it) }

            CompactSwitchRow(
                pal = pal,
                label = "⛅ ${tr(vm.lang, "نمایش کارت آب‌وهوا و کیفیت هوا", "پیشاندانی کارتی کەشوهەوا", "Show Weather & AQI Card")}",
                checked = vm.showW
            ) { vm.updateToggles(newShowW = it) }
        }

        // 7 Fonts
        Text("🔤 ${tr(vm.lang, "فونت برنامه", "فۆنت", "App Font")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            localizedFontChoices(vm.lang).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (id, label) ->
                        Box(Modifier.weight(1f)) {
                            FChip(pal, label, vm.fontName == id, Modifier.fillMaxWidth()) { vm.updateFontName(id) }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // Font Scale Slider
        Text(
            text = "${tr(vm.lang, "اندازه فونت", "قەبارەی فۆنت", "Font Scale")}: ${locNum(vm.lang, vm.fontPct)}${if (vm.lang == "en") "%" else "٪"}",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = pal.sec
        )
        Slider(
            value = vm.fontPct.toFloat(),
            onValueChange = { vm.updateFontPct(it.toInt()) },
            valueRange = 90f..118f,
            steps = 27,
            colors = SliderDefaults.colors(thumbColor = pal.pri, activeTrackColor = pal.pri)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(92, 100, 108, 116).forEach { p ->
                FChip(pal, locDigits(vm.lang, "$p${if (vm.lang == "en") "%" else "٪"}"), vm.fontPct == p) {
                    vm.updateFontPct(p)
                }
            }
        }

        // 6 Accent Color Swatches
        Text("🎯 ${tr(vm.lang, "رنگ تأکیدی", "ڕەنگی سەرەکی", "Accent Color")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            accentPairs.forEachIndexed { i, pair ->
                val c = if (pal.dark) pair.second else pair.first
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (vm.accent == i) 2.5.dp else 0.dp, if (vm.accent == i) pal.txt else Color.Transparent, CircleShape)
                        .clickable { vm.updateAccent(i) }
                        .semantics { contentDescription = "accent $i" }
                )
            }
        }

        // All 21 UI Styles (plain Column inside scrollable WebSheet — zero nested LazyColumn!)
        Text("✨ ${tr(vm.lang, "سبک طراحی (۲۱ پوسته)", "ستایلی دیزاین (٢١ ڕووکار)", "UI Design Style (21 Themes)")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            webUiStyleIds.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { id ->
                        val p2 = webPalette(pal.dark, id)
                        val active = vm.uiStyle == id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) pal.priBg else pal.sub)
                                .border(2.dp, if (active) pal.pri else Color.Transparent, RoundedCornerShape(16.dp))
                                .clickable { vm.updateUiStyle(id) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p2.bgBrush ?: Brush.linearGradient(listOf(p2.bg, p2.sub)))
                                    .border(1.dp, pal.brd, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(p2.pri, p2.hol, p2.grn).forEach { c ->
                                    Box(Modifier.size(13.dp).clip(RoundedCornerShape(4.dp)).background(c))
                                }
                            }
                            Text(
                                text = localizedUiStyleName(id, vm.lang),
                                fontSize = 11.8.sp,
                                fontWeight = FontWeight.Bold,
                                color = pal.txt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CompactSwitchRow(
    pal: WebPalette,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.2.sp, fontWeight = FontWeight.SemiBold, color = pal.txt, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = pal.onPri, checkedTrackColor = pal.pri)
        )
    }
}

// ===========================================================================
// 2. Settings Sheet (Weekends, Status Notification, PIN Lock, Backup & WAQI)
// ===========================================================================

@android.annotation.SuppressLint("UnsafeIntentLaunch", "QueryPermissionsNeeded")
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsSheetModal(vm: SmartCalViewModel, pal: WebPalette, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var statusNotif by remember { mutableStateOf(IconUpdater.isStatusNotifActuallyOn(ctx)) }
    var notifNeedsPerm by remember { mutableStateOf(IconUpdater.isStatusNotifEnabled(ctx) && !IconUpdater.notificationsActuallyEnabled(ctx)) }
    var notifCals by remember { mutableStateOf(IconUpdater.getStatusNotifCalendars(ctx).toSet()) }
    var showNotifRationale by remember { mutableStateOf(false) }

    // 3-State Safe Runtime Permission Launcher per android-permissions-security skill
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            statusNotif = true
            notifNeedsPerm = false
            IconUpdater.setStatusNotifEnabled(ctx, true)
        } else {
            statusNotif = false
            notifNeedsPerm = true
            IconUpdater.setStatusNotifEnabled(ctx, false)
            val act = ctx as? Activity
            if (Build.VERSION.SDK_INT >= 33 && act != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(act, Manifest.permission.POST_NOTIFICATIONS)
            ) {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", ctx.packageName, null)
                }
                ctx.startActivity(intent)
            } else {
                vm.showToast(tr(vm.lang, "مجوز اعلان برای نمایش تاریخ در نوار وضعیت لازم است", "مۆڵەتی ئاگادارکردنەوە پێویستە", "Notification permission is required"))
            }
        }
    }

    var pinInput by rememberSaveable { mutableStateOf("") } // never prefill the stored PIN
    var waqiInput by rememberSaveable { mutableStateOf(vm.waqiToken) }
    var aiEndpointInput by rememberSaveable { mutableStateOf(vm.aiEndpoint) }
    var aiKeyInput by rememberSaveable { mutableStateOf(vm.aiApiKey) }
    var importJsonTxt by rememberSaveable { mutableStateOf("") }
    var showImportBox by rememberSaveable { mutableStateOf(false) }

    WebSheet(
        pal = pal,
        title = tr(vm.lang, "تنظیمات جامع، اعلان و پشتیبان‌گیری", "ڕێکخستن و پاڵپشتی", "Settings, Notifications & Backup"),
        onClose = onClose
    ) {
        // Section 1: Week Start & Weekends
        Text("📅 ${tr(vm.lang, "شروع هفته و روزهای تعطیل", "دەستپێکی هەفتە و پشووەکان", "Week Start & Weekends")}", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                0 to tr(vm.lang, "شنبه", "شەممە", "Saturday"),
                1 to tr(vm.lang, "یکشنبه", "یەکشەممە", "Sunday"),
                2 to tr(vm.lang, "دوشنبه", "دووشەممە", "Monday")
            ).forEach { (idx, name) ->
                FChip(pal, name, vm.firstDay == idx, Modifier.weight(1f)) { vm.updateFirstDay(idx) }
            }
        }
        Text(tr(vm.lang, "روزهای تعطیل آخر هفته:", "پشووەکانی کۆتایی هەفتە:", "Weekend days:"), fontSize = 11.8.sp, color = pal.sec)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            weekdaySat(vm.lang).forEachIndexed { idx, name ->
                FChip(pal, name, idx in vm.weekends) { vm.toggleWeekendDay(idx) }
            }
        }

        HorizontalDivider(color = pal.brd)

        // Section 2: Status Bar Date Notification & Display
        Text("🔔 ${tr(vm.lang, "اعلان تاریخ نوار وضعیت و نمایش", "ڕێکەوت لە شریتی سەرەوە", "Status Bar Date & Display")}", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
        CompactSwitchRow(
            pal = pal,
            label = tr(vm.lang, "نمایش دائمی تاریخ روز در نوار وضعیت بالای گوشی", "پیشاندانی بەروار لە شریتی سەرەوە", "Persistent Date in Status Bar"),
            checked = statusNotif
        ) { enable ->
            if (!enable) {
                statusNotif = false
                notifNeedsPerm = false
                IconUpdater.setStatusNotifEnabled(ctx, false)
            } else if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                val act = ctx as? Activity
                if (act != null && ActivityCompat.shouldShowRequestPermissionRationale(act, Manifest.permission.POST_NOTIFICATIONS)) {
                    showNotifRationale = true
                } else {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                statusNotif = true
                notifNeedsPerm = false
                IconUpdater.setStatusNotifEnabled(ctx, true)
            }
        }
        if (notifNeedsPerm) {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(pal.priBg).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tr(vm.lang, "مجوز اعلان داده نشده؛ برای نمایش تاریخ در نوار وضعیت مجوز اعلان را تایید کنید.", "ئاگادارکردنەوە پێویستی بە مۆڵەتە.", "Notification permission is not granted; allow notifications to show the date in the status bar."),
                    fontSize = 11.8.sp, color = pal.txt
                )
                IBnt(pal, tr(vm.lang, "تایید مجوز اعلان", "پەسەندکردن", "Grant Permission"), primary = true) {
                    if (Build.VERSION.SDK_INT >= 33) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        if (showNotifRationale && Build.VERSION.SDK_INT >= 33) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.priBg)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tr(vm.lang, "برای نمایش عدد روز در نوار بالای گوشی و یادآورهای یادداشت، مجوز اعلان را تایید کنید.", "بۆ پیشاندانی بەروار، مۆڵەتی ئاگادارکردنەوە بدە.", "Allow notifications to display today's date in the status bar and fire reminders."),
                    fontSize = 11.8.sp,
                    color = pal.txt
                )
                IBnt(pal, tr(vm.lang, "تایید مجوز اعلان", "پەسەندکردن", "Grant Permission"), primary = true) {
                    showNotifRationale = false
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "jalali" to tr(vm.lang, "شمسی", "هەتاوی", "Jalali"),
                "kurdish" to tr(vm.lang, "کوردی", "کوردی", "Kurdish"),
                "gregorian" to tr(vm.lang, "میلادی", "زایینی", "Gregorian")
            ).forEach { (id, lbl) ->
                val active = id in notifCals
                FChip(pal, lbl, active) {
                    val next = if (active && notifCals.size > 1) notifCals - id else notifCals + id
                    notifCals = next
                    IconUpdater.setStatusNotifCalendars(ctx, next.joinToString(","))
                    IconUpdater.refreshStatusDateNotificationIfEnabled(ctx)
                }
            }
        }

        CompactSwitchRow(
            pal = pal,
            label = "🕌 ${tr(vm.lang, "نمایش کارت اوقات شرعی", "کارتی کاتەکانی نوێژ", "Show Prayer Times Card")}",
            checked = vm.showPrayer
        ) { vm.updateToggles(newShowPrayer = it) }

        CompactSwitchRow(
            pal = pal,
            label = "📳 ${tr(vm.lang, "بازخورد لمسی (لرزش ظریف دکمه‌ها)", "لەرزینی دوگمەکان", "Tactile Haptic Feedback")}",
            checked = vm.hapticEnabled
        ) { vm.updateToggles(newHaptic = it) }

        HorizontalDivider(color = pal.brd)

        // Section 3: Privacy PIN Lock & WAQI API Token
        Text("🔒 ${tr(vm.lang, "قفل حریم خصوصی (پین ۴ رقمی)", "قفڵی نهێنی (٤ ژمارە)", "4-Digit Privacy PIN Lock")}", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            WebField(
                pal = pal,
                value = pinInput,
                onChange = { pinInput = toLatinDigits(it).filter { c -> c.isDigit() }.take(4) },
                label = tr(vm.lang, "پین ۴ رقمی (خالی = بدون قفل)", "پینی ٤ ژمارە", "4-digit PIN (empty = off)"),
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
            )
            IBnt(pal, tr(vm.lang, "ذخیره پین", "پاشەکەوت", "Save PIN"), primary = true, icon = WebIcon.LOCK) {
                if (pinInput.isEmpty() || pinInput.length == 4) {
                    vm.updatePrivacyPin(pinInput)
                    vm.showToast(
                        if (pinInput.isEmpty()) tr(vm.lang, "قفل برنامه غیرفعال شد", "قفڵ لابرا", "PIN lock disabled")
                        else tr(vm.lang, "قفل ۴ رقمی فعال شد 🔒", "قفڵ چالاک کرا 🔒", "4-digit PIN lock active 🔒")
                    )
                } else {
                    vm.showToast(tr(vm.lang, "پین باید دقیقاً ۴ رقم باشد", "دەبێت ٤ ژمارە بێت", "PIN must be 4 digits"))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            WebField(
                pal = pal,
                value = waqiInput,
                onChange = { waqiInput = it.trim() },
                label = tr(vm.lang, "توکن ایستگاه WAQI (اختیاری)", "تۆکنی WAQI (ئارەزوومەندانە)", "Optional WAQI Token"),
                modifier = Modifier.weight(1f)
            )
            IBnt(pal, tr(vm.lang, "ثبت", "تۆمار", "Save")) {
                vm.updateWaqiToken(waqiInput)
                vm.showToast("✅ WAQI")
            }
        }

        // AI notes assistant (web parity): user's own Gemini key / Worker URL
        Text("✨ ${tr(vm.lang, "دستیار هوش مصنوعی یادداشت‌ها (AI)", "یاریدەدەری AIی تێبینییەکان", "AI Notes Assistant")}", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
        Text(
            vm.aiStatus.ifBlank {
                tr(vm.lang, "برای تحلیل جملات پیچیده، کلید Gemini API یا لینک Cloudflare Worker خود را وارد کنید (کلید فقط رمزنگاری‌شده روی گوشی شما ذخیره می‌شود):", "کلیلی Gemini API یان لینکی Cloudflare Worker بنووسە:", "Enter your Gemini API key or Cloudflare Worker URL (key stored encrypted on your device only):")
            },
            fontSize = 11.5.sp, color = pal.sec, lineHeight = 17.sp
        )
        WebField(
            pal = pal,
            value = aiEndpointInput,
            onChange = { aiEndpointInput = it.trim() },
            label = tr(vm.lang, "لینک Cloudflare Worker (اختیاری)", "لینکی Worker (ئارەزوومەندانە)", "Cloudflare Worker URL (optional)"),
            modifier = Modifier.fillMaxWidth()
        )
        WebField(
            pal = pal,
            value = aiKeyInput,
            onChange = { aiKeyInput = it.trim() },
            label = tr(vm.lang, "کلید Gemini API", "کلیلی Gemini API", "Gemini API Key"),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IBnt(pal, tr(vm.lang, "💾 ذخیره تنظیمات AI", "💾 پاشەکەوت", "💾 Save AI"), primary = true) {
                vm.saveAiNotesCfg(aiEndpointInput, aiKeyInput)
                vm.showToast("✅ AI")
            }
            IBnt(pal, if (vm.aiBusy) tr(vm.lang, "⏳ در حال تست...", "⏳", "⏳ Testing...") else tr(vm.lang, "🧪 تست اتصال AI", "🧪 تاقیکردنەوەی AI", "🧪 Test AI")) {
                vm.saveAiNotesCfg(aiEndpointInput, aiKeyInput)
                vm.testAiNotesConnection()
            }
        }

        HorizontalDivider(color = pal.brd)

        // App update check (GitHub Releases)
        Text("✨ ${tr(vm.lang, "بروزرسانی برنامه", "نوێکردنەوەی ئەپ", "App Update")}", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${tr(vm.lang, "نسخه فعلی", "وەشانی ئێستا", "Current version")}: v${locDigits(vm.lang, vm.currentVersion)}" +
                    (vm.updateInfo?.let { " • ${tr(vm.lang, "نسخه جدید", "وەشانی نوێ", "New")} v${locDigits(vm.lang, it.version)}" } ?: ""),
                fontSize = 12.sp,
                color = pal.sec,
                modifier = Modifier.weight(1f)
            )
            IBnt(
                pal = pal,
                text = if (vm.updateChecking)
                    tr(vm.lang, "در حال بررسی...", "پشکنین...", "Checking...")
                else
                    tr(vm.lang, "بررسی بروزرسانی", "پشکنینی نوێکردنەوە", "Check for updates"),
                icon = WebIcon.REFRESH
            ) { vm.checkForUpdate(manual = true) }
        }
        vm.updateInfo?.let { upd ->
            IBnt(
                pal = pal,
                text = "⬇️ ${tr(vm.lang, "دانلود نسخه جدید", "داگرتنی وەشانی نوێ", "Download new version")} v${locDigits(vm.lang, upd.version)}",
                modifier = Modifier.fillMaxWidth(),
                primary = true
            ) {
                try {
                    val url = upd.apkUrl.ifBlank { upd.releaseUrl }
                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                } catch (_: Exception) {}
            }
        }

        HorizontalDivider(color = pal.brd)

        // Section 4: Backup, Restore & Reset
        Text("💾 ${tr(vm.lang, "پشتیبان‌گیری، بازیابی و بروزرسانی", "پاڵپشتی و گەڕاندنەوە", "Backup, Restore & Sync")}", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IBnt(pal, tr(vm.lang, "کپی پشتیبان کامل (JSON)", "کۆپی پاڵپشتی", "Copy JSON Backup"), Modifier.weight(1f), icon = WebIcon.COPY) {
                val json = vm.exportFullBackupJson()
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("smartcal_backup", json))
                vm.showToast("💾 ${tr(vm.lang, "پشتیبان کامل در کلیپ‌بورد کپی شد", "پاڵپشتی کۆپی کرا", "Full JSON backup copied")}")
            }
            IBnt(pal, tr(vm.lang, "بازیابی پشتیبان", "گەڕاندنەوە", "Restore"), Modifier.weight(1f), icon = WebIcon.DOWNLOAD) {
                showImportBox = !showImportBox
            }
        }
        if (showImportBox) {
            OutlinedTextField(
                value = importJsonTxt,
                onValueChange = { importJsonTxt = it },
                label = { Text(tr(vm.lang, "متن JSON پشتیبان را اینجا جای‌گذاری کنید", "دەقی JSON لێرە دابنێ", "Paste backup JSON here"), fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = pal.pri,
                    unfocusedBorderColor = pal.brd,
                    focusedTextColor = pal.txt,
                    unfocusedTextColor = pal.txt,
                    focusedContainerColor = pal.sub,
                    unfocusedContainerColor = pal.sub
                )
            )
            IBnt(pal, tr(vm.lang, "اعمال بازیابی اطلاعات", "گەڕاندنەوەی داتا", "Import Backup"), Modifier.fillMaxWidth(), primary = true) {
                if (vm.importFullBackupJson(importJsonTxt)) {
                    importJsonTxt = ""
                    showImportBox = false
                    vm.showToast(tr(vm.lang, "اطلاعات با موفقیت بازیابی شد ✅", "گەڕێندرایەوە ✅", "Backup restored ✅"))
                } else {
                    vm.showToast(tr(vm.lang, "فرمت JSON نامعتبر است", "هەڵەیە", "Invalid backup JSON"))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IBnt(pal, tr(vm.lang, "بروزرسانی تعطیلات", "نوێکردنەوەی پشووەکان", "Sync Holidays"), Modifier.weight(1f), icon = WebIcon.REFRESH) {
                vm.refreshHolidaysOnline { ok ->
                    vm.showToast(if (ok) tr(vm.lang, "تعطیلات بروز شد ✅", "نوێ کرایەوە ✅", "Holidays updated ✅") else tr(vm.lang, "خطا در ارتباط", "هەڵە", "Sync failed"))
                }
            }
            IBnt(pal, tr(vm.lang, "بازنشانی پیش‌فرض", "ڕێکخستنەوەی بنەڕەت", "Reset Defaults"), Modifier.weight(1f), icon = WebIcon.UNDO) {
                vm.resetPreferencesToDefault()
            }
        }
    }
}

// ===========================================================================
// 3. Tools Sheet (4 Tabs: Date Converter, Date Difference, Exact Age, World Clock)
// ===========================================================================

@Composable
fun ToolsSheetModal(
    vm: SmartCalViewModel,
    pal: WebPalette,
    initialTab: Int = 0,
    onClose: () -> Unit
) {
    var toolTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    WebSheet(
        pal = pal,
        title = tr(vm.lang, "ابزارهای هوشمند تاریخ و زمان", "ئامرازە زیرەکەکانی کات", "Smart Date & Time Tools"),
        onClose = onClose
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "🔄 ${tr(vm.lang, "مبدل تاریخ", "گۆڕەری بەروار", "Converter")}",
                "📏 ${tr(vm.lang, "فاصله دو تاریخ", "جیاوازی بەروار", "Date Diff")}",
                "🎂 ${tr(vm.lang, "سن دقیق", "تەمەنی ورد", "Exact Age")}",
                "🌍 ${tr(vm.lang, "ساعت جهانی", "کاتژمێری جیهانی", "World Clock")}"
            ).forEachIndexed { i, t ->
                FChip(pal, t, toolTab == i) { toolTab = i }
            }
        }

        when (toolTab) {
            0 -> UniversalDateConverterSection(vm = vm, pal = pal, onJumpAndClose = { jy, jm, jd ->
                vm.jumpToJalali(jy, jm, jd)
                onClose()
            })
            1 -> DateDifferenceSection(vm = vm, pal = pal)
            2 -> ExactAgeSection(vm = vm, pal = pal)
            else -> WorldClockSection(vm = vm, pal = pal)
        }
    }
}

@Composable
private fun UniversalDateConverterSection(
    vm: SmartCalViewModel,
    pal: WebPalette,
    onJumpAndClose: (Int, Int, Int) -> Unit
) {
    val ctx = LocalContext.current
    var srcCalIdx by rememberSaveable { mutableIntStateOf(0) } // 0=Jalali, 1=Kurdish, 2=Gregorian
    var inYear by rememberSaveable { mutableIntStateOf(vm.selJy) }
    var inMon by rememberSaveable { mutableIntStateOf(vm.selJm) }
    var inDay by rememberSaveable { mutableIntStateOf(vm.selJd) }

    Seg(
        pal = pal,
        options = listOf(
            tr(vm.lang, "از شمسی", "لە هەتاوی", "From Jalali"),
            tr(vm.lang, "از کوردی", "لە کوردی", "From Kurdish"),
            tr(vm.lang, "از میلادی", "لە زایینی", "From Gregorian")
        ),
        selected = srcCalIdx,
        modifier = Modifier.fillMaxWidth()
    ) { nextIdx ->
        val curJ = when (srcCalIdx) {
            1 -> JalaliHelper.JalaliDate(inYear - 1321, inMon, inDay)
            2 -> JalaliHelper.gregorianToJalali(inYear, inMon, inDay)
            else -> JalaliHelper.JalaliDate(inYear, inMon, inDay)
        }
        srcCalIdx = nextIdx
        when (nextIdx) {
            1 -> { inYear = curJ.year + 1321; inMon = curJ.month; inDay = curJ.day }
            2 -> {
                val g = JalaliHelper.jalaliToGregorian(curJ.year, curJ.month, curJ.day)
                inYear = g.year; inMon = g.month; inDay = g.day
            }
            else -> { inYear = curJ.year; inMon = curJ.month; inDay = curJ.day }
        }
    }

    val yearRange = when (srcCalIdx) {
        1 -> 2650..2780
        2 -> 1930..2080
        else -> 1310..1460
    }
    val maxD = when (srcCalIdx) {
        2 -> JalaliHelper.gregorianMonthLength(inYear, inMon)
        1 -> JalaliHelper.jalaliMonthLength(inYear - 1321, inMon)
        else -> JalaliHelper.jalaliMonthLength(inYear, inMon)
    }
    if (inDay > maxD) inDay = maxD

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AssetDropdownField(
            pal = pal,
            selectedLabel = locNum(vm.lang, inDay),
            options = (1..maxD).map { it.toString() to locNum(vm.lang, it) },
            onSelect = { inDay = it.toIntOrNull() ?: 1 },
            modifier = Modifier.weight(0.8f)
        )
        AssetDropdownField(
            pal = pal,
            selectedLabel = when (srcCalIdx) {
                1 -> kurdishMonth(vm.lang, inMon)
                2 -> gregorianMonth(vm.lang, inMon)
                else -> jalaliMonth(vm.lang, inMon)
            },
            options = (1..12).map { m ->
                m.toString() to when (srcCalIdx) {
                    1 -> kurdishMonth(vm.lang, m)
                    2 -> gregorianMonth(vm.lang, m)
                    else -> jalaliMonth(vm.lang, m)
                }
            },
            onSelect = { inMon = it.toIntOrNull() ?: 1 },
            modifier = Modifier.weight(1.3f)
        )
        AssetDropdownField(
            pal = pal,
            selectedLabel = locDigits(vm.lang, inYear.toString()),
            options = yearRange.reversed().map { it.toString() to locDigits(vm.lang, it.toString()) },
            onSelect = { inYear = it.toIntOrNull() ?: inYear },
            modifier = Modifier.weight(1f)
        )
    }

    val jRes = when (srcCalIdx) {
        1 -> JalaliHelper.JalaliDate(inYear - 1321, inMon, inDay)
        2 -> JalaliHelper.gregorianToJalali(inYear, inMon, inDay)
        else -> JalaliHelper.JalaliDate(inYear, inMon, inDay)
    }
    val gRes = JalaliHelper.jalaliToGregorian(jRes.year, jRes.month, jRes.day)
    val kuRes = KurdishCalendar.fromJalali(jRes.year, jRes.month, jRes.day)
    val wd = weekdaySat(vm.lang)[NativeCalendarLogic.gregorianWeekdaySatIndex(gRes.year, gRes.month, gRes.day)]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(pal.sub)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val jLine = "📅 ${tr(vm.lang, "شمسی", "هەتاوی", "Jalali")}: $wd ${locNum(vm.lang, jRes.day)} ${jalaliMonth(vm.lang, jRes.month)} ${locYear(vm.lang, jRes.year)}"
        val kLine = "🏔️ ${tr(vm.lang, "کوردی", "کوردی", "Kurdish")}: ${locNum(vm.lang, kuRes.third)} ${kurdishMonth(vm.lang, kuRes.second)} ${locYear(vm.lang, kuRes.first)}"
        val gLine = "🌍 ${tr(vm.lang, "میلادی", "زایینی", "Gregorian")}: ${locNum(vm.lang, gRes.day)} ${gregorianMonth(vm.lang, gRes.month)} ${locYear(vm.lang, gRes.year)}"
        Text(jLine, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
        Text(kLine, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)
        Text(gLine, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.txt)

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IBnt(pal, tr(vm.lang, "کپی نتیجه", "کۆپی", "Copy"), Modifier.weight(1f), icon = WebIcon.COPY) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("converted_date", "$jLine\n$kLine\n$gLine"))
                vm.showToast("📋 ${tr(vm.lang, "کپی شد", "کۆپی کرا", "Copied")}")
            }
            IBnt(pal, tr(vm.lang, "پرش در تقویم", "بازدان", "Jump to Date"), Modifier.weight(1f), primary = true) {
                onJumpAndClose(jRes.year, jRes.month, jRes.day)
            }
        }
    }
}

@Composable
private fun DateDifferenceSection(vm: SmartCalViewModel, pal: WebPalette) {
    val t = vm.todayJalali
    var y1 by rememberSaveable { mutableIntStateOf(t.year) }
    var m1 by rememberSaveable { mutableIntStateOf(t.month) }
    var d1 by rememberSaveable { mutableIntStateOf(t.day) }
    var y2 by rememberSaveable { mutableIntStateOf(t.year + 1) }
    var m2 by rememberSaveable { mutableIntStateOf(1) }
    var d2 by rememberSaveable { mutableIntStateOf(1) }

    Text(tr(vm.lang, "تاریخ اول (شمسی):", "بەرواری یەکەم:", "Start Date (Jalali):"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
    JalaliPickerRow(pal = pal, lang = vm.lang, year = y1, month = m1, day = d1, yearRange = 1310..1460) { ny, nm, nd ->
        y1 = ny; m1 = nm; d1 = nd
    }

    Text(tr(vm.lang, "تاریخ دوم (شمسی):", "بەرواری دووەم:", "End Date (Jalali):"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
    JalaliPickerRow(pal = pal, lang = vm.lang, year = y2, month = m2, day = d2, yearRange = 1310..1460) { ny, nm, nd ->
        y2 = ny; m2 = nm; d2 = nd
    }

    val diffDays = ExactAgeCalculator.daysBetweenJalali(y1, m1, d1, y2, m2, d2)
    val weeks = diffDays / 7L
    val remDays = diffDays % 7L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(pal.priBg)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "${locNum(vm.lang, diffDays)} ${tr(vm.lang, "روز اختلاف", "ڕۆژ جیاوازی", "days apart")}",
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = pal.pri
        )
        Text(
            text = "${locNum(vm.lang, weeks)} ${tr(vm.lang, "هفته و", "هەفتە و", "weeks &")} ${locNum(vm.lang, remDays)} ${tr(vm.lang, "روز", "ڕۆژ", "days")} • ${locNum(vm.lang, diffDays * 24L)} ${tr(vm.lang, "ساعت", "کاتژمێر", "hours")}",
            fontSize = 12.sp,
            color = pal.txt
        )
    }
}

@Composable
private fun ExactAgeSection(vm: SmartCalViewModel, pal: WebPalette) {
    var by by rememberSaveable(vm.birthYear) { mutableIntStateOf(vm.birthYear) }
    var bm by rememberSaveable(vm.birthMonth) { mutableIntStateOf(vm.birthMonth) }
    var bd by rememberSaveable(vm.birthDay) { mutableIntStateOf(vm.birthDay) }

    Text(tr(vm.lang, "تاریخ تولد (شمسی):", "ڕۆژی لەدایکبوون:", "Birthdate (Jalali):"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
    JalaliPickerRow(pal = pal, lang = vm.lang, year = by, month = bm, day = bd, yearRange = 1300..vm.todayJalali.year) { ny, nm, nd ->
        by = ny; bm = nm; bd = nd
    }

    val stats = remember(by, bm, bd, vm.todayJalali) {
        ExactAgeCalculator.calculate(by, bm, bd, vm.todayJalali)
    }
    if (stats != null) {
        val wd = weekdaySat(vm.lang)[stats.birthWeekdayIndexSat]
        val animal = ChineseZodiac.forJalaliYear(by)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(pal.sub)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "🎂 ${locNum(vm.lang, stats.years)} ${tr(vm.lang, "سال و", "ساڵ و", "yrs,")} ${locNum(vm.lang, stats.months)} ${tr(vm.lang, "ماه و", "مانگ و", "mos,")} ${locNum(vm.lang, stats.days)} ${tr(vm.lang, "روز", "ڕۆژ", "days")}",
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pal.pri
            )
            Text("📅 ${tr(vm.lang, "روز هفته تولد", "ڕۆژی لەدایکبوون", "Born on")}: $wd", fontSize = 12.5.sp, color = pal.txt)
            Text("🌍 ${tr(vm.lang, "معادل میلادی", "زایینی", "Gregorian")}: ${locNum(vm.lang, stats.gregorianBirth.day)} ${gregorianMonth(vm.lang, stats.gregorianBirth.month)} ${locYear(vm.lang, stats.gregorianBirth.year)}", fontSize = 12.5.sp, color = pal.txt)
            Text("🏔️ ${tr(vm.lang, "معادل کوردی", "کوردی", "Kurdish")}: ${locNum(vm.lang, stats.kurdishBirth.third)} ${kurdishMonth(vm.lang, stats.kurdishBirth.second)} ${locYear(vm.lang, stats.kurdishBirth.first)}", fontSize = 12.5.sp, color = pal.txt)
            Text("⏳ ${tr(vm.lang, "مانده تا تولد بعدی", "بۆ لەدایکبوونی داهاتوو", "Next birthday in")}: ${locNum(vm.lang, stats.daysUntilNextBirthday)} ${tr(vm.lang, "روز", "ڕۆژ", "days")}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.grn)
            Text("⚡ ${tr(vm.lang, "کل عمر سپری‌شده", "کۆی تەمەن", "Total lived")}: ${locNum(vm.lang, stats.totalDays)} ${tr(vm.lang, "روز", "ڕۆژ", "days")} (${locNum(vm.lang, stats.totalHours)} ${tr(vm.lang, "ساعت", "کاتژمێر", "hrs")})", fontSize = 12.sp, color = pal.sec)
            Text("🔮 ${zodiacName(vm.lang, bm)} • ${animal.emoji} ${animal.label(vm.lang)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.pri)
        }
    }
}

@Composable
private fun WorldClockSection(vm: SmartCalViewModel, pal: WebPalette) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            tick++
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        worldCities.forEach { (faCity, zone) ->
            val tStr = remember(zone, tick, vm.lang) { locDigits(vm.lang, worldTime(zone)) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(pal.sub)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🌐 ${worldCityLabel(faCity, vm.lang)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.txt)
                Text(tStr, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
            }
        }
    }
}

@Composable
fun JalaliPickerRow(
    pal: WebPalette,
    lang: String,
    year: Int,
    month: Int,
    day: Int,
    yearRange: IntRange,
    onChange: (Int, Int, Int) -> Unit
) {
    val maxD = JalaliHelper.jalaliMonthLength(year, month)
    val safeD = day.coerceIn(1, maxD)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AssetDropdownField(
            pal = pal,
            selectedLabel = locNum(lang, safeD),
            options = (1..maxD).map { it.toString() to locNum(lang, it) },
            onSelect = { onChange(year, month, it.toIntOrNull() ?: 1) },
            modifier = Modifier.weight(0.8f)
        )
        AssetDropdownField(
            pal = pal,
            selectedLabel = jalaliMonth(lang, month),
            options = (1..12).map { it.toString() to jalaliMonth(lang, it) },
            onSelect = {
                val nm = it.toIntOrNull() ?: 1
                onChange(year, nm, safeD.coerceAtMost(JalaliHelper.jalaliMonthLength(year, nm)))
            },
            modifier = Modifier.weight(1.3f)
        )
        AssetDropdownField(
            pal = pal,
            selectedLabel = locDigits(lang, year.toString()),
            options = yearRange.reversed().map { it.toString() to locDigits(lang, it.toString()) },
            onSelect = {
                val ny = it.toIntOrNull() ?: year
                onChange(ny, month, safeD.coerceAtMost(JalaliHelper.jalaliMonthLength(ny, month)))
            },
            modifier = Modifier.weight(1f)
        )
    }
}

// ===========================================================================
// 4. Jump-To-Date Sheet (#jumpModal — Adapts to active Jalali/Kurdish/Gregorian!)
// ===========================================================================

@Composable
fun JumpToDateSheetModal(vm: SmartCalViewModel, pal: WebPalette, onClose: () -> Unit) {
    val gCur = remember(vm.selJy, vm.selJm, vm.selJd) {
        JalaliHelper.jalaliToGregorian(vm.selJy, vm.selJm, vm.selJd)
    }
    var y by rememberSaveable {
        mutableIntStateOf(
            when (vm.calType) {
                "kurdish" -> vm.selJy + 1321
                "gregorian" -> gCur.year
                else -> vm.selJy
            }
        )
    }
    var m by rememberSaveable {
        mutableIntStateOf(if (vm.calType == "gregorian") gCur.month else vm.selJm)
    }
    var d by rememberSaveable {
        mutableIntStateOf(if (vm.calType == "gregorian") gCur.day else vm.selJd)
    }

    val yearRange = when (vm.calType) {
        "kurdish" -> 2660..2780
        "gregorian" -> 1940..2080
        else -> 1320..1460
    }
    val maxD = when (vm.calType) {
        "gregorian" -> JalaliHelper.gregorianMonthLength(y, m)
        "kurdish" -> JalaliHelper.jalaliMonthLength(y - 1321, m)
        else -> JalaliHelper.jalaliMonthLength(y, m)
    }
    if (d > maxD) d = maxD

    WebSheet(
        pal = pal,
        title = "🚀 ${tr(vm.lang, "پرش سریع به تاریخ", "بازدان بۆ بەروار", "Jump to Date")}",
        onClose = onClose
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssetDropdownField(
                pal = pal,
                selectedLabel = locNum(vm.lang, d),
                options = (1..maxD).map { it.toString() to locNum(vm.lang, it) },
                onSelect = { d = it.toIntOrNull() ?: 1 },
                modifier = Modifier.weight(0.8f)
            )
            AssetDropdownField(
                pal = pal,
                selectedLabel = when (vm.calType) {
                    "kurdish" -> kurdishMonth(vm.lang, m)
                    "gregorian" -> gregorianMonth(vm.lang, m)
                    else -> jalaliMonth(vm.lang, m)
                },
                options = (1..12).map { idx ->
                    idx.toString() to when (vm.calType) {
                        "kurdish" -> kurdishMonth(vm.lang, idx)
                        "gregorian" -> gregorianMonth(vm.lang, idx)
                        else -> jalaliMonth(vm.lang, idx)
                    }
                },
                onSelect = { m = it.toIntOrNull() ?: 1 },
                modifier = Modifier.weight(1.3f)
            )
            AssetDropdownField(
                pal = pal,
                selectedLabel = locDigits(vm.lang, y.toString()),
                options = yearRange.reversed().map { it.toString() to locDigits(vm.lang, it.toString()) },
                onSelect = { y = it.toIntOrNull() ?: y },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IBnt(pal, tr(vm.lang, "امروز", "ئەمڕۆ", "Today"), Modifier.weight(1f), icon = WebIcon.UNDO) {
                vm.goToday()
                onClose()
            }
            IBnt(pal, tr(vm.lang, "پرش به این تاریخ", "بڕۆ", "Jump Now"), Modifier.weight(1.4f), primary = true) {
                when (vm.calType) {
                    "gregorian" -> {
                        val j = JalaliHelper.gregorianToJalali(y, m, d)
                        vm.jumpToJalali(j.year, j.month, j.day)
                    }
                    "kurdish" -> vm.jumpToJalali(y - 1321, m, d)
                    else -> vm.jumpToJalali(y, m, d)
                }
                onClose()
            }
        }
    }
}

// ===========================================================================
// 5. City Picker Sheet (#cityModal) & Country Picker Sheet
// ===========================================================================

@Composable
fun CityPickerSheetModal(vm: SmartCalViewModel, pal: WebPalette, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<CityResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    WebSheet(
        pal = pal,
        title = "📍 ${tr(vm.lang, "انتخاب شهر آب‌وهوا و اوقات شرعی", "هەڵبژاردنی شار", "Select City")}",
        onClose = onClose
    ) {
        IBnt(
            pal = pal,
            text = "🎯 ${tr(vm.lang, "تشخیص خودکار مکان فعلی من", "دۆزینەوەی شوێنی ئێستام", "Auto-detect My Current Location")}",
            modifier = Modifier.fillMaxWidth(),
            primary = true,
            icon = WebIcon.TARGET
        ) {
            vm.detectMyLocationAndCountry(updateCityToo = true)
            onClose()
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            WebField(
                pal = pal,
                value = query,
                onChange = { query = it },
                label = tr(vm.lang, "جستجوی آنلاین هر شهر جهان...", "گەڕانی شار...", "Search any city online..."),
                modifier = Modifier.weight(1f)
            )
            IBnt(pal, tr(vm.lang, "جستجو", "گەڕان", "Search"), icon = WebIcon.SEARCH) {
                if (query.isNotBlank()) {
                    searching = true
                    scope.launch {
                        onlineResults = withContext(Dispatchers.IO) { searchCity(query, vm.lang) }
                        searching = false
                    }
                }
            }
        }

        if (searching) {
            Text(tr(vm.lang, "در حال جستجو...", "گەڕان...", "Searching..."), fontSize = 12.sp, color = pal.sec)
        }
        onlineResults.forEach { r ->
            IBnt(
                pal,
                "📍 ${r.name}" + if (r.region.isNotBlank()) " — ${r.region}" else "" +
                    if (r.country.isNotBlank() && r.country != r.region) "، ${r.country}" else "",
                Modifier.fillMaxWidth()
            ) {
                vm.selectCity(r.name, r.lat, r.lon, saveCustom = true, newRegion = r.region)
                onClose()
            }
        }

        if (vm.savedCities.isNotEmpty()) {
            Text("⭐ ${tr(vm.lang, "شهرهای ذخیره‌شده من", "شارە هەڵگیراوەکان", "Saved Cities")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.savedCities.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { c ->
                            FChip(pal, c.displayName(vm.lang), vm.city == c.nameFa, Modifier.weight(1f)) {
                                vm.selectCity(c.nameFa, c.lat, c.lon)
                                onClose()
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Text("🏙️ ${tr(vm.lang, "شهرهای منتخب ایران و کوردستان", "شارە سەرەکییەکان", "Preset Cities")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OccasionsCatalog.presetCities.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c ->
                        FChip(pal, c.displayName(vm.lang), vm.city == c.nameFa, Modifier.weight(1f)) {
                            vm.selectCity(c.nameFa, c.lat, c.lon)
                            onClose()
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun CountryPickerSheetModal(vm: SmartCalViewModel, pal: WebPalette, onClose: () -> Unit) {
    WebSheet(
        pal = pal,
        title = "🌍 ${tr(vm.lang, "کشور تقویم مناسبت‌ها", "وڵاتی بۆنەکان", "Occasions Country")}",
        onClose = onClose
    ) {
        IBnt(
            pal = pal,
            text = "🎯 ${tr(vm.lang, "تشخیص خودکار کشور از اینترنت", "دۆزینەوەی خۆکاری وڵات", "Auto-detect Country")}",
            modifier = Modifier.fillMaxWidth(),
            primary = true,
            icon = WebIcon.GLOBE
        ) {
            vm.detectMyLocationAndCountry(updateCityToo = false)
            onClose()
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OccasionsCatalog.countries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c ->
                        FChip(pal, "${c.label(vm.lang)} (${c.code})", vm.countryCode == c.code, Modifier.weight(1f)) {
                            vm.updateCountryCode(c.code)
                            onClose()
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

// ===========================================================================
// 6. Global Search Sheet (Searches Notes + Full Year Occasions & Holidays)
// ===========================================================================

@Composable
fun GlobalSearchSheetModal(
    vm: SmartCalViewModel,
    pal: WebPalette,
    onJumpToDay: (Int, Int, Int) -> Unit,
    onClose: () -> Unit
) {
    var q by rememberSaveable { mutableStateOf("") }
    val year = vm.selJy

    val matchingNotes = remember(q, vm.notes) {
        if (q.isBlank()) emptyList()
        else vm.notes.filter { it.title.contains(q, true) || it.body.contains(q, true) }.take(15)
    }

    val matchingEvents = remember(q, year, vm.holidayData, vm.lang) {
        val query = q.trim()
        if (query.length < 2) emptyList()
        else {
            val found = mutableListOf<Triple<Int, Int, OccasionEntry>>()
            for (m in 1..12) {
                val len = JalaliHelper.jalaliMonthLength(year, m)
                for (d in 1..len) {
                    val evs = vm.entriesForDay(year, m, d)
                    for (e in evs) {
                        if (e.title.contains(query, true) || e.rawTitleFa.contains(query, true) || e.reason.contains(query, true)) {
                            found += Triple(m, d, e)
                            if (found.size >= 30) return@remember found
                        }
                    }
                }
            }
            found
        }
    }

    WebSheet(
        pal = pal,
        title = "🔍 ${tr(vm.lang, "جستجوی سراسری مناسبت‌ها و یادداشت‌ها", "گەڕانی گشتی", "Global Search")}",
        onClose = onClose
    ) {
        WebField(
            pal = pal,
            value = q,
            onChange = { q = it },
            label = tr(vm.lang, "نام مناسبت، تعطیلی یا یادداشت...", "ناوی بۆنە یان تێبینی...", "Search occasions, holidays & notes..."),
            modifier = Modifier.fillMaxWidth()
        )
        if (q.isNotBlank() && matchingNotes.isEmpty() && matchingEvents.isEmpty()) {
            Text(tr(vm.lang, "نتیجه‌ای یافت نشد.", "هیچ نەدۆزرایەوە.", "No results found."), fontSize = 12.5.sp, color = pal.sec)
        }
        matchingNotes.forEach { n ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(pal.priBg)
                    .clickable {
                        val p = n.dateKey.split("-")
                        if (p.size == 3) {
                            onJumpToDay(p[0].toIntOrNull() ?: year, p[1].toIntOrNull() ?: 1, p[2].toIntOrNull() ?: 1)
                        }
                        onClose()
                    }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("📝 ${n.title}", fontSize = 12.8.sp, fontWeight = FontWeight.Bold, color = pal.txt, modifier = Modifier.weight(1f))
                Text(locDigits(vm.lang, n.dateKey), fontSize = 11.5.sp, color = pal.pri)
            }
        }
        matchingEvents.forEach { (m, d, e) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (e.isHoliday) pal.holBg else pal.sub)
                    .clickable {
                        onJumpToDay(year, m, d)
                        onClose()
                    }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${locNum(vm.lang, d)} ${jalaliMonth(vm.lang, m)}",
                    fontSize = 11.8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (e.isHoliday) pal.hol else pal.pri
                )
                Text(e.title, fontSize = 12.5.sp, color = pal.txt, modifier = Modifier.weight(1f))
            }
        }
    }
}

// ===========================================================================
// 7. Rich Note Modal Sheet (Category, Priority, Swatches, Checklist, Alarm)
// ===========================================================================

@Composable
fun RichNoteModalSheet(
    vm: SmartCalViewModel,
    pal: WebPalette,
    editingNote: NoteItem?,
    defaultJy: Int,
    defaultJm: Int,
    defaultJd: Int,
    onClose: () -> Unit
) {
    val isRealEdit = editingNote != null && editingNote.id > 0L
    val initParts = editingNote?.dateKey?.split("-")?.takeIf { it.size == 3 }
    var nYear by rememberSaveable { mutableIntStateOf(initParts?.get(0)?.toIntOrNull() ?: defaultJy) }
    var nMon by rememberSaveable { mutableIntStateOf(initParts?.get(1)?.toIntOrNull() ?: defaultJm) }
    var nDay by rememberSaveable { mutableIntStateOf(initParts?.get(2)?.toIntOrNull() ?: defaultJd) }

    var title by rememberSaveable { mutableStateOf(editingNote?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(editingNote?.body.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(editingNote?.category ?: "personal") }
    var priority by rememberSaveable { mutableIntStateOf(editingNote?.priority ?: 0) }
    var colorHex by rememberSaveable { mutableStateOf(editingNote?.colorHex.orEmpty()) }
    var pinned by rememberSaveable { mutableStateOf(editingNote?.pinned ?: false) }
    var remindTime by rememberSaveable { mutableStateOf(editingNote?.remindTimeStr.orEmpty()) }
    var remindDayBefore by rememberSaveable { mutableStateOf(editingNote?.remindDayBefore ?: false) }

    val colorSwatches = listOf("", "#2563EB", "#16A34A", "#D97706", "#DC2626", "#9333EA")

    WebSheet(
        pal = pal,
        title = if (isRealEdit) "✏️ ${tr(vm.lang, "ویرایش یادداشت", "دەستکاری تێبینی", "Edit Note")}"
        else "➕ ${tr(vm.lang, "یادداشت و یادآور جدید", "تێبینی نوێ", "New Note & Reminder")}",
        onClose = onClose
    ) {
        WebField(
            pal = pal,
            value = title,
            onChange = { title = it },
            label = tr(vm.lang, "عنوان یادداشت (جلسه، خرید، تولد...)", "ناونیشان", "Note title"),
            modifier = Modifier.fillMaxWidth()
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr(vm.lang, "متن یا چک‌لیست:", "دەق یان چێکلیست:", "Details or Checklist:"), fontSize = 11.8.sp, color = pal.sec)
            FChip(pal, "☑️ + ${tr(vm.lang, "سطر چک‌لیست", "بڕگەی چێکلیست", "Checklist item")}", active = false) {
                body = if (body.isBlank()) "- [ ] " else "$body\n- [ ] "
            }
        }
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text(tr(vm.lang, "متن یادداشت (با - [ ] چک‌لیست بسازید)", "دەقی تێبینی", "Note body (use - [ ] for checklist)"), fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pal.pri,
                unfocusedBorderColor = pal.brd,
                focusedTextColor = pal.txt,
                unfocusedTextColor = pal.txt,
                focusedContainerColor = pal.sub,
                unfocusedContainerColor = pal.sub
            )
        )

        Text("📅 ${tr(vm.lang, "تاریخ یادداشت (شمسی):", "بەروار:", "Date (Jalali):")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        JalaliPickerRow(pal = pal, lang = vm.lang, year = nYear, month = nMon, day = nDay, yearRange = 1400..1420) { ny, nm, nd ->
            nYear = ny; nMon = nm; nDay = nd
        }

        // Category Chips
        Text("🏷️ ${tr(vm.lang, "دسته‌بندی:", "پۆلێن:", "Category:")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "personal" to "👤 ${tr(vm.lang, "شخصی", "کەسی", "Personal")}",
                "work" to "💼 ${tr(vm.lang, "کاری", "کار", "Work")}",
                "finance" to "💰 ${tr(vm.lang, "مالی", "دارایی", "Finance")}",
                "shopping" to "🛒 ${tr(vm.lang, "خرید", "کڕین", "Shopping")}",
                "urgent" to "🔥 ${tr(vm.lang, "مهم", "گرنگ", "Important")}"
            ).forEach { (id, lbl) ->
                FChip(pal, lbl, category == id) { category = id }
            }
        }

        // Priority & Pin
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Seg(
                pal = pal,
                options = listOf(
                    tr(vm.lang, "عادی", "ئاسایی", "Normal"),
                    tr(vm.lang, "متوسط", "مامناوەند", "Medium"),
                    "🔥 ${tr(vm.lang, "فوری", "بەپەلە", "Urgent")}"
                ),
                selected = priority
            ) { priority = it }
            FChip(pal, "📌 ${tr(vm.lang, "سنجاق", "دەرزی", "Pin")}", pinned) { pinned = !pinned }
        }

        // Color Swatches
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🎨 ${tr(vm.lang, "رنگ کارت:", "ڕەنگ:", "Color:")}", fontSize = 12.sp, color = pal.sec)
            colorSwatches.forEach { hex ->
                val c = if (hex.isEmpty()) pal.sub else Color(android.graphics.Color.parseColor(hex))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (colorHex == hex) 2.5.dp else 1.dp, if (colorHex == hex) pal.txt else pal.brd, CircleShape)
                        .clickable { colorHex = hex }
                )
            }
        }

        // Alarm Time (HH:mm) + 1-Day-Before Toggle
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            WebField(
                pal = pal,
                value = remindTime,
                onChange = { remindTime = toLatinDigits(it).filter { c -> c.isDigit() || c == ':' }.take(5) },
                label = "⏰ ${tr(vm.lang, "ساعت هشدار (مثلاً 09:30)", "کاتژمێری بیرخستنەوە (09:30)", "Alarm time (e.g. 09:30)")}",
                modifier = Modifier.weight(1f)
            )
            FChip(pal, "09:00", remindTime == "09:00") { remindTime = if (remindTime == "09:00") "" else "09:00" }
            FChip(pal, "18:00", remindTime == "18:00") { remindTime = if (remindTime == "18:00") "" else "18:00" }
        }
        CompactSwitchRow(
            pal = pal,
            label = "🔔 ${tr(vm.lang, "یادآوری یک روز قبل از موعد", "بیرخستنەوە ڕۆژێک پێشتر", "Remind 1 day before")}",
            checked = remindDayBefore
        ) { remindDayBefore = it }

        IBnt(
            pal = pal,
            text = "💾 ${tr(vm.lang, "ذخیره یادداشت", "پاشەکەوتکردن", "Save Note")}",
            modifier = Modifier.fillMaxWidth(),
            primary = true
        ) {
            if (title.isBlank() && body.isBlank()) {
                vm.showToast(tr(vm.lang, "عنوان یا متن یادداشت را وارد کنید", "ناونیشان بنووسە", "Enter a title or note body"))
            } else {
                val g = JalaliHelper.jalaliToGregorian(nYear, nMon, nDay)
                val reminderAtMs = parseAlarmTimestamp(g.year, g.month, g.day, remindTime)
                val finalNote = NoteItem(
                    id = if (isRealEdit) editingNote!!.id else System.currentTimeMillis(),
                    title = title.trim().ifBlank { body.trim().lineSequence().first().take(40) },
                    body = body.trim(),
                    dateKey = "$nYear-$nMon-$nDay",
                    reminderAt = reminderAtMs,
                    done = editingNote?.done ?: false,
                    category = category,
                    priority = priority,
                    colorHex = colorHex,
                    pinned = pinned,
                    remindTimeStr = remindTime,
                    remindDayBefore = remindDayBefore
                )
                vm.saveOrUpdateNote(finalNote, isEdit = isRealEdit)
                vm.showToast(tr(vm.lang, "یادداشت ذخیره شد ✅", "تۆمار کرا ✅", "Note saved ✅"))
                onClose()
            }
        }
    }
}

private fun parseAlarmTimestamp(gy: Int, gm: Int, gd: Int, timeStr: String): Long {
    val clean = timeStr.trim()
    if (clean.isEmpty()) return 0L
    val parts = clean.split(":")
    val hh = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return 0L
    val mm = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    return Calendar.getInstance().apply {
        set(gy, gm - 1, gd, hh, mm, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

// ===========================================================================
// 8. Frosted-Glass ZedSecure Privacy PIN Lock Overlay
// ===========================================================================

@Composable
fun PinLockOverlay(vm: SmartCalViewModel, pal: WebPalette) {
    var entered by remember { mutableStateOf("") }
    var errorShake by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (pal.bgBrush != null) Modifier.background(pal.bgBrush) else Modifier.background(pal.bg))
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(pal.card)
                .border(1.dp, pal.brd, RoundedCornerShape(28.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(pal.priBg),
                contentAlignment = Alignment.Center
            ) {
                WebSvgIcon(WebIcon.LOCK, pal.pri, 26.dp)
            }
            Text(
                text = tr(vm.lang, "قفل حریم خصوصی Smart Cal", "قفڵی نهێنی Smart Cal", "Smart Cal Privacy Lock"),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pal.txt,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (errorShake) tr(vm.lang, "رمز اشتباه است، دوباره تلاش کنید", "پین هەڵەیە", "Incorrect PIN, try again")
                else tr(vm.lang, "پین ۴ رقمی خود را وارد کنید", "پینی ٤ ژمارەیی بنووسە", "Enter your 4-digit PIN"),
                fontSize = 12.5.sp,
                color = if (errorShake) pal.hol else pal.sec
            )

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    val filled = i < entered.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) pal.pri else pal.sub)
                            .border(1.5.dp, if (filled) pal.pri else pal.brd, CircleShape)
                    )
                }
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "⌫")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        r.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.weight(1f).height(52.dp))
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(pal.sub)
                                        .clickable {
                                            if (key == "⌫") {
                                                if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                                errorShake = false
                                            } else if (entered.length < 4) {
                                                val next = entered + key
                                                entered = next
                                                if (next.length == 4) {
                                                    if (!vm.unlockWithPin(next)) {
                                                        errorShake = true
                                                        entered = ""
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (key == "⌫") key else locDigits(vm.lang, key),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = pal.txt
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
