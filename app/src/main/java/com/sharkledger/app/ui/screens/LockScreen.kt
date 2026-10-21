package com.sharkledger.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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

/** 解锁全屏遮罩。 */
@Composable
fun LockOverlay(
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit,
    onRequestBiometric: () -> Unit
) {
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    var resetKey by remember { mutableStateOf(0) }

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
                "绘制手势密码解锁",
                fontSize = 12.sp,
                color = C.Ink3,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))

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

            Spacer(Modifier.height(14.dp))
            Text(
                error ?: " ",
                fontSize = 12.sp,
                color = if (error != null) C.Danger else Color.Transparent
            )

            if (biometricEnabled) {
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier.clip(RoundedCornerShape(12.dp)).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TextButton(onClick = onRequestBiometric) {
                        Icon(
                            Icons.Outlined.Fingerprint, null,
                            Modifier.size(20.dp), tint = C.Ink
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("使用指纹解锁", color = C.Ink, fontSize = 13.sp)
                    }
                }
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
