package com.smartcal.app

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NotesScreen(
    vm: SmartCalViewModel,
    pal: WebPalette,
    onOpenNoteModal: (NoteItem?) -> Unit
) {
    val ctx = LocalContext.current
    val today = vm.todayJalali
    var studioTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Focus Pomodoro, 1 = 7-Day Habits
    var filterIdx by rememberSaveable { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    var quickTitle by rememberSaveable { mutableStateOf("") }

    val allNotes = vm.notes
    val doneCount = allNotes.count { it.done }
    val progressFrac = if (allNotes.isEmpty()) 0f else doneCount.toFloat() / allNotes.size.toFloat()
    val animProg by animateFloatAsState(progressFrac, spring(0.8f, 320f), label = "notesProg")

    val selDateKey = "${vm.selJy}-${vm.selJm}-${vm.selJd}"
    val monthPrefix = "${vm.selJy}-${vm.selJm}-"

    val filteredNotes = remember(allNotes, filterIdx, search, selDateKey, monthPrefix) {
        allNotes
            .filter { n ->
                val matchesSearch = search.isBlank() ||
                    n.title.contains(search, ignoreCase = true) ||
                    n.body.contains(search, ignoreCase = true)
                val matchesFilter = when (filterIdx) {
                    1 -> n.pinned
                    2 -> n.priority == 2
                    3 -> n.reminderAt > 0L || n.remindDayBefore
                    4 -> !n.done
                    5 -> n.done
                    6 -> n.dateKey == selDateKey
                    7 -> n.dateKey.startsWith(monthPrefix)
                    else -> true
                }
                matchesSearch && matchesFilter
            }
            .sortedWith(
                compareByDescending<NoteItem> { it.pinned }
                    .thenBy { it.done }
                    .thenByDescending { it.priority }
                    .thenByDescending { it.id }
            )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // 1) Studio Header + Productivity Progress Bar
        item(key = "notes_header", contentType = "notes_head") {
            WebCard(pal = pal, cascadeIndex = 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "📒 ${tr(vm.lang, "استودیو هوشمند یادداشت و وظایف", "ستۆدیۆی تێبینی و ئەرکەکان", "Smart Notes & Tasks Studio")}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pal.txt
                        )
                        Text(
                            text = tr(vm.lang, "یادداشت‌ها، چک‌لیست‌ها، پومودورو و عادت‌ها", "تێبینی، چێکلیست و تەرکیز", "Notes, checklists, Pomodoro & habits"),
                            fontSize = 11.8.sp,
                            color = pal.sec
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        IBnt(pal = pal, text = tr(vm.lang, "خروجی", "هەناردن", "Export"), icon = WebIcon.DOWNLOAD) {
                            val ics = NotesStore.exportIcs(allNotes)
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/calendar"
                                putExtra(Intent.EXTRA_SUBJECT, "SmartCal-Notes.ics")
                                putExtra(Intent.EXTRA_TEXT, ics)
                            }
                            ctx.startActivity(Intent.createChooser(send, tr(vm.lang, "خروجی تقویم (.ics)", "هەناردنی .ics", "Export .ics")))
                        }
                        IBnt(pal = pal, text = tr(vm.lang, "یادداشت جدید", "نوێ", "New Note"), primary = true, icon = WebIcon.PLUS) {
                            onOpenNoteModal(null)
                        }
                    }
                }

                // Productivity Progress Bar (#notesProgBar)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.sub)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "📊 ${tr(vm.lang, "پیشرفت انجام کارها", "پێشکەوتنی کارەکان", "Task Completion")}",
                            fontSize = 11.8.sp,
                            fontWeight = FontWeight.Bold,
                            color = pal.txt
                        )
                        Text(
                            text = "${locNum(vm.lang, doneCount)} / ${locNum(vm.lang, allNotes.size)} (${locNum(vm.lang, (progressFrac * 100).roundToInt())}${if (vm.lang == "en") "%" else "٪"})",
                            fontSize = 11.8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pal.pri
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(pal.brd)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animProg.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(pal.grn)
                        )
                    }
                }
            }
        }

        // 2) Focus Pomodoro (with Offline Soundscapes) + Multi-Habit 7-Day Streak Studio
        item(key = "focus_habit_studio", contentType = "focus_habit") {
            WebCard(pal = pal, cascadeIndex = 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚡ ${tr(vm.lang, "استودیو تمرکز و عادت‌ها", "ستۆدیۆی تەرکیز و خووەکان", "Focus & Habits Studio")}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.txt
                    )
                    Seg(
                        pal = pal,
                        options = listOf(
                            "⏱️ ${tr(vm.lang, "تمرکز", "تەرکیز", "Focus")}",
                            "🔥 ${tr(vm.lang, "عادت‌ها", "خووەکان", "Habits")}"
                        ),
                        selected = studioTab
                    ) { studioTab = it }
                }

                if (studioTab == 0) {
                    PomodoroSubSection(vm = vm, pal = pal)
                } else {
                    HabitsSubSection(vm = vm, pal = pal)
                }
            }
        }

        // 3) Recurring Reminders & Installments Card
        item(key = "recurring_card", contentType = "recurring") {
            RecurringRemindersCard(vm = vm, pal = pal, cascadeIndex = 2)
        }

        // 4) Quick Smart Entry + Templates + Search + 8 Filter Chips
        item(key = "quick_entry_filters", contentType = "notes_filters") {
            WebCard(pal = pal, cascadeIndex = 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    WebField(
                        pal = pal,
                        value = quickTitle,
                        onChange = { quickTitle = it },
                        label = "⚡ ${tr(vm.lang, "ثبت سریع کار برای امروز...", "تۆماری خێرا...", "Quick add task for today...")}",
                        modifier = Modifier.weight(1f)
                    )
                    IBnt(pal = pal, text = tr(vm.lang, "ثبت", "تۆمار", "Add"), primary = true, icon = WebIcon.PLUS) {
                        if (quickTitle.isNotBlank()) {
                            vm.saveOrUpdateNote(
                                NoteItem(
                                    id = System.currentTimeMillis(),
                                    title = quickTitle.trim(),
                                    body = "",
                                    dateKey = "${today.year}-${today.month}-${today.day}",
                                    reminderAt = 0L
                                ),
                                isEdit = false
                            )
                            quickTitle = ""
                        }
                    }
                    IBnt(pal = pal, text = if (vm.aiBusy) "⏳" else "✨ AI", primary = false) {
                        if (quickTitle.isNotBlank()) {
                            vm.addQuickNoteAI(quickTitle) { quickTitle = "" }
                        }
                    }
                }

                // 4 Quick Templates matching web
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val templates = listOf(
                        Triple("🛒 ${tr(vm.lang, "لیست خرید", "لیستی کڕین", "Shopping")}", "shopping", "- [ ] "),
                        Triple("📞 ${tr(vm.lang, "تماس مهم", "پەیوەندی گرنگ", "Call")}", "work", ""),
                        Triple("💊 ${tr(vm.lang, "دارو / سلامت", "دەرمان", "Health")}", "urgent", ""),
                        Triple("💡 ${tr(vm.lang, "ایده جدید", "بیرۆکەی نوێ", "Idea")}", "personal", "")
                    )
                    templates.forEach { (label, cat, bodyPref) ->
                        FChip(pal, label, active = false) {
                            onOpenNoteModal(
                                NoteItem(
                                    id = 0L,
                                    title = label.substringAfter(" "),
                                    body = bodyPref,
                                    dateKey = selDateKey,
                                    reminderAt = 0L,
                                    category = cat,
                                    priority = if (cat == "urgent") 2 else 0
                                )
                            )
                        }
                    }
                }

                WebField(
                    pal = pal,
                    value = search,
                    onChange = { search = it },
                    label = "🔍 ${tr(vm.lang, "جستجو در عنوان و متن یادداشت‌ها...", "گەڕان لە تێبینییەکان...", "Search notes...")}",
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        tr(vm.lang, "همه", "هەموو", "All"),
                        "📌 ${tr(vm.lang, "سنجاق‌شده", "دەرزیلێدراو", "Pinned")}",
                        "🔥 ${tr(vm.lang, "فوری", "بەپەلە", "High Priority")}",
                        "⏰ ${tr(vm.lang, "دارای هشدار", "بیرخستنەوە", "Reminders")}",
                        "⏳ ${tr(vm.lang, "در جریان", "لە کاردا", "Open")}",
                        "✅ ${tr(vm.lang, "انجام‌شده", "ئەنجامدراو", "Completed")}",
                        "📅 ${tr(vm.lang, "روز انتخابی", "ڕۆژی هەڵبژێردراو", "Selected Day")}",
                        "🗓️ ${tr(vm.lang, "این ماه", "ئەم مانگە", "This Month")}"
                    ).forEachIndexed { idx, lbl ->
                        FChip(pal, lbl, filterIdx == idx) { filterIdx = idx }
                    }
                }
            }
        }

        // 5) Notes Feed (with primitive key & contentType per lazy-layouts skill!)
        if (filteredNotes.isEmpty()) {
            item(key = "notes_empty", contentType = "empty") {
                WebCard(pal = pal, cascadeIndex = 4) {
                    Text(
                        text = tr(vm.lang, "یادداشتی در این بخش وجود ندارد.", "هیچ تێبینییەک لێرە نییە.", "No notes match the current filter."),
                        fontSize = 13.sp,
                        color = pal.sec
                    )
                }
            }
        } else {
            items(
                items = filteredNotes,
                key = { it.id },
                contentType = { "note_card" }
            ) { note ->
                RichNoteItemCard(
                    note = note,
                    vm = vm,
                    pal = pal,
                    ctx = ctx,
                    onEdit = { onOpenNoteModal(note) }
                )
            }
        }
    }
}

