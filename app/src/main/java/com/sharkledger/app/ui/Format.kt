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

private val ZONE: ZoneId = ZoneId.systemDefault()

fun toLocal(ms: Long): LocalDateTime = Instant.ofEpochMilli(ms).atZone(ZONE).toLocalDateTime()

fun fromLocal(dt: LocalDateTime): Long = dt.atZone(ZONE).toInstant().toEpochMilli()

fun monthRange(ym: YearMonth): Pair<Long, Long> {
    val from = ym.atDay(1).atStartOfDay(ZONE).toInstant().toEpochMilli()
    val to = ym.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant().toEpochMilli()
    return from to to
}

fun dayRange(date: LocalDate): Pair<Long, Long> {
    val from = date.atStartOfDay(ZONE).toInstant().toEpochMilli()
    val to = date.plusDays(1).atStartOfDay(ZONE).toInstant().toEpochMilli()
    return from to to
}

fun yearRange(year: Int): Pair<Long, Long> {
    val from = LocalDate.of(year, 1, 1).atStartOfDay(ZONE).toInstant().toEpochMilli()
    val to = LocalDate.of(year + 1, 1, 1).atStartOfDay(ZONE).toInstant().toEpochMilli()
    return from to to
}

fun monthKey(ym: YearMonth): String = ym.format(DateTimeFormatter.ofPattern("yyyy-MM"))

fun money(cents: Long, symbol: Boolean = true): String {
    val neg = cents < 0
    val v = abs(cents)
    val body = String.format(Locale.CHINA, "%,d.%02d", v / 100, v % 100)
    val sign = if (neg) "-" else ""
    return if (symbol) "$sign¥$body" else "$sign$body"
}

fun moneyPlain(cents: Long): String = money(cents, symbol = false)

/** 输入缓冲 "12.3" -> 123 分 */
fun parseAmountToCents(text: String): Long {
    if (text.isBlank() || text == ".") return 0
    val parts = text.split(".")
    val yuan = parts[0].ifBlank { "0" }.toLongOrNull() ?: 0
    val fenRaw = if (parts.size > 1) parts[1].take(2).padEnd(2, '0') else "00"
    val fen = fenRaw.toLongOrNull() ?: 0
    return yuan * 100 + fen
}

fun centsToInput(cents: Long): String {
    if (cents == 0L) return ""
    val y = cents / 100
    val f = cents % 100
    return if (f == 0L) y.toString() else String.format(Locale.CHINA, "%d.%02d", y, f).trimEnd('0')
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
