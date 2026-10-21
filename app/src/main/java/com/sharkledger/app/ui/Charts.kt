package com.sharkledger.app.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

val CHART_COLORS = listOf(
    Color(0xFFFFCB05),
    Color(0xFFFF9F1C),
    Color(0xFFFF6B6B),
    Color(0xFF4ECDC4),
    Color(0xFF5B8FF9),
    Color(0xFFA78BFA),
    Color(0xFFF472B6),
    Color(0xFF94A3B8)
)

@Composable
fun LineChart(
    values: List<Long>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = C.Brand
) {
    val maxV = max(values.maxOrNull() ?: 0L, 1L)
    Canvas(modifier.fillMaxWidth().height(150.dp)) {
        val h = size.height
        val w = size.width
        val bottomPad = 18.dp.toPx()
        val topPad = 8.dp.toPx()
        val usable = h - bottomPad - topPad

        val gridPaint = Paint().apply {
            this.color = 0x14000000
            strokeWidth = 1.dp.toPx()
            isAntiAlias = true
        }
        for (i in 0..2) {
            val y = topPad + usable * i / 2f
            drawContext.canvas.nativeCanvas.drawLine(0f, y, w, y, gridPaint)
        }

        if (values.isEmpty()) return@Canvas

        val step = if (values.size <= 1) w else w / (values.size - 1)
        val points = values.mapIndexed { i, v ->
            val x = if (values.size <= 1) w / 2f else i * step
            val ratio = v.toFloat() / maxV.toFloat()
            Offset(x, topPad + usable * (1f - ratio))
        }

        val path = Path()
        points.forEachIndexed { i, p ->
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        points.forEachIndexed { i, p ->
            if (values[i] > 0) {
                drawCircle(Color.White, 3.4.dp.toPx(), p)
                drawCircle(color, 3.4.dp.toPx(), p, style = Stroke(width = 1.6.dp.toPx()))
            }
        }

        val textPaint = Paint().apply {
            this.color = 0xB3A5A5AD.toInt()
            textSize = 9.sp.toPx()
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val every = if (labels.size <= 7) 1 else (labels.size / 6).coerceAtLeast(1)
        labels.forEachIndexed { i, l ->
            if (i % every == 0 || i == labels.lastIndex) {
                val x = if (labels.size <= 1) w / 2f else i * (w / (labels.size - 1))
                drawContext.canvas.nativeCanvas.drawText(l, x, h - 3.dp.toPx(), textPaint)
            }
        }
    }
}

@Composable
fun DonutChart(
    slices: List<Pair<Long, Color>>,
    centerTop: String,
    centerBottom: String,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.first }.coerceAtLeast(1L)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 16.dp.toPx()
            val radius = (size.minDimension - stroke) / 2f
            val topLeft = Offset((size.width - radius * 2) / 2f, (size.height - radius * 2) / 2f)
            val arcSize = androidx.compose.ui.geometry.Size(radius * 2, radius * 2)

            drawArc(
                Color(0xFFF1F1F3), 0f, 360f, false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = stroke)
            )
            var start = -90f
            slices.forEach { (value, color) ->
                val sweep = 360f * value.toFloat() / total.toFloat()
                if (sweep > 0f) {
                    drawArc(
                        color, start + 1.2f, (sweep - 2.4f).coerceAtLeast(0.6f), false,
                        topLeft = topLeft, size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, fontSize = 11.sp, color = C.Ink3)
            Text(centerBottom, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = C.Ink)
        }
    }
}

@Composable
fun BarRow(
    label: String,
    ratio: Float,
    color: Color,
    trailing: String,
    icon: String? = null
) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            CategoryBadge(icon, size = 32)
            androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
        }
        Text(label, fontSize = 13.sp, color = C.Ink, modifier = Modifier.width(62.dp))
        Box(
            Modifier.weight(1f).height(6.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                .background(Color(0xFFF1F1F3))
        ) {
            Box(
                Modifier.fillMaxWidth(ratio.coerceIn(0.03f, 1f)).height(6.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
        androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
        Text(
            trailing,
            fontSize = 12.sp,
            color = C.Ink2,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(66.dp)
        )
    }
}

