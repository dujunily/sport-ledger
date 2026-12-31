package com.dongzhang.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/** 时间工具。用 java.time，minSdk 26 可直接用，不需要 desugaring。 */
object T {

    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun now(): Long = System.currentTimeMillis()

    fun toDate(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()

    fun toDateTime(ts: Long): LocalDateTime = Instant.ofEpochMilli(ts).atZone(zone).toLocalDateTime()

    fun startOfDay(ts: Long): Long = toDate(ts).atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfDay(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()

    fun endOfDay(ts: Long): Long = startOfDay(ts) + 86_400_000L

    fun todayStart(): Long = startOfDay(LocalDate.now())

    /** 周一为一周起点 */
    fun weekStart(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - 1).toLong())

    fun weekStart(ts: Long): Long = startOfDay(weekStart(toDate(ts)))

    /** ISO 周数（周一开头、第 1 周含 1 月 4 日），和「第 N 周」的日常说法一致 */
    fun weekOfYear(ts: Long): Int = toDate(ts).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

    fun monthStart(d: LocalDate): LocalDate = d.withDayOfMonth(1)

    fun monthStart(ts: Long): Long = startOfDay(monthStart(toDate(ts)))

    fun yearStart(ts: Long): Long = startOfDay(toDate(ts).withDayOfYear(1))

    fun plusDays(ts: Long, days: Long): Long = toDate(ts).plusDays(days).let { startOfDay(it) }

    fun plusMonths(ts: Long, months: Long): Long = toDate(ts).plusMonths(months).let { startOfDay(it) }

    fun daysBetween(from: Long, to: Long): Long =
        ChronoUnit.DAYS.between(toDate(from), toDate(to))

    fun hhmm(ts: Long): String {
        val t = toDateTime(ts)
        return String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
    }

    fun md(ts: Long): String {
        val d = toDate(ts)
        return "${d.monthValue}月${d.dayOfMonth}日"
    }

    fun mdShort(ts: Long): String {
        val d = toDate(ts)
        return String.format(Locale.US, "%02d-%02d", d.monthValue, d.dayOfMonth)
    }

    fun weekdayCn(ts: Long): String = "周" + "一二三四五六日"[toDate(ts).dayOfWeek.value - 1]

    fun relativeDay(ts: Long): String {
        val today = LocalDate.now()
        val d = toDate(ts)
        return when (ChronoUnit.DAYS.between(d, today)) {
            0L -> "今天"
            1L -> "昨天"
            2L -> "前天"
            else -> if (d.year == today.year) md(ts) else "${d.year}年${d.monthValue}月${d.dayOfMonth}日"
        }
    }

    fun dayOfMonth(ts: Long): Int = toDate(ts).dayOfMonth

    /**
     * 相对时间：「刚刚 / N 分钟前 / N 小时前 / 今天 08:30 / 昨天 / 3月8日」。
     * 同步页的「上次成功 · 刚刚」用的就是它——绝对时间戳对用户没意义，
     * 「多久之前」才回答得了「我刚才记的那笔传上去没有」。
     */
    fun relative(ts: Long): String {
        val diff = System.currentTimeMillis() - ts
        if (diff < 60_000L) return "刚刚"
        if (diff < 3_600_000L) return "${diff / 60_000L} 分钟前"
        val today = todayStart()
        return when {
            ts >= today -> hhmm(ts)
            ts >= today - 86_400_000L -> "昨天"
            diff < 30L * 86_400_000L -> md(ts)
            else -> md(ts) + (toDate(ts).year.takeIf { it != LocalDate.now().year }?.let { " ${it}年" } ?: "")
        }
    }

    /** 当天第几分钟，用于提醒时段比较 */
    fun minuteOfDay(ts: Long): Int {
        val t = toDateTime(ts)
        return t.hour * 60 + t.minute
    }

    fun atMinuteOfDay(dayStart: Long, minute: Int): Long = dayStart + minute * 60_000L
}

/**
 * 数字显示：整数不带小数点，小数最多保留两位、去掉没意义的 0。
 *
 * 以前固定一位，体重记 82.45 就显示成 82.5——用户填的是两位，显示的却是一位，
 * 看上去像被改了数。现在按实际精度显示：82 → "82"，82.5 → "82.5"，82.45 → "82.45"。
 * 上限两位是因为秤的读数就到两位，再多就是浮点噪声。
 */
object Fmt {
    fun v(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        if (abs(value - floor(value)) < 0.001) return value.toLong().toString()
        // 先按两位格式化，再把尾随的 0 和小数点一起去掉，
        // 避免出现 "82.50" 这种「假装精确到两位」的写法
        return String.format(Locale.US, "%.2f", value)
            .trimEnd('0')
            .trimEnd('.')
            // 极小的数被 trim 成空串（如 0.001 → "0.00" → "0." → "0"）不会走到这里，
            // 但 "-0" 之类的边界也要兜住
            .let { if (it.isEmpty() || it == "-" || it == "-0") "0" else it }
    }

    fun pct(value: Double): String = "${value.toInt()}%"

    fun signed(value: Double, unit: String = ""): String {
        val s = if (value > 0) "+" else ""
        return s + v(value) + unit
    }

    fun duration(sec: Int): String {
        val m = sec / 60
        val s = sec % 60
        return if (m > 0) "${m}分${s}秒" else "${s}秒"
    }
}
