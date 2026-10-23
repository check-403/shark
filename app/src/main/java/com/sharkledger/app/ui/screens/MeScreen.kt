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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.appVersion
import com.sharkledger.app.ui.HLine
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.rememberData

@Composable
fun MeScreen(
    onOpenBooks: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenLabels: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenAuto: () -> Unit,
    onOpenYearBill: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenMonthBill: () -> Unit
) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val days = rememberData(bookId, initial = 0) { repo.activeDayCount(bookId) }
    val count = rememberData(bookId, initial = 0) { repo.recordCount(bookId) }
    val bookName = rememberData(bookId, initial = "") { repo.books().firstOrNull { it.id == bookId }?.name ?: "" }
    val bookCount = rememberData(initial = 1) { repo.books().size }

    Column(Modifier.fillMaxSize().background(C.Bg)) {

        Column(
            Modifier.fillMaxWidth().background(C.Brand).statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("账", fontSize = 20.sp, color = C.Ink, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(bookName.ifBlank { "本地账本" }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
                    Spacer(Modifier.height(2.dp))
                    Text("数据仅保存在本机", fontSize = 11.sp, color = Color(0x99000000))
                }
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth()) {
                StatCell("记账天数", "$days", Modifier.weight(1f))
                StatCell("记账笔数", "$count", Modifier.weight(1f))
                StatCell("账本数", "$bookCount", Modifier.weight(1f))
            }
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniAction("分类", Icons.Outlined.Class, onOpenCategories)
                MiniAction("账户", Icons.Outlined.AccountBalanceWallet, onOpenAccounts)
                MiniAction("标签", Icons.Outlined.Label, onOpenLabels)
                MiniAction("导出", Icons.Outlined.Description) { onOpenSettings() }
            }

            Spacer(Modifier.height(10.dp))

            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)) {
                ListRow("我的账本", Icons.Outlined.MenuBook, onOpenBooks)
                HLine()
                ListRow("预算管理", Icons.Outlined.PieChart, onOpenBudget)
                HLine()
                ListRow("自动记账", Icons.Outlined.Sync, onOpenAuto)
                HLine()
                ListRow("记账模板", Icons.Outlined.Bolt, onOpenTemplates)
                HLine()
                ListRow("回收站", Icons.Outlined.DeleteOutline, onOpenTrash)
                HLine()
                ListRow("月度账单", Icons.Outlined.CalendarMonth, onOpenMonthBill)
                HLine()
                ListRow("年度账单", Icons.Outlined.Description, onOpenYearBill)
            }

            Spacer(Modifier.height(10.dp))

            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)) {
                ListRow("设置", Icons.Outlined.Settings, onOpenSettings)
            }

            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("鲨鱼账本 v${appVersion(context)}", fontSize = 11.sp, color = C.Ink3)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = C.Ink)
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 11.sp, color = Color(0x99000000))
    }
}

@Composable
private fun MiniAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(
        Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, Modifier.size(22.dp), tint = C.Ink)
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, color = C.Ink2)
    }
}

@Composable
private fun ListRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = C.Ink)
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.sp, color = C.Ink)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = C.Ink3)
    }
}
