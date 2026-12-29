package com.sharkledger.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.ArrowBack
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.CategoryBadge
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.dayRange
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.monthRange
import com.sharkledger.app.ui.rememberData
import com.sharkledger.app.ui.toLocal
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }

    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val monthRecords = rememberData(bookId, ym, initial = emptyList<RecordItem>()) {
        val (f, t) = monthRange(ym)
        repo.recordsBetween(bookId, f, t)
    }
    val dayMap = remember(monthRecords) {
        monthRecords.groupBy { toLocal(it.occurredAt).toLocalDate() }
    }
    val selectedRecords = remember(dayMap, selected) { dayMap[selected] ?: emptyList() }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        Column(Modifier.fillMaxWidth().background(C.Brand).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.ArrowBack, "返回", Modifier.size(21.dp), tint = C.Ink)
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.ChevronLeft, "上月", Modifier.size(22.dp)
                            .clickable {
                                ym = ym.minusMonths(1)
                                selected = ym.atDay(1)
                            },
                        tint = C.Ink
                    )
                    Text(
                        "${ym.year}年${ym.monthValue}月",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = C.Ink,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    Icon(
                        Icons.Outlined.ChevronRight, "下月", Modifier.size(22.dp)
                            .clickable {
                                ym = ym.plusMonths(1)
                                selected = ym.atDay(1)
                            },
                        tint = C.Ink
                    )
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(40.dp))
            }
            Spacer(Modifier.height(6.dp))
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {

            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 10.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                        Text(
                            it, fontSize = 11.sp, color = C.Ink3,
                            modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                val first = ym.atDay(1)
                val offset = first.dayOfWeek.value - 1
                val cells = offset + ym.lengthOfMonth()
                val rows = (cells + 6) / 7

                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until 7) {
                            val index = r * 7 + c
                            val dayNum = index - offset + 1
                            if (dayNum in 1..ym.lengthOfMonth()) {
                                val date = ym.atDay(dayNum)
                                val recs = dayMap[date].orEmpty()
                                val expense = recs.filter { it.type == RecType.EXPENSE && !it.excluded }.sumOf { it.amount }
                                val income = recs.filter { it.type == RecType.INCOME && !it.excluded }.sumOf { it.amount }
                                val isSel = date == selected
                                val isToday = date == LocalDate.now()
                                Column(
                                    Modifier.weight(1f).aspectRatio(0.78f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selected = date },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        Modifier.size(28.dp).clip(CircleShape)
                                            .background(if (isSel) C.Brand else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "$dayNum",
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = when {
                                                isSel -> C.Ink
                                                isToday -> C.Ink
                                                else -> C.Ink2
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    if (expense > 0) {
                                        Text(
                                            money(expense, symbol = false),
                                            fontSize = 8.sp,
                                            color = C.Ink3,
                                            maxLines = 1
                                        )
                                    } else if (income > 0) {
                                        Text(money(income, symbol = false), fontSize = 8.sp, color = C.Income, maxLines = 1)
                                    } else {
                                        Spacer(Modifier.height(10.dp))
                                    }
                                }
                            } else {
                                Box(Modifier.weight(1f).aspectRatio(0.78f))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(Modifier.fillMaxWidth().background(Color.White)) {
                Row(Modifier.fillMaxWidth().padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${selected.monthValue}月${selected.dayOfMonth}日",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = C.Ink
                    )
                    Spacer(Modifier.weight(1f))
                    val e = selectedRecords.filter { it.type == RecType.EXPENSE && !it.excluded }.sumOf { it.amount }
                    val i = selectedRecords.filter { it.type == RecType.INCOME && !it.excluded }.sumOf { it.amount }
                    Text("支 ${money(e)}", fontSize = 11.sp, color = C.Ink3)
                    Spacer(Modifier.width(10.dp))
                    Text("收 ${money(i)}", fontSize = 11.sp, color = C.Ink3)
                }
                if (selectedRecords.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 30.dp), contentAlignment = Alignment.Center) {
                        Text("当天没有记录", fontSize = 12.sp, color = C.Ink3)
                    }
                } else {
                    selectedRecords.forEach { r ->
                        val isTransfer = r.type == RecType.TRANSFER
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(if (isTransfer) "transfer" else r.categoryIcon, size = 34)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (isTransfer) "转账" else r.categoryName, fontSize = 14.sp, color = C.Ink)
                                val sub = if (isTransfer) {
                                    "${r.accountName} → ${r.toAccountName.ifBlank { "?" }}" +
                                        if (r.note.isNotBlank()) " · ${r.note}" else ""
                                } else r.note
                                if (sub.isNotBlank()) Text(sub, fontSize = 11.sp, color = C.Ink3, maxLines = 1)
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

            Spacer(Modifier.height(24.dp))
        }
    }
}
