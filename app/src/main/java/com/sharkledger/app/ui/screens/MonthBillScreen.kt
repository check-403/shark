package com.sharkledger.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.Category
import com.sharkledger.app.data.CategoryTotal
import com.sharkledger.app.data.DayTotal
import com.sharkledger.app.data.MonthSummary
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.CategoryBadge
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.SubPageBar
import com.sharkledger.app.ui.dayTitle
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.monthRange
import com.sharkledger.app.ui.rememberData
import com.sharkledger.app.ui.toLocal
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

/** 单月账单：收支汇总 + 环比 + 每日柱状 + 分类排行，分类可下钻到明细。 */
@Composable
fun MonthBillScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var drill by remember { mutableStateOf<Drill?>(null) }

    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val (from, to) = remember(ym) { monthRange(ym) }
    val (prevFrom, prevTo) = remember(ym) { monthRange(ym.minusMonths(1)) }

    val summary = rememberData(bookId, from, to, initial = MonthSummary(0, 0)) {
        repo.summary(bookId, from, to)
    }
    val prev = rememberData(bookId, prevFrom, prevTo, initial = MonthSummary(0, 0)) {
        repo.summary(bookId, prevFrom, prevTo)
    }
    val cats = rememberData(bookId, from, to, initial = emptyList<CategoryTotal>()) {
        repo.categoryTotals(bookId, from, to, RecType.EXPENSE)
    }
    val days = rememberData(bookId, from, to, initial = emptyList<DayTotal>()) {
        repo.dayTotals(bookId, from, to)
    }
    val records = rememberData(bookId, from, to, initial = emptyList<RecordItem>()) {
        repo.recordsBetween(bookId, from, to)
    }
    val allCats = rememberData(bookId, initial = emptyList<Category>()) {
        repo.categories(RecType.EXPENSE, includeArchived = true)
    }

    // 父分类下钻要把子分类的记录一起带上，否则点「餐饮」看到的笔数比排行上的金额少一截
    val idsUnder = remember(allCats) {
        val byParent = allCats.groupBy { it.parentId }
        fun collect(root: Long): Set<Long> {
            val out = linkedSetOf(root)
            val queue = ArrayDeque(listOf(root))
            while (queue.isNotEmpty()) {
                byParent[queue.removeFirst()].orEmpty().forEach { child ->
                    if (out.add(child.id)) queue.addLast(child.id)
                }
            }
            return out
        }
        { root: Long -> collect(root) }
    }

    drill?.let { d ->
        DrillScreen(d) { drill = null }
        return
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar("月度账单", onBack)

        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Outlined.ChevronLeft, "上月", Modifier.size(20.dp)
                    .clickable { ym = ym.minusMonths(1) }, tint = C.Ink2
            )
            Text(
                "${ym.year}年${ym.monthValue}月",
                fontSize = 14.sp, color = C.Ink,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Icon(
                Icons.Outlined.ChevronRight, "下月", Modifier.size(20.dp)
                    .clickable { ym = ym.plusMonths(1) }, tint = C.Ink2
            )
        }

        LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).padding(18.dp)
                ) {
                    Text("本月支出", fontSize = 12.sp, color = C.Ink3)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        money(summary.expense),
                        fontSize = 30.sp, fontWeight = FontWeight.Medium, color = C.Ink
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        compareText(summary.expense, prev.expense),
                        fontSize = 11.sp,
                        color = if (prev.expense > 0 && summary.expense > prev.expense) C.Danger else C.Ink3
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("收入", fontSize = 11.sp, color = C.Ink3)
                            Text(money(summary.income), fontSize = 15.sp, color = C.Income)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("结余", fontSize = 11.sp, color = C.Ink3)
                            Text(money(summary.balance), fontSize = 15.sp, color = C.Ink)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).padding(16.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("每日支出", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                        Spacer(Modifier.weight(1f))
                        val peak = days.maxOfOrNull { it.expense } ?: 0L
                        Text(
                            if (peak > 0) "最高 ${money(peak)}" else "本月无支出",
                            fontSize = 11.sp, color = C.Ink3
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    DailyBars(days, ym.lengthOfMonth())
                }
            }

            item {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("分类排行", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    Spacer(Modifier.weight(1f))
                    Text("点击查看明细", fontSize = 11.sp, color = C.Ink3)
                }
                Spacer(Modifier.height(8.dp))
            }

            if (cats.isEmpty()) {
                item {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color.White).padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("本月没有支出记录", fontSize = 12.sp, color = C.Ink3) }
                }
            } else {
                val max = cats.maxOf { it.total }
                items(cats, key = { it.categoryId }) { c ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(14.dp)).background(Color.White)
                            .clickable {
                                val ids = idsUnder(c.categoryId)
                                val hits = records.filter { it.type == RecType.EXPENSE && !it.excluded && it.categoryId in ids }
                                drill = Drill(
                                    title = c.name,
                                    subtitle = "${ym.monthValue}月 · ${hits.size} 笔",
                                    rootId = c.categoryId,
                                    items = hits
                                )
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(c.icon, size = 34)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(c.name, fontSize = 14.sp, color = C.Ink)
                                Spacer(Modifier.weight(1f))
                                Text(money(c.total), fontSize = 13.sp, color = C.Ink)
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier.fillMaxWidth().height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)).background(Color(0xFFF1F1F3))
                            ) {
                                Box(
                                    Modifier.fillMaxWidth(
                                        (c.total.toFloat() / max.toFloat()).coerceIn(0.02f, 1f)
                                    ).height(5.dp).clip(RoundedCornerShape(3.dp)).background(C.Brand)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        val pct = if (summary.expense > 0L) (c.total * 100.0 / summary.expense).roundToInt() else 0
                        Text(
                            "$pct%",
                            fontSize = 11.sp, color = C.Ink3, modifier = Modifier.width(38.dp)
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(10.dp))
                val activeDays = records.map { toLocal(it.occurredAt).toLocalDate() }.distinct().size
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "共 ${records.size} 笔 · 记账 $activeDays 天",
                        fontSize = 11.sp, color = C.Ink3
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private data class Drill(
    val title: String,
    val subtitle: String,
    val rootId: Long,
    val items: List<RecordItem>
)

@Composable
private fun DrillScreen(drill: Drill, onBack: () -> Unit) {
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar(drill.title, onBack = { onBack() })
        Row(Modifier.fillMaxWidth().padding(18.dp, 10.dp)) {
            Text(drill.subtitle, fontSize = 11.sp, color = C.Ink3)
            Spacer(Modifier.weight(1f))
            Text(
                "合计 ${money(drill.items.filter { it.type == RecType.EXPENSE }.sumOf { it.amount })}",
                fontSize = 11.sp, color = C.Ink3
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(drill.items, key = { it.id }) { r ->
                Row(
                    Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.note.ifBlank { "—" },
                            fontSize = 14.sp, color = C.Ink, maxLines = 1
                        )
                        Text(
                            buildString {
                                if (r.categoryId != drill.rootId) append(r.categoryName).append(" · ")
                                append(dayTitle(toLocal(r.occurredAt).toLocalDate()))
                                append(" ")
                                append(r.accountName)
                            },
                            fontSize = 11.sp, color = C.Ink3
                        )
                    }
                    Text(
                        (if (r.type == RecType.INCOME) "+" else "-") + money(r.amount, symbol = false),
                        fontSize = 15.sp,
                        color = if (r.type == RecType.INCOME) C.Income else C.Ink
                    )
                }
                Box(Modifier.fillMaxWidth().padding(start = 18.dp).height(1.dp).background(C.Line))
            }
        }
    }
}

