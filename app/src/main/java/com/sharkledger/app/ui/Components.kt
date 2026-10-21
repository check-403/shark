package com.sharkledger.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.sharkledger.app.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val LocalRepo = compositionLocalOf<Repo> { error("Repo not provided") }

/** 以 repo.version 为失效信号，在 IO 线程重算查询结果。 */
@Composable
fun <T> rememberData(vararg keys: Any?, initial: T, block: () -> T): T {
    val repo = LocalRepo.current
    val version = repo.version.collectAsState().value
    var value by remember(version, *keys) { mutableStateOf(initial) }
    LaunchedEffect(version, *keys) {
        value = withContext(Dispatchers.IO) { block() }
    }
    return value
}

@Composable
fun CategoryBadge(icon: String, size: Int = 40, selected: Boolean = false, tint: Color? = null) {
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .background(if (selected) C.Brand else C.IconCircle),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Ico.category(icon),
            contentDescription = null,
            modifier = Modifier.size((size * 0.5f).dp),
            tint = tint ?: if (selected) C.Ink else Color(0xFF3A3A3A)
        )
    }
}

@Composable
fun CardBox(
    modifier: Modifier = Modifier,
    padding: Int = 16,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(C.Card)
            .padding(padding.dp),
        content = content
    )
}

@Composable
fun SectionTitle(text: String, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun EmptyView(text: String = "暂无数据", modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(C.IconCircle),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Inbox, null, Modifier.size(26.dp), tint = C.Ink3)
        }
        Spacer(Modifier.height(14.dp))
        Text(text, color = C.Ink3, fontSize = 13.sp)
    }
}

@Composable
fun YellowHeader(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(C.Brand).statusBarsPadding(),
        content = content
    )
}

@Composable
fun SubPageBar(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().background(Color.White).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.ArrowBack, "返回", Modifier.size(22.dp), tint = C.Ink)
            }
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
            Spacer(Modifier.weight(1f))
            action?.invoke()
            Spacer(Modifier.width(6.dp))
        }
        HLine()
    }
}

@Composable
fun HLine(color: Color = C.Line) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, dark: Boolean = false) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (dark) C.Brand else C.IconCircle)
            .padding(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier.weight(1f).height(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .then(if (active) Modifier.background(if (dark) Color(0xFF3A3A3A) else Color.White) else Modifier)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = when {
                        active && dark -> C.Brand
                        active -> C.Ink
                        else -> C.Ink2
                    }
                )
            }
        }
    }
}

@Composable
fun MonthPickerDialog(current: YearMonth, onDismiss: () -> Unit, onPick: (YearMonth) -> Unit) {
    var year by remember { mutableStateOf(current.year) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).padding(18.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.ChevronLeft, "上一年", Modifier.size(24.dp).clickable { year-- }, tint = C.Ink2
                )
                Text(
                    "$year 年",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = C.Ink
                )
                Icon(
                    Icons.Outlined.ChevronRight, "下一年", Modifier.size(24.dp).clickable { year++ }, tint = C.Ink2
                )
            }
            Spacer(Modifier.height(12.dp))
            for (row in 0 until 4) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0 until 3) {
                        val m = row * 3 + col + 1
                        val active = year == current.year && m == current.monthValue
                        Box(
                            Modifier.weight(1f).height(44.dp).padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) C.Brand else C.IconCircle)
                                .clickable { onPick(YearMonth.of(year, m)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$m 月", fontSize = 14.sp, color = C.Ink)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Text("取消", color = C.Ink2, fontSize = 14.sp)
            }
        }
    }
}

private val MONTH_FMT = DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)

fun monthText(ym: YearMonth): String = ym.format(MONTH_FMT)

@Composable
fun SmallTag(text: String, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(C.IconCircle).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(13.dp), tint = C.Ink2)
            Spacer(Modifier.width(4.dp))
        }
        Text(text, fontSize = 11.sp, color = C.Ink2)
    }
}

@Composable
fun BottomDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
    Box(Modifier.fillMaxWidth().navigationBarsPadding())
}

@Composable
fun RoundIconButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, Modifier.size(21.dp), tint = C.Ink)
    }
}

@Composable
fun BorderedBox(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.border(1.dp, C.Line, RoundedCornerShape(14.dp)).background(Color.White).padding(16.dp),
        content = content
    )
}

@Composable
fun LabelValue(label: String, value: String, valueColor: Color = C.Ink, size: Int = 22) {
    Column {
        Text(label, fontSize = 12.sp, color = C.Ink2)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = size.sp, fontWeight = FontWeight.Medium, color = valueColor)
    }
}

@Composable
fun PressableRow(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    Row(
        modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
