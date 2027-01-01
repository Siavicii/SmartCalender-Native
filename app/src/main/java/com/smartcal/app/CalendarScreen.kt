package com.smartcal.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    vm: SmartCalViewModel,
    pal: WebPalette,
    onOpenSheet: (String) -> Unit,
    onQuickAddNoteForDay: (Int, Int, Int) -> Unit,
    onOpenNoteTab: () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    BackHandler(enabled = vm.fullscreenCal) {
        vm.setFullscreen(false)
    }

    val today = vm.todayJalali
    val notes = vm.notes
    val noteDays = remember(notes) { notes.mapTo(HashSet()) { it.dateKey } }
    var dismissedEmgToday by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (!vm.fullscreenCal) {
            // 1) Today Briefing Bar (#todayBriefingBar)
            val todayKey = "${today.year}-${today.month}-${today.day}"
            val openNotesToday = notes.count { it.dateKey == todayKey && !it.done }
            val todayOccasions = vm.entriesForDay(today.year, today.month, today.day)
            val dueRecurring = vm.recurringItems.count { r ->
                when (r.freq) {
                    "yearly" -> r.month == today.month && r.day == today.day
                    "weekly" -> ((r.day % 7) == (NativeCalendarLogic.firstDayOffset(today.year, today.month) + today.day - 1) % 7)
                    else -> r.day == today.day
                }
            }
            if (openNotesToday > 0 || dueRecurring > 0 || todayOccasions.isNotEmpty()) {
                item(key = "briefing_bar", contentType = "briefing") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zCascade(0)
                            .shadow(pal.elev.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.card)
                            .border(1.dp, pal.brd, RoundedCornerShape(14.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (openNotesToday > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(pal.priBg)
                                    .clickable { onOpenNoteTab() }
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "📝 ${locNum(vm.lang, openNotesToday)} ${tr(vm.lang, "یادداشت باز امروز", "تێبینی ئەمڕۆ", "open note(s) today")}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pal.pri
                                )
                            }
                        }
                        if (dueRecurring > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(pal.remBg)
                                    .clickable { onOpenNoteTab() }
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "🔁 ${locNum(vm.lang, dueRecurring)} ${tr(vm.lang, "سررسید امروز", "بەرواری ئەمڕۆ", "due today")}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pal.rem
                                )
                            }
                        }
                        todayOccasions.take(2).forEach { e ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (e.isHoliday) pal.holBg else if (e.isRemote) pal.remBg else pal.sub)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = e.title,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (e.isHoliday) pal.hol else if (e.isRemote) pal.rem else pal.sec,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 2) Top Emergency Closure Banner (real reason, badge & source — never hardcoded!)
            val emgToday = vm.emergencyForToday()
            if (emgToday.isNotEmpty() && !dismissedEmgToday) {
                item(key = "emg_banner", contentType = "emg_banner") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zCascade(1)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                when {
                                    emgToday.any { it.isHoliday } -> pal.holBg
                                    emgToday.any { it.isRemote } -> pal.remBg
                                    else -> pal.sub
                                }
                            )
                            .border(
                                1.dp,
                                (when {
                                    emgToday.any { it.isHoliday } -> pal.hol
                                    emgToday.any { it.isRemote } -> pal.rem
                                    else -> pal.sec
                                }).copy(alpha = 0.45f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (emgToday.all { it.isTraffic }) {
                                    "🚗 ${tr(vm.lang, "محدودیت ترافیکی امروز", "سنوورداری هاتوچۆی ئەمڕۆ", "Today's Traffic Restriction")}"
                                } else {
                                    "🚨 ${tr(vm.lang, "اطلاعیه وضعیت اضطراری امروز", "ڕاگەیاندنی نائاسایی ئەمڕۆ", "Today's Emergency Notice")}"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    emgToday.any { it.isHoliday } -> pal.hol
                                    emgToday.any { it.isRemote } -> pal.rem
                                    else -> pal.sec
                                }
                            )
                            Text(
                                text = "✕",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = pal.sec,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { dismissedEmgToday = true }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        emgToday.forEach { e ->
                            Text(
                                text = e.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = pal.txt
                            )
                            val metaParts = buildList {
                                if (e.badge.isNotBlank()) add(e.badge)
                                if (e.reason.isNotBlank()) {
                                    val reasonLabel = if (e.isTraffic) {
                                        tr(vm.lang, "علت محدودیت", "هۆکاری سنوورداری", "Restriction reason")
                                    } else {
                                        tr(vm.lang, "علت", "هۆکار", "Reason")
                                    }
                                    add("$reasonLabel: ${e.reason}")
                                }
                                if (e.source.isNotBlank()) add("${tr(vm.lang, "منبع", "سەرچاوە", "Source")}: ${e.source}")
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    fontSize = 11.5.sp,
                                    color = pal.sec
                                )
                            }
                        }
                    }
                }
            }

            // Card layout edit toggle (web layout-edit-mode parity)
            item(key = "layout_edit_bar", contentType = "layout_edit") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FChip(
                        pal,
                        if (vm.layoutEditMode) tr(vm.lang, "✅ ذخیره چیدمان", "✅ پاشەکەوت", "✅ Done")
                        else tr(vm.lang, "🔀 چیدمان کارت‌ها", "🔀 ڕێکخستنی کارتەکان", "🔀 Card layout"),
                        vm.layoutEditMode
                    ) { vm.updateLayoutEditMode(!vm.layoutEditMode) }
                    if (vm.layoutEditMode) {
                        FChip(pal, tr(vm.lang, "♻️ پیش‌فرض", "♻️ بنەڕەتی", "♻️ Reset"), false) { vm.resetCardOrder() }
                    }
                }
            }
        }

        // Reorderable cards (web card-tools.js): weather / prayer / calendar /
        // day detail / countdowns / month events, order persisted in prefs.
        val visibleCards = vm.cardOrderCal.filter { id ->
            when {
                vm.fullscreenCal -> id == "calCard"
                id == "weatherCard" -> vm.showW
                id == "prayerCard" -> vm.showPrayer
                else -> true
            }
        }
        visibleCards.forEachIndexed { idx, cardId ->
            item(key = cardId, contentType = cardId) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (vm.layoutEditMode && !vm.fullscreenCal) {
                        CardMoveBar(vm = vm, pal = pal, group = "cal", cardId = cardId)
                    }
                    when (cardId) {
                        "weatherCard" -> WeatherCardSection(vm = vm, pal = pal, cascadeIndex = idx, onOpenCityPicker = { onOpenSheet("city") })
                        "prayerCard" -> PrayerTimesCardSection(vm = vm, pal = pal, cascadeIndex = idx, onOpenCityPicker = { onOpenSheet("city") })
                        "calCard" -> MainCalendarGridCard(
                            vm = vm,
                            pal = pal,
                            isRtl = isRtl,
                            noteDays = noteDays,
                            cascadeIndex = idx,
                            onOpenJumpSheet = { onOpenSheet("jump") },
                            onHaptic = { vm.haptic(view) }
                        )
                        "dayDetailCard" -> SelectedDayDetailCard(
                            vm = vm,
                            pal = pal,
                            ctx = ctx,
                            cascadeIndex = idx,
                            onQuickAddNote = { onQuickAddNoteForDay(vm.selJy, vm.selJm, vm.selJd) },
                            onOpenNoteTab = onOpenNoteTab
                        )
                        "countdownCard" -> SmartCountdownsCard(vm = vm, pal = pal, cascadeIndex = idx)
                        "monthEvCard" -> MonthEventsCard(vm = vm, pal = pal, cascadeIndex = idx, onOpenCountrySheet = { onOpenSheet("country") })
                    }
                }
            }
        }
    }
}

