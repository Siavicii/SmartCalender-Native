package com.smartcal.app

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val donutColors = listOf(
    Color(0xFF2563EB), Color(0xFF16A34A), Color(0xFFF59E0B), Color(0xFFDC2626),
    Color(0xFF8B5CF6), Color(0xFF06B6D4), Color(0xFFEC4899), Color(0xFF14B8A6)
)

// ===========================================================================
// Market & 3-Tab Pro Suite Screen (#view-mkt)
// ===========================================================================

@Composable
fun MarketScreen(vm: SmartCalViewModel, pal: WebPalette) {
    var cat by rememberSaveable { mutableIntStateOf(0) } // 0=All, 1=Watchlist, 2=Metals, 3=FX
    var proTab by rememberSaveable { mutableIntStateOf(0) } // 0=Portfolio, 1=Alerts, 2=Converter

    val items = vm.marketItems
    val watchItems = remember(items, vm.watchlistIds) { items.filter { it.ico in vm.watchlistIds } }
    val metals = remember(items) { items.filter { it.cat == "gold" } }
    val fx = remember(items) { items.filter { it.cat == "fx" } }
    val tomanAssets = remember(items) { items.filter { it.price > 0 && it.ico != "ounce" && it.ico != "silver_oz" } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item(key = "mkt_layout_bar", contentType = "layout_edit") {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                FChip(pal, if (vm.layoutEditMode) tr(vm.lang, "✅ ذخیره چیدمان", "✅ پاشەکەوت", "✅ Done") else tr(vm.lang, "🔀 چیدمان کارت‌ها", "🔀 ڕێکخستنی کارتەکان", "🔀 Card layout"), vm.layoutEditMode) { vm.updateLayoutEditMode(!vm.layoutEditMode) }
                if (vm.layoutEditMode) FChip(pal, tr(vm.lang, "♻️ پیش‌فرض", "♻️ بنەڕەتی", "♻️ Reset"), false) { vm.resetCardOrder() }
            }
        }
        vm.cardOrderMkt.forEach { cardId ->
        item(key = cardId, contentType = cardId) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (vm.layoutEditMode) CardMoveBar(vm = vm, pal = pal, group = "mkt", cardId = cardId)
            when (cardId) {
            "mktRatesCard" -> {
        // 1) Live Rates Card
            WebCard(pal = pal, cascadeIndex = 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "💰 ${tr(vm.lang, "نرخ لحظه‌ای طلا، سکه و ارز", "نرخی زێڕ و دراو", "Live Gold, Coin & FX Rates")}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pal.txt
                        )
                        val src = vm.marketSourceLabel()
                        Text(
                            text = if (vm.marketLoading) tr(vm.lang, "در حال بروزرسانی نرخ لحظه‌ای...", "پەیوەندی...", "Syncing live market rates...")
                            else tr(vm.lang, "نرخ‌ها به تومان", "نرخەکان بە تومان", "Prices in Toman") + if (src.isNotEmpty()) " • $src" else "",
                            fontSize = 11.8.sp,
                            color = pal.sec
                        )
                        if (vm.marketUpdatedAtMs > 0L) {
                            val cal = java.util.Calendar.getInstance().apply { timeInMillis = vm.marketUpdatedAtMs }
                            val hh = cal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
                            val mm = cal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')
                            Text(
                                text = "🕐 ${tr(vm.lang, "آخرین بروزرسانی", "دوایین نوێکردنەوە", "Last updated")}: ${locDigits(vm.lang, "$hh:$mm")}",
                                fontSize = 11.sp,
                                color = pal.sec
                            )
                        }
                    }
                    IBnt(pal = pal, text = tr(vm.lang, "بروزرسانی", "نوێکردنەوە", "Refresh"), icon = WebIcon.REFRESH) {
                        vm.refreshMarket()
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        tr(vm.lang, "همه", "هەموو", "All"),
                        "⭐ ${tr(vm.lang, "اولویت من", "گرنگەکانم", "Watchlist")}",
                        "🪙 ${tr(vm.lang, "طلا و فلزات", "زێڕ", "Metals")}",
                        "💵 ${tr(vm.lang, "ارزها", "دراوەکان", "Currencies")}"
                    ).forEachIndexed { idx, label ->
                        FChip(pal, label, cat == idx) { cat = idx }
                    }
                }

                if (vm.marketLoading && items.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = pal.pri, modifier = Modifier.size(28.dp))
                    }
                }

                when (cat) {
                    1 -> {
                        if (watchItems.isEmpty()) {
                            Text(
                                text = tr(vm.lang, "با زدن ستاره کنار هر دارایی، آن را به اولویت‌های خود و ویجت بازار اضافه کنید.", "ئەستێرە لێبدە بۆ زیادکردن.", "Tap the star next to any asset to pin it to your watchlist & widget."),
                                fontSize = 12.5.sp,
                                color = pal.sec
                            )
                        } else {
                            watchItems.forEach { m ->
                                MarketAssetRow(vm = vm, pal = pal, item = m)
                            }
                        }
                    }
                    else -> {
                        if (cat != 3 && metals.isNotEmpty()) {
                            Text(
                                text = "🪙 ${tr(vm.lang, "بازار طلا، نقره و سکه", "بازاڕی زێڕ و سکە", "Gold, Silver & Coins")}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = pal.sec
                            )
                            metals.forEach { m -> MarketAssetRow(vm = vm, pal = pal, item = m) }
                        }
                        if (cat != 2 && fx.isNotEmpty()) {
                            Text(
                                text = "💵 ${tr(vm.lang, "نرخ ارزهای خارجی (تومان)", "نرخی دراوی بیانی", "Foreign Currencies (Toman)")}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = pal.sec
                            )
                            fx.forEach { m -> MarketAssetRow(vm = vm, pal = pal, item = m) }
                        }
                    }
                }
            }
        }

            }
            else -> {
        // 2) 3-Tab Pro Suite Card
            WebCard(pal = pal, cascadeIndex = 1) {
                Text(
                    text = "💼 ${tr(vm.lang, "استودیو حرفه‌ای مدیریت دارایی", "ئامرازە پیشەییەکانی سامان", "Pro Asset Management Suite")}",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.txt
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FChip(pal, "💼 ${tr(vm.lang, "سبد دارایی", "سبەتەی سامان", "Portfolio")}", proTab == 0) { proTab = 0 }
                    FChip(pal, "🔔 ${tr(vm.lang, "هشدار قیمت", "ئاگادارکردنەوە", "Price Alerts")}", proTab == 1) { proTab = 1 }
                    FChip(pal, "⇄ ${tr(vm.lang, "مبدل نرخ", "گۆڕەری نرخ", "Converter")}", proTab == 2) { proTab = 2 }
                }

                when (proTab) {
                    0 -> PortfolioProTab(vm = vm, pal = pal, assets = tomanAssets)
                    1 -> PriceAlertsProTab(vm = vm, pal = pal, assets = tomanAssets)
                    else -> RateConverterProTab(vm = vm, pal = pal, assets = tomanAssets)
                }
            }
            }
            }
          }
        }
        }
    }
}

