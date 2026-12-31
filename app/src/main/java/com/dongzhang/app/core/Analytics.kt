package com.dongzhang.app.core

import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.BodyMetric
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.periodLabel
import com.dongzhang.app.data.LogEntry
import java.time.LocalDate
import kotlin.math.abs

enum class Period(val label: String) {
    WEEK("周"), MONTH("月"), YEAR("年")
}

data class Bucket(
    val label: String,
    val from: Long,
    val to: Long,
    val value: Double = 0.0,
    val count: Int = 0
)

data class Progress(
    val current: Double,
    val target: Double,
    val ratio: Double,
    val unit: String,
    val label: String
)

data class DayWeight(
    val day: Long,
    val value: Double?,
    val ma: Double?,
    val reference: Boolean
)

object Analytics {

    // ---------------- 总量 ----------------

    fun sum(logs: List<LogEntry>, activityId: String, unit: String, from: Long, to: Long): Double =
        logs.asSequence()
            .filter { !it.deleted && it.activityId == activityId && it.unit == unit && it.at >= from && it.at < to }
            .sumOf { it.value }

    fun sumAnyUnit(logs: List<LogEntry>, activityId: String, from: Long, to: Long): Double =
        logs.asSequence()
            .filter { !it.deleted && it.activityId == activityId && it.at >= from && it.at < to }
            .sumOf { it.value }

    fun todaySum(logs: List<LogEntry>, activityId: String, unit: String): Double {
        val from = T.todayStart()
        return sum(logs, activityId, unit, from, from + 86_400_000L)
    }

    fun weekSum(logs: List<LogEntry>, activityId: String, unit: String): Double {
        val from = T.weekStart(T.todayStart())
        return sum(logs, activityId, unit, from, from + 7L * 86_400_000L)
    }

    fun logsOn(logs: List<LogEntry>, from: Long, to: Long, activityId: String? = null): List<LogEntry> =
        logs.filter {
            !it.deleted && it.at >= from && it.at < to && (activityId == null || it.activityId == activityId)
        }

    /** 有记录的不同天数 */
    fun activeDays(logs: List<LogEntry>, activityId: String, from: Long, to: Long): Int =
        logsOn(logs, from, to, activityId).map { T.toDate(it.at) }.distinct().size

    /** 连续有记录的天数（从今天或昨天往前数） */
    fun streak(logs: List<LogEntry>, activityId: String): Int {
        val days = logsOn(logs, 0, Long.MAX_VALUE, activityId).map { T.toDate(it.at) }.toSet()
        if (days.isEmpty()) return 0
        var cursor = LocalDate.now()
        if (!days.contains(cursor)) {
            cursor = cursor.minusDays(1)
            if (!days.contains(cursor)) return 0
        }
        var n = 0
        while (days.contains(cursor) && n < 999) {
            n++
            cursor = cursor.minusDays(1)
        }
        return n
    }

    // ---------------- 目标 ----------------

    fun progress(
        logs: List<LogEntry>,
        activity: ActivityDef,
        goal: Goal?
    ): Progress {
        if (goal == null) {
            return Progress(0.0, 0.0, 0.0, activity.defaultUnit, "未设目标")
        }
        val from: Long
        val to: Long
        when (goal.period) {
            "day" -> {
                from = T.todayStart()
                to = from + 86_400_000L
            }
            "month" -> {
                val d = T.toDate(T.now())
                from = T.startOfDay(d.withDayOfMonth(1))
                to = T.startOfDay(d.withDayOfMonth(1).plusMonths(1))
            }
            else -> {
                from = T.weekStart(T.todayStart())
                to = from + 7L * 86_400_000L
            }
        }
        val current = if (goal.metric == "days") {
            activeDays(logs, activity.id, from, to).toDouble()
        } else {
            sum(logs, activity.id, goal.unit, from, to)
        }
        val ratio = if (goal.target > 0) (current / goal.target).coerceIn(0.0, 1.0) else 0.0
        val label = when {
            goal.metric == "days" -> "${goal.periodLabel()}打卡"
            goal.period == "day" -> "今日"
            goal.period == "month" -> "本月"
            else -> "本周"
        }
        return Progress(current, goal.target, ratio, goal.unit, label)
    }

    // ---------------- 分桶 ----------------

    fun periodRange(period: Period, now: Long = T.now()): Pair<Long, Long> = when (period) {
        Period.WEEK -> {
            val s = T.weekStart(now)
            s to s + 7L * 86_400_000L
        }
        Period.MONTH -> {
            val d = T.toDate(now)
            val s = T.startOfDay(d.withDayOfMonth(1))
            val e = T.startOfDay(d.withDayOfMonth(1).plusMonths(1))
            s to e
        }
        Period.YEAR -> {
            val d = T.toDate(now)
            val s = T.startOfDay(d.withDayOfYear(1))
            val e = T.startOfDay(d.withDayOfYear(1).plusYears(1))
            s to e
        }
    }

