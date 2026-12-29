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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.Account
import com.sharkledger.app.data.Asset
import com.sharkledger.app.data.MonthSummary
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.monthKey
import com.sharkledger.app.ui.monthRange
import com.sharkledger.app.ui.rememberData
import java.time.YearMonth

@Composable
fun DiscoverScreen(
    onOpenBudget: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenAssets: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenChart: () -> Unit,
    onOpenYearBill: () -> Unit
) {
    val repo = LocalRepo.current
    val ym = YearMonth.now()
    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val summary = rememberData(bookId, ym, initial = MonthSummary(0, 0)) {
        val (f, t) = monthRange(ym)
        repo.summary(bookId, f, t)
    }
    val budget = rememberData(bookId, ym, initial = 0L) {
        repo.budgets(bookId, monthKey(ym)).firstOrNull { it.categoryId == 0L }?.amount ?: 0L
    }
    val accounts = rememberData(initial = emptyList<Account>()) { repo.accounts() }
    val balances = rememberData(accounts, initial = emptyMap<Long, Long>()) { repo.accountBalances() }
    val assets = rememberData(initial = emptyList<Asset>()) { repo.assets() }

    val accountAsset = accounts.sumOf { (balances[it.id] ?: 0L).coerceAtLeast(0L) }
    val debtTotal = accounts.sumOf { (-(balances[it.id] ?: 0L)).coerceAtLeast(0L) }
    val assetTotal = accountAsset + assets.sumOf { it.value }
    val net = assetTotal - debtTotal

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        Column(Modifier.fillMaxWidth().background(C.Brand).statusBarsPadding().padding(18.dp)) {
            Text("发现", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
            Spacer(Modifier.height(2.dp))
            Text("${ym.year}年${ym.monthValue}月 · 本月概览", fontSize = 12.sp, color = Color(0xB3000000))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                SumCell("收入", summary.income, Modifier.weight(1f))
                SumCell("支出", summary.expense, Modifier.weight(1f))
                SumCell("结余", summary.balance, Modifier.weight(1f))
            }
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                    .clickable { onOpenBudget() }.padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("本月预算", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (budget > 0) "剩余 ${money((budget - summary.expense).coerceAtLeast(0))}" else "去设置",
                        fontSize = 12.sp,
                        color = if (budget > 0) C.Ink2 else C.Ink3
                    )
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = C.Ink3)
                }
                Spacer(Modifier.height(12.dp))
                val ratio = if (budget > 0) (summary.expense.toFloat() / budget.toFloat()).coerceIn(0f, 1f) else 0f
                Box(
                    Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF1F1F3))
                ) {
                    Box(
                        Modifier.fillMaxWidth(ratio).height(8.dp).clip(RoundedCornerShape(4.dp))
                            .background(if (ratio >= 1f) C.Danger else C.Brand)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (budget > 0) "已用 ${(ratio * 100).toInt()}%" else "尚未设置预算",
                        fontSize = 11.sp, color = C.Ink3
                    )
                    Text(if (budget > 0) "预算 ${money(budget)}" else "", fontSize = 11.sp, color = C.Ink3)
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                    .clickable { onOpenAssets() }.padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("资产管家", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = C.Ink3)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("净资产", fontSize = 11.sp, color = C.Ink3)
                        Text(money(net), fontSize = 21.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("资产", fontSize = 11.sp, color = C.Ink3)
                        Text(money(assetTotal), fontSize = 14.sp, color = C.Ink2)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("负债", fontSize = 11.sp, color = C.Ink3)
                        Text(money(debtTotal), fontSize = 14.sp, color = C.Ink2)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(16.dp)) {
                Text("常用功能", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                Spacer(Modifier.height(14.dp))
                val tools = listOf(
                    Triple("图表", Icons.Outlined.PieChart, onOpenChart),
                    Triple("日历", Icons.Outlined.CalendarMonth, onOpenCalendar),
                    Triple("搜索", Icons.Outlined.Search, onOpenSearch),
                    Triple("年度账单", Icons.Outlined.Description, onOpenYearBill),
                    Triple("预算", Icons.Outlined.TrendingUp, onOpenBudget),
                    Triple("资产", Icons.Outlined.AccountBalanceWallet, onOpenAssets)
                )
                tools.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { (label, icon, action) ->
                            ToolItem(label, icon, action, Modifier.weight(1f))
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SumCell(label: String, value: Long, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 11.sp, color = Color(0xB3000000))
        Spacer(Modifier.height(3.dp))
        Text(money(value, symbol = false), fontSize = 19.sp, fontWeight = FontWeight.Medium, color = C.Ink)
    }
}

@Composable
private fun ToolItem(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(C.IconCircle),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, Modifier.size(19.dp), tint = C.Ink)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, color = C.Ink2)
    }
}
