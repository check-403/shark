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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.sharkledger.app.data.BudgetAlertPrefs
import com.sharkledger.app.data.BudgetOver
import com.sharkledger.app.data.MonthSummary
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import com.sharkledger.app.data.ShareImage
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.CategoryBadge
import com.sharkledger.app.ui.EmptyView
import com.sharkledger.app.ui.MonthPickerDialog
import com.sharkledger.app.ui.RecordCard
import com.sharkledger.app.ui.dayTitle
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.monthKey
import com.sharkledger.app.ui.monthRange
import com.sharkledger.app.ui.parseIdList
import com.sharkledger.app.ui.rememberData
import com.sharkledger.app.ui.timeText
import com.sharkledger.app.ui.toLocal
import java.time.YearMonth
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RecordsScreen(
    onOpenAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenChart: () -> Unit,
    onOpenAssets: () -> Unit
) {
    val repo = LocalRepo.current
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var pickMonth by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RecordItem?>(null) }
    var pendingTemplate by remember { mutableStateOf<RecordItem?>(null) }

    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val bookName = rememberData(initial = "") { repo.books().firstOrNull { it.id == repo.defaultBookId() }?.name ?: "" }
    val records = rememberData(bookId, ym, initial = emptyList<RecordItem>()) {
        val (from, to) = monthRange(ym)
        repo.recordsBetween(bookId, from, to)
    }
    val summary = rememberData(bookId, ym, initial = MonthSummary(0, 0)) {
        val (from, to) = monthRange(ym)
        repo.summary(bookId, from, to)
    }
    val labelMap = rememberData(initial = emptyMap<Long, String>()) { repo.labelMap() }

    val context = LocalContext.current
    var alertHidden by remember { mutableStateOf(BudgetAlertPrefs.isHiddenToday(context)) }
    val isCurrentMonth = ym == YearMonth.now()
    val overs = rememberData(bookId, ym, initial = emptyList<BudgetOver>()) {
        if (ym != YearMonth.now()) emptyList()
        else {
            val (from, to) = monthRange(ym)
            repo.budgetOvers(bookId, from, to, monthKey(ym))
        }
    }

    val scope = rememberCoroutineScope()
    var sharingId by remember { mutableStateOf<Long?>(null) }
    var shareMsg by remember { mutableStateOf<String?>(null) }

    fun shareRecord(r: RecordItem) {
        if (sharingId != null) return
        sharingId = r.id
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                runCatching {
                    val names = parseIdList(r.labels).mapNotNull { labelMap[it] }
                    val bmp = RecordCard.render(r, bookName, names)
                    try {
                        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                        ShareImage.save(context, "sharkledger-record-$stamp.png", bmp)
                    } finally {
                        bmp.recycle()
                    }
                }.getOrNull()
            }
            sharingId = null
            if (uri == null) shareMsg = "生成分享图失败，请重试" else ShareImage.share(context, uri, "分享记账卡片")
        }
    }

    val grouped = remember(records) {
        records.groupBy { toLocal(it.occurredAt).toLocalDate() }.toSortedMap(compareByDescending { it })
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {

        Column(
            Modifier.fillMaxWidth().background(C.Brand)
                .statusBarsPadding()
                .padding(bottom = 26.dp)
        ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.clip(RoundedCornerShape(20.dp)).clickable { onOpenBooks() }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(bookName, fontSize = 12.sp, color = Color(0xCC000000))
                        Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp), tint = Color(0x99000000))
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        Icons.Outlined.CalendarMonth, "日历", Modifier.size(21.dp)
                            .clickable { onOpenCalendar() }, tint = Color(0xCC000000)
                    )
                    Spacer(Modifier.width(16.dp))
                    Icon(
                        Icons.Outlined.Search, "搜索", Modifier.size(21.dp)
                            .clickable { onOpenSearch() }, tint = Color(0xCC000000)
                    )
                    Spacer(Modifier.width(8.dp))
                }

                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${ym.year}年", fontSize = 11.sp, color = Color(0xB3000000))
                        Row(
                            Modifier.clickable { pickMonth = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${ym.monthValue}", fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
                            Text("月", fontSize = 15.sp, color = C.Ink, modifier = Modifier.padding(start = 1.dp, bottom = 4.dp))
                            Icon(
                                Icons.Outlined.ArrowDropDown, null, Modifier.size(20.dp).padding(top = 6.dp),
                                tint = Color(0xAA000000)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("收入", fontSize = 11.sp, color = Color(0xB3000000))
                        Spacer(Modifier.height(2.dp))
                        Text(money(summary.income, symbol = false), fontSize = 19.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                    Spacer(Modifier.width(26.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("支出", fontSize = 11.sp, color = Color(0xB3000000))
                        Spacer(Modifier.height(2.dp))
                        Text(money(summary.expense, symbol = false), fontSize = 19.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                }
            }

        QuickEntries(
            modifier = Modifier.padding(horizontal = 12.dp).offsetY(-22),
            onBill = onOpenChart,
            onBudget = onOpenBudget,
            onAssets = onOpenAssets,
            onCalendar = onOpenCalendar,
            onMore = onOpenBooks
        )

        Spacer(Modifier.height(4.dp))

        if (isCurrentMonth && overs.isNotEmpty() && !alertHidden) {
            BudgetAlertBar(
                overs = overs,
                onOpenBudget = onOpenBudget,
                onDismiss = {
                    BudgetAlertPrefs.hideToday(context)
                    alertHidden = true
                }
            )
            Spacer(Modifier.height(6.dp))
        }

        if (records.isEmpty()) {
            EmptyView("本月还没有记录，点下方 + 记一笔")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                grouped.forEach { (date, list) ->
                    item(key = "h$date") {
                        val income = list.filter { it.type == RecType.INCOME }.sumOf { it.amount }
                        val expense = list.filter { it.type == RecType.EXPENSE }.sumOf { it.amount }
                        Row(
                            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(dayTitle(date), fontSize = 12.sp, color = C.Ink2)
                            Spacer(Modifier.weight(1f))
                            if (income > 0) Text("收 ${money(income, symbol = false)}", fontSize = 11.sp, color = C.Ink3)
                            if (income > 0 && expense > 0) Spacer(Modifier.width(8.dp))
                            if (expense > 0) Text("支 ${money(expense, symbol = false)}", fontSize = 11.sp, color = C.Ink3)
                        }
                    }
                    items(list, key = { it.id }) { record ->
                        RecordRow(
                            record = record,
                            labelMap = labelMap,
                            onEdit = { onEdit(record.id) },
                            onDelete = { pendingDelete = record },
                            onSaveTemplate = { pendingTemplate = record },
                            onShare = { shareRecord(record) },
                            sharing = sharingId == record.id
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (pickMonth) {
        MonthPickerDialog(
            current = ym,
            onDismiss = { pickMonth = false },
            onPick = { ym = it; pickMonth = false }
        )
    }

    shareMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { shareMsg = null },
            title = { Text("提示") },
            text = { Text(msg, fontSize = 13.sp, color = C.Ink2) },
            confirmButton = {
                TextButton(onClick = { shareMsg = null }) { Text("好", color = C.Ink) }
            }
        )
    }

    pendingDelete?.let { rec ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("这笔记录") },
            text = { Text("${rec.categoryName}  ${money(rec.amount)}  ${timeText(rec.occurredAt)}") },
            confirmButton = {
                TextButton(onClick = {
                    val id = rec.id
                    pendingDelete = null
                    scope.launch(Dispatchers.IO) { repo.deleteRecord(id) }
                }) {
                    Text("删除", color = C.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("关闭", color = C.Ink2) }
            }
        )
    }

    pendingTemplate?.let { rec ->
        TextInputDialog(
            title = "存为模板",
            initial = rec.categoryName,
            placeholder = "模板名称",
            onDismiss = { pendingTemplate = null },
            onConfirm = { name ->
                pendingTemplate = null
                scope.launch(Dispatchers.IO) {
                    repo.addTemplate(
                        name = name.ifBlank { rec.categoryName },
                        type = rec.type,
                        categoryId = rec.categoryId,
                        accountId = rec.accountId,
                        amount = rec.amount,
                        note = rec.note,
                        bookId = rec.bookId,
                        labels = rec.labels
                    )
                }
            }
        )
    }
}

private fun Modifier.offsetY(dp: Int): Modifier = this.then(Modifier.offset(y = dp.dp))

private fun Modifier.statusBarTop(): Modifier =
    this.then(Modifier.statusBarsPadding())

@Composable
private fun QuickEntries(
    modifier: Modifier,
    onBill: () -> Unit,
    onBudget: () -> Unit,
    onAssets: () -> Unit,
    onCalendar: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        QuickItem("账单", Icons.Outlined.ReceiptLong, onBill)
        QuickItem("预算", Icons.Outlined.PieChart, onBudget)
        QuickItem("资产", Icons.Outlined.AccountBalanceWallet, onAssets)
        QuickItem("日历", Icons.Outlined.CalendarMonth, onCalendar)
        QuickItem("更多", Icons.Outlined.MoreHoriz, onMore)
    }
}

@Composable
private fun QuickItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(C.BrandSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, Modifier.size(18.dp), tint = Color(0xFF7A5B00))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, color = C.Ink2)
    }
}

@Composable
private fun BudgetAlertBar(
    overs: List<BudgetOver>,
    onOpenBudget: () -> Unit,
    onDismiss: () -> Unit
) {
    val first = overs.first()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFF3F1))
            .clickable { onOpenBudget() }
            .padding(start = 12.dp, end = 2.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(15.dp), tint = C.Danger)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${first.name}超支 ${money(first.over)}",
                fontSize = 12.sp,
                color = C.Danger,
                fontWeight = FontWeight.Medium
            )
            if (overs.size > 1) {
                Text("另有 ${overs.size - 1} 项超支", fontSize = 10.sp, color = C.Ink3)
            }
        }
        Text(
            "查看",
            fontSize = 12.sp,
            color = C.Danger,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Icon(
            Icons.Outlined.Close, "不再提示",
            Modifier.size(16.dp).clickable { onDismiss() }.padding(2.dp),
            tint = C.Ink3
        )
    }
}

