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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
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
import com.sharkledger.app.data.Budget
import com.sharkledger.app.data.BudgetAlertPrefs
import com.sharkledger.app.data.Category
import com.sharkledger.app.data.CategoryTotal
import com.sharkledger.app.data.RecType
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.CategoryBadge
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.SubPageBar
import com.sharkledger.app.ui.centsToInput
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.monthKey
import com.sharkledger.app.ui.monthRange
import com.sharkledger.app.ui.parseAmountToCents
import com.sharkledger.app.ui.rememberData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun BudgetScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var editTotal by remember { mutableStateOf(false) }
    var editCat by remember { mutableStateOf<Category?>(null) }

    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val month = monthKey(ym)
    val budgets = rememberData(bookId, month, initial = emptyList<Budget>()) { repo.budgets(bookId, month) }
    val totals = rememberData(bookId, month, initial = emptyList<CategoryTotal>()) {
        val (f, t) = monthRange(ym)
        repo.categoryTotals(bookId, f, t, RecType.EXPENSE)
    }
    val cats = rememberData(RecType.EXPENSE, initial = emptyList<Category>()) {
        repo.categories(RecType.EXPENSE).filter { it.parentId == 0L }
    }

    val totalBudget = budgets.firstOrNull { it.categoryId == 0L }?.amount ?: 0L
    val used = totals.sumOf { it.total }
    val catBudgets = budgets.filter { it.categoryId > 0 }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar("预算管理", onBack)
        Column(Modifier.fillMaxSize()) {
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
                    fontSize = 14.sp,
                    color = C.Ink,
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
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("总预算", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "修改",
                                fontSize = 12.sp,
                                color = C.Ink2,
                                modifier = Modifier.clickable { editTotal = true }.padding(4.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(if (totalBudget > 0) money(totalBudget) else "未设置", fontSize = 26.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                        Spacer(Modifier.height(12.dp))
                        if (totalBudget > 0) {
                            val ratio = (used.toFloat() / totalBudget.toFloat()).coerceIn(0f, 1f)
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF1F1F3))) {
                                Box(
                                    Modifier.fillMaxWidth(ratio).height(8.dp).clip(RoundedCornerShape(4.dp))
                                        .background(if (ratio >= 1f) C.Danger else C.Brand)
                                )
                            }
                        } else {
                            Text("设置一个上限，超支时会在这里提示", fontSize = 11.sp, color = C.Ink3)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("已用 ${money(used)}", fontSize = 11.sp, color = C.Ink3)
                            Text(
                                if (totalBudget > 0) "剩余 ${money((totalBudget - used).coerceAtLeast(0))}" else "",
                                fontSize = 11.sp,
                                color = C.Ink3
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("分类预算", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                        Spacer(Modifier.weight(1f))
                        Text("按分类限制", fontSize = 11.sp, color = C.Ink3)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                items(cats, key = { it.id }) { cat ->
                    val b = catBudgets.firstOrNull { it.categoryId == cat.id }?.amount ?: 0L
                    val spent = totals.firstOrNull { it.categoryId == cat.id }?.total ?: 0L
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color.White).clickable { editCat = cat }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(cat.icon, size = 34)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(cat.name, fontSize = 14.sp, color = C.Ink)
                                Spacer(Modifier.weight(1f))
                                Text(
                                    if (b > 0) "${money(spent)} / ${money(b)}" else money(spent),
                                    fontSize = 11.sp,
                                    color = if (b > 0 && spent > b) C.Danger else C.Ink3
                                )
                            }
                            if (b > 0) {
                                Spacer(Modifier.height(6.dp))
                                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFF1F1F3))) {
                                    Box(
                                        Modifier.fillMaxWidth((spent.toFloat() / b.toFloat()).coerceIn(0f, 1f))
                                            .height(5.dp).clip(RoundedCornerShape(3.dp))
                                            .background(if (spent > b) C.Danger else C.Brand)
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (editTotal) {
        AmountDialog(
            title = "设置总预算",
            initial = totalBudget,
            onDismiss = { editTotal = false },
            onSave = { cents ->
                editTotal = false
                scope.launch(Dispatchers.IO) {
                    val targetBookId = if (bookId > 0L) bookId else repo.defaultBookId()
                    repo.setBudget(targetBookId, 0L, month, cents)
                    BudgetAlertPrefs.clear(context)
                }
            }
        )
    }
    editCat?.let { cat ->
        val cur = budgets.firstOrNull { it.categoryId == cat.id }?.amount ?: 0L
        AmountDialog(
            title = "${cat.name} 预算",
            initial = cur,
            onDismiss = { editCat = null },
            onSave = { cents ->
                editCat = null
                scope.launch(Dispatchers.IO) {
                    val targetBookId = if (bookId > 0L) bookId else repo.defaultBookId()
                    repo.setBudget(targetBookId, cat.id, month, cents)
                    BudgetAlertPrefs.clear(context)
                }
            }
        )
    }
}

@Composable
private fun AmountDialog(
    title: String,
    initial: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var text by remember(initial) { mutableStateOf(centsToInput(initial)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { v ->
                        if (v.isEmpty() || v.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) text = v
                    },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                    ),
                    placeholder = { Text("0.00", fontSize = 13.sp) }
                )
                if (initial > 0L) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "清除这项预算",
                        fontSize = 12.sp,
                        color = C.Danger,
                        modifier = Modifier.clickable { onSave(0L) }.padding(vertical = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(parseAmountToCents(text)) }) { Text("保存", color = C.Ink) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = C.Ink2) }
        }
    )
}