@Composable
private fun MarketAssetRow(vm: SmartCalViewModel, pal: WebPalette, item: MarketItem) {
    val starred = item.ico in vm.watchlistIds
    val rad = when (pal.ui) {
        "ios26" -> 18
        "android17" -> 20
        "minimal" -> 7
        "bento" -> 18
        else -> 14
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(rad.dp))
            .background(pal.sub)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (item.ico.isNotBlank()) {
                Text(
                    text = if (starred) "★" else "☆",
                    fontSize = 16.sp,
                    color = if (starred) Color(0xFFF59E0B) else pal.sec,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { vm.toggleWatchlist(item.ico) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            Text(
                text = item.displayName(vm.lang),
                fontSize = 12.8.sp,
                fontWeight = FontWeight.Bold,
                color = pal.txt,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = locDigits(vm.lang, if (vm.lang == "en") item.value.replace("تومان", "Toman") else item.value),
                fontSize = 13.8.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pal.pri
            )
            if (item.change.isNotBlank()) {
                Text(
                    text = item.change.replace("%", "").removePrefix("~").toDoubleOrNull()?.let { locPercent(vm.lang, it, approx = item.change.startsWith("~")) }
                        ?: locDigits(vm.lang, item.change),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.change.contains("-")) pal.hol else pal.grn
                )
            }
        }
    }
}

