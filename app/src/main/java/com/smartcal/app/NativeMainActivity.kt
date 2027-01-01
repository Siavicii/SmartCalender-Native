package com.smartcal.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Log
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

class NativeMainActivity : ComponentActivity() {
    private var vmRef: SmartCalViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)

        try {
            IconUpdater.scheduleNextMidnight(this)
            IconUpdater.refreshStatusDateNotificationIfEnabled(this)
            // First run: status notification defaults ON, so ask for the
            // Android 13+ permission once instead of silently doing nothing.
            val prefs = getSharedPreferences("smartcal_icon_prefs", MODE_PRIVATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                IconUpdater.isStatusNotifEnabled(this) &&
                !IconUpdater.hasNotificationPermission(this) &&
                !prefs.getBoolean("notif_perm_requested", false)
            ) {
                prefs.edit().putBoolean("notif_perm_requested", true).apply()
                ActivityCompat.requestPermissions(
                    this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 6202
                )
            }
        } catch (e: Exception) {
            Log.w("SmartCal", "icon/status-date init failed", e)
        }

        setContent {
            val vm: SmartCalViewModel = viewModel()
            vmRef = vm
            SmartCalNativeRoot(activity = this, vm = vm)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 6202) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            if (granted) {
                IconUpdater.setStatusNotifEnabled(this, true)
            } else {
                // Keep switch honest: no permission -> not actually on.
                IconUpdater.setStatusNotifEnabled(this, false)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Privacy PIN re-locks whenever the app leaves the foreground.
        vmRef?.lockPin()
        // Sync dynamic launcher icon alias when leaving foreground so launching never flickers
        try {
            IconUpdater.updateTodayIcon(this)
        } catch (e: Exception) {
            Log.w("SmartCal", "dynamic icon sync failed", e)
        }
    }
}

@Composable
fun SmartCalNativeRoot(
    activity: ComponentActivity,
    vm: SmartCalViewModel
) {
    val ctx = LocalContext.current
    val sysDark = isSystemInDarkTheme()
    val effectiveStyle = vm.effectiveUiStyle()
    val pal = resolveAppPalette(
        ctx = ctx,
        sysDark = sysDark,
        themeMode = vm.themeMode,
        effectiveStyle = effectiveStyle,
        accentIdx = vm.accent,
        systemSync = vm.systemSync
    )

    // Keep status & navigation bar icons legible across all 21 light/dark themes
    SideEffect {
        val barStyle = if (pal.dark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activity.window.isNavigationBarContrastEnforced = false
        }
    }

    val colorScheme = if (pal.dark) {
        darkColorScheme(
            primary = pal.pri,
            onPrimary = pal.onPri,
            background = pal.bg,
            surface = pal.card,
            onSurface = pal.txt,
            error = pal.hol
        )
    } else {
        lightColorScheme(
            primary = pal.pri,
            onPrimary = pal.onPri,
            background = pal.bg,
            surface = pal.card,
            onSurface = pal.txt,
            error = pal.hol
        )
    }

    val font = webFont(vm.fontName)
    val baseTypo = Typography()
    val appTypography = remember(font) {
        Typography(
            displayLarge = baseTypo.displayLarge.copy(fontFamily = font),
            headlineMedium = baseTypo.headlineMedium.copy(fontFamily = font),
            titleLarge = baseTypo.titleLarge.copy(fontFamily = font),
            titleMedium = baseTypo.titleMedium.copy(fontFamily = font),
            bodyLarge = baseTypo.bodyLarge.copy(fontFamily = font),
            bodyMedium = baseTypo.bodyMedium.copy(fontFamily = font),
            bodySmall = baseTypo.bodySmall.copy(fontFamily = font),
            labelLarge = baseTypo.labelLarge.copy(fontFamily = font),
            labelMedium = baseTypo.labelMedium.copy(fontFamily = font),
            labelSmall = baseTypo.labelSmall.copy(fontFamily = font)
        )
    }

    val isRtl = vm.lang != "en"
    MaterialTheme(colorScheme = colorScheme, typography = appTypography) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalDensity provides Density(LocalDensity.current.density, vm.fontPct / 100f),
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = font)
        ) {
            // Keying the whole tree by language forces every remembered
            // label/month/digit to rebuild in the selected language;
            // nothing can stay bilingual or in the previous language.
            key(vm.lang) {
                if (!vm.isPinUnlocked) {
                    PinLockOverlay(vm = vm, pal = pal)
                } else {
                    SmartCalMainShell(vm = vm, pal = pal, isRtl = isRtl)
                }
            }
        }
    }
}

