package com.dongzhang.app.reminder

import com.dongzhang.app.core.T

/**
 * 提醒时刻的纯计算逻辑。
 *
 * 两种完全不同的调度：
 *  - 久坐是「状态机」：距上次起身超过 N 分钟才响，起身即重置。
 *  - 喝水是「进度条」：剩余量 ÷ 剩余时间，动态算下一次。
 * 用同一个「每 N 分钟」循环是实现这两件事最常见的错误。
 */
object ReminderEngine {

    private const val MIN = 60_000L
    private const val DAY = 86_400_000L

    /** 午休时段：12:30–13:30，两种提醒共用 */
    private const val LUNCH_FROM = 12 * 60 + 30
    private const val LUNCH_TO = 13 * 60 + 30

    private fun weekday(d: java.time.LocalDate): Boolean =
        d.dayOfWeek.value in 1..5

    /** 落在午休里的时刻统一推到午休结束 */
    private fun shiftLunch(next: Long, enabled: Boolean): Long {
        if (!enabled) return next
        val day = T.startOfDay(next)
        val from = day + LUNCH_FROM * MIN
        val to = day + LUNCH_TO * MIN
        return if (next in from until to) to else next
    }

    /** 在 now 所在的窗口之前/之内，找下一个可用窗口 */
    private fun nextWindow(now: Long, from: Int, to: Int, weekdayOnly: Boolean): Pair<Long, Long> {
        var day = T.toDate(now)
        var guard = 0
        while (guard++ < 14) {
            if (!weekdayOnly || weekday(T.toDate(T.startOfDay(day)))) {
                val base = T.startOfDay(day)
                val start = base + from * MIN
                val end = base + to * MIN
                if (end > now) {
                    return start to end
                }
            }
            day = day.plusDays(1)
        }
        val base = T.startOfDay(day)
        return base + from * MIN to base + to * MIN
    }

    /**
     * 久坐：下一次提醒时刻。返回 null 表示不需要排。
     */
    fun nextSed(
        now: Long,
        s: com.dongzhang.app.data.ReminderSettings,
        lastResetAt: Long,
        firedToday: Int,
        muted: Boolean
    ): Long? {
        if (!s.sedOn) return null
        if (muted) return null
        if (firedToday >= s.sedCap) return null

        val (start, end) = nextWindow(now, s.sedFrom, s.sedTo, s.sedWeekdayOnly)
        var base = if (lastResetAt in start..end) lastResetAt else start
        if (base < start) base = start

        var next = base + s.sedInterval * MIN
        if (next <= now) {
            // 闹钟被系统吞掉过，不要立刻补响，给一个短缓冲
            next = now + 5 * MIN
        }
        if (next > end) {
            val (s2, _) = nextWindow(end + 1, s.sedFrom, s.sedTo, s.sedWeekdayOnly)
            next = s2 + s.sedInterval * MIN
        }
        // 午休静音：落在 12:30–13:30 的往后推到午休结束
        next = shiftLunch(next, s.sedLunchBreak)
        // 推出午休后若已出窗口（比如时段只到 13:00），直接顺到下一天
        if (next > end) {
            val (s2, _) = nextWindow(end + 1, s.sedFrom, s.sedTo, s.sedWeekdayOnly)
            next = shiftLunch(s2 + s.sedInterval * MIN, s.sedLunchBreak)
        }
        return if (next > now) next else null
    }

    /**
     * 喝水：按剩余量排期。已达标返回 null（达标即停，只发一条祝贺由上层处理）。
     */
    fun nextWater(
        now: Long,
        s: com.dongzhang.app.data.ReminderSettings,
        consumedToday: Int,
        firedToday: Int,
        muted: Boolean
    ): Long? {
        if (!s.waterOn) return null
        if (muted) return null
        if (s.waterGoal <= 0) return null   // 没设目标就不提醒
        if (firedToday >= s.waterCap) return null
        val left = s.waterGoal - consumedToday
        if (left <= 0 && s.waterStopWhenDone) return null

        val (start, end) = nextWindow(now, s.waterFrom, s.waterTo, false)
        if (now < start) return start + 30 * MIN
        if (now >= end) {
            val (s2, _) = nextWindow(end + 1, s.waterFrom, s.waterTo, false)
            return s2 + 30 * MIN
        }

        val remainMin = ((end - now) / MIN).toInt().coerceAtLeast(1)
        val slots = ((left + s.waterCup - 1) / s.waterCup).coerceAtLeast(1)
        val gap = if (s.waterSmart) {
            (remainMin / slots).coerceIn(20, 90)
        } else {
            60
        }
        val next = shiftLunch(now + gap * MIN, s.waterLunchBreak)
        return if (next < end) next else null
    }

    /** 补记提醒：每天固定时间，今天没记录才发 */
    fun nextCheckin(
        now: Long,
        s: com.dongzhang.app.data.ReminderSettings,
        hasLogToday: Boolean,
        muted: Boolean
    ): Long? {
        if (!s.ckinOn) return null
        if (muted) return null
        val today = T.startOfDay(now)
        val at = today + s.ckinAt * MIN
        if (at > now) {
            return if (hasLogToday) at else at
        }
        // 今天已过点：只有「今天还没记」才补发一次（5 分钟内）
        if (!hasLogToday && now - at < 5 * MIN) return now + MIN
        return T.startOfDay(today + DAY) + s.ckinAt * MIN
    }

    /** 给 UI 用：下次提醒的可读描述 */
    fun describe(now: Long, target: Long?): String {
        if (target == null) return "不再提醒"
        val today = T.startOfDay(now)
        val diff = target - now
        val hm = T.hhmm(target)
        return when {
            target < today + DAY -> "今天 $hm"
            target < today + 2 * DAY -> "明天 $hm"
            else -> {
                val d = T.toDate(target)
                "${d.monthValue}月${d.dayOfMonth}日 $hm"
            }
        }.let { if (diff < 60 * MIN && diff > 0) "$it · ${diff / MIN + 1} 分钟后" else it }
    }
}