@Composable
fun CardMoveBar(vm: SmartCalViewModel, pal: WebPalette, group: String, cardId: String) {
    val label = when (cardId) {
        "weatherCard" -> tr(vm.lang, "🌤️ کارت آب‌وهوا", "🌤️ کارتی کەشوهەوا", "🌤️ Weather Card")
        "prayerCard" -> tr(vm.lang, "🕌 اوقات شرعی", "🕌 کاتەکانی نوێژ", "🕌 Prayer Times")
        "calCard" -> tr(vm.lang, "📅 کارت تقویم", "📅 کارتی ڕۆژژمێر", "📅 Calendar Card")
        "dayDetailCard" -> tr(vm.lang, "📝 جزئیات روز", "📝 وردەکاریی ڕۆژ", "📝 Day Details")
        "countdownCard" -> tr(vm.lang, "⏳ روزشمار رویدادها", "⏳ ڕۆژژمێری بۆنەکان", "⏳ Event Countdowns")
        "monthEvCard" -> tr(vm.lang, "📌 مناسبت‌های ماه", "📌 بۆنەکانی مانگ", "📌 Month Events")
        "mktRatesCard" -> tr(vm.lang, "💰 نرخ‌های بازار", "💰 نرخەکانی بازاڕ", "💰 Market Rates")
        "mktProCard" -> tr(vm.lang, "💼 استودیو دارایی", "💼 سامان", "💼 Asset Studio")
        else -> cardId
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.sec)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FChip(pal, "▲", false) { vm.moveCard(group, cardId, -1) }
            FChip(pal, "▼", false) { vm.moveCard(group, cardId, 1) }
        }
    }
}