@android.annotation.SuppressLint("UnsafeIntentLaunch", "QueryPermissionsNeeded")
@Composable
private fun SmartCalMainShell(
    vm: SmartCalViewModel,
    pal: WebPalette,
    isRtl: Boolean
) {
    val view = LocalView.current
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0=Cal, 1=Market, 2=Fal, 3=Notes
    var activeSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var toolsInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var toolsMenuOpen by remember { mutableStateOf(false) }

    // Note Modal state
    var noteModalVisible by rememberSaveable { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var noteDefaultJy by rememberSaveable { mutableIntStateOf(vm.todayJalali.year) }
    var noteDefaultJm by rememberSaveable { mutableIntStateOf(vm.todayJalali.month) }
    var noteDefaultJd by rememberSaveable { mutableIntStateOf(vm.todayJalali.day) }

    // Return to Calendar tab on Back before exiting app
    BackHandler(enabled = tab != 0 && activeSheet == null && !noteModalVisible) {
        tab = 0
    }

    val openNotesCount = remember(vm.notes) { vm.notes.count { !it.done } }
    val today = vm.todayJalali
    val todayG = vm.todayGregorian
    val todayPillLabel = when (vm.calType) {
        "kurdish" -> "${tr(vm.lang, "امروز", "ئەمڕۆ", "Today")} ${locNum(vm.lang, today.day)} ${kurdishMonth(vm.lang, today.month)}"
        "gregorian" -> "${tr(vm.lang, "امروز", "ئەمڕۆ", "Today")} ${todayG.day} ${gregorianMonth(vm.lang, todayG.month)}"
        else -> "${tr(vm.lang, "امروز", "ئەمڕۆ", "Today")} ${locNum(vm.lang, today.day)} ${jalaliMonth(vm.lang, today.month)}"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (pal.bgBrush != null) Modifier.background(pal.bgBrush) else Modifier.background(pal.bg))
    ) {
        // Continuous cross-tab live Weather & Season Ambient Overlay (never freezes when switching tabs!)
        WeatherAtmosphereOverlay(
            enabled = vm.autoAtm,
            weatherCode = vm.weatherInfo?.code ?: 0,
            isDay = vm.weatherInfo?.isDay ?: true,
            jalaliMonth = today.month,
            pal = pal
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 468.dp)
                    .fillMaxWidth()
            ) {
                // Top Action Bar (.bar) matching PWA/Android 100%
                if (!vm.fullscreenCal || tab != 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val todayInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .zPress(todayInteraction, pressedScale = 0.93f)
                                .clip(RoundedCornerShape((if (pal.ui == "android17") 16 else 99).dp))
                                .background(pal.priBg)
                                .then(
                                    if (pal.ui == "android17") Modifier
                                    else Modifier.border(1.dp, pal.pri.copy(alpha = 0.24f), RoundedCornerShape(99.dp))
                                )
                                .clickable(interactionSource = todayInteraction, indication = null) {
                                    vm.haptic(view)
                                    tab = 0
                                    vm.goToday()
                                }
                                .padding(horizontal = 10.dp)
                                .semantics { contentDescription = todayPillLabel },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WebSvgIcon(WebIcon.CALENDAR_DOT, pal.pri, 14.dp)
                                Text(
                                    text = todayPillLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = pal.pri,
                                    maxLines = 1
                                )
                            }
                        }

                        IBnt(
                            pal = pal,
                            text = tr(vm.lang, "جستجو", "گەڕان", "Search"),
                            modifier = Modifier.weight(1f),
                            icon = WebIcon.SEARCH,
                            bar = true
                        ) { activeSheet = "search" }

                        // Tools Dropdown Button (#topToolsWrap / #topToolsMenu matching web!)
                        Box(modifier = Modifier.weight(1f)) {
                            IBnt(
                                pal = pal,
                                text = tr(vm.lang, "ابزارها ▾", "ئامراز ▾", "Tools ▾"),
                                modifier = Modifier.fillMaxWidth(),
                                icon = WebIcon.REPEAT,
                                bar = true
                            ) { toolsMenuOpen = true }

                            DropdownMenu(
                                expanded = toolsMenuOpen,
                                onDismissRequest = { toolsMenuOpen = false },
                                modifier = Modifier.background(pal.card)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("🚀 ${tr(vm.lang, "پرش به تاریخ", "بازدان بۆ بەروار", "Jump to Date")}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt) },
                                    onClick = {
                                        toolsMenuOpen = false
                                        tab = 0
                                        activeSheet = "jump"
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🔄 ${tr(vm.lang, "مبدل و فاصله تاریخ", "گۆڕین و جیاوازی بەروار", "Converter & Date Diff")}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt) },
                                    onClick = {
                                        toolsMenuOpen = false
                                        toolsInitialTab = 0
                                        activeSheet = "tools"
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🎂 ${tr(vm.lang, "محاسبه سن دقیق", "ژماردنی تەمەنی ورد", "Exact Age Calculator")}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt) },
                                    onClick = {
                                        toolsMenuOpen = false
                                        toolsInitialTab = 2
                                        activeSheet = "tools"
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("⏱️ ${tr(vm.lang, "تمرکز و عادت‌ها", "تەرکیز و خووەکان", "Focus & Habits")}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt) },
                                    onClick = {
                                        toolsMenuOpen = false
                                        tab = 3
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🌍 ${tr(vm.lang, "ساعت جهانی", "کاتژمێری جیهانی", "World Clock")}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt) },
                                    onClick = {
                                        toolsMenuOpen = false
                                        toolsInitialTab = 3
                                        activeSheet = "tools"
                                    }
                                )
                            }
                        }

                        IBnt(
                            pal = pal,
                            text = tr(vm.lang, "طراحی", "دیزاین", "Design"),
                            modifier = Modifier.weight(1f),
                            icon = WebIcon.PALETTE,
                            bar = true
                        ) { activeSheet = "style" }

                        IBnt(
                            pal = pal,
                            text = tr(vm.lang, "تنظیمات", "ڕێکخستن", "Settings"),
                            modifier = Modifier.weight(1f),
                            icon = WebIcon.SETTINGS,
                            bar = true
                        ) { activeSheet = "settings" }
                    }
                }

                // In-app update banner (GitHub Releases, gentle, dismissible)
                val upd = vm.updateInfo
                if (upd != null && upd.version != vm.updateDismissedVersion) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.priBg)
                            .border(1.dp, pal.pri.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "✨ ${tr(vm.lang, "نسخه جدید تقویم هوشمند", "وەشانی نوێ", "New SmartCal version")} v${locDigits(vm.lang, upd.version)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = pal.txt
                            )
                            Text(
                                text = tr(
                                    vm.lang,
                                    "نسخه فعلی شما v${locDigits(vm.lang, vm.currentVersion)} است",
                                    "وەشانی ئێستا v${locDigits(vm.lang, vm.currentVersion)}",
                                    "You are on v${vm.currentVersion}"
                                ),
                                fontSize = 11.5.sp,
                                color = pal.sec
                            )
                        }
                        IBnt(
                            pal = pal,
                            text = tr(vm.lang, "دانلود", "داگرتن", "Download"),
                            primary = true,
                            icon = WebIcon.DOWNLOAD
                        ) {
                            try {
                                val url = upd.apkUrl.ifBlank { upd.releaseUrl }
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            } catch (e: Exception) {
                                Log.w("SmartCal", "open update url failed", e)
                            }
                        }
                        IBnt(pal = pal, text = "", icon = WebIcon.X) { vm.dismissUpdate() }
                    }
                }

                // ZedSecure Spatial Directional Tab Content
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 10.dp),
                    transitionSpec = { zedSpatialTransition(isRtl = isRtl) },
                    label = "zedMainTabs"
                ) { targetTab ->
                    when (targetTab) {
                        0 -> CalendarScreen(
                            vm = vm,
                            pal = pal,
                            onOpenSheet = { activeSheet = it },
                            onQuickAddNoteForDay = { jy, jm, jd ->
                                editingNote = null
                                noteDefaultJy = jy
                                noteDefaultJm = jm
                                noteDefaultJd = jd
                                noteModalVisible = true
                            },
                            onOpenNoteTab = { tab = 3 }
                        )
                        1 -> MarketScreen(vm = vm, pal = pal)
                        2 -> FalScreen(vm = vm, pal = pal)
                        else -> NotesScreen(
                            vm = vm,
                            pal = pal,
                            onOpenNoteModal = { note ->
                                editingNote = note
                                noteDefaultJy = vm.selJy
                                noteDefaultJm = vm.selJm
                                noteDefaultJd = vm.selJd
                                noteModalVisible = true
                            }
                        )
                    }
                }

                // ZedSecure Stretching Liquid Capsule + Hold-and-Scrub Interactive Dock
                if (!vm.fullscreenCal || tab != 0) {
                    ZedFloatingDock(
                        pal = pal,
                        lang = vm.lang,
                        items = listOf(
                            DockNavItem(WebIcon.CALENDAR, tr(vm.lang, "تقویم", "ڕۆژژمێر", "Calendar")),
                            DockNavItem(WebIcon.COINS, tr(vm.lang, "دارایی‌ها", "سامانەکان", "Assets")),
                            DockNavItem(WebIcon.SPARKLE, tr(vm.lang, "طالع و فال", "فال", "Horoscope")),
                            DockNavItem(WebIcon.NOTE, tr(vm.lang, "یادداشت‌ها", "تێبینییەکان", "Notes"), badgeCount = openNotesCount)
                        ),
                        selectedTab = tab,
                        onSelectTab = { tab = it },
                        onHaptic = { vm.haptic(view) }
                    )
                }
            }

            // Floating Top In-App Toast Banner
            SmartToastBanner(
                message = vm.toastMessage,
                pal = pal,
                onDismiss = { vm.dismissToast() },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    // Active Bottom Sheets & Modals
    when (activeSheet) {
        "style" -> StyleSheetModal(vm = vm, pal = pal) { activeSheet = null }
        "settings" -> SettingsSheetModal(vm = vm, pal = pal) { activeSheet = null }
        "tools" -> ToolsSheetModal(vm = vm, pal = pal, initialTab = toolsInitialTab) { activeSheet = null }
        "jump" -> JumpToDateSheetModal(vm = vm, pal = pal) { activeSheet = null }
        "city" -> CityPickerSheetModal(vm = vm, pal = pal) { activeSheet = null }
        "country" -> CountryPickerSheetModal(vm = vm, pal = pal) { activeSheet = null }
        "search" -> GlobalSearchSheetModal(
            vm = vm,
            pal = pal,
            onJumpToDay = { jy, jm, jd ->
                tab = 0
                vm.jumpToJalali(jy, jm, jd)
            },
            onClose = { activeSheet = null }
        )
    }

    if (noteModalVisible) {
        RichNoteModalSheet(
            vm = vm,
            pal = pal,
            editingNote = editingNote,
            defaultJy = noteDefaultJy,
            defaultJm = noteDefaultJm,
            defaultJd = noteDefaultJd,
            onClose = { noteModalVisible = false }
        )
    }
}
