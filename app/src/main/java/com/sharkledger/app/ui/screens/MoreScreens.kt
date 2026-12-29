package com.sharkledger.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.AutoRecord
import com.sharkledger.app.data.Category
import com.sharkledger.app.data.LabelItem
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import com.sharkledger.app.ui.BarRow
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.CHART_COLORS
import com.sharkledger.app.ui.CategoryBadge
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.Segmented
import com.sharkledger.app.ui.SubPageBar
import com.sharkledger.app.ui.dayTitle
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.monthRange
import com.sharkledger.app.ui.parseAmountToCents
import com.sharkledger.app.ui.rememberData
import com.sharkledger.app.ui.timeText
import com.sharkledger.app.ui.toLocal
import com.sharkledger.app.ui.yearRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/* ---------------- 搜索 ---------------- */

@Composable
fun SearchScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    var keyword by remember { mutableStateOf("") }
    var type by remember { mutableStateOf<Int?>(null) }
    var labelFilter by remember { mutableStateOf<Long?>(null) }
    var catFilter by remember { mutableStateOf<Long?>(null) }
    var catPicker by remember { mutableStateOf(false) }

    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val allLabels = rememberData(initial = emptyList<LabelItem>()) { repo.labels() }
    val cats = rememberData(type, initial = emptyList<Category>()) { repo.categories(type) }
    val catName = cats.firstOrNull { it.id == catFilter }?.name

    LaunchedEffect(cats) {
        if (catFilter != null && cats.none { it.id == catFilter }) catFilter = null
    }

    val results = rememberData(bookId, keyword, type, labelFilter, catFilter, initial = emptyList<RecordItem>()) {
        if (keyword.isBlank() && type == null && labelFilter == null && catFilter == null) emptyList()
        else repo.search(bookId, keyword, type, catFilter, null, null, labelFilter)
    }
    val summaryTotal = remember(results, type) {
        when (type) {
            RecType.INCOME -> results.filter { it.type == RecType.INCOME }.sumOf { it.amount }
            RecType.TRANSFER -> results.filter { it.type == RecType.TRANSFER }.sumOf { it.amount }
            else -> results.filter { it.type == RecType.EXPENSE }.sumOf { it.amount }
        }
    }
    val summaryLabel = when (type) {
        RecType.INCOME -> "收入合计"
        RecType.TRANSFER -> "转账合计"
        else -> "支出合计"
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        Column(Modifier.fillMaxWidth().background(Color.White).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.ArrowBack, "返回", Modifier.size(21.dp), tint = C.Ink) }
                Row(
                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(19.dp))
                        .background(C.IconCircle).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, null, Modifier.size(17.dp), tint = C.Ink3)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (keyword.isEmpty()) {
                            Text("搜索备注、分类", fontSize = 13.sp, color = C.Ink3)
                        }
                        BasicTextField(
                            value = keyword,
                            onValueChange = { keyword = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = C.Ink),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                        )
                    }
                    if (keyword.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Close, "清除", Modifier.size(16.dp)
                                .clickable { keyword = "" }, tint = C.Ink3
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    Segmented(
                        listOf("全部", "支出", "收入", "转账"),
                        when (type) {
                            null -> 0
                            RecType.EXPENSE -> 1
                            RecType.INCOME -> 2
                            else -> 3
                        },
                        {
                            type = when (it) {
                                1 -> RecType.EXPENSE
                                2 -> RecType.INCOME
                                3 -> RecType.TRANSFER
                                else -> null
                            }
                        }
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier.height(34.dp).clip(RoundedCornerShape(17.dp))
                        .background(if (catFilter != null) C.Brand else C.IconCircle)
                        .clickable { catPicker = true }
                        .padding(start = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        catName ?: "分类",
                        fontSize = 12.sp,
                        color = if (catFilter != null) C.Ink else C.Ink2,
                        maxLines = 1
                    )
                    Icon(
                        Icons.Outlined.ArrowDropDown, null, Modifier.size(15.dp),
                        tint = if (catFilter != null) C.Ink else C.Ink2
                    )
                }
            }
            if (allLabels.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip("全部标签", labelFilter == null) { labelFilter = null }
                    allLabels.forEach { l ->
                        FilterChip("#${l.name}", labelFilter == l.id) {
                            labelFilter = if (labelFilter == l.id) null else l.id
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (catPicker) {
            val roots = remember(cats) { cats.filter { it.parentId == 0L } }
            val childrenOf = remember(cats) { cats.groupBy { it.parentId } }
            AlertDialog(
                onDismissRequest = { catPicker = false },
                title = { Text("按分类筛选") },
                text = {
                    Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                        Row(
                            Modifier.fillMaxWidth().clickable { catFilter = null; catPicker = false }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "全部分类",
                                fontSize = 14.sp,
                                color = if (catFilter == null) C.Ink else C.Ink2,
                                fontWeight = if (catFilter == null) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                        roots.forEach { c ->
                            Row(
                                Modifier.fillMaxWidth().clickable { catFilter = c.id; catPicker = false }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(c.icon, size = 26)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    c.name,
                                    fontSize = 14.sp,
                                    color = if (catFilter == c.id) C.Ink else C.Ink2,
                                    fontWeight = if (catFilter == c.id) FontWeight.Medium else FontWeight.Normal
                                )
                            }
                            childrenOf[c.id].orEmpty().forEach { child ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { catFilter = child.id; catPicker = false }
                                        .padding(start = 16.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("└ ", fontSize = 12.sp, color = C.Ink3)
                                    CategoryBadge(child.icon, size = 22)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        child.name,
                                        fontSize = 13.sp,
                                        color = if (catFilter == child.id) C.Ink else C.Ink2,
                                        fontWeight = if (catFilter == child.id) FontWeight.Medium else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { catPicker = false }) { Text("关闭", color = C.Ink2) }
                }
            )
        }

        if (results.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(18.dp, 10.dp)) {
                Text("共 ${results.size} 条", fontSize = 11.sp, color = C.Ink3)
                Spacer(Modifier.weight(1f))
                Text("$summaryLabel ${money(summaryTotal)}", fontSize = 11.sp, color = C.Ink3)
            }
        }

        if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (keyword.isBlank() && type == null && labelFilter == null && catFilter == null)
                        "输入关键词、选分类或标签开始搜索"
                    else "没有匹配的记录",
                    fontSize = 12.sp, color = C.Ink3
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(results, key = { it.id }) { r ->
                    Row(
                        Modifier.fillMaxWidth().background(Color.White)
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(
                            if (r.type == RecType.TRANSFER) "transfer" else r.categoryIcon,
                            size = 36
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (r.type == RecType.TRANSFER) "转账" else r.categoryName,
                                fontSize = 14.sp, color = C.Ink
                            )
                            Text(
                                "${dayTitle(toLocal(r.occurredAt).toLocalDate())} ${timeText(r.occurredAt)}" +
                                    if (r.note.isNotBlank()) " · ${r.note}" else "",
                                fontSize = 11.sp, color = C.Ink3, maxLines = 1
                            )
                        }
                        Text(
                            when (r.type) {
                                RecType.INCOME -> "+${money(r.amount, symbol = false)}"
                                RecType.TRANSFER -> money(r.amount, symbol = false)
                                else -> "-${money(r.amount, symbol = false)}"
                            },
                            fontSize = 15.sp,
                            color = when (r.type) {
                                RecType.INCOME -> C.Income
                                RecType.TRANSFER -> C.Ink2
                                else -> C.Ink
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (selected) C.Brand else C.IconCircle)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(label, fontSize = 12.sp, color = if (selected) C.Ink else C.Ink2)
    }
}

/* ---------------- 年度账单 ---------------- */
@Composable
fun YearBillScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    var year by remember { mutableStateOf(LocalDate.now().year) }
    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val (from, to) = remember(year) { yearRange(year) }
    val records = rememberData(bookId, from, to, initial = emptyList<RecordItem>()) {
        repo.recordsBetween(bookId, from, to)
    }
    val effective = remember(records) { records.filter { !it.excluded } }
    val income = effective.filter { it.type == RecType.INCOME }.sumOf { it.amount }
    val expense = effective.filter { it.type == RecType.EXPENSE }.sumOf { it.amount }
    val cats = rememberData(bookId, initial = emptyList<Category>()) { repo.categories(includeArchived = true) }
    // 子分类要并到一级分类上，否则年度排行会把「早餐」单列成一项，和图表口径对不上
    val rootOf = remember(cats) {
        val byId = cats.associateBy { it.id }
        byId.keys.associateWith { id ->
            var cur = byId.getValue(id)
            var guard = 0
            while (cur.parentId > 0L && guard < 8) {
                cur = byId[cur.parentId] ?: break
                guard++
            }
            cur.id
        }
    }
    val monthly = remember(effective) {
        val inc = LongArray(12)
        val exp = LongArray(12)
        effective.forEach {
            val m = toLocal(it.occurredAt).monthValue - 1
            when (it.type) {
                RecType.INCOME -> inc[m] += it.amount
                RecType.EXPENSE -> exp[m] += it.amount
            }
        }
        inc to exp
    }
    val maxV = maxOf(monthly.first.maxOrNull() ?: 0L, monthly.second.maxOrNull() ?: 1L, 1L)

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar("$year 年度账单", onBack)
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Outlined.ChevronLeft, "上一年",
                Modifier.size(20.dp).clickable { year-- }, tint = C.Ink2
            )
            Text(
                "${year}年",
                fontSize = 14.sp, color = C.Ink,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Icon(
                Icons.Outlined.ChevronRight, "下一年",
                Modifier.size(20.dp).clickable { year++ }, tint = C.Ink2
            )
        }
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Brand).padding(18.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Column {
                        Text("年收入", fontSize = 11.sp, color = Color(0xB3000000))
                        Text(money(income), fontSize = 20.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                    Column {
                        Text("年支出", fontSize = 11.sp, color = Color(0xB3000000))
                        Text(money(expense), fontSize = 20.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                    Column {
                        Text("结余", fontSize = 11.sp, color = Color(0xB3000000))
                        Text(money(income - expense), fontSize = 20.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(16.dp)) {
                Text("月度趋势", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth().height(140.dp), verticalAlignment = Alignment.Bottom) {
                    for (m in 0 until 12) {
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Row(
                                Modifier.height(110.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (monthly.second[m] > 0) {
                                    Box(
                                        Modifier.width(5.dp)
                                            .height((monthly.second[m].toFloat() / maxV * 100).dp)
                                            .clip(RoundedCornerShape(2.dp)).background(C.Brand)
                                    )
                                }
                                if (monthly.first[m] > 0) {
                                    Box(
                                        Modifier.width(5.dp)
                                            .height((monthly.first[m].toFloat() / maxV * 100).dp)
                                            .clip(RoundedCornerShape(2.dp)).background(C.Income)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("${m + 1}", fontSize = 9.sp, color = C.Ink3)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(16.dp)) {
                Text("年度支出排行", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                Spacer(Modifier.height(8.dp))
                val totals = remember(effective, rootOf, cats) {
                    effective.asSequence().filter { it.type == RecType.EXPENSE }
                        .groupBy { rootOf[it.categoryId] ?: it.categoryId }
                        .map { (cid, v) ->
                            val c = cats.firstOrNull { it.id == cid }
                            Triple(
                                c?.name ?: v.first().categoryName,
                                c?.icon ?: v.first().categoryIcon,
                                v.sumOf { it.amount }
                            )
                        }
                        .sortedByDescending { it.third }
                }
                LazyColumn {
                    items(totals.take(20).size) { i ->
                        val t = totals[i]
                        BarRow(
                            label = t.first,
                            ratio = if (expense <= 0) 0f else t.third.toFloat() / expense.toFloat(),
                            color = CHART_COLORS[i % CHART_COLORS.size],
                            trailing = money(t.third),
                            icon = t.second
                        )
                    }
                }
            }
        }
    }
}

/* ---------------- 自动记账 ---------------- */

@Composable
fun AutoRecordScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    val rules = rememberData(initial = emptyList<AutoRecord>()) { repo.autoRecords() }
    val allCats = rememberData(initial = emptyList<Category>()) { repo.categories(includeArchived = true) }
    val expenseCats = remember(allCats) { allCats.filter { it.type == RecType.EXPENSE && !it.archived } }
    var adding by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<AutoRecord?>(null) }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar("自动记账", onBack) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { adding = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Add, "新增", Modifier.size(21.dp), tint = C.Ink) }
        }
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            if (rules.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 30.dp), contentAlignment = Alignment.Center) {
                    Text("设置周期规则，到期自动生成一笔记账", fontSize = 12.sp, color = C.Ink3)
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(rules, key = { it.id }) { rule ->
                    val cat = allCats.firstOrNull { it.id == rule.categoryId }
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color.White).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(cat?.icon ?: "other", size = 34)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${cat?.name ?: "分类"} ${money(rule.amount)}",
                                fontSize = 14.sp, color = C.Ink
                            )
                            val meta = buildString {
                                append(cycleText(rule.cycle, rule.interval))
                                append(" · 下次 ").append(dateText(rule.nextAt))
                                if (rule.endAt > 0) append(" · 至 ").append(dateText(rule.endAt))
                                if (rule.note.isNotBlank()) append(" · ").append(rule.note)
                            }
                            Text(meta, fontSize = 11.sp, color = C.Ink3)
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { on ->
                                val id = rule.id
                                scope.launch(Dispatchers.IO) { repo.setAutoEnabled(id, on) }
                            }
                        )
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            Icons.Outlined.Delete, "删除规则", Modifier.size(18.dp)
                                .clickable { pendingDelete = rule }, tint = C.Ink3
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条规则") },
            text = {
                Text(
                    "已生成的记录会保留，只是不再自动记账。",
                    fontSize = 13.sp, color = C.Ink2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = rule.id
                    pendingDelete = null
                    scope.launch(Dispatchers.IO) { repo.deleteAuto(id) }
                }) {
                    Text("删除", color = C.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    if (adding) {
        AutoAddDialog(
            cats = expenseCats,
            onDismiss = { adding = false },
            onConfirm = { amount, catId, cycle, note, interval, endAt ->
                adding = false
                if (amount > 0L) {
                    scope.launch(Dispatchers.IO) {
                        repo.addAuto(
                            bookId = repo.defaultBookId(),
                            type = RecType.EXPENSE,
                            amount = amount,
                            categoryId = catId,
                            accountId = repo.accounts().firstOrNull()?.id ?: 0L,
                            note = note,
                            cycle = cycle,
                            dayOfMonth = LocalDate.now().dayOfMonth,
                            interval = interval,
                            endAt = endAt
                        )
                    }
                }
            }
        )
    }
}

private fun cycleText(cycle: Int, interval: Int = 1): String {
    val unit = when (cycle) {
        0 -> "天"
        1 -> "周"
        2 -> "月"
        else -> "年"
    }
    return if (interval <= 1) "每$unit" else "每 $interval $unit"
}

private fun cycleUnit(cycle: Int): String = when (cycle) {
    0 -> "天"
    1 -> "周"
    2 -> "月"
    else -> "年"
}

private fun dateText(ms: Long): String {
    val d = toLocal(ms).toLocalDate()
    return "${d.monthValue}月${d.dayOfMonth}日"
}

@Composable
private fun AutoAddDialog(
    cats: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Int, String, Int, Long) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var cycle by remember { mutableStateOf(2) }
    var interval by remember { mutableStateOf(1) }
    var endDate by remember { mutableStateOf<LocalDate?>(null) }
    var showEnd by remember { mutableStateOf(false) }
    var catIndex by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current

    LaunchedEffect(showEnd) {
        if (showEnd) {
            val base = endDate ?: LocalDate.now()
            android.app.DatePickerDialog(
                ctx,
                { _, y, m, d ->
                    endDate = LocalDate.of(y, m + 1, d)
                    showEnd = false
                },
                base.year, base.monthValue - 1, base.dayOfMonth
            ).apply {
                setOnDismissListener { showEnd = false }
                show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增自动记账") },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = amount,
                    onValueChange = { v ->
                        if (v.isEmpty() || v.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) {
                            amount = v
                            error = null
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("金额", fontSize = 13.sp) }
                )
                if (error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(error!!, fontSize = 11.sp, color = C.Danger)
                }
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    singleLine = true,
                    placeholder = { Text("备注", fontSize = 13.sp) }
                )
                Spacer(Modifier.height(12.dp))
                Text("周期", fontSize = 11.sp, color = C.Ink3)
                Spacer(Modifier.height(6.dp))
                Segmented(listOf("天", "周", "月", "年"), cycle, { cycle = it })
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("间隔", fontSize = 11.sp, color = C.Ink3)
                    Spacer(Modifier.width(12.dp))
                    StepBtn("−") { if (interval > 1) interval-- }
                    Text(
                        "每 $interval ${cycleUnit(cycle)}",
                        fontSize = 14.sp, color = C.Ink,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    StepBtn("+") { if (interval < 30) interval++ }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { showEnd = true },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("结束", fontSize = 11.sp, color = C.Ink3)
                    Spacer(Modifier.weight(1f))
                    Text(
                        endDate?.let { "${it.year}-${it.monthValue}-${it.dayOfMonth}" } ?: "永不结束",
                        fontSize = 13.sp,
                        color = if (endDate == null) C.Ink3 else C.Ink
                    )
                }
                if (endDate != null) {
                    Text(
                        "清除结束日期",
                        fontSize = 11.sp,
                        color = C.Ink3,
                        modifier = Modifier.clickable { endDate = null }.padding(vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("分类", fontSize = 11.sp, color = C.Ink3)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.height(110.dp)) {
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(5)
                    ) {
                        items(cats.size) { index ->
                            val cat = cats[index]
                            Column(
                                Modifier.padding(4.dp).clip(RoundedCornerShape(10.dp))
                                    .background(if (index == catIndex) C.BrandSoft else Color.Transparent)
                                    .clickable { catIndex = index }.padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CategoryBadge(cat.icon, size = 28)
                                Text(cat.name, fontSize = 9.sp, color = C.Ink2)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cents = parseAmountToCents(amount)
                if (cents <= 0L) {
                    error = "请输入大于 0 的金额"
                    return@TextButton
                }
                if (cats.isEmpty()) {
                    error = "没有可用的支出分类"
                    return@TextButton
                }
                val endMillis = endDate
                    ?.atTime(23, 59, 59)
                    ?.atZone(java.time.ZoneId.systemDefault())
                    ?.toInstant()?.toEpochMilli() ?: 0L
                val pickedCat = cats.getOrNull(catIndex)?.id ?: cats.first().id
                onConfirm(cents, pickedCat, cycle, note.trim(), interval, endMillis)
            }) { Text("保存", color = C.Ink) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = C.Ink2) }
        }
    )
}

@Composable
private fun StepBtn(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(C.IconCircle).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 15.sp, color = C.Ink) }
}