@Composable
private fun WeatherCardSection(
    vm: SmartCalViewModel,
    pal: WebPalette,
    cascadeIndex: Int,
    onOpenCityPicker: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val info = vm.weatherInfo
    val shape = RoundedCornerShape(pal.rad.dp)
    val aqiVal = info?.aqi
    val aqiTone = when {
        aqiVal == null -> pal.pri
        aqiVal <= 50 -> pal.grn
        aqiVal <= 100 -> Color(0xFFD97706)
        else -> pal.hol
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zCascade(cascadeIndex)
            .shadow(pal.elev.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(pal.card, pal.sub)))
            .border(if (pal.ui == "brutal") 2.dp else 1.dp, pal.brd, shape)
            .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 380f))
            .padding(start = 15.dp, end = 15.dp, top = 13.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(pal.priBg)
                        .clickable { expanded = !expanded },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = info?.let { weatherEmoji(it.code, it.isDay) } ?: "⛅",
                        fontSize = 26.sp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(pal.card.copy(alpha = 0.85f))
                                .border(1.dp, pal.brd, RoundedCornerShape(99.dp))
                                .clickable { onOpenCityPicker() }
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "📍 ${OccasionsCatalog.translateCity(vm.city, vm.lang)}" +
                                    (vm.region.ifBlank { OccasionsCatalog.provinceOf(vm.city) ?: "" }
                                        .takeIf { it.isNotBlank() && OccasionsCatalog.canonicalCity(it) != vm.city }
                                        ?.let { "، ${OccasionsCatalog.translateCity(it, vm.lang)}" } ?: ""),
                                fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            WebSvgIcon(WebIcon.CHEV_DOWN, pal.sec, 12.dp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(pal.priBg)
                                .clickable { vm.detectMyLocationAndCountry(updateCityToo = true) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("🎯 ${tr(vm.lang, "مکان من", "شوێنم", "Locate")}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.pri)
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = info?.let { weatherLabel(it.code, vm.lang) }
                            ?: tr(vm.lang, "در حال دریافت وضعیت هوا...", "چاوەڕوان بە...", "Loading weather..."),
                        fontSize = 12.sp,
                        color = pal.sec
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = info?.let { "${locNum(vm.lang, it.temp.roundToInt())}°" } ?: "--°",
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = pal.pri,
                    lineHeight = 26.sp
                )
                Text(
                    text = info?.daily?.firstOrNull()?.let {
                        "${locNum(vm.lang, it.min.roundToInt())}° / ${locNum(vm.lang, it.max.roundToInt())}°"
                    } ?: "--° / --°",
                    fontSize = 11.5.sp,
                    color = pal.sec
                )
            }
        }

        // Color-coded AQI Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(pal.card)
                .border(1.dp, aqiTone.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(aqiTone))
                Text(
                    text = "${tr(vm.lang, "کیفیت هوا (AQI)", "کوالێتی هەوا", "Air Quality (AQI)")}: ${aqiVal?.let { locNum(vm.lang, it) } ?: "--"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pal.txt
                )
            }
            Text(
                text = aqiVal?.let { aqiLabel(it, vm.lang) } ?: tr(vm.lang, "بروزرسانی...", "پشکنین...", "Syncing..."),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = aqiTone
            )
        }

        if (info != null && (info.observedAt.isNotBlank() || info.aqiSource.isNotBlank())) {
            Text(
                text = buildString {
                    append(tr(vm.lang, "منبع: Open-Meteo", "سەرچاوە: Open-Meteo", "Source: Open-Meteo"))
                    if (info.observedAt.isNotBlank()) {
                        append(" • ")
                        append(tr(vm.lang, "زمان داده", "کاتی داتا", "Data time"))
                        append(": ")
                        append(locDigits(vm.lang, info.observedAt.take(5)))
                    }
                    if (info.aqiSource.isNotBlank()) {
                        append(" • AQI: ")
                        append(info.aqiSource)
                    }
                },
                fontSize = 10.5.sp,
                color = pal.sec
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (info != null) {
                    // 4-Box Microclimate Grid matching PWA/Android (#wMicroGrid)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MicroStatBox(
                            pal = pal,
                            label = "🌡️ ${tr(vm.lang, "دمای حسی", "هەستکراو", "Feels like")}",
                            value = "${locNum(vm.lang, info.feels.roundToInt())}°",
                            modifier = Modifier.weight(1f)
                        )
                        MicroStatBox(
                            pal = pal,
                            label = "💧 ${tr(vm.lang, "رطوبت", "شێ", "Humidity")}",
                            value = "${locNum(vm.lang, info.humidity)}${if (vm.lang == "en") "%" else "٪"}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MicroStatBox(
                            pal = pal,
                            label = "🌧️ ${tr(vm.lang, "احتمال بارش", "ئەگەری باران", "Rain prob.")}",
                            value = "${locNum(vm.lang, info.rainProbToday)}${if (vm.lang == "en") "%" else "٪"}",
                            modifier = Modifier.weight(1f)
                        )
                        MicroStatBox(
                            pal = pal,
                            label = "☀️ ${tr(vm.lang, "اشعه UV", "تیشکی UV", "UV Index")}",
                            value = locNum(vm.lang, (info.uvMax * 10).roundToInt() / 10.0),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "💨 ${tr(vm.lang, "سرعت باد", "خێرایی با", "Wind")}: ${locNum(vm.lang, info.wind.roundToInt())} km/h" +
                            (info.pm25?.let { "  •  PM2.5: ${locNum(vm.lang, (it * 10).roundToInt() / 10.0)}" } ?: ""),
                        fontSize = 11.5.sp,
                        color = pal.sec
                    )

                    // 5-day forecast strip with proper localized dates & weather emoji
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        info.daily.take(5).forEach { d ->
                            val dateParts = d.date.split("-")
                            val dayLabel = if (dateParts.size == 3) {
                                val gy = dateParts[0].toIntOrNull() ?: 2026
                                val gm = dateParts[1].toIntOrNull() ?: 1
                                val gd = dateParts[2].toIntOrNull() ?: 1
                                if (vm.calType == "gregorian" || vm.lang == "en") {
                                    "$gm/$gd"
                                } else {
                                    val j = JalaliHelper.gregorianToJalali(gy, gm, gd)
                                    locDigits(vm.lang, "${j.month}/${j.day}")
                                }
                            } else locDigits(vm.lang, d.date.takeLast(5))

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pal.card)
                                    .border(1.dp, pal.brd, RoundedCornerShape(12.dp))
                                    .padding(vertical = 7.dp, horizontal = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(dayLabel, fontSize = 10.5.sp, color = pal.sec)
                                Text(weatherEmoji(d.code, true), fontSize = 16.sp)
                                Text(
                                    "${locNum(vm.lang, d.min.roundToInt())}°/${locNum(vm.lang, d.max.roundToInt())}°",
                                    fontSize = 11.2.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pal.txt
                                )
                                Text(
                                    "💧${locNum(vm.lang, d.rainProb)}${if (vm.lang == "en") "%" else "٪"}",
                                    fontSize = 10.2.sp,
                                    color = pal.pri
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IBnt(
                pal = pal,
                text = if (expanded) tr(vm.lang, "بستن جزئیات", "داخستن", "Less details")
                else tr(vm.lang, "جزئیات بیشتر و پیش‌بینی ۵ روزه", "وردەکاری و پێشبینی ٥ ڕۆژە", "5-day forecast & details"),
                modifier = Modifier.weight(1f)
            ) { expanded = !expanded }
            IBnt(pal = pal, text = "", icon = WebIcon.REFRESH) { vm.refreshWeather() }
        }
    }
}

@Composable
private fun MicroStatBox(pal: WebPalette, label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(pal.card)
            .border(1.dp, pal.brd, RoundedCornerShape(11.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.2.sp, color = pal.sec, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
    }
}

@Composable
private fun PrayerTimesCardSection(
    vm: SmartCalViewModel,
    pal: WebPalette,
    cascadeIndex: Int,
    onOpenCityPicker: () -> Unit
) {
    val times = remember(vm.lang, vm.lat, vm.lon, vm.city) {
        PrayerTimeCalculator.calculate(vm.lang, vm.lat, vm.lon, vm.city)
    }
    WebCard(pal = pal, cascadeIndex = cascadeIndex) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "🕌 ${tr(vm.lang, "اوقات شرعی امروز", "کاتەکانی نوێژی ئەمڕۆ", "Today's Prayer Times")}",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pal.txt
            )
            Text(
                text = "📍 ${OccasionsCatalog.translateCity(vm.city, vm.lang)}",
                fontSize = 11.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = pal.pri,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .clickable { onOpenCityPicker() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        times.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (name, time) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.sub)
                            .border(1.dp, pal.brd, RoundedCornerShape(12.dp))
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(name, fontSize = 11.2.sp, color = pal.sec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(time, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MainCalendarGridCard(
    vm: SmartCalViewModel,
    pal: WebPalette,
    isRtl: Boolean,
    noteDays: Set<String>,
    cascadeIndex: Int,
    onOpenJumpSheet: () -> Unit,
    onHaptic: () -> Unit
) {
    val calTypeBadge = when (vm.calType) {
        "kurdish" -> tr(vm.lang, "کوردی", "کوردی", "KU")
        "gregorian" -> tr(vm.lang, "میلادی", "زایینی", "EN")
        else -> tr(vm.lang, "شمسی", "هەتاوی", "FA")
    }
    var swipeDragAccum by remember { mutableFloatStateOf(0f) }

    WebCard(pal = pal, pad = 12, cascadeIndex = cascadeIndex) {
        // Top Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Seg(
                pal = pal,
                options = listOf(
                    tr(vm.lang, "ماهانه", "مانگانە", "Monthly"),
                    tr(vm.lang, "سالانه", "ساڵانە", "Yearly")
                ),
                selected = if (vm.calModeYear) 1 else 0
            ) { vm.setCalendarModeYear(it == 1) }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                IBnt(pal = pal, text = calTypeBadge, icon = WebIcon.CYCLE_CAL) { vm.cycleCalType() }
                AnimatedVisibility(
                    visible = !vm.isViewingToday(),
                    enter = fadeIn(tween(180)) + scaleIn(spring(0.7f, 400f), initialScale = 0.85f),
                    exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.85f)
                ) {
                    IBnt(
                        pal = pal,
                        text = tr(vm.lang, "امروز", "ئەمڕۆ", "Today"),
                        primary = true,
                        icon = WebIcon.UNDO
                    ) { vm.goToday() }
                }
                IBnt(
                    pal = pal,
                    text = if (vm.fullscreenCal) tr(vm.lang, "خروج", "دەرچوون", "Exit") else "",
                    icon = WebIcon.EXPAND
                ) { vm.setFullscreen(!vm.fullscreenCal) }
            }
        }

        // Month / Year Header (.mhead)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IBnt(pal, "", icon = if (isRtl) WebIcon.CHEV_RIGHT else WebIcon.CHEV_LEFT) {
                onHaptic()
                vm.shiftCalendarPeriod(-1)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenJumpSheet() }
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                val primaryTitle = if (vm.calModeYear) {
                    when (vm.calType) {
                        "kurdish" -> locYear(vm.lang, vm.viewYear + KurdishCalendar.YEAR_OFFSET)
                        "gregorian" -> locYear(vm.lang, vm.viewYear)
                        else -> locYear(vm.lang, vm.viewYear)
                    }
                } else {
                    when (vm.calType) {
                        "kurdish" -> "${kurdishMonth(vm.lang, vm.viewMonth)} ${locYear(vm.lang, vm.viewYear + KurdishCalendar.YEAR_OFFSET)}"
                        "gregorian" -> "${gregorianMonth(vm.lang, vm.viewMonth)} ${locDigits(vm.lang, vm.viewYear.toString())}"
                        else -> "${jalaliMonth(vm.lang, vm.viewMonth)} ${locYear(vm.lang, vm.viewYear)}"
                    }
                }
                Text(primaryTitle, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)

                if (!vm.calModeYear) {
                    val subTitle = when (vm.calType) {
                        "gregorian" -> {
                            val jStart = JalaliHelper.gregorianToJalali(vm.viewYear, vm.viewMonth, 1)
                            val jEnd = JalaliHelper.gregorianToJalali(
                                vm.viewYear,
                                vm.viewMonth,
                                JalaliHelper.gregorianMonthLength(vm.viewYear, vm.viewMonth)
                            )
                            val jmStr = if (jStart.month == jEnd.month) jalaliMonth(vm.lang, jStart.month)
                            else "${jalaliMonth(vm.lang, jStart.month)} - ${jalaliMonth(vm.lang, jEnd.month)}"
                            "$jmStr ${locYear(vm.lang, jEnd.year)} • ${kurdishMonth(vm.lang, jEnd.month)} ${locYear(vm.lang, jEnd.year + 1321)}"
                        }
                        "kurdish" -> {
                            val g1 = JalaliHelper.jalaliToGregorian(vm.viewYear, vm.viewMonth, 1)
                            "${jalaliMonth(vm.lang, vm.viewMonth)} ${locYear(vm.lang, vm.viewYear)} • ${gregorianMonth(vm.lang, g1.month)} ${locDigits(vm.lang, g1.year.toString())}"
                        }
                        else -> {
                            val g1 = JalaliHelper.jalaliToGregorian(vm.viewYear, vm.viewMonth, 1)
                            val g2 = JalaliHelper.jalaliToGregorian(vm.viewYear, vm.viewMonth, JalaliHelper.jalaliMonthLength(vm.viewYear, vm.viewMonth))
                            val gmSpan = if (g1.month == g2.month) gregorianMonth(vm.lang, g1.month)
                            else "${gregorianMonth(vm.lang, g1.month)} - ${gregorianMonth(vm.lang, g2.month)}"
                            "$gmSpan ${locDigits(vm.lang, g2.year.toString())} • ${kurdishMonth(vm.lang, vm.viewMonth)} ${locYear(vm.lang, vm.viewYear + 1321)}"
                        }
                    }
                    Text(subTitle, fontSize = 11.5.sp, color = pal.sec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            IBnt(pal, "", icon = if (isRtl) WebIcon.CHEV_LEFT else WebIcon.CHEV_RIGHT) {
                onHaptic()
                vm.shiftCalendarPeriod(1)
            }
        }

        if (vm.calModeYear) {
            YearlyOverviewGrid(vm = vm, pal = pal)
        } else {
            // Weekday Headers rotated by vm.firstDay (0=Sat, 1=Sun, 2=Mon)
            val baseWd = weekdayShort(vm.lang)
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val satIdx = (vm.firstDay + col) % 7
                    val isWknd = satIdx in vm.weekends
                    Text(
                        text = baseWd[satIdx],
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 4.dp),
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isWknd) pal.hol else pal.sec
                    )
                }
            }

            // Animated & Swipeable Month Grid
            val periodState = Triple(vm.calType, vm.viewYear, vm.viewMonth)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(isRtl, vm.calType) {
                        detectHorizontalDragGestures(
                            onDragStart = { swipeDragAccum = 0f },
                            onHorizontalDrag = { _, dragAmount -> swipeDragAccum += dragAmount },
                            onDragEnd = {
                                if (swipeDragAccum > 90f) {
                                    onHaptic()
                                    vm.shiftCalendarPeriod(if (isRtl) 1 else -1)
                                } else if (swipeDragAccum < -90f) {
                                    onHaptic()
                                    vm.shiftCalendarPeriod(if (isRtl) -1 else 1)
                                }
                                swipeDragAccum = 0f
                            }
                        )
                    }
            ) {
                AnimatedContent(
                    targetState = periodState,
                    transitionSpec = {
                        val sign = vm.monthAnimDir * (if (isRtl) -1 else 1)
                        (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { sign * it / 5 } +
                            fadeIn(tween(190))) togetherWith
                            (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -sign * it / 6 } +
                                fadeOut(tween(130)))
                    },
                    label = "monthGridAnim"
                ) { (animCalType, animYear, animMonth) ->
                    val (leadingBlanks, cells) = remember(animCalType, animYear, animMonth, vm.firstDay) {
                        NativeCalendarLogic.buildMonthGrid(animCalType, animYear, animMonth, vm.firstDay)
                    }
                    val slots: List<NativeCalendarLogic.GridCell?> = remember(leadingBlanks, cells) {
                        List(leadingBlanks) { null } + cells
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        slots.chunked(7).forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                week.forEach { cell ->
                                    Box(Modifier.weight(1f)) {
                                        if (cell != null) {
                                            CalendarDayCellItem(
                                                cell = cell,
                                                vm = vm,
                                                pal = pal,
                                                hasNote = "${cell.jy}-${cell.jm}-${cell.jd}" in noteDays,
                                                onClick = {
                                                    onHaptic()
                                                    vm.selectGridCell(cell)
                                                }
                                            )
                                        } else {
                                            Spacer(Modifier.height(44.dp))
                                        }
                                    }
                                }
                                repeat(7 - week.size) {
                                    Box(Modifier.weight(1f)) { Spacer(Modifier.height(44.dp)) }
                                }
                            }
                        }
                    }
                }
            }

            // Legend (.cal-legend)
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                HorizontalDivider(color = pal.brd)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LegendDotItem(pal, Color(0xFFDC2626), shape = "circle", label = tr(vm.lang, "تعطیل", "پشوو", "Holiday"))
                    LegendDotItem(pal, Color(0xFFD97706), shape = "bar", label = tr(vm.lang, "غیرحضوری", "ئۆنلاین", "Remote"))
                    LegendDotItem(pal, Color(0xFF059669), shape = "smallCircle", label = tr(vm.lang, "یادداشت", "تێبینی", "Note"))
                    LegendDotItem(pal, Color(0xFF7C3AED), shape = "diamond", label = tr(vm.lang, "مناسبت", "بۆنە", "Occasion"))
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCellItem(
    cell: NativeCalendarLogic.GridCell,
    vm: SmartCalViewModel,
    pal: WebPalette,
    hasNote: Boolean,
    onClick: () -> Unit
) {
    val today = vm.todayJalali
    val isToday = cell.jy == today.year && cell.jm == today.month && cell.jd == today.day
    val isSel = cell.jy == vm.selJy && cell.jm == vm.selJm && cell.jd == vm.selJd
    val entries = vm.entriesForDay(cell.jy, cell.jm, cell.jd)
    val isOfficialHol = entries.any { it.isHoliday }
    val isHol = isOfficialHol || (cell.weekdaySatIndex in vm.weekends)
    val isRem = !isOfficialHol && entries.any { it.isRemote }
    val hasRegularOcc = entries.any { !it.isHoliday && !it.isRemote && !it.isTraffic }

    val bg = when {
        isSel -> pal.pri
        isHol -> pal.holBg
        isRem -> pal.remBg
        isToday -> pal.priBg
        else -> Color.Transparent
    }
    val fg = when {
        isSel -> pal.onPri
        isHol -> pal.hol
        isRem -> pal.rem
        else -> pal.txt
    }
    val dayRad = when {
        isToday || isSel -> 14
        pal.ui == "minimal" -> 6
        pal.ui == "bento" -> 99
        pal.ui in listOf("ios26", "android17") -> 14
        else -> 11
    }
    val interaction = remember { MutableInteractionSource() }
    val primaryStr = if (vm.calType == "gregorian") {
        locDigits(vm.lang, cell.primaryDay.toString())
    } else {
        locNum(vm.lang, cell.primaryDay)
    }
    val secondaryStr = locDigits(vm.lang, cell.secondaryDay.toString())

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (vm.fullscreenCal) 58.dp else 48.dp)
            .zPress(interaction, pressedScale = 0.90f)
            .zedRadarPulse(color = pal.pri, active = isToday && !isSel)
            .clip(RoundedCornerShape(dayRad.dp))
            .background(bg)
            .border(
                width = when {
                    isToday -> 1.6.dp
                    pal.ui == "minimal" -> 1.dp
                    else -> 0.dp
                },
                color = when {
                    isToday -> pal.pri
                    pal.ui == "minimal" && isHol -> pal.hol
                    pal.ui == "minimal" && isRem -> pal.rem
                    else -> pal.brd
                },
                shape = RoundedCornerShape(dayRad.dp)
            )
            .clickable(interactionSource = interaction, indication = null) { onClick() }
            .padding(start = 1.dp, end = 1.dp, top = 3.dp, bottom = 0.dp)
            .semantics { contentDescription = "$primaryStr" },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 9.dp)
        ) {
            Text(
                text = primaryStr,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                lineHeight = 15.5.sp
            )
            if (vm.showG) {
                Text(
                    text = secondaryStr,
                    fontSize = 10.5.sp,
                    color = fg.copy(alpha = 0.75f),
                    lineHeight = 11.sp
                )
            }
        }
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isOfficialHol) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isSel) Color(0xFFFECACA) else Color(0xFFDC2626))
                )
            }
            if (isRem) {
                Box(
                    Modifier
                        .width(7.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isSel) Color(0xFFFDE68A) else Color(0xFFD97706))
                )
            }
            if (hasRegularOcc && !isOfficialHol && !isRem) {
                Box(
                    Modifier
                        .size(5.dp)
                        .graphicsLayer { rotationZ = 45f }
                        .clip(RoundedCornerShape(1.dp))
                        .background(if (isSel) Color(0xFFDDD6FE) else Color(0xFF7C3AED))
                )
            }
            if (hasNote) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSel) Color(0xFFA7F3D0) else Color(0xFF059669))
                )
            }
        }
    }
}

