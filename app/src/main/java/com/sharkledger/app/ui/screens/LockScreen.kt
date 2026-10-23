package com.sharkledger.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sharkledger.app.data.Security
import com.sharkledger.app.ui.C
import kotlin.math.hypot

/** 3x3 手势九宫格。最少 4 个点，松手即回调。 */
@Composable
fun PatternLock(
    modifier: Modifier = Modifier,
    minSize: Int = 4,
    resetKey: Int = 0,
    onDone: (List<Int>) -> Unit
) {
    val selected = remember { mutableStateListOf<Int>() }
    var cursor by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(resetKey) {
        selected.clear()
        cursor = null
    }

    Canvas(
        modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { pos ->
                        selected.clear()
                        cursor = pos
                        cellAt(pos, Size(size.width.toFloat(), size.height.toFloat()))?.let { selected.add(it) }
                    },
                    onDrag = { change, _ ->
                        cursor = change.position
                        cellAt(change.position, Size(size.width.toFloat(), size.height.toFloat()))?.let { idx ->
                            if (!selected.contains(idx)) selected.add(idx)
                        }
                    },
                    onDragEnd = {
                        cursor = null
                        if (selected.size >= minSize) onDone(selected.toList())
                        else selected.clear()
                    },
                    onDragCancel = {
                        cursor = null
                        selected.clear()
                    }
                )
            }
    ) {
        val side = size.minDimension
        val step = side / 3f
        val dotR = step * 0.085f
        val ringR = step * 0.30f

        fun center(index: Int): Offset {
            val c = index % 3
            val r = index / 3
            return Offset(step * (c + 0.5f), step * (r + 0.5f))
        }

        for (i in 0 until 9) {
            val p = center(i)
            val active = selected.contains(i)
            drawCircle(
                color = if (active) C.Brand else Color(0xFFF2F2F4),
                radius = ringR,
                center = p
            )
            drawCircle(
                color = if (active) C.Ink else Color(0xFFD8D8DE),
                radius = if (active) dotR * 1.3f else dotR,
                center = p
            )
        }

        for (i in 0 until selected.size - 1) {
            drawLine(
                color = C.Brand,
                start = center(selected[i]),
                end = center(selected[i + 1]),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
        }
        val last = selected.lastOrNull()
        val cur = cursor
        if (last != null && cur != null) {
            drawLine(
                color = C.Brand.copy(alpha = 0.55f),
                start = center(last),
                end = cur,
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun cellAt(pos: Offset, size: Size): Int? {
    if (size.width <= 0f) return null
    val step = size.width / 3f
    val c = (pos.x / step).toInt()
    val r = (pos.y / step).toInt()
    if (c !in 0..2 || r !in 0..2) return null
    val cx = step * (c + 0.5f)
    val cy = step * (r + 0.5f)
    return if (hypot(pos.x - cx, pos.y - cy) <= step * 0.36f) r * 3 + c else null
}

/** iOS 风格 PIN 输入：圆点回显 + 3x4 数字键盘，输满自动回调。 */
@Composable
fun PinLock(
    modifier: Modifier = Modifier,
    pinLength: Int,
    resetKey: Int = 0,
    onDone: (String) -> Unit
) {
    val entered = remember { mutableStateListOf<Char>() }

    LaunchedEffect(resetKey) { entered.clear() }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
            repeat(pinLength) { i ->
                Box(
                    Modifier.size(13.dp).clip(CircleShape)
                        .background(if (i < entered.size) C.Ink else Color(0xFFE3E3EA))
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "⌫")
            ).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    row.forEach { key ->
                        val enabled = key.isNotEmpty()
                        Box(
                            Modifier.size(64.dp)
                                .clip(CircleShape)
                                .background(if (enabled) Color.White else Color.Transparent)
                                .clickable(enabled = enabled) {
                                    when {
                                        key == "⌫" ->
                                            if (entered.isNotEmpty()) entered.removeAt(entered.size - 1)
                                        entered.size < pinLength -> {
                                            entered.add(key[0])
                                            if (entered.size == pinLength) {
                                                onDone(entered.joinToString(""))
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                key == "⌫" -> Icon(
                                    Icons.AutoMirrored.Outlined.Backspace, "删除",
                                    Modifier.size(22.dp), tint = C.Ink
                                )
                                key.isNotEmpty() -> Text(
                                    key, fontSize = 24.sp,
                                    fontWeight = FontWeight.Normal, color = C.Ink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 解锁全屏遮罩：PIN 与手势并行，底部互切。 */
@Composable
fun LockOverlay(
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit,
    onRequestBiometric: () -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(if (Security.hasPin(context)) "pin" else "pattern") }
    var error by remember { mutableStateOf<String?>(null) }
    var resetKey by remember { mutableStateOf(0) }
    val canSwitch = Security.hasPin(context) && Security.hasPattern(context)

    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(C.Brand),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Lock, null, Modifier.size(26.dp), tint = C.Ink)
            }
            Spacer(Modifier.height(16.dp))
            Text("鲨鱼账本", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
            Spacer(Modifier.height(6.dp))
            Text(
                if (mode == "pin") "输入密码解锁" else "绘制手势密码解锁",
                fontSize = 12.sp,
                color = C.Ink3,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))

            if (mode == "pin") {
                PinLock(pinLength = Security.pinLength(context), resetKey = resetKey) { code ->
                    if (Security.verifyPin(context, code)) {
                        onUnlocked()
                    } else {
                        error = "密码不正确，请重试"
                        resetKey++
                    }
                }
            } else {
                PatternLock(
                    modifier = Modifier.fillMaxWidth(0.82f),
                    resetKey = resetKey
                ) { seq ->
                    if (Security.verifyPattern(context, seq)) {
                        onUnlocked()
                    } else {
                        error = "手势不正确，请重试"
                        resetKey++
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                error ?: " ",
                fontSize = 12.sp,
                color = if (error != null) C.Danger else Color.Transparent
            )

            if (biometricEnabled) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onRequestBiometric) {
                    Icon(
                        Icons.Outlined.Fingerprint, null,
                        Modifier.size(20.dp), tint = C.Ink
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("使用指纹解锁", color = C.Ink, fontSize = 13.sp)
                }
            }

            if (canSwitch) {
                TextButton(onClick = {
                    mode = if (mode == "pin") "pattern" else "pin"
                    error = null
                    resetKey++
                }) {
                    Text(
                        if (mode == "pin") "使用手势解锁" else "使用 PIN 解锁",
                        color = C.Ink2, fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/** 设置 PIN 码：先选位数，输入两次一致才生效；已设置时提供移除。 */
@Composable
fun PinSetupDialog(
    hasExisting: Boolean,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit,
    onRemove: () -> Unit
) {
    var first by remember { mutableStateOf<String?>(null) }
    var len by remember { mutableStateOf(6) }
    var error by remember { mutableStateOf<String?>(null) }
    var resetKey by remember { mutableStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(20.dp)).background(Color.White)
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (first == null) "设置 PIN 码" else "再次输入确认",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = C.Ink
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (first == null) "输入 $len 位数字" else "请重复上一次的密码",
                fontSize = 12.sp,
                color = C.Ink3
            )
            Spacer(Modifier.height(12.dp))

            if (first == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(4, 6).forEach { n ->
                        val selected = len == n
                        Text(
                            "$n 位",
                            fontSize = 12.sp,
                            color = if (selected) Color.White else C.Ink2,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) C.Brand else C.Bg)
                                .clickable {
                                    if (len != n) {
                                        len = n
                                        resetKey++
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            } else {
                Spacer(Modifier.height(32.dp))
            }

            PinLock(pinLength = first?.length ?: len, resetKey = resetKey) { code ->
                if (first == null) {
                    first = code
                    error = null
                    resetKey++ // 清空键盘，进入确认输入
                } else if (first == code) {
                    onDone(code)
                } else {
                    error = "两次输入不一致，请重新设置"
                    first = null
                    resetKey++
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                error ?: " ",
                fontSize = 12.sp,
                color = if (error != null) C.Danger else Color.Transparent,
                textAlign = TextAlign.Center
            )
            Row {
                if (hasExisting) {
                    TextButton(onClick = onRemove) {
                        Text("移除 PIN 码", color = C.Danger, fontSize = 13.sp)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消", color = C.Ink2, fontSize = 13.sp) }
            }
        }
    }
}

/** 设置手势密码：绘制两次，一致才生效。 */
@Composable
fun PatternSetupDialog(onDismiss: () -> Unit, onDone: (List<Int>) -> Unit) {
    var first by remember { mutableStateOf<List<Int>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var resetKey by remember { mutableStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(20.dp)).background(Color.White)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (first == null) "设置手势密码" else "再次绘制确认",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = C.Ink
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (first == null) "连接至少 4 个点" else "请重复上一次的手势",
                fontSize = 12.sp,
                color = C.Ink3
            )
            Spacer(Modifier.height(18.dp))

            PatternLock(
                modifier = Modifier.fillMaxWidth(0.8f),
                resetKey = resetKey
            ) { seq ->
                if (first == null) {
                    first = seq
                    error = null
                    resetKey++
                } else if (first == seq) {
                    onDone(seq)
                } else {
                    error = "两次绘制不一致，请重新设置"
                    first = null
                    resetKey++
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                error ?: " ",
                fontSize = 12.sp,
                color = if (error != null) C.Danger else Color.Transparent,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onDismiss) { Text("取消", color = C.Ink2, fontSize = 13.sp) }
        }
    }
}
