package com.dongzhang.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.dongzhang.app.core.T
import com.dongzhang.app.data.AppDatabase
import com.dongzhang.app.data.DongzhangDao
import com.dongzhang.app.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 用 AlarmManager 排「一次性」闹钟，每次触发后由接收器重排。
 *
 * 为什么不用 setRepeating：周期性闹钟在安卓上会被系统对齐成「差不多那个时段」，
 * 误差可能到十几分钟。setExactAndAllowWhileIdle + 每次重排，才能把误差压到 1–2 分钟。
 */
object ReminderScheduler {

    const val TYPE_SED = "sed"
    const val TYPE_WATER = "water"
    const val TYPE_CKIN = "ckin"

    private const val REQ_SED = 1001
    private const val REQ_WATER = 1002
    private const val REQ_CKIN = 1003

    fun reschedule(context: Context) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch { rescheduleNow(app) }
    }

    suspend fun rescheduleNow(context: Context) {
        val app = context.applicationContext
        val store = SettingsStore.get(app)
        val dao = AppDatabase.get(app).dao()
        val s = store.current.reminder
        val now = System.currentTimeMillis()

        val consumed = todayWater(dao)
        val logged = hasLogToday(dao)

        // ---- 久坐 ----
        val sedAt = ReminderEngine.nextSed(
            now, s, store.sedLastResetAt, store.firedToday(TYPE_SED), store.isMutedToday(TYPE_SED)
        )
        schedule(app, TYPE_SED, REQ_SED, sedAt)

        // ---- 喝水 ----
        val waterAt = ReminderEngine.nextWater(
            now, s, consumed, store.firedToday(TYPE_WATER), store.isMutedToday(TYPE_WATER)
        )
        schedule(app, TYPE_WATER, REQ_WATER, waterAt)

        // ---- 补记 ----
        val ckinAt = ReminderEngine.nextCheckin(
            now, s, logged, store.isMutedToday(TYPE_CKIN)
        )
        schedule(app, TYPE_CKIN, REQ_CKIN, ckinAt)
    }

    /**
     * 这一刻每种提醒的状态：排在什么时候、或者为什么不排。
     *
     * 「提醒没响」最大的问题是没有现场：到底是没排上、还是排了没到点、
     * 还是到点了通知被系统挡了。这里把前两问的答案直接摆到界面上。
     */
    suspend fun probe(context: Context, type: String): Probe {
        val app = context.applicationContext
        val store = SettingsStore.get(app)
        val dao = AppDatabase.get(app).dao()
        val s = store.current.reminder
        val now = System.currentTimeMillis()
        val at = store.scheduledAt(type)
        if (at > now) return Probe(at, "已排期")
        val why = when (type) {
            TYPE_WATER -> when {
                !s.waterOn -> "喝水提醒已关闭"
                store.isMutedToday(type) -> "今天被「今天不提醒」压住了"
                s.waterGoal <= 0 -> "还没设每日目标，设了才会提醒"
                store.firedToday(type) >= s.waterCap -> "今天已提醒 ${s.waterCap} 次，到上限了"
                s.waterStopWhenDone && todayWater(dao) >= s.waterGoal -> "今天已达标"
                now < T.startOfDay(now) + s.waterFrom * 60_000L -> "还没到生效时段"
                now >= T.startOfDay(now) + s.waterTo * 60_000L -> "今天已过生效时段"
                else -> "这段时间内没有合适的时刻"
            }
            TYPE_SED -> when {
                !s.sedOn -> "久坐提醒已关闭"
                store.isMutedToday(type) -> "今天被「今天不提醒」压住了"
                store.firedToday(type) >= s.sedCap -> "今天已提醒 ${s.sedCap} 次，到上限了"
                s.sedWeekdayOnly && java.time.LocalDate.now().dayOfWeek.value !in 1..5 -> "只在工作日提醒"
                else -> "今天已过生效时段"
            }
            else -> when {
                !s.ckinOn -> "补记提醒已关闭"
                store.isMutedToday(type) -> "今天被「今天不提醒」压住了"
                hasLogToday(dao) -> "今天已经记过了，不用提醒"
                else -> "今天已过点，明天同一时间"
            }
        }
        return Probe(0L, why)
    }

    /** [at] = 0 表示当前没排，[why] 是给人看的原因 */
    data class Probe(val at: Long, val why: String)

    /** 一次把三种提醒的现场信息取齐，给「提醒中心」展示 */
    data class Diag(
        val waterAt: Long,
        val waterWhy: String,
        val sedAt: Long,
        val sedWhy: String,
        val ckinAt: Long,
        val ckinWhy: String,
        val waterToday: Int = 0,
        val fireAt: Long,
        val fireOk: Boolean,
        val fireType: String,
        val fireMiss: String,
    )

    suspend fun snapshot(context: Context): Diag {
        val w = probe(context, TYPE_WATER)
        val s = probe(context, TYPE_SED)
        val c = probe(context, TYPE_CKIN)
        val store = SettingsStore.get(context.applicationContext)
        return Diag(
            waterAt = w.at, waterWhy = w.why,
            sedAt = s.at, sedWhy = s.why,
            ckinAt = c.at, ckinWhy = c.why,
            waterToday = todayWater(AppDatabase.get(context.applicationContext).dao()),
            fireAt = store.lastFireAt,
            fireOk = store.lastFireOk,
            fireType = store.lastFireType,
            fireMiss = store.lastFireMiss,
        )
    }

    private fun schedule(ctx: Context, type: String, req: Int, at: Long?) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val store = SettingsStore.get(ctx)
        val pi = firingIntent(ctx, type, req)
        if (at == null) {
            am.cancel(pi)
            pi.cancel()
            store.setScheduledAt(type, 0L)
            return
        }
        if (at <= System.currentTimeMillis()) {
            store.setScheduledAt(type, 0L)
            return
        }
        val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
        val ok = runCatching {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                // 没拿到精确闹钟权限：退化成非精确，至少还会响，只是可能晚几分钟
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
            true
        }.getOrDefault(false)
        // 只记真正交到系统手里的那一个，界面显示的就是它
        store.setScheduledAt(type, if (ok) at else 0L)
    }

    /** 「稍后 15 分钟」：一次性补排，不占用每日上限 */
    fun snooze(ctx: Context, type: String, minutes: Int = 15) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val req = when (type) {
            TYPE_SED -> 1101
            TYPE_WATER -> 1102
            else -> 1103
        }
        val i = Intent(ctx, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE
            putExtra("type", type)
            putExtra("snooze", true)
            data = Uri.parse("dongzhang://snooze/$type")
        }
        val pi = PendingIntent.getBroadcast(
            ctx, req, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val at = System.currentTimeMillis() + minutes * 60_000L
        val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** 体检用：几秒后真发一条通知，跑通「闹钟 → 通知」整条链路 */
    fun testIn(ctx: Context, seconds: Int = 10) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val i = Intent(ctx, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE
            putExtra("type", TYPE_SED)
            putExtra("test", true)
            data = Uri.parse("dongzhang://test/sed")
        }
        val pi = PendingIntent.getBroadcast(
            ctx, 1201, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val at = System.currentTimeMillis() + seconds * 1000L
        val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancelAll(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        listOf(TYPE_SED to REQ_SED, TYPE_WATER to REQ_WATER, TYPE_CKIN to REQ_CKIN).forEach { (t, r) ->
            val pi = firingIntent(ctx, t, r)
            am.cancel(pi)
            pi.cancel()
        }
    }

    private fun firingIntent(ctx: Context, type: String, req: Int): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE
            putExtra("type", type)
            data = Uri.parse("dongzhang://fire/$type")
        }
        return PendingIntent.getBroadcast(
            ctx, req, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    suspend fun todayWater(dao: DongzhangDao): Int {
        val from = T.todayStart()
        val to = from + 86_400_000L
        return dao.logsAllOnce()
            .filter { !it.deleted && it.activityId == "water" && it.at in from until to }
            .sumOf { it.value }
            .toInt()
    }

    suspend fun hasLogToday(dao: DongzhangDao): Boolean {
        val from = T.todayStart()
        val to = from + 86_400_000L
        return dao.logsAllOnce().any { !it.deleted && it.activityId != "water" && it.at in from until to }
    }
}