@Composable
private fun LegendDotItem(pal: WebPalette, color: Color, shape: String, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (shape) {
            "circle" -> Box(Modifier.size(9.dp).clip(CircleShape).background(color))
            "bar" -> Box(Modifier.width(12.dp).height(5.dp).clip(RoundedCornerShape(2.dp)).background(color))
            "diamond" -> Box(Modifier.size(7.dp).graphicsLayer { rotationZ = 45f }.clip(RoundedCornerShape(1.dp)).background(color))
            else -> Box(Modifier.size(5.dp).clip(CircleShape).background(color))
        }
        Text(label, fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = pal.sec, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun YearlyOverviewGrid(vm: SmartCalViewModel, pal: WebPalette) {
    val today = vm.todayJalali
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..12).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { m ->
                    val monthLabel = when (vm.calType) {
                        "kurdish" -> kurdishMonth(vm.lang, m)
                        "gregorian" -> gregorianMonth(vm.lang, m)
                        else -> jalaliMonth(vm.lang, m)
                    }
                    val (lead, cells) = NativeCalendarLogic.buildMonthGrid(vm.calType, vm.viewYear, m, vm.firstDay)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.sub)
                            .border(1.5.dp, if (m == vm.viewMonth) pal.pri else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable { vm.pickMonthFromYearView(m) }
                            .padding(horizontal = 5.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = monthLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = pal.pri,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                        )
                        (List(lead) { null } + cells).chunked(7).forEach { wk ->
                            Row(Modifier.fillMaxWidth()) {
                                wk.forEach { c ->
                                    val isT = c != null && c.jy == today.year && c.jm == today.month && c.jd == today.day
                                    val hol = c != null && ((c.weekdaySatIndex in vm.weekends) || vm.entriesForDay(c.jy, c.jm, c.jd).any { it.isHoliday })
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (isT) pal.pri else Color.Transparent)
                                            .padding(vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (c != null) {
                                            Text(
                                                text = if (vm.calType == "gregorian") locDigits(vm.lang, c.primaryDay.toString()) else locNum(vm.lang, c.primaryDay),
                                                fontSize = 9.8.sp,
                                                fontWeight = if (hol || isT) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isT -> pal.onPri
                                                    hol -> pal.hol
                                                    else -> pal.txt
                                                }
                                            )
                                        }
                                    }
                                }
                                repeat(7 - wk.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDayDetailCard(
    vm: SmartCalViewModel,
    pal: WebPalette,
    ctx: Context,
    cascadeIndex: Int,
    onQuickAddNote: () -> Unit,
    onOpenNoteTab: () -> Unit
) {
    val jy = vm.selJy
    val jm = vm.selJm
    val jd = vm.selJd
    val entries = vm.entriesForDay(jy, jm, jd)
    val g = JalaliHelper.jalaliToGregorian(jy, jm, jd)
    val ku = KurdishCalendar.fromJalali(jy, jm, jd)
    val wd = weekdaySat(vm.lang)[(NativeCalendarLogic.firstDayOffset(jy, jm) + jd - 1) % 7]

    val jalaliText = "$wd ${locNum(vm.lang, jd)} ${jalaliMonth(vm.lang, jm)} ${locYear(vm.lang, jy)}"
    val kurdishText = "${locNum(vm.lang, ku.third)} ${kurdishMonth(vm.lang, ku.second)} ${locYear(vm.lang, ku.first)}"
    val gregText = "${locNum(vm.lang, g.day)} ${gregorianMonth(vm.lang, g.month)} ${locYear(vm.lang, g.year)}"

    val dayPrayer = remember(vm.lang, vm.lat, vm.lon, vm.city, g.year, g.month, g.day) {
        val c = Calendar.getInstance().apply { set(g.year, g.month - 1, g.day, 12, 0, 0) }
        PrayerTimeCalculator.calculate(vm.lang, vm.lat, vm.lon, vm.city, c)
    }

    val isSelectedBirthday = vm.hasSavedBirth && jm == vm.birthMonth && jd == vm.birthDay
    val dayNotes = vm.notes.filter { it.dateKey == "$jy-$jm-$jd" }

    WebCard(pal = pal, cascadeIndex = cascadeIndex) {
        // Primary date + Action buttons (Add Note, Copy Jalali, Copy Gregorian, Share Briefing)
        Text(
            text = when (vm.calType) {
                "kurdish" -> "$wd $kurdishText"
                "gregorian" -> "$wd $gregText"
                else -> "$wd ${locNum(vm.lang, jd)} ${jalaliMonth(vm.lang, jm)} ${locYear(vm.lang, jy)}"
            },
            fontSize = 14.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = pal.txt
        )
        Text(
            text = "${locNum(vm.lang, jd)} ${jalaliMonth(vm.lang, jm)} ${locYear(vm.lang, jy)} • $kurdishText • $gregText",
            fontSize = 12.sp,
            color = pal.sec
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IBnt(pal = pal, text = tr(vm.lang, "یادداشت", "تێبینی", "Add Note"), primary = true, icon = WebIcon.PLUS) {
                onQuickAddNote()
            }
            IBnt(pal = pal, text = tr(vm.lang, "کپی شمسی", "کۆپی هەتاوی", "Copy Jalali"), icon = WebIcon.COPY) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("jalali_date", jalaliText))
                vm.showToast("📋 ${tr(vm.lang, "تاریخ شمسی کپی شد", "کۆپی کرا", "Jalali date copied")}")
            }
            IBnt(pal = pal, text = tr(vm.lang, "کپی میلادی", "کۆپی زایینی", "Copy Greg."), icon = WebIcon.COPY) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("gregorian_date", gregText))
                vm.showToast("📋 ${tr(vm.lang, "تاریخ میلادی کپی شد", "کۆپی کرا", "Gregorian date copied")}")
            }
            IBnt(pal = pal, text = tr(vm.lang, "اشتراک", "هاوبەش", "Share"), icon = WebIcon.SHARE) {
                val briefing = buildString {
                    appendLine("📅 $jalaliText")
                    appendLine("🏔️ $kurdishText")
                    appendLine("🌍 $gregText")
                    if (entries.isNotEmpty()) {
                        appendLine()
                        entries.forEach { e ->
                            append("• ${e.title}")
                            if (e.reason.isNotBlank()) append(" (${e.reason})")
                            appendLine()
                        }
                    }
                    vm.weatherInfo?.let { w ->
                        appendLine()
                        append("🌤️ ${OccasionsCatalog.translateCity(vm.city, vm.lang)}: ${locNum(vm.lang, w.temp.roundToInt())}° • ${weatherLabel(w.code, vm.lang)}")
                    }
                }
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, briefing.trim())
                }
                ctx.startActivity(Intent.createChooser(send, tr(vm.lang, "اشتراک‌گذاری خلاصه روز", "هاوبەشکردن", "Share day briefing")))
            }
        }

        // Birthday / Nowruz Celebration Banner
        if (isSelectedBirthday) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.priBg)
                    .border(1.dp, pal.pri.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "🎂🎉 ${tr(vm.lang, "سالروز تولد شما مبارک! بهترین آرزوها در سال جدید زندگی", "ڕۆژی لەدایکبوونت پیرۆز بێت!", "Happy Birthday! Wishing you a wonderful year ahead")}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.pri
                )
            }
        }

        // Sunrise / Solar Noon / Sunset Strip (#sunTimesBox)
        if (dayPrayer.size >= 4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(pal.sub)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("🌅 ${tr(vm.lang, "طلوع", "هەڵاتن", "Rise")}: ${dayPrayer[1].second}", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = pal.sec)
                Text("☀️ ${tr(vm.lang, "ظهر", "نیوەڕۆ", "Noon")}: ${dayPrayer[2].second}", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = pal.sec)
                Text("🌇 ${tr(vm.lang, "غروب", "ئاوابوون", "Set")}: ${dayPrayer[3].second}", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = pal.sec)
            }
        }

        // Occasions & Emergency Closures
        if (entries.isEmpty()) {
            Text(
                text = tr(vm.lang, "مناسبتی برای این روز ثبت نشده است.", "هیچ بۆنەیەک بۆ ئەم ڕۆژە نییە.", "No occasion recorded for this day."),
                fontSize = 12.5.sp,
                color = pal.sec
            )
        } else {
            entries.forEach { e ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            when {
                                e.isHoliday -> pal.holBg
                                e.isRemote -> pal.remBg
                                else -> pal.sub
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = e.title,
                            fontSize = 12.8.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                e.isHoliday -> pal.hol
                                e.isRemote -> pal.rem
                                else -> pal.txt
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (e.badge.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(pal.card.copy(alpha = 0.8f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = e.badge,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (e.isHoliday) pal.hol else pal.rem
                                )
                            }
                        }
                    }
                    if (e.reason.isNotBlank() || e.source.isNotBlank()) {
                        val sub = listOfNotNull(
                            e.reason.takeIf { it.isNotBlank() }?.let { "${tr(vm.lang, "علت", "هۆکار", "Reason")}: $it" },
                            e.source.takeIf { it.isNotBlank() }?.let { "${tr(vm.lang, "منبع", "سەرچاوە", "Source")}: $it" }
                        ).joinToString(" • ")
                        Text(sub, fontSize = 11.2.sp, color = pal.sec)
                    }
                }
            }
        }

        // Notes on selected day
        dayNotes.forEach { n ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(pal.priBg)
                    .clickable { onOpenNoteTab() }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${if (n.done) "✅" else "📝"} ${n.title}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.txt,
                    modifier = Modifier.weight(1f)
                )
                if (n.remindTimeStr.isNotBlank()) {
                    Text("⏰ ${locDigits(vm.lang, n.remindTimeStr)}", fontSize = 11.sp, color = pal.pri)
                }
            }
        }
    }
}

