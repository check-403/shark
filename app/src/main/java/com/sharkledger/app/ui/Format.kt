package com.sharkledger.app.ui

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private fun zone(): ZoneId = ZoneId.systemDefault()

fun toLocal(ms: Long): LocalDateTime = Instant.ofEpochMilli(ms).atZone(zone()).toLocalDateTime()

fun fromLocal(dt: LocalDateTime): Long = dt.atZone(zone()).toInstant().toEpochMilli()

fun monthRange(ym: YearMonth): Pair<Long, Long> {
    val z = zone()
    val from = ym.atDay(1).atStartOfDay(z).toInstant().toEpochMilli()
    val to = ym.plusMonths(1).atDay(1).atStartOfDay(z).toInstant().toEpochMilli()
    return from to to
}

fun dayRange(date: LocalDate): Pair<Long, Long> {
    val z = zone()
    val from = date.atStartOfDay(z).toInstant().toEpochMilli()
    val to = date.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli()
    return from to to
}

fun yearRange(year: Int): Pair<Long, Long> {
    val z = zone()
    val from = LocalDate.of(year, 1, 1).atStartOfDay(z).toInstant().toEpochMilli()
    val to = LocalDate.of(year + 1, 1, 1).atStartOfDay(z).toInstant().toEpochMilli()
    return from to to
}

fun monthKey(ym: YearMonth): String = ym.format(DateTimeFormatter.ofPattern("yyyy-MM"))

fun money(cents: Long, symbol: Boolean = true): String {
    val neg = cents < 0
    val v = if (cents == Long.MIN_VALUE) Long.MAX_VALUE else abs(cents)
    val body = String.format(Locale.CHINA, "%,d.%02d", v / 100, v % 100)
    val sign = if (neg) "-" else ""
    return if (symbol) "$sign¥$body" else "$sign$body"
}

fun moneyPlain(cents: Long): String = money(cents, symbol = false)

/**
 * 输入缓冲转分（纯整数运算，避免 Double 乘法截断误差）：
 * - "12.3" -> 1230 分
 * - "-12.34" -> -1234 分
 * - "-0.50" -> -50 分
 * 非法格式或整数部分超过 12 位时返回 0L，防止溢出。
 */
fun parseAmountToCents(text: String): Long {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0L
    val negative = trimmed.startsWith('-')
    val unsigned = if (negative) trimmed.substring(1) else trimmed
    if (unsigned.isEmpty() || unsigned == ".") return 0L
    val parts = unsigned.split('.')
    if (parts.size > 2) return 0L
    val intPart = parts[0]
    val fracPart = if (parts.size == 2) parts[1] else ""
    if (intPart.length > 12) return 0L
    if (intPart.any { !it.isDigit() } || fracPart.any { !it.isDigit() }) return 0L
    val yuan = if (intPart.isEmpty()) 0L else intPart.toLongOrNull() ?: return 0L
    val fenStr = fracPart.take(2).padEnd(2, '0')
    val fen = if (fenStr.isEmpty()) 0L else fenStr.toLongOrNull() ?: return 0L
    val magnitude = yuan * 100L + fen
    return if (negative && magnitude != 0L) -magnitude else magnitude
}

fun centsToInput(cents: Long): String {
    if (cents == 0L) return ""
    val neg = cents < 0L
    val v = if (cents == Long.MIN_VALUE) Long.MAX_VALUE else abs(cents)
    val y = v / 100L
    val f = v % 100L
    val body = if (f == 0L) y.toString() else String.format(Locale.US, "%d.%02d", y, f).trimEnd('0')
    return if (neg) "-$body" else body
}

private val WEEK = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun weekName(dow: DayOfWeek): String = WEEK[dow.value - 1]

fun dayTitle(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日 ${weekName(date.dayOfWeek)}"

fun shortDate(date: LocalDate): String =
    if (date.year == LocalDate.now().year) "${date.monthValue}月${date.dayOfMonth}日"
    else "${date.year}年${date.monthValue}月${date.dayOfMonth}日"

fun relativeDayTitle(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "今天 ${weekName(date.dayOfWeek)}"
        today.minusDays(1) -> "昨天 ${weekName(date.dayOfWeek)}"
        else -> dayTitle(date)
    }
}

fun timeText(ms: Long): String = toLocal(ms).format(DateTimeFormatter.ofPattern("HH:mm"))

fun nowAt(date: LocalDate, time: LocalTime): Long = fromLocal(LocalDateTime.of(date, time))

fun ymTitle(ym: YearMonth): String = "${ym.year}年${ym.monthValue}月"

fun percent(part: Long, whole: Long): Float =
    if (whole <= 0) 0f else (part.toDouble() / whole.toDouble()).toFloat()

/** 解析以逗号分隔的 id 列表（记录里的标签字段）。 */
fun parseIdList(raw: String): List<Long> =
    if (raw.isBlank()) emptyList()
    else raw.split(',').mapNotNull { it.trim().toLongOrNull() }

fun joinIds(ids: Collection<Long>): String = ids.joinToString(",")

/** 版本号唯一来源：build.gradle 的 versionName，避免界面里到处硬编码。 */
fun appVersion(context: android.content.Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
}.getOrDefault("")
