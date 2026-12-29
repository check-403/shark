package com.sharkledger.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 单笔流水的分享卡片，1080x1200，纯 Canvas 绘制。 */
object RecordCard {

    private const val W = 1080
    private const val PAD = 80f

    private val brand = Color.parseColor("#FFCB05")
    private val ink = Color.parseColor("#17171A")
    private val ink2 = Color.parseColor("#6E6E76")
    private val ink3 = Color.parseColor("#A5A5AD")
    private val income = Color.parseColor("#0E9F6E")
    private val card = Color.parseColor("#FAFAFB")

    private val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE HH:mm", Locale.CHINA)

    fun render(record: RecordItem, bookName: String, labelNames: List<String>): Bitmap {
        val isTransfer = record.type == RecType.TRANSFER
        val rows = buildList {
            add("时间" to toLocal(record.occurredAt).format(dateFmt))
            if (record.note.isNotBlank()) add("备注" to record.note.take(18))
            if (labelNames.isNotEmpty()) add("标签" to labelNames.take(3).joinToString(" ") { "#$it" })
            add("账本" to bookName.ifBlank { "日常账本" })
        }
        // 卡片高度随信息行数变化，避免行数少时留大片空白
        val cardTop = 530f
        val cardBottom = cardTop + 76f + (rows.size - 1) * 84f + 52f
        val h = (cardBottom + 190f).toInt()

        val bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        // 顶部色条
        c.drawRect(0f, 0f, W.toFloat(), 14f, fill(brand))

        val title = if (isTransfer) "转账" else record.categoryName.ifBlank { "未分类" }

        // 分类名
        c.drawText(title, W / 2f, 210f, alignCenter(text(40f, ink, bold = true)))

        // 金额
        val sign = when (record.type) {
            RecType.INCOME -> "+"
            RecType.EXPENSE -> "-"
            else -> ""
        }
        c.drawText(
            "$sign${money(record.amount)}",
            W / 2f, 372f,
            alignCenter(text(104f, if (record.type == RecType.INCOME) income else ink, bold = true))
        )

        // 账户 / 转账路径
        val accountLine = if (isTransfer) {
            "${record.accountName} → ${record.toAccountName.ifBlank { "?" }}"
        } else {
            record.accountName.ifBlank { "未指定账户" }
        }
        c.drawText(accountLine, W / 2f, 452f, alignCenter(text(26f, ink2)))

        // 中间信息卡
        c.drawRoundRect(RectF(PAD, cardTop, W - PAD, cardBottom), 28f, 28f, fill(card))
        var y = cardTop + 76f
        rows.forEach { (label, value) ->
            c.drawText(label, PAD + 44f, y, text(24f, ink3))
            c.drawText(value, W - PAD - 44f, y, alignRight(text(26f, ink)))
            y += 84f
        }

        // 页脚
        c.drawText("鲨鱼账本", W / 2f, h - 96f, alignCenter(text(28f, ink3, bold = true)))
        c.drawText("数据仅存于本机", W / 2f, h - 58f, alignCenter(text(20f, ink3)))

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

    private fun alignCenter(paint: Paint) = paint.apply { textAlign = Paint.Align.CENTER }

    private fun alignRight(paint: Paint) = paint.apply { textAlign = Paint.Align.RIGHT }
}