@Composable
private fun SmartCountdownsCard(
    vm: SmartCalViewModel,
    pal: WebPalette,
    cascadeIndex: Int
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var cEmoji by rememberSaveable { mutableStateOf("🎯") }
    var cTitle by rememberSaveable { mutableStateOf("") }
    var cDay by rememberSaveable { mutableStateOf(vm.selJd.toString()) }
    var cMon by rememberSaveable { mutableStateOf(vm.selJm.toString()) }
    var cYear by rememberSaveable { mutableStateOf(vm.selJy.toString()) }

    val today = vm.todayJalali

    data class CountdownRowModel(
        val id: Long?,
        val emoji: String,
        val title: String,
        val subtitle: String,
        val daysLeft: Int,
        val progress: Float,
        val jy: Int,
        val jm: Int,
        val jd: Int,
        val color: Color
    )

    val rows = remember(vm.lang, vm.holidayData, vm.customCountdowns, vm.hasSavedBirth, vm.birthMonth, vm.birthDay) {
        val list = mutableListOf<CountdownRowModel>()
        // 1) Next Official Holiday
        val nextHol = (1..90).firstNotNullOfOrNull { add ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, add) }
            val j = JalaliHelper.gregorianToJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            vm.entriesForDay(j.year, j.month, j.day).firstOrNull { it.isHoliday }?.let { Triple(add, j, it.title) }
        }
        if (nextHol != null) {
            list += CountdownRowModel(
                id = null,
                emoji = "🔴",
                title = tr(vm.lang, "تعطیلی رسمی بعدی", "پشووی داهاتوو", "Next Official Holiday"),
                subtitle = nextHol.third,
                daysLeft = nextHol.first,
                progress = (1f - (nextHol.first / 30f)).coerceIn(0.08f, 1f),
                jy = nextHol.second.year,
                jm = nextHol.second.month,
                jd = nextHol.second.day,
                color = pal.hol
            )
        }
        // 2) Yalda (30 Azar)
        val yaldaYear = if (today.month < 9 || (today.month == 9 && today.day <= 30)) today.year else today.year + 1
        val daysToYalda = ExactAgeCalculator.daysBetweenJalali(today.year, today.month, today.day, yaldaYear, 9, 30).toInt()
        if (daysToYalda in 0..120) {
            list += CountdownRowModel(
                id = null,
                emoji = "🍉",
                title = tr(vm.lang, "شب یلدا (چله)", "شەوی یەڵدا", "Yalda Night"),
                subtitle = "${locNum(vm.lang, 30)} ${jalaliMonth(vm.lang, 9)} ${locYear(vm.lang, yaldaYear)}",
                daysLeft = daysToYalda,
                progress = (1f - (daysToYalda / 120f)).coerceIn(0.08f, 1f),
                jy = yaldaYear,
                jm = 9,
                jd = 30,
                color = Color(0xFFE11D48)
            )
        }
        // 3) Nowruz (1 Farvardin)
        val nowruzYear = if (today.month == 1 && today.day == 1) today.year else today.year + 1
        val dNowruz = daysUntilNowruz()
        list += CountdownRowModel(
            id = null,
            emoji = "🌸",
            title = tr(vm.lang, "تحویل سال نو و نوروز", "نەورۆز و ساڵی نوێ", "Nowruz New Year"),
            subtitle = "${locNum(vm.lang, 1)} ${jalaliMonth(vm.lang, 1)} ${locYear(vm.lang, nowruzYear)}",
            daysLeft = dNowruz,
            progress = (1f - (dNowruz / 365f)).coerceIn(0.06f, 1f),
            jy = nowruzYear,
            jm = 1,
            jd = 1,
            color = pal.grn
        )
        // 4) User's Birthday
        if (vm.hasSavedBirth) {
            val bNextY = if (today.month < vm.birthMonth || (today.month == vm.birthMonth && today.day <= vm.birthDay)) today.year else today.year + 1
            val bDays = ExactAgeCalculator.daysBetweenJalali(today.year, today.month, today.day, bNextY, vm.birthMonth, vm.birthDay).toInt()
            list += CountdownRowModel(
                id = null,
                emoji = "🎂",
                title = tr(vm.lang, "سالروز تولد شما", "ڕۆژی لەدایکبوونت", "Your Birthday"),
                subtitle = "${locNum(vm.lang, vm.birthDay)} ${jalaliMonth(vm.lang, vm.birthMonth)}",
                daysLeft = bDays,
                progress = (1f - (bDays / 365f)).coerceIn(0.06f, 1f),
                jy = bNextY,
                jm = vm.birthMonth,
                jd = vm.birthDay,
                color = Color(0xFFD946EF)
            )
        }
        // 5) Custom User Countdowns
        for (c in vm.customCountdowns) {
            val gTarget = JalaliHelper.jalaliToGregorian(c.jy, c.jm, c.jd)
            val gToday = JalaliHelper.jalaliToGregorian(today.year, today.month, today.day)
            val utc = TimeZone.getTimeZone("UTC")
            val tMs = Calendar.getInstance(utc).apply { clear(); set(gTarget.year, gTarget.month - 1, gTarget.day, 12, 0, 0) }.timeInMillis
            val nMs = Calendar.getInstance(utc).apply { clear(); set(gToday.year, gToday.month - 1, gToday.day, 12, 0, 0) }.timeInMillis
            val diff = ((tMs - nMs) / 86_400_000L).toInt().coerceAtLeast(0)
            list += CountdownRowModel(
                id = c.id,
                emoji = c.emoji,
                title = c.title,
                subtitle = "${locNum(vm.lang, c.jd)} ${jalaliMonth(vm.lang, c.jm)} ${locYear(vm.lang, c.jy)}",
                daysLeft = diff,
                progress = (1f - (diff / 90f)).coerceIn(0.1f, 1f),
                jy = c.jy,
                jm = c.jm,
                jd = c.jd,
                color = pal.pri
            )
        }
        list
    }

    WebCard(pal = pal, cascadeIndex = cascadeIndex) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "⏳ ${tr(vm.lang, "روزشمار رویدادها و اهداف", "ژماردنەوەی بۆنەکان", "Smart Event Countdowns")}",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.txt
                )
                Text(
                    text = tr(vm.lang, "لمس هر کارت برای پرش به تاریخ در تقویم", "گرتە بکە بۆ بازدان بۆ بەروار", "Tap any card to jump to its date"),
                    fontSize = 11.2.sp,
                    color = pal.sec
                )
            }
            IBnt(pal = pal, text = tr(vm.lang, "روزشمار", "زیادکردن", "Add"), primary = adding, icon = WebIcon.PLUS) {
                adding = !adding
            }
        }

        AnimatedVisibility(visible = adding) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.sub)
                    .border(1.dp, pal.brd, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("🎯", "✈️", "💍", "🎓", "🏆", "🎂").forEach { em ->
                        FChip(pal, em, cEmoji == em) { cEmoji = em }
                    }
                }
                WebField(pal, cTitle, { cTitle = it }, tr(vm.lang, "عنوان روزشمار (سفر، آزمون...)", "ناونیشان", "Event title"), Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WebField(pal, cDay, { cDay = it.filter { ch -> ch.isDigit() }.take(2) }, tr(vm.lang, "روز", "ڕۆژ", "Day"), Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    WebField(pal, cMon, { cMon = it.filter { ch -> ch.isDigit() }.take(2) }, tr(vm.lang, "ماه", "مانگ", "Month"), Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    WebField(pal, cYear, { cYear = it.filter { ch -> ch.isDigit() }.take(4) }, tr(vm.lang, "سال شمسی", "ساڵ", "Year"), Modifier.weight(1.2f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                IBnt(pal, tr(vm.lang, "ثبت روزشمار شخصی", "تۆمارکردن", "Save countdown"), Modifier.fillMaxWidth(), primary = true) {
                    val y = cYear.toIntOrNull() ?: today.year
                    val m = cMon.toIntOrNull() ?: today.month
                    val d = cDay.toIntOrNull() ?: today.day
                    if (cTitle.isNotBlank()) {
                        vm.addCustomCountdown(cTitle, cEmoji, y, m, d)
                        cTitle = ""
                        adding = false
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { r ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(pal.sub)
                        .clickable { vm.jumpToJalali(r.jy, r.jm, r.jd) }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${r.emoji} ${r.title}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                            Text(r.subtitle, fontSize = 11.sp, color = pal.sec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (r.daysLeft == 0) tr(vm.lang, "امروز! 🎉", "ئەمڕۆ! 🎉", "Today! 🎉")
                                else "${locNum(vm.lang, r.daysLeft)} ${tr(vm.lang, "روز", "ڕۆژ", "days")}",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = r.color
                            )
                            if (r.id != null) {
                                Text(
                                    text = "✕",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pal.hol,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { vm.removeCustomCountdown(r.id) }
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.5.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(pal.brd)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(r.progress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(r.color)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthEventsCard(
    vm: SmartCalViewModel,
    pal: WebPalette,
    cascadeIndex: Int,
    onOpenCountrySheet: () -> Unit
) {
    val activeCountry = OccasionsCatalog.countries.firstOrNull { it.code == vm.countryCode }
        ?: OccasionsCatalog.countries.first()

    val (_, monthCells) = remember(vm.calType, vm.viewYear, vm.viewMonth, vm.firstDay) {
        NativeCalendarLogic.buildMonthGrid(vm.calType, vm.viewYear, vm.viewMonth, vm.firstDay)
    }
    val monthEntries = remember(
        monthCells, vm.holidayData, vm.lang, vm.calType, vm.city,
        vm.showWorldDays, vm.showOccasions, vm.countryCode
    ) {
        monthCells.flatMap { cell ->
            vm.entriesForDay(cell.jy, cell.jm, cell.jd).map { cell to it }
        }
    }

    WebCard(pal = pal, cascadeIndex = cascadeIndex) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr(vm.lang, "مناسبت‌ها و تعطیلات این ماه", "بۆنەکانی ئەم مانگە", "This Month's Occasions"),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = pal.txt,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                IBnt(pal = pal, text = activeCountry.label(vm.lang), icon = WebIcon.GLOBE) {
                    onOpenCountrySheet()
                }
                IBnt(pal = pal, text = "", icon = WebIcon.REFRESH) {
                    vm.refreshHolidaysOnline { ok ->
                        vm.showToast(
                            if (ok) tr(vm.lang, "تقویم رسمی و اضطراری بروز شد ✅", "نوێ کرایەوە ✅", "Holidays synced ✅")
                            else tr(vm.lang, "مناسبت‌های آفلاین فعال است", "ئۆفلاین چالاکە", "Using offline occasions")
                        )
                    }
                }
            }
        }

        // Filter Chips matching web (#monthEvCard filters)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FChip(
                pal = pal,
                text = "📌 ${tr(vm.lang, "مناسبت‌های ملی", "بۆنەکان", "National Occasions")}",
                active = vm.showOccasions
            ) { vm.updateToggles(newShowOccasions = !vm.showOccasions) }
            FChip(
                pal = pal,
                text = "🌐 ${tr(vm.lang, "روزهای جهانی", "ڕۆژە جیهانییەکان", "World Days")}",
                active = vm.showWorldDays
            ) { vm.updateToggles(newShowWorldDays = !vm.showWorldDays) }
        }

        if (monthEntries.isEmpty()) {
            Text(
                text = tr(vm.lang, "مناسبتی با فیلتر فعلی در این ماه یافت نشد.", "هیچ بۆنەیەک نییە.", "No occasions match current filters."),
                fontSize = 12.5.sp,
                color = pal.sec
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                monthEntries.forEach { (cell, e) ->
                    val dateChip = when (vm.calType) {
                        "kurdish" -> "${locNum(vm.lang, cell.jd)} ${kurdishMonth(vm.lang, cell.jm)}"
                        "gregorian" -> "${cell.gd} ${gregorianMonth(vm.lang, cell.gm)}"
                        else -> "${locNum(vm.lang, cell.jd)} ${jalaliMonth(vm.lang, cell.jm)}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (e.isHoliday) pal.holBg else if (e.isRemote) pal.remBg else pal.sub)
                            .clickable { vm.selectGridCell(cell) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateChip,
                            fontSize = 11.8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                e.isHoliday -> pal.hol
                                e.isRemote -> pal.rem
                                else -> pal.pri
                            }
                        )
                        Text(
                            text = e.title,
                            fontSize = 12.5.sp,
                            color = pal.txt,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
