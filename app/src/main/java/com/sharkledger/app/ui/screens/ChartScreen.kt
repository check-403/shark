package com.sharkledger.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.CategoryTotal
import com.sharkledger.app.data.ChartPrefs
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import com.sharkledger.app.data.ShareImage
import com.sharkledger.app.ui.BarRow
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.CHART_COLORS
import com.sharkledger.app.ui.DonutChart
import com.sharkledger.app.ui.LineChart
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.ReportCard
import com.sharkledger.app.ui.Segmented
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.monthRange
import com.sharkledger.app.ui.rememberData
import com.sharkledger.app.ui.toLocal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun ChartScreen(onBack: () -> Unit, onOpenCategory: (Long) -> Unit) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    var type by remember { mutableStateOf(ChartPrefs.type(context)) }
    var range by remember { mutableStateOf(ChartPrefs.range(context)) }
    var dim by remember { mutableStateOf(ChartPrefs.dim(context)) }
    var rankSize by remember { mutableStateOf(ChartPrefs.rankSize(context)) }
    var pickType by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    // 改动即时落盘，下次进图表页按这里的选择来
    LaunchedEffect(type, range, dim, rankSize) {
        ChartPrefs.save(context, type, range, dim, rankSize)
    }

    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val today = LocalDate.now()

    val (fromDate, toDate, labels) = remember(range, today) {
        when (range) {
            0 -> {
                val start = today.minusDays(6)
                Triple(start, today.plusDays(1), (0..6).map { "${start.plusDays(it.toLong()).monthValue}-${start.plusDays(it.toLong()).dayOfMonth}" })
            }
            1 -> {
                val ym = YearMonth.from(today)
                Triple(ym.atDay(1), ym.plusMonths(1).atDay(1), (1..ym.lengthOfMonth()).map { "$it" })
            }
            else -> {
                Triple(LocalDate.of(today.year, 1, 1), LocalDate.of(today.year + 1, 1, 1), (1..12).map { "${it}月" })
            }
        }
    }

    val fromMs = remember(fromDate) { fromDate.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val toMs = remember(toDate) { toDate.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }

    val records = rememberData(bookId, fromMs, toMs, initial = emptyList<RecordItem>()) {
        repo.recordsBetween(bookId, fromMs, toMs)
    }
    val totals = rememberData(bookId, fromMs, toMs, type, dim, initial = emptyList<CategoryTotal>()) {
        if (dim == 0) repo.categoryTotals(bookId, fromMs, toMs, type)
        else repo.labelTotals(bookId, fromMs, toMs, type)
    }

    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    fun shareMonthly() {
        if (sharing) return
        sharing = true
        scope.launch {
            val ymNow = YearMonth.now()
            val uri = withContext(Dispatchers.IO) {
                runCatching {
                    val (from, to) = monthRange(ymNow)
                    val monthSummary = repo.summary(bookId, from, to)
                    val cats = repo.categoryTotals(bookId, from, to, RecType.EXPENSE)
                    val monthRecords = repo.recordsBetween(bookId, from, to)
                    val days = monthRecords.map { toLocal(it.occurredAt).toLocalDate() }.distinct().size
                    val maxSingle = monthRecords.filter { it.type == RecType.EXPENSE }
                        .maxOfOrNull { it.amount } ?: 0L
                    val bmp = ReportCard.render(ymNow, monthSummary, cats, days, monthRecords.size, maxSingle)
                    try {
                        val stamp = LocalDateTime.now()
                            .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                        ShareImage.save(context, "sharkledger-report-$stamp.png", bmp)
                    } finally {
                        bmp.recycle()
                    }
                }.getOrNull()
            }
            sharing = false
            if (uri == null) message = "生成卡片失败，请重试" else ShareImage.share(context, uri, "分享月度账单")
        }
    }

    val values = remember(records, type, range) {
        val arr = LongArray(labels.size)
        records.filter { it.type == type && !it.excluded }.forEach { r ->
            val d = toLocal(r.occurredAt).toLocalDate()
            val idx = when (range) {
                0 -> java.time.temporal.ChronoUnit.DAYS.between(fromDate, d).toInt()
                1 -> d.dayOfMonth - 1
                else -> d.monthValue - 1
            }
            if (idx in arr.indices) arr[idx] += r.amount
        }
        arr.toList()
    }

    val total = values.sum()
    val avg = if (labels.isEmpty()) 0L else total / labels.size
    val head = when (range) { 0 -> "本周"; 1 -> "本月"; else -> "本年" }

    Column(Modifier.fillMaxSize().background(C.Bg)) {

        Column(Modifier.fillMaxWidth().background(C.Brand).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.ArrowBack, "返回", Modifier.size(21.dp), tint = C.Ink)
                }
                // 右侧有设置+分享两个按钮，左侧补一个等宽空位，"支出/收入" 才落在正中
                Spacer(Modifier.width(40.dp))
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).clickable { pickType = !pickType }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (type == RecType.EXPENSE) "支出" else "收入",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = C.Ink
                    )
                    Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(20.dp), tint = C.Ink)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(20.dp))
                        .clickable { showSettings = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Settings, "图表设置", Modifier.size(20.dp), tint = C.Ink)
                }
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(20.dp))
                        .clickable(enabled = !sharing) { shareMonthly() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (sharing) Icons.Outlined.HourglassEmpty else Icons.Outlined.IosShare,
                        "分享月报",
                        Modifier.size(20.dp),
                        tint = C.Ink
                    )
                }
            }

            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Segmented(listOf("周", "月", "年"), range, { range = it }, dark = true)
            }
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {

            Column(Modifier.fillMaxWidth().background(Color.White).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(head, fontSize = 13.sp, color = C.Ink)
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.width(18.dp).height(2.dp).background(C.Ink))
                }
                Spacer(Modifier.height(12.dp))
                Row {
                    Column {
                        Text("总${if (type == RecType.EXPENSE) "支出" else "收入"}", fontSize = 11.sp, color = C.Ink3)
                        Spacer(Modifier.height(3.dp))
                        Text(money(total), fontSize = 22.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                    Spacer(Modifier.width(32.dp))
                    Column {
                        Text("平均值", fontSize = 11.sp, color = C.Ink3)
                        Spacer(Modifier.height(3.dp))
                        Text(money(avg), fontSize = 22.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LineChart(values = values, labels = labels, color = if (type == RecType.EXPENSE) C.BrandDeep else C.Income)
            }

            Spacer(Modifier.height(10.dp))

            if (totals.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().background(Color.White).padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (dim == 0) "分类占比" else "标签占比",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = C.Ink
                        )
                        Spacer(Modifier.weight(1f))
                        DimToggle(dim) { dim = it }
                    }
                    Spacer(Modifier.height(14.dp))
                    val pctBase = if (dim == 0) total else totals.sumOf { it.total }
                    val topTotals = totals.take(5)
                    val otherSum = totals.drop(5).sumOf { it.total }
                    val donutSlices = buildList {
                        topTotals.forEachIndexed { i, t -> add(t.total to CHART_COLORS[i % CHART_COLORS.size]) }
                        if (otherSum > 0L) add(otherSum to CHART_COLORS[5 % CHART_COLORS.size])
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DonutChart(
                            slices = donutSlices,
                            centerTop = "共",
                            centerBottom = money(total),
                            modifier = Modifier.size(132.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            topTotals.forEachIndexed { i, t ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(CHART_COLORS[i % CHART_COLORS.size]))
                                    Spacer(Modifier.width(7.dp))
                                    Text(t.name, fontSize = 12.sp, color = C.Ink2, modifier = Modifier.weight(1f))
                                    Text(
                                        "${(t.total * 100 / pctBase.coerceAtLeast(1L))}%",
                                        fontSize = 12.sp,
                                        color = C.Ink3
                                    )
                                }
                            }
                            if (otherSum > 0L) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(CHART_COLORS[5 % CHART_COLORS.size]))
                                    Spacer(Modifier.width(7.dp))
                                    Text("其他", fontSize = 12.sp, color = C.Ink2, modifier = Modifier.weight(1f))
                                    Text(
                                        "${(otherSum * 100 / pctBase.coerceAtLeast(1L))}%",
                                        fontSize = 12.sp,
                                        color = C.Ink3
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(Modifier.fillMaxWidth().background(Color.White).padding(18.dp)) {
                    Text(
                        "${if (type == RecType.EXPENSE) "支出" else "收入"}${if (dim == 0) "" else "标签"}排行榜",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = C.Ink
                    )
                    Spacer(Modifier.height(8.dp))
                    totals.take(if (rankSize == 0) totals.size else rankSize).forEachIndexed { i, t ->
                        BarRow(
                            label = t.name,
                            ratio = if (total <= 0) 0f else t.total.toFloat() / total.toFloat(),
                            color = CHART_COLORS[i % CHART_COLORS.size],
                            trailing = money(t.total),
                            icon = t.icon.ifBlank { null }
                        )
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().background(Color.White).padding(20.dp)) {
                    Text(
                        "${if (type == RecType.EXPENSE) "支出" else "收入"}${if (dim == 0) "" else "标签"}排行榜",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = C.Ink
                    )
                    Spacer(Modifier.height(30.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("暂无数据", fontSize = 13.sp, color = C.Ink3)
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    message?.let { msg ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("提示") },
            text = { Text(msg, fontSize = 13.sp, color = C.Ink2) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { message = null }) {
                    Text("好", color = C.Ink)
                }
            }
        )
    }

    if (pickType) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pickType = false },
            title = { Text("图表类型") },
            text = {
                Column {
                    listOf("支出" to RecType.EXPENSE, "收入" to RecType.INCOME).forEach { (label, t) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { type = t; pickType = false }.padding(vertical = 12.dp)
                        ) {
                            Text(label, fontSize = 14.sp, color = if (type == t) C.Ink else C.Ink2)
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { pickType = false }) { Text("关闭", color = C.Ink2) }
            }
        )
    }

    if (showSettings) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("图表设置") },
            text = {
                Column {
                    ChartSettingRow(
                        "默认视图",
                        listOf("支出" to RecType.EXPENSE, "收入" to RecType.INCOME),
                        type
                    ) { type = it }
                    ChartSettingRow(
                        "默认周期",
                        listOf("周" to ChartPrefs.RANGE_WEEK, "月" to ChartPrefs.RANGE_MONTH, "年" to ChartPrefs.RANGE_YEAR),
                        range
                    ) { range = it }
                    ChartSettingRow(
                        "默认分组",
                        listOf("分类" to ChartPrefs.DIM_CATEGORY, "标签" to ChartPrefs.DIM_LABEL),
                        dim
                    ) { dim = it }
                    ChartSettingRow("排行榜条数", ChartPrefs.RANK_CHOICES, rankSize) { rankSize = it }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "只记住图表页看什么，不改动账本里的任何数据。",
                        fontSize = 11.sp,
                        color = C.Ink3
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showSettings = false }) {
                    Text("完成", color = C.Ink)
                }
            }
        )
    }
}

@Composable
private fun ChartSettingRow(
    title: String,
    options: List<Pair<String, Int>>,
    selected: Int,
    onPick: (Int) -> Unit
) {
    Column(Modifier.padding(vertical = 7.dp)) {
        Text(title, fontSize = 12.sp, color = C.Ink3)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (label, value) ->
                val on = value == selected
                Text(
                    label,
                    fontSize = 12.sp,
                    color = if (on) C.Ink else C.Ink2,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) C.Brand else C.IconCircle)
                        .clickable { onPick(value) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun DimToggle(dim: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(C.IconCircle).padding(2.dp)
    ) {
        listOf("分类", "标签").forEachIndexed { i, text ->
            val on = dim == i
            Box(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { onChange(i) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(text, fontSize = 11.sp, color = if (on) C.Ink else C.Ink3)
            }
        }
    }
}