@Composable
private fun DailyBars(days: List<DayTotal>, monthDays: Int) {
    val byDay = remember(days) { days.associateBy { it.day } }
    val peak = days.maxOfOrNull { it.expense } ?: 0L
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        if (peak <= 0L) return@Canvas
        val gap = 3.dp.toPx()
        val barW = (size.width - gap * (monthDays - 1)) / monthDays
        for (i in 1..monthDays) {
            val v = byDay[i]?.expense ?: 0L
            if (v <= 0L) continue
            val h = size.height * (v.toFloat() / peak.toFloat())
            drawRoundRect(
                color = Color(0xFFFFCB05),
                topLeft = Offset((i - 1) * (barW + gap), size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 3f, barW / 3f)
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("1日", fontSize = 9.sp, color = C.Ink3)
        Text("${monthDays / 2}日", fontSize = 9.sp, color = C.Ink3)
        Text("${monthDays}日", fontSize = 9.sp, color = C.Ink3)
    }
}

private fun compareText(current: Long, previous: Long): String {
    if (previous <= 0L) return if (current > 0L) "上月无支出记录" else "本月还没有支出"
    val diff = current - previous
    if (diff == 0L) return "与上月持平"
    val pct = abs(diff * 100.0 / previous).roundToInt()
    return if (diff > 0) "较上月多花 $pct%" else "较上月少花 $pct%"
}