@Composable
private fun RecordRow(
    record: RecordItem,
    labelMap: Map<Long, String>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSaveTemplate: () -> Unit,
    onShare: () -> Unit,
    sharing: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val tags = remember(record.labels, labelMap) {
        parseIdList(record.labels).mapNotNull { labelMap[it] }
    }
    Column(Modifier.background(Color.White)) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded }
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryBadge(
                if (record.type == RecType.TRANSFER) "transfer" else record.categoryIcon,
                size = 38
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (record.type == RecType.TRANSFER) "转账" else record.categoryName,
                    fontSize = 15.sp,
                    color = C.Ink,
                    fontWeight = FontWeight.Normal
                )
                val sub = if (record.type == RecType.TRANSFER) {
                    "${record.accountName} → ${record.toAccountName.ifBlank { "?" }}"
                } else record.note
                if (sub.isNotBlank()) {
                    Text(sub, fontSize = 11.sp, color = C.Ink3, maxLines = 1)
                }
                if (tags.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        tags.take(3).forEach { t ->
                            Text(
                                "#$t",
                                fontSize = 10.sp,
                                color = C.Ink2,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                        if (tags.size > 3) {
                            Text("+${tags.size - 3}", fontSize = 10.sp, color = C.Ink3)
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    when (record.type) {
                        RecType.INCOME -> "+${money(record.amount, symbol = false)}"
                        RecType.TRANSFER -> money(record.amount, symbol = false)
                        else -> "-${money(record.amount, symbol = false)}"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = when (record.type) {
                        RecType.INCOME -> C.Income
                        RecType.TRANSFER -> C.Ink2
                        else -> C.Ink
                    }
                )
                Text(
                    if (record.type == RecType.TRANSFER) timeText(record.occurredAt)
                    else "${record.accountName} ${timeText(record.occurredAt)}",
                    fontSize = 10.sp,
                    color = C.Ink3
                )
            }
        }
        if (expanded) {
            Row(
                Modifier.fillMaxWidth().padding(start = 68.dp, end = 18.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionChip("删除") { onDelete() }
                ActionChip("编辑") { onEdit() }
                if (!sharing) ActionChip("分享") { onShare() }
                if (record.type != RecType.TRANSFER) ActionChip("存为模板") { onSaveTemplate() }
            }
        }
        Box(Modifier.fillMaxWidth().padding(start = 68.dp).height(1.dp).background(C.Line))
    }
}

@Composable
private fun ActionChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(C.IconCircle).clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(text, fontSize = 12.sp, color = C.Ink2)
    }
}