@Composable
private fun PomodoroSubSection(vm: SmartCalViewModel, pal: WebPalette) {
    val totalSec = (vm.pomoPresetMin * 60).coerceAtLeast(1)
    val frac = (vm.pomoRemainingSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
    val ringSweep by animateFloatAsState(frac * 360f, spring(0.85f, 300f), label = "pomoSweep")

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Circular SVG/Canvas Progress Ring + ZedSecure Radar Halo when running
        Box(
            modifier = Modifier
                .size(138.dp)
                .zedRadarPulse(color = pal.pri, active = vm.pomoRunning)
                .drawWithCache {
                    val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                    val pad = 10.dp.toPx()
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val tl = Offset(pad, pad)
                    onDrawBehind {
                        drawArc(
                            color = pal.brd,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = stroke
                        )
                        drawArc(
                            color = pal.pri,
                            startAngle = -90f,
                            sweepAngle = ringSweep,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = stroke
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = locDigits(
                        vm.lang,
                        String.format(Locale.US, "%02d:%02d", vm.pomoRemainingSec / 60, vm.pomoRemainingSec % 60)
                    ),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = pal.pri
                )
                Text(
                    text = "🔥 ${tr(vm.lang, "امروز", "ئەمڕۆ", "Today")}: ${locNum(vm.lang, vm.pomoCompletedToday)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pal.sec
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FChip(pal, "🎯 ${locNum(vm.lang, 25)}m", vm.pomoPresetMin == 25) { vm.selectPomodoroPreset(25) }
            FChip(pal, "☕ ${locNum(vm.lang, 5)}m", vm.pomoPresetMin == 5) { vm.selectPomodoroPreset(5) }
            FChip(pal, "🌿 ${locNum(vm.lang, 15)}m", vm.pomoPresetMin == 15) { vm.selectPomodoroPreset(15) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            IBnt(
                pal = pal,
                text = if (vm.pomoRunning) "⏸ ${tr(vm.lang, "توقف تمرکز", "وەستان", "Pause")}"
                else "▶ ${tr(vm.lang, "شروع تمرکز", "دەستپێکردن", "Start Focus")}",
                modifier = Modifier.weight(1f),
                primary = true
            ) { vm.togglePomodoro() }
            IBnt(pal = pal, text = tr(vm.lang, "بازنشانی", "سەرلەنوێ", "Reset"), icon = WebIcon.UNDO) {
                vm.resetPomodoro()
            }
        }

        // Offline Synthesized Ambient Focus Soundscape Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(pal.sub)
                .padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "🎧 ${tr(vm.lang, "صدای محیطی تمرکز (کاملاً آفلاین)", "دەنگی ژینگەیی تەرکیز (ئۆفلاین)", "Offline Ambient Soundscape")}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = pal.sec
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "off" to "🔇 ${tr(vm.lang, "خاموش", "بێدەنگ", "Off")}",
                    "rain" to "🌧️ ${tr(vm.lang, "باران ملایم", "باران", "Soft Rain")}",
                    "waves" to "🌊 ${tr(vm.lang, "موج دریا", "شەپۆلی دەریا", "Ocean Waves")}",
                    "brown" to "🧘 ${tr(vm.lang, "نویز عمیق", "دەنگی قووڵ", "Deep Focus")}"
                ).forEach { (mode, lbl) ->
                    FChip(pal, lbl, vm.ambientSound == mode) { vm.setAmbientSoundMode(mode) }
                }
            }
        }
    }
}

@Composable
private fun HabitsSubSection(vm: SmartCalViewModel, pal: WebPalette) {
    var hEmoji by rememberSaveable { mutableStateOf("🔥") }
    var hTitle by rememberSaveable { mutableStateOf("") }

    // Last 7 Jalali days (oldest -> today)
    val last7Days = remember(vm.todayJalali) {
        (6 downTo 0).map { back ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -back) }
            val j = JalaliHelper.gregorianToJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            Triple("${j.year}-${j.month}-${j.day}", j.day, c.get(Calendar.DAY_OF_WEEK) % 7)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("🔥", "💧", "📚", "🧘").forEach { em ->
                    FChip(pal, em, hEmoji == em) { hEmoji = em }
                }
            }
            WebField(
                pal = pal,
                value = hTitle,
                onChange = { hTitle = it },
                label = tr(vm.lang, "عادت جدید...", "خووی نوێ...", "New habit..."),
                modifier = Modifier.weight(1f)
            )
            IBnt(pal = pal, text = "", primary = true, icon = WebIcon.PLUS) {
                if (hTitle.isNotBlank()) {
                    vm.addHabit(hEmoji, hTitle)
                    hTitle = ""
                }
            }
        }

        vm.habits.forEach { habit ->
            // Calculate current streak backwards from today
            val streak = remember(habit.completedDays, vm.todayJalali) {
                var count = 0
                for (back in 0..365) {
                    val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -back) }
                    val j = JalaliHelper.gregorianToJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
                    val k = "${j.year}-${j.month}-${j.day}"
                    if (k in habit.completedDays) count++
                    else if (back > 0) break
                }
                count
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(pal.sub)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${habit.emoji} ${habit.title(vm.lang)}",
                        fontSize = 12.8.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.txt,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "🔥 ${locNum(vm.lang, streak)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pal.pri
                        )
                        Text(
                            text = "✕",
                            fontSize = 11.5.sp,
                            color = pal.sec,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { vm.removeHabit(habit.id) }
                                .padding(3.dp)
                        )
                    }
                }

                // 7-Day Interactive Dot Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val wdShort = weekdayShort(vm.lang)
                    last7Days.forEach { (dKey, dNum, wdSat) ->
                        val done = dKey in habit.completedDays
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (done) pal.pri else pal.card)
                                .border(1.dp, if (done) pal.pri else pal.brd, RoundedCornerShape(10.dp))
                                .clickable { vm.toggleHabitDay(habit.id, dKey) }
                                .padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(wdShort[wdSat], fontSize = 10.sp, color = if (done) pal.onPri.copy(alpha = 0.85f) else pal.sec)
                            Text(
                                text = locNum(vm.lang, dNum),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (done) pal.onPri else pal.txt
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecurringRemindersCard(vm: SmartCalViewModel, pal: WebPalette, cascadeIndex: Int) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var rTitle by rememberSaveable { mutableStateOf("") }
    var rAmount by rememberSaveable { mutableStateOf("") }
    var rDay by rememberSaveable { mutableStateOf(vm.todayJalali.day.toString()) }
    var rFreqIdx by rememberSaveable { mutableIntStateOf(0) } // 0=monthly, 1=weekly, 2=yearly
    val freqs = listOf("monthly", "weekly", "yearly")

    WebCard(pal = pal, cascadeIndex = cascadeIndex) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "🔁 ${tr(vm.lang, "اقساط، چک‌ها و یادآورهای تکرارشونده", "قیست و بیرخستنەوەی دووبارە", "Recurring Bills & Reminders")}",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.txt
                )
                Text(
                    text = tr(vm.lang, "یادآوری خودکار ماهانه، هفتگی و سالانه", "مانگانە، هەفتانە و ساڵانە", "Monthly, weekly & annual recurring items"),
                    fontSize = 11.2.sp,
                    color = pal.sec
                )
            }
            IBnt(pal = pal, text = tr(vm.lang, "افزودن", "زیادکردن", "Add"), primary = adding, icon = WebIcon.PLUS) {
                adding = !adding
            }
        }

        AnimatedVisibility(visible = adding) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(pal.sub)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Seg(
                    pal = pal,
                    options = listOf(
                        tr(vm.lang, "ماهانه", "مانگانە", "Monthly"),
                        tr(vm.lang, "هفتگی", "هەفتانە", "Weekly"),
                        tr(vm.lang, "سالانه", "ساڵانە", "Yearly")
                    ),
                    selected = rFreqIdx
                ) { rFreqIdx = it }
                WebField(pal, rTitle, { rTitle = it }, tr(vm.lang, "عنوان (قسط وام، اجاره، چک...)", "ناونیشان", "Title (Rent, loan...)"), Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WebField(
                        pal = pal,
                        value = rDay,
                        onChange = { rDay = toLatinDigits(it).filter { c -> c.isDigit() }.take(2) },
                        label = tr(vm.lang, "روز ماه (۱-۳۱)", "ڕۆژی مانگ", "Day (1-31)"),
                        modifier = Modifier.weight(0.9f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    WebField(
                        pal = pal,
                        value = rAmount,
                        onChange = { rAmount = toLatinDigits(it).filter { c -> c.isDigit() }.take(12) },
                        label = tr(vm.lang, "مبلغ تومان (اختیاری)", "بڕی تمەن", "Amount (opt)"),
                        modifier = Modifier.weight(1.3f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                IBnt(pal, tr(vm.lang, "ثبت یادآور دوره‌ای", "تۆمارکردن", "Save Recurring"), Modifier.fillMaxWidth(), primary = true) {
                    if (rTitle.isNotBlank()) {
                        vm.addRecurringReminder(
                            title = rTitle,
                            amountToman = rAmount.toLongOrNull() ?: 0L,
                            freq = freqs[rFreqIdx],
                            day = rDay.toIntOrNull() ?: 1,
                            month = vm.selJm
                        )
                        rTitle = ""; rAmount = ""; adding = false
                    }
                }
            }
        }

        if (vm.recurringItems.isEmpty()) {
            Text(
                text = tr(vm.lang, "مورد تکرارشونده‌ای ثبت نشده است.", "هیچ دانەیەک نییە.", "No recurring items yet."),
                fontSize = 12.sp,
                color = pal.sec
            )
        } else {
            vm.recurringItems.forEach { r ->
                val freqLbl = when (r.freq) {
                    "weekly" -> tr(vm.lang, "هفتگی", "هەفتانە", "Weekly")
                    "yearly" -> "${tr(vm.lang, "سالانه", "ساڵانە", "Yearly")} (${locNum(vm.lang, r.day)} ${jalaliMonth(vm.lang, r.month)})"
                    else -> "${tr(vm.lang, "هر ماه روز", "هەموو مانگێک ڕۆژی", "Monthly day")} ${locNum(vm.lang, r.day)}"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.sub)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.title, fontSize = 12.8.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        val amtPart = if (r.amountToman > 0) " • ${locNum(vm.lang, r.amountToman)} ${tr(vm.lang, "تومان", "تمەن", "Toman")}" else ""
                        Text(freqLbl + amtPart, fontSize = 11.2.sp, color = pal.sec)
                    }
                    Text(
                        text = "✕",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.hol,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { vm.removeRecurringReminder(r.id) }
                            .padding(4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RichNoteItemCard(
    note: NoteItem,
    vm: SmartCalViewModel,
    pal: WebPalette,
    ctx: Context,
    onEdit: () -> Unit
) {
    val priBorder = when (note.priority) {
        2 -> pal.hol
        1 -> Color(0xFFD97706)
        else -> pal.brd
    }
    val customTint = remember(note.colorHex) {
        if (note.colorHex.isBlank()) null
        else try { Color(android.graphics.Color.parseColor(note.colorHex)).copy(alpha = 0.16f) } catch (_: Exception) { null }
    }
    val catBadge = when (note.category) {
        "work" -> "💼 ${tr(vm.lang, "کاری", "کار", "Work")}"
        "finance" -> "💰 ${tr(vm.lang, "مالی", "دارایی", "Finance")}"
        "shopping" -> "🛒 ${tr(vm.lang, "خرید", "کڕین", "Shopping")}"
        "urgent" -> "🔥 ${tr(vm.lang, "مهم", "گرنگ", "Urgent")}"
        else -> "👤 ${tr(vm.lang, "شخصی", "کەسی", "Personal")}"
    }

    val lines = remember(note.body) { note.body.lines() }
    val hasChecklist = remember(lines) { lines.any { it.trimStart().startsWith("- ") } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(customTint ?: pal.card)
            .border(if (note.priority > 0) 1.6.dp else 1.dp, priBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = note.done,
                onCheckedChange = { vm.toggleNoteDone(note.id) },
                colors = CheckboxDefaults.colors(checkedColor = pal.pri)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = (if (note.pinned) "📌 " else "") + note.title,
                    fontSize = 13.8.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (note.done) pal.sec else pal.txt,
                    textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(catBadge, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = pal.pri)
                    Text("📅 ${locDigits(vm.lang, note.dateKey)}", fontSize = 11.sp, color = pal.sec)
                    if (note.reminderAt > 0 || note.remindDayBefore) {
                        Text("⏰ ${locDigits(vm.lang, note.remindTimeStr.ifBlank { "✓" })}", fontSize = 11.sp, color = pal.rem)
                    }
                }
            }
            IBnt(pal = pal, text = "", icon = WebIcon.PIN) { vm.toggleNotePinned(note.id) }
            IBnt(pal = pal, text = "", icon = WebIcon.EDIT) { onEdit() }
            IBnt(pal = pal, text = "", icon = WebIcon.TRASH) { vm.deleteNote(note.id) }
        }

        if (note.body.isNotBlank()) {
            if (hasChecklist) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(start = 8.dp)) {
                    lines.forEachIndexed { idx, ln ->
                        val trimmed = ln.trimStart()
                        if (trimmed.startsWith("- ")) {
                            val checked = trimmed.startsWith("- [x] ", ignoreCase = true)
                            val itemTxt = trimmed
                                .removePrefix("- [x] ")
                                .removePrefix("- [X] ")
                                .removePrefix("- [ ] ")
                                .removePrefix("- ")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { vm.toggleNoteChecklistLine(note.id, idx) }
                                    .padding(vertical = 3.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (checked) "☑️" else "⬜", fontSize = 13.sp)
                                Text(
                                    text = itemTxt,
                                    fontSize = 12.5.sp,
                                    color = if (checked) pal.sec else pal.txt,
                                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                )
                            }
                        } else if (trimmed.isNotEmpty()) {
                            Text(trimmed, fontSize = 12.5.sp, color = pal.sec)
                        }
                    }
                }
            } else {
                Text(
                    text = note.body,
                    fontSize = 12.5.sp,
                    color = pal.sec,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }

        // Zero-permission Google Calendar Intent Action
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                text = "📅 ${tr(vm.lang, "افزودن به تقویم گوگل", "زیادکردن بۆ ڕۆژژمێری گووگڵ", "Add to Google Calendar")}",
                fontSize = 11.2.sp,
                fontWeight = FontWeight.Bold,
                color = pal.pri,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(pal.priBg)
                    .clickable { openGoogleCalendarInsertIntent(ctx, note) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

fun openGoogleCalendarInsertIntent(ctx: Context, note: NoteItem) {
    try {
        val p = note.dateKey.split("-")
        val beginMs = if (p.size == 3) {
            val g = JalaliHelper.jalaliToGregorian(
                p[0].toIntOrNull() ?: 1405,
                (p[1].toIntOrNull() ?: 1).coerceIn(1, 12),
                (p[2].toIntOrNull() ?: 1).coerceIn(1, 31)
            )
            Calendar.getInstance().apply { set(g.year, g.month - 1, g.day, 9, 0, 0) }.timeInMillis
        } else System.currentTimeMillis()

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, note.title)
            putExtra(CalendarContract.Events.DESCRIPTION, note.body)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, beginMs + 3_600_000L)
        }
        ctx.startActivity(intent)
    } catch (_: Exception) {}
}