@Composable
private fun PortfolioProTab(vm: SmartCalViewModel, pal: WebPalette, assets: List<MarketItem>) {
    var selectedIco by rememberSaveable { mutableStateOf("g18") }
    var qtyTxt by rememberSaveable { mutableStateOf("") }

    val byIco = remember(assets) { assets.associateBy { it.ico } }
    val usdRate = byIco["usd"]?.price ?: 0.0

    data class ComputedHolding(
        val ico: String,
        val name: String,
        val qty: Double,
        val valueToman: Double,
        val color: Color
    )

    val rows = remember(vm.portfolio, byIco, vm.lang) {
        vm.portfolio.mapIndexed { idx, h ->
            val meta = byIco[h.ico]
            ComputedHolding(
                ico = h.ico,
                name = meta?.displayName(vm.lang) ?: h.ico,
                qty = h.qty,
                valueToman = (meta?.price ?: 0.0) * h.qty,
                color = donutColors[idx % donutColors.size]
            )
        }.sortedByDescending { it.valueToman }
    }

    val totalToman = rows.sumOf { it.valueToman }
    val weightedDailyChg = remember(rows, byIco, totalToman) {
        if (totalToman <= 0.0) 0.0
        else {
            val sum = rows.sumOf { r ->
                val chgNum = byIco[r.ico]?.change?.replace("%", "")?.removePrefix("~")?.toDoubleOrNull() ?: 0.0
                r.valueToman * chgNum
            }
            sum / totalToman
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Donut Chart + Total Summary Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(pal.sub)
                .border(1.dp, pal.brd, RoundedCornerShape(15.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .drawWithCache {
                        val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Butt)
                        val pad = 6.dp.toPx()
                        val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                        val topLeft = Offset(pad, pad)
                        onDrawBehind {
                            if (totalToman <= 0.0 || rows.isEmpty()) {
                                drawArc(
                                    color = pal.brd,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = stroke
                                )
                            } else {
                                var start = -90f
                                for (r in rows) {
                                    val sweep = ((r.valueToman / totalToman) * 360.0).toFloat()
                                    drawArc(
                                        color = r.color,
                                        startAngle = start,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = stroke
                                    )
                                    start += sweep
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${locNum(vm.lang, rows.size)}\n${tr(vm.lang, "دارایی", "سامان", "assets")}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.sec,
                    textAlign = TextAlign.Center,
                    lineHeight = 13.sp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(tr(vm.lang, "ارزش کل سبد دارایی", "کۆی بەهای سامان", "Total Portfolio Value"), fontSize = 11.5.sp, color = pal.sec)
                Text(
                    text = "${locNum(vm.lang, totalToman.roundToLong())} ${tr(vm.lang, "تومان", "تمەن", "Toman")}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = pal.pri
                )
                val usdStr = if (usdRate > 0) "≈ \$${locDigits(vm.lang, String.format(Locale.US, "%.1f", totalToman / usdRate))}" else "≈ \$--"
                val sign = if (weightedDailyChg > 0) "+" else if (weightedDailyChg < 0) "-" else ""
                val chgStr = "$sign${locDigits(vm.lang, String.format(Locale.US, "%.2f", abs(weightedDailyChg)))}${if (vm.lang == "en") "%" else "٪"}"
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(usdStr, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                    Text(
                        text = chgStr,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (weightedDailyChg >= 0) pal.grn else pal.hol
                    )
                }
            }
        }

        // Add Asset Row
        if (assets.isNotEmpty()) {
            val currentAsset = assets.firstOrNull { it.ico == selectedIco } ?: assets.first()
            if (currentAsset.ico != selectedIco) selectedIco = currentAsset.ico

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AssetDropdownField(
                    pal = pal,
                    selectedLabel = currentAsset.displayName(vm.lang),
                    options = assets.map { it.ico to it.displayName(vm.lang) },
                    onSelect = { selectedIco = it },
                    modifier = Modifier.weight(1.3f)
                )
                WebField(
                    pal = pal,
                    value = qtyTxt,
                    onChange = { qtyTxt = toLatinDigits(it).filter { c -> c.isDigit() || c == '.' }.take(10) },
                    label = tr(vm.lang, "تعداد / گرم", "بڕ", "Qty / g"),
                    modifier = Modifier.weight(0.9f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
            IBnt(
                pal = pal,
                text = tr(vm.lang, "افزودن به سبد دارایی", "زیادکردن بۆ سبەتە", "Add to Portfolio"),
                modifier = Modifier.fillMaxWidth(),
                primary = true,
                icon = WebIcon.PLUS
            ) {
                val q = qtyTxt.toDoubleOrNull()
                if (q != null && q > 0) {
                    vm.addPortfolioHolding(selectedIco, q)
                    qtyTxt = ""
                } else {
                    vm.showToast(tr(vm.lang, "مقدار معتبر وارد کنید", "بڕی دروست بنووسە", "Enter a valid quantity"))
                }
            }
        }

        if (rows.isEmpty()) {
            Text(
                text = tr(vm.lang, "هنوز دارایی ثبت نشده است. طلا، سکه یا ارز خود را بالا اضافه کنید.", "هیچ سامانێک تۆمار نەکراوە.", "No holdings added yet."),
                fontSize = 12.sp,
                color = pal.sec
            )
        } else {
            rows.forEach { r ->
                val sharePct = if (totalToman > 0) String.format(Locale.US, "%.1f", (r.valueToman / totalToman) * 100.0) else "0.0"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.sub)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(r.color))
                        Column {
                            Text(r.name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${locDigits(vm.lang, r.qty.toString())} × • ${locDigits(vm.lang, sharePct)}%", fontSize = 11.sp, color = pal.sec)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(locNum(vm.lang, r.valueToman.roundToLong()), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
                        Text(
                            text = "✕",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = pal.hol,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { vm.removePortfolioHolding(r.ico) }
                                .padding(4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceAlertsProTab(vm: SmartCalViewModel, pal: WebPalette, assets: List<MarketItem>) {
    var selectedIco by rememberSaveable { mutableStateOf("usd") }
    var above by rememberSaveable { mutableStateOf(true) }
    var targetTxt by rememberSaveable { mutableStateOf("") }

    val byIco = remember(assets) { assets.associateBy { it.ico } }
    val cleanTarget = toLatinDigits(targetTxt).filter { it.isDigit() }.toLongOrNull() ?: 0L
    val words = remember(cleanTarget, vm.lang) { NumberToWords.convert(cleanTarget, vm.lang) }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (assets.isNotEmpty()) {
            val currentAsset = assets.firstOrNull { it.ico == selectedIco } ?: assets.first()
            if (currentAsset.ico != selectedIco) selectedIco = currentAsset.ico

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AssetDropdownField(
                    pal = pal,
                    selectedLabel = currentAsset.displayName(vm.lang),
                    options = assets.map { it.ico to it.displayName(vm.lang) },
                    onSelect = { selectedIco = it },
                    modifier = Modifier.weight(1f)
                )
                Seg(
                    pal = pal,
                    options = listOf(
                        "▲ ${tr(vm.lang, "بالاتر از", "زیاتر لە", "Above")}",
                        "▼ ${tr(vm.lang, "پایین‌تر از", "کەمتر لە", "Below")}"
                    ),
                    selected = if (above) 0 else 1
                ) { above = it == 0 }
            }

            WebField(
                pal = pal,
                value = targetTxt,
                onChange = { targetTxt = toLatinDigits(it).filter { c -> c.isDigit() }.take(13) },
                label = tr(vm.lang, "قیمت هدف (تومان)", "نرخی ئامانج (تمەن)", "Target price (Toman)"),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            if (words.isNotEmpty()) {
                Text(
                    text = "💬 $words ${tr(vm.lang, "تومان", "تمەن", "Toman")}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pal.pri
                )
            }
            IBnt(
                pal = pal,
                text = tr(vm.lang, "ثبت هشدار قیمت", "تۆمارکردنی ئاگادارکردنەوە", "Set Price Alert"),
                modifier = Modifier.fillMaxWidth(),
                primary = true,
                icon = WebIcon.BELL
            ) {
                if (cleanTarget > 0) {
                    vm.addPriceAlert(selectedIco, cleanTarget.toDouble(), above)
                    targetTxt = ""
                }
            }
        }

        if (vm.priceAlerts.isEmpty()) {
            Text(
                text = tr(vm.lang, "هشداری ثبت نشده است.", "هیچ ئاگادارکردنەوەیەک نییە.", "No price alerts set."),
                fontSize = 12.sp,
                color = pal.sec
            )
        } else {
            vm.priceAlerts.forEach { al ->
                val meta = byIco[al.ico]
                val curP = meta?.price ?: 0.0
                val hit = curP > 0 && (if (al.above) curP >= al.targetPrice else curP <= al.targetPrice)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (hit) pal.priBg else pal.sub)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(meta?.displayName(vm.lang) ?: al.ico, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                        Text(
                            text = "${if (al.above) "▲ ≥" else "▼ ≤"} ${locNum(vm.lang, al.targetPrice.roundToLong())} ${tr(vm.lang, "تومان", "تمەن", "Toman")}",
                            fontSize = 11.5.sp,
                            color = if (hit) pal.grn else pal.sec
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (hit) "✅" else "⏳",
                            fontSize = 13.sp
                        )
                        Text(
                            text = "✕",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = pal.hol,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { vm.removePriceAlert(al.id) }
                                .padding(4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RateConverterProTab(vm: SmartCalViewModel, pal: WebPalette, assets: List<MarketItem>) {
    val tomanLabel = tr(vm.lang, "تومان ایران", "تمەنی ئێرانی", "Iranian Toman")
    val convOptions = remember(assets, vm.lang) {
        listOf("toman" to tomanLabel) + assets.map { it.ico to it.displayName(vm.lang) }
    }
    var fromKey by rememberSaveable { mutableStateOf("usd") }
    var toKey by rememberSaveable { mutableStateOf("toman") }
    var amountTxt by rememberSaveable { mutableStateOf("100") }

    fun unitPriceToman(key: String): Double {
        if (key == "toman") return 1.0
        return assets.firstOrNull { it.ico == key }?.price ?: 0.0
    }

    val amt = toLatinDigits(amountTxt).toDoubleOrNull() ?: 0.0
    val fromP = unitPriceToman(fromKey)
    val toP = unitPriceToman(toKey)
    val converted = if (amt > 0 && fromP > 0 && toP > 0) (amt * fromP) / toP else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        WebField(
            pal = pal,
            value = amountTxt,
            onChange = { amountTxt = toLatinDigits(it).filter { c -> c.isDigit() || c == '.' }.take(14) },
            label = tr(vm.lang, "مقدار ورودی", "بڕ", "Amount"),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            AssetDropdownField(
                pal = pal,
                selectedLabel = convOptions.firstOrNull { it.first == fromKey }?.second ?: fromKey,
                options = convOptions,
                onSelect = { fromKey = it },
                modifier = Modifier.weight(1f)
            )
            IBnt(pal = pal, text = "", icon = WebIcon.SWAP) {
                val tmp = fromKey
                fromKey = toKey
                toKey = tmp
            }
            AssetDropdownField(
                pal = pal,
                selectedLabel = convOptions.firstOrNull { it.first == toKey }?.second ?: toKey,
                options = convOptions,
                onSelect = { toKey = it },
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(pal.priBg)
                .border(1.dp, pal.pri.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val formattedOut = if (converted <= 0.0) "—"
            else if (toKey == "toman" || converted >= 100.0) locNum(vm.lang, converted.roundToLong())
            else locDigits(vm.lang, String.format(Locale.US, "%.4f", converted))
            val targetName = convOptions.firstOrNull { it.first == toKey }?.second.orEmpty()
            Text(
                text = "≈ $formattedOut $targetName",
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pal.pri,
                textAlign = TextAlign.Center
            )
            if (toKey == "toman" && converted >= 1.0) {
                val words = NumberToWords.convert(converted.roundToLong(), vm.lang)
                if (words.isNotEmpty()) {
                    Text("$words ${tr(vm.lang, "تومان", "تمەن", "Toman")}", fontSize = 11.5.sp, color = pal.sec, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun AssetDropdownField(
    pal: WebPalette,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pal.sub)
                .border(1.dp, pal.brd, RoundedCornerShape(12.dp))
                .clickable { open = true }
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = pal.txt,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            WebSvgIcon(WebIcon.CHEV_DOWN, pal.sec, 13.dp)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.background(pal.card)
        ) {
            options.forEach { (k, label) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 12.5.sp, color = pal.txt) },
                    onClick = {
                        onSelect(k)
                        open = false
                    }
                )
            }
        }
    }
}

// ===========================================================================
// Horoscope & Daily Fal Screen (#view-fal)
// ===========================================================================

@Composable
fun FalScreen(vm: SmartCalViewModel, pal: WebPalette) {
    val today = vm.todayJalali
    var selDay by rememberSaveable(vm.birthDay) { mutableIntStateOf(vm.birthDay) }
    var selMon by rememberSaveable(vm.birthMonth) { mutableIntStateOf(vm.birthMonth) }
    var selYear by rememberSaveable(vm.birthYear) { mutableIntStateOf(vm.birthYear) }

    val chineseAnimal = remember(selYear) { ChineseZodiac.forJalaliYear(selYear) }
    val ageStats = remember(selYear, selMon, selDay, today) {
        ExactAgeCalculator.calculate(selYear, selMon, selDay, today)
    }
    val isBirthdayToday = vm.hasSavedBirth && today.month == vm.birthMonth && today.day == vm.birthDay

    val falObj = remember(vm.dailyFalText, selMon, vm.lang, vm.falNonce, today) {
        val raw = vm.dailyFalText ?: return@remember null
        try {
            val langs = JSONObject(raw).optJSONObject("langs")
            val arr = langs?.optJSONObject(vm.lang)?.optJSONArray("${selMon - 1}")
                ?: langs?.optJSONObject("fa")?.optJSONArray("${selMon - 1}")
            if (arr != null && arr.length() > 0) {
                val base = dailyFalIndex("${today.year}-${today.month}-${today.day}-$selMon", arr.length())
                arr.optJSONObject((base + vm.falNonce) % arr.length())
            } else null
        } catch (_: Exception) { null }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (isBirthdayToday) {
            item(key = "bday_surprise", contentType = "bday") {
                WebCard(pal = pal, cascadeIndex = 0) {
                    Text(
                        text = "🎂✨ ${tr(vm.lang, "تولدت مبارک! امروز روز ویژه انرژی و درخشش توست", "ڕۆژی لەدایکبوونت پیرۆز بێت!", "Happy Birthday! Today is your special day")}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = pal.pri
                    )
                }
            }
        }

        item(key = "fal_main_card", contentType = "fal") {
            WebCard(pal = pal, cascadeIndex = 1) {
                Text(
                    text = "🔮 ${tr(vm.lang, "طالع‌بینی و فال روزانه شخصی", "فالی ڕۆژانەی تایبەت", "Personalized Daily Horoscope")}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.txt
                )
                Text(
                    text = tr(vm.lang, "بر اساس تاریخ تولد، برج فلکی، نماد سال و انرژی امروز", "بەپێی ڕۆژی لەدایکبوون و وزەی ئەمڕۆ", "Based on your birthdate, solar & Chinese zodiac"),
                    fontSize = 12.sp,
                    color = pal.sec
                )

                // Clean Dropdown Selectors matching web (#falBirthRow)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(pal.sub)
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "🎂 ${tr(vm.lang, "تاریخ تولد شما (شمسی):", "ڕۆژی لەدایکبوون (هەتاوی):", "Your Birthdate (Jalali):")}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.pri
                    )
                    val maxD = JalaliHelper.jalaliMonthLength(selYear, selMon)
                    if (selDay > maxD) selDay = maxD
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssetDropdownField(
                            pal = pal,
                            selectedLabel = locNum(vm.lang, selDay),
                            options = (1..maxD).map { it.toString() to locNum(vm.lang, it) },
                            onSelect = { selDay = it.toIntOrNull() ?: 1 },
                            modifier = Modifier.weight(0.8f)
                        )
                        AssetDropdownField(
                            pal = pal,
                            selectedLabel = jalaliMonth(vm.lang, selMon),
                            options = (1..12).map { it.toString() to jalaliMonth(vm.lang, it) },
                            onSelect = { selMon = it.toIntOrNull() ?: 1 },
                            modifier = Modifier.weight(1.3f)
                        )
                        AssetDropdownField(
                            pal = pal,
                            selectedLabel = locDigits(vm.lang, selYear.toString()),
                            options = (today.year downTo 1310).map { it.toString() to locDigits(vm.lang, it.toString()) },
                            onSelect = { selYear = it.toIntOrNull() ?: 1375 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IBnt(
                        pal = pal,
                        text = tr(vm.lang, "ثبت تاریخ تولد و مشاهده طالع روزانه", "تۆمارکردن و بینینی فال", "Save Birthdate & View Horoscope"),
                        modifier = Modifier.fillMaxWidth(),
                        primary = true,
                        icon = WebIcon.SPARKLE
                    ) {
                        vm.saveBirthDate(selDay, selMon, selYear)
                    }
                }

                // 3 Badges: Solar Zodiac + Chinese Animal Zodiac + Exact Age & Next Birthday
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.priBg)
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("♈ ${zodiacName(vm.lang, selMon)}", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri, maxLines = 1)
                        Text(jalaliMonth(vm.lang, selMon), fontSize = 11.sp, color = pal.sec, maxLines = 1)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.sub)
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("${chineseAnimal.emoji} ${chineseAnimal.label(vm.lang)}", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt, maxLines = 1)
                        Text(tr(vm.lang, "نماد سال تولد", "هێمای ساڵ", "Year Symbol"), fontSize = 11.sp, color = pal.sec, maxLines = 1)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.sub)
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val yrs = ageStats?.years ?: 0
                        val remBday = ageStats?.daysUntilNextBirthday ?: 0
                        Text("${locNum(vm.lang, yrs)} ${tr(vm.lang, "سال", "ساڵ", "yrs")}", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt, maxLines = 1)
                        Text("🎂 ${locNum(vm.lang, remBday)} ${tr(vm.lang, "روز", "ڕۆژ", "d")}", fontSize = 11.sp, color = pal.sec, maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🌟 ${tr(vm.lang, "طالع روزانه شما", "فالی ئەمڕۆت", "Your Daily Reading")}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.pri
                    )
                    IBnt(pal = pal, text = tr(vm.lang, "فال جدید", "فالی نوێ", "New Reading"), icon = WebIcon.REFRESH) {
                        vm.nextFalReading()
                    }
                }

                if (falObj == null) {
                    Text(tr(vm.lang, "در حال آماده‌سازی طالع روزانه...", "چاوەڕوان بە...", "Preparing daily reading..."), fontSize = 12.5.sp, color = pal.sec)
                } else {
                    listOf(
                        Triple("general", "🌟", tr(vm.lang, "طالع عمومی امروز", "بەختی گشتی ئەمڕۆ", "General Outlook")),
                        Triple("work", "💼", tr(vm.lang, "کار و امور مالی", "کار و دارایی", "Career & Finance")),
                        Triple("emotion", "❤️", tr(vm.lang, "عشق و روابط عاطفی", "خۆشەویستی و پەیوەندی", "Love & Relationships"))
                    ).forEach { (k, ico, label) ->
                        val body = falObj.optString(k)
                        if (body.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.sub)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("$ico $label", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
                                Text(body, fontSize = 13.sp, color = pal.txt, lineHeight = 22.sp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(pal.priBg)
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(tr(vm.lang, "🍀 عدد شانس", "🍀 ژمارەی بەخت", "🍀 Lucky Number"), fontSize = 11.8.sp, color = pal.sec)
                            Text(locDigits(vm.lang, falObj.optString("lucky_num", "7")), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = pal.pri)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(pal.sub)
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(tr(vm.lang, "🎨 رنگ شانس", "🎨 ڕەنگی بەخت", "🎨 Lucky Color"), fontSize = 11.8.sp, color = pal.sec)
                            Text(falObj.optString("lucky_color", "—"), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = pal.txt)
                        }
                    }
                }
            }
        }
        item(key = "hafez_card", contentType = "hafez") {
            var roll by rememberSaveable { mutableIntStateOf(0) }
            val verses = listOf(
                "الا یا ایها الساقی ادر کاسا و ناولها / که عشق آسان نمود اول ولی افتاد مشکل‌ها",
                "صلاح کار کجا و من خراب کجا / ببین تفاوت ره کز کجاست تا به کجا",
                "دوش وقت سحر از غصه نجاتم دادند / و اندر آن ظلمت شب آب حیاتم دادند",
                "یوسف گمگشته بازآید به کنعان غم مخور / کلبه احزان شود روزی گلستان غم مخور",
                "حافظا علم و ادب ورز که در مجلس شاه / هر که را نیست ادب لایق صحبت نشود",
                "رسید مژده که ایام غم نخواهد ماند / چنان نماند و چنین نیز هم نخواهد ماند",
                "در ازل پرتو حسنت ز تجلی دم زد / عشق پیدا شد و آتش به همه عالم زد",
                "ساقیا برخیز و درده جام را / خاک بر سر کن غم ایام را"
            )
            val idx = dailyFalIndex("hafez-${today.year}-${today.month}-${today.day}", verses.size)
            WebCard(pal = pal, cascadeIndex = 2) {
                Text("📜 ${tr(vm.lang, "فال حافظ", "فاڵی حافز", "Hafez Omen")}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.txt)
                Text(verses[(idx + roll) % verses.size], fontSize = 13.5.sp, color = pal.txt, lineHeight = 22.sp)
                Text(tr(vm.lang, "دیوان حافظ (بیت برگزیده امروز)", "دیوانی حافز", "Divan of Hafez (today's verse)"), fontSize = 11.5.sp, color = pal.sec)
                IBnt(pal = pal, text = tr(vm.lang, "فال دوباره", "فاڵی دووبارە", "Draw again"), primary = true) { roll++ }
            }
        }
    }
}