    fun previousRange(period: Period, now: Long = T.now()): Pair<Long, Long> {
        val d = T.toDate(now)
        return when (period) {
            Period.WEEK -> {
                val s = T.startOfDay(T.weekStart(d).minusWeeks(1))
                s to s + 7L * 86_400_000L
            }
            Period.MONTH -> {
                val s = T.startOfDay(d.withDayOfMonth(1).minusMonths(1))
                val e = T.startOfDay(d.withDayOfMonth(1))
                s to e
            }
            Period.YEAR -> {
                val s = T.startOfDay(d.withDayOfYear(1).minusYears(1))
                val e = T.startOfDay(d.withDayOfYear(1))
                s to e
            }
        }
    }

    fun buckets(
        logs: List<LogEntry>,
        activityId: String,
        unit: String,
        period: Period,
        now: Long = T.now()
    ): List<Bucket> {
        val (from, to) = periodRange(period, now)
        val list = when (period) {
            Period.WEEK -> {
                val labels = listOf("一", "二", "三", "四", "五", "六", "日")
                (0 until 7).map { i ->
                    val s = from + i * 86_400_000L
                    Bucket(labels[i], s, s + 86_400_000L)
                }
            }
            Period.MONTH -> {
                val days = ((to - from) / 86_400_000L).toInt()
                val chunks = (0 until days step 7).toList()
                chunks.map { start ->
                    val s = from + start * 86_400_000L
                    val e = minOf(to, s + 7L * 86_400_000L)
                    val d1 = T.toDate(s).dayOfMonth
                    val d2 = T.toDate(e - 1).dayOfMonth
                    Bucket("$d1-$d2", s, e)
                }
            }
            Period.YEAR -> (0 until 12).map { m ->
                val d = T.toDate(from).plusMonths(m.toLong())
                val s = T.startOfDay(d)
                val e = T.startOfDay(d.plusMonths(1))
                Bucket("${d.monthValue}月", s, e)
            }
        }
        return list.map { b ->
            val items = logs.filter {
                !it.deleted && it.activityId == activityId && it.unit == unit && it.at >= b.from && it.at < b.to
            }
            b.copy(value = items.sumOf { it.value }, count = items.size)
        }
    }

    /**
     * 运动构成：按「记录条数」算占比，不按数值求和。
     * 快走的 4018 步和深蹲的 15 组加在一起没有意义，条数才是可比的。
     */
    fun distribution(
        logs: List<LogEntry>,
        activities: List<ActivityDef>,
        from: Long,
        to: Long
    ): List<Pair<ActivityDef, Int>> {
        // 习惯类（喝水/睡眠/冥想）另有自己的卡片，混进「运动构成」会一条喝水
        // 就吃掉整根彩条，看不出真正在练什么。
        return activities.filter { !ActivityKind.isHabit(it.kind) }.mapNotNull { a ->
            val n = logs.count {
                !it.deleted && it.activityId == a.id && it.at >= from && it.at < to
            }
            if (n > 0) a to n else null
        }.sortedByDescending { it.second }
    }

    // ---------------- 体重 ----------------

    fun weightSeries(metrics: List<BodyMetric>, days: Int, now: Long = T.now()): List<DayWeight> {
        val end = T.todayStart()
        val start = T.plusDays(end, -(days - 1).toLong())
        val weights = metrics.filter { it.kind == "weight" && !it.deleted }
        val byDay = weights.groupBy { T.toDate(it.at) }

        val daily = (0 until days).map { i ->
            val day = T.toDate(start).plusDays(i.toLong())
            val items = byDay[day].orEmpty()
            val real = items.filter { !it.reference }.maxByOrNull { it.at }
            val any = items.maxByOrNull { it.at }
            DayWeight(
                day = T.startOfDay(day),
                value = (real ?: any)?.value,
                ma = null,
                reference = real == null && any != null
            )
        }

        // 7 日滑动平均：按日历天算，缺的那天跳过但不拉长窗口
        val withMa = daily.mapIndexed { idx, p ->
            val win = daily.subList(maxOf(0, idx - 6), idx + 1)
                .mapNotNull { it.value }
            val ma = if (win.size >= 3) win.average() else null
            p.copy(ma = ma)
        }
        return withMa
    }

    fun latestWeight(metrics: List<BodyMetric>): Double? =
        metrics.filter { it.kind == "weight" && !it.deleted }.maxByOrNull { it.at }?.value

    fun bmi(weight: Double?, heightCm: Double): Double? {
        if (weight == null || heightCm <= 0) return null
        val h = heightCm / 100.0
        return weight / (h * h)
    }

    fun bmiLabel(bmi: Double): String = when {
        bmi < 18.5 -> "偏瘦"
        bmi < 24 -> "正常"
        bmi < 28 -> "偏胖"
        else -> "肥胖"
    }

    /** 周变化率：近 7 天均值 vs 前 7 天均值 */
    fun weeklyChange(series: List<DayWeight>): Double? {
        if (series.size < 14) return null
        val last = series.takeLast(7).mapNotNull { it.value }
        val prev = series.dropLast(7).takeLast(7).mapNotNull { it.value }
        if (last.isEmpty() || prev.isEmpty()) return null
        return last.average() - prev.average()
    }

    /** 21 天平台期判定 */
    fun isPlateau(series: List<DayWeight>): Boolean {
        if (series.size < 42) return false
        val a = series.takeLast(21).mapNotNull { it.value }
        val b = series.dropLast(21).takeLast(21).mapNotNull { it.value }
        if (a.isEmpty() || b.isEmpty()) return false
        return abs(a.average() - b.average()) < 0.12
    }
}
