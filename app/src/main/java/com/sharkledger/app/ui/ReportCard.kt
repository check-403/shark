package com.sharkledger.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.sharkledger.app.data.CategoryTotal
import com.sharkledger.app.data.MonthSummary
import java.time.YearMonth

/** 把当月账单画成分享卡片（纯 Canvas 绘制，高度随分类数量自增，不留大片空白）。 */
object ReportCard {

    private const val W = 1080
    private const val PAD = 72f
    private const val HEADER = 430f
    private const val TITLE_Y = 746f
    private const val ROW_TOP = 806f
    private const val ROW_H = 96f

    private val brand = Color.parseColor("#FFCB05")
    private val ink = Color.parseColor("#17171A")
    private val ink2 = Color.parseColor("#6E6E76")
    private val ink3 = Color.parseColor("#A5A5AD")
    private val track = Color.parseColor("#F1F1F3")
    private val bars = intArrayOf(
        Color.parseColor("#F0B900"),
        Color.parseColor("#FFD64D"),
        Color.parseColor("#FFC078"),
        Color.parseColor("#F4A261"),
        Color.parseColor("#E76F51")
    )

    fun render(
        ym: YearMonth,
        summary: MonthSummary,
        totals: List<CategoryTotal>,
        days: Int,
        count: Int,
        maxSingle: Long
    ): Bitmap {
        val rows = totals.take(5)
        val rowCount = rows.size.coerceAtLeast(1)
        val statsY = ROW_TOP + rowCount * ROW_H + 44f
        val h = (statsY + 190f).toInt()

        val bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        // 头部
        c.drawRect(0f, 0f, W.toFloat(), HEADER, fill(brand))
        c.drawText("${ym.year}年${ym.monthValue}月", PAD, 118f, text(44f, ink, bold = true))
        c.drawText("月度账单", PAD, 172f, text(26f, Color.parseColor("#996600")))
        c.drawText("本月支出", PAD, 286f, text(24f, Color.parseColor("#806000")))
        c.drawText(money(summary.expense), PAD, 386f, text(82f, ink, bold = true))

        // 收入 / 结余
        val label = text(24f, ink3)
        val value = text(40f, ink, bold = true)
        c.drawText("收入", PAD, 540f, label)
        c.drawText(money(summary.income), PAD, 596f, value)
        c.drawText("结余", PAD + 420f, 540f, label)
        c.drawText(money(summary.balance), PAD + 420f, 596f, value)
        c.drawRect(PAD, 668f, W - PAD, 669.5f, fill(Color.parseColor("#EDEDF0")))

        // 分类排行
        c.drawText("支出排行", PAD, TITLE_Y, text(28f, ink, bold = true))
        c.drawText("共 $count 笔", W - PAD, TITLE_Y, alignRight(text(22f, ink3)))

        if (rows.isEmpty()) {
            c.drawText("本月还没有支出记录", PAD, ROW_TOP + 24f, text(26f, ink3))
        } else {
            val max = rows.maxOf { it.total }.coerceAtLeast(1L)
            var y = ROW_TOP
            rows.forEachIndexed { i, t ->
                c.drawText(t.name, PAD, y, text(28f, ink))
                c.drawText(money(t.total), W - PAD, y, alignRight(text(28f, ink, bold = true)))
                val ratio = t.total.toFloat() / max.toFloat()
                c.drawRoundRect(RectF(PAD, y + 18f, W - PAD, y + 32f), 7f, 7f, fill(track))
                c.drawRoundRect(
                    RectF(PAD, y + 18f, PAD + (W - PAD * 2) * ratio, y + 32f), 7f, 7f,
                    fill(bars[i % bars.size])
                )
                y += ROW_H
            }
        }

        // 关键指标
        val stats = listOf(
            "日均支出" to money(summary.expense / ym.lengthOfMonth()),
            "最大单笔" to money(maxSingle),
            "记账天数" to "${days} 天"
        )
        stats.forEachIndexed { i, (name, v) ->
            val x = PAD + i * 312f
            c.drawText(name, x, statsY, text(22f, ink3))
            c.drawText(v, x, statsY + 46f, text(34f, ink, bold = true))
        }

        // 页脚
        c.drawText("鲨鱼账本 · 数据仅存于本机", PAD, h - 56f, text(22f, ink3))
        c.drawText(
            "${ym.year}.${ym.monthValue.toString().padStart(2, '0')}",
            W - PAD, h - 56f, alignRight(text(22f, ink3))
        )

        return bmp
    }

    private fun fill(color: Int) = Paint().apply {
        isAntiAlias = true
        this.color = color
        style = Paint.Style.FILL
    }

    private fun text(size: Float, color: Int, bold: Boolean = false) = Paint().apply {
        isAntiAlias = true
        this.color = color
        textSize = size
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun alignRight(paint: Paint) = paint.apply { textAlign = Paint.Align.RIGHT }
}
