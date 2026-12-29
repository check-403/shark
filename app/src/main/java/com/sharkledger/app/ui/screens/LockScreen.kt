package com.sharkledger.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sharkledger.app.data.Security
import com.sharkledger.app.ui.C
import kotlinx.coroutines.delay
import kotlin.math.hypot

/** 3x3 手势九宫格。最少 4 个点，松手即回调；自动补齐直连跳过的中间点。 */
@Composable
fun PatternLock(
    modifier: Modifier = Modifier,
    minSize: Int = 4,
    enabled: Boolean = true,
    resetKey: Int = 0,
    onDone: (List<Int>) -> Unit
) {
    val selected = remember { mutableStateListOf<Int>() }
    var cursor by remember { mutableStateOf<Offset?>(null) }
    val currentOnDone by rememberUpdatedState(onDone)
    val currentEnabled by rememberUpdatedState(enabled)

    LaunchedEffect(resetKey, enabled) {
        selected.clear()
        cursor = null
    }

    fun appendWithMidpoint(idx: Int) {
        val prev = selected.lastOrNull()
        if (prev != null && prev != idx) {
            val r1 = prev / 3
            val c1 = prev % 3
            val r2 = idx / 3
            val c2 = idx % 3
            if ((r1 + r2) % 2 == 0 && (c1 + c2) % 2 == 0) {
                val mid = ((r1 + r2) / 2) * 3 + ((c1 + c2) / 2)
                if (mid != prev && mid != idx && !selected.contains(mid)) {
                    selected.add(mid)
                }
            }
        }
        if (!selected.contains(idx)) selected.add(idx)
    }

    Canvas(
        modifier
            .aspectRatio(1f)
            .alpha(if (enabled) 1f else 0.45f)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { pos ->
                        if (!currentEnabled) return@detectDragGestures
                        selected.clear()
                        cursor = pos
                        cellAt(pos, Size(size.width.toFloat(), size.height.toFloat()))?.let { appendWithMidpoint(it) }
                    },
                    onDrag = { change, _ ->
                        if (!currentEnabled) return@detectDragGestures
                        cursor = change.position
                        cellAt(change.position, Size(size.width.toFloat(), size.height.toFloat()))?.let { appendWithMidpoint(it) }
                    },
                    onDragEnd = {
                        cursor = null
                        if (!currentEnabled) {
                            selected.clear()
                            return@detectDragGestures
                        }
                        if (selected.size >= minSize) currentOnDone(selected.toList())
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
    enabled: Boolean = true,
    keyBg: Color = Color.White,
    resetKey: Int = 0,
    onDone: (String) -> Unit
) {
    val entered = remember { mutableStateListOf<Char>() }

    LaunchedEffect(resetKey, pinLength) { entered.clear() }

    Column(
        modifier.alpha(if (enabled) 1f else 0.45f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
            repeat(pinLength) { i ->
                Box(
                    Modifier.size(13.dp).clip(CircleShape)
                        .background(if (i < entered.size) C.Ink else Color(0xFFD8D8E0))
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
                        val active = enabled && key.isNotEmpty()
                        Box(
                            Modifier.size(64.dp)
                                .clip(CircleShape)
                                .background(if (key.isNotEmpty()) keyBg else Color.Transparent)
                                .clickable(enabled = active) {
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

/** 解锁全屏遮罩：拦截返回键与所有底层点击，PIN 与手势并行，支持错误冷却。 */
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
    var lockRemaining by remember { mutableStateOf(Security.remainingLockMillis(context)) }
    val canSwitch = Security.hasPin(context) && Security.hasPattern(context)

    BackHandler(enabled = true) {}

    LaunchedEffect(lockRemaining > 0L) {
        while (true) {
            val left = Security.remainingLockMillis(context)
            lockRemaining = left
            if (left <= 0L) break
            delay(500L)
        }
    }

    val isLockedOut = lockRemaining > 0L
    val statusText = when {
        isLockedOut -> "尝试次数过多，请 ${(lockRemaining + 999L) / 1000L} 秒后重试"
        error != null -> error!!
        else -> " "
    }

    Box(
        Modifier.fillMaxSize()
            .background(C.Bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {},
        contentAlignment = Alignment.Center
    ) {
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
                PinLock(
                    pinLength = Security.pinLength(context),
                    enabled = !isLockedOut,
                    keyBg = Color.White,
                    resetKey = resetKey
                ) { code ->
                    if (Security.verifyPin(context, code)) {
                        Security.resetFailures(context)
                        onUnlocked()
                    } else {
                        val (fails, cooldown) = Security.recordFailure(context)
                        if (cooldown > 0L) {
                            lockRemaining = cooldown
                            error = null
                        } else {
                            error = "密码不正确，还可尝试 ${5 - fails} 次"
                        }
                        resetKey++
                    }
                }
            } else {
                PatternLock(
                    modifier = Modifier.fillMaxWidth(0.82f),
                    enabled = !isLockedOut,
                    resetKey = resetKey
                ) { seq ->
                    if (Security.verifyPattern(context, seq)) {
                        Security.resetFailures(context)
                        onUnlocked()
                    } else {
                        val (fails, cooldown) = Security.recordFailure(context)
                        if (cooldown > 0L) {
                            lockRemaining = cooldown
                            error = null
                        } else {
                            error = "手势不正确，还可尝试 ${5 - fails} 次"
                        }
                        resetKey++
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                statusText,
                fontSize = 12.sp,
                color = if (isLockedOut || error != null) C.Danger else Color.Transparent,
                textAlign = TextAlign.Center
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

/** 修改/关闭安全锁前的身份核验弹窗，复用 PIN 与手势及冷却限制。 */
@Composable
fun VerifyLockDialog(
    title: String,
    onDismiss: () -> Unit,
    onVerified: () -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(if (Security.hasPin(context)) "pin" else "pattern") }
    var error by remember { mutableStateOf<String?>(null) }
    var resetKey by remember { mutableStateOf(0) }
    var lockRemaining by remember { mutableStateOf(Security.remainingLockMillis(context)) }
    val canSwitch = Security.hasPin(context) && Security.hasPattern(context)

    LaunchedEffect(lockRemaining > 0L) {
        while (true) {
            val left = Security.remainingLockMillis(context)
            lockRemaining = left
            if (left <= 0L) break
            delay(500L)
        }
    }

    val isLockedOut = lockRemaining > 0L
    val statusText = when {
        isLockedOut -> "尝试次数过多，请 ${(lockRemaining + 999L) / 1000L} 秒后重试"
        error != null -> error!!
        else -> " "
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(20.dp)).background(Color.White)
                .padding(vertical = 24.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
            Spacer(Modifier.height(6.dp))
            Text(
                if (mode == "pin") "请输入当前 PIN 码" else "请绘制当前手势密码",
                fontSize = 12.sp,
                color = C.Ink3
            )
            Spacer(Modifier.height(18.dp))

            if (mode == "pin") {
                PinLock(
                    pinLength = Security.pinLength(context),
                    enabled = !isLockedOut,
                    keyBg = C.IconCircle,
                    resetKey = resetKey
                ) { code ->
                    if (Security.verifyPin(context, code)) {
                        Security.resetFailures(context)
                        onVerified()
                    } else {
                        val (fails, cooldown) = Security.recordFailure(context)
                        if (cooldown > 0L) {
                            lockRemaining = cooldown
                            error = null
                        } else {
                            error = "密码不正确，还可尝试 ${5 - fails} 次"
                        }
                        resetKey++
                    }
                }
            } else {
                PatternLock(
                    modifier = Modifier.fillMaxWidth(0.8f),
                    enabled = !isLockedOut,
                    resetKey = resetKey
                ) { seq ->
                    if (Security.verifyPattern(context, seq)) {
                        Security.resetFailures(context)
                        onVerified()
                    } else {
                        val (fails, cooldown) = Security.recordFailure(context)
                        if (cooldown > 0L) {
                            lockRemaining = cooldown
                            error = null
                        } else {
                            error = "手势不正确，还可尝试 ${5 - fails} 次"
                        }
                        resetKey++
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                statusText,
                fontSize = 12.sp,
                color = if (isLockedOut || error != null) C.Danger else Color.Transparent,
                textAlign = TextAlign.Center
            )
            Row {
                if (canSwitch) {
                    TextButton(onClick = {
                        mode = if (mode == "pin") "pattern" else "pin"
                        error = null
                        resetKey++
                    }) {
                        Text(
                            if (mode == "pin") "改用手势验证" else "改用 PIN 验证",
                            color = C.Ink2, fontSize = 13.sp
                        )
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消", color = C.Ink2, fontSize = 13.sp) }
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
                            color = if (selected) C.Ink else C.Ink2,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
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

            PinLock(
                pinLength = first?.length ?: len,
                keyBg = C.IconCircle,
                resetKey = resetKey
            ) { code ->
                if (first == null) {
                    first = code
                    error = null
                    resetKey++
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
