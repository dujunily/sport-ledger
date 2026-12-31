package com.dongzhang.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dongzhang.app.core.T
import com.dongzhang.app.data.AppDatabase
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

/** 闹钟到点：发通知 + 立刻重排下一次 */
class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE = "com.dongzhang.app.action.FIRE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra("type") ?: return
        if (intent.action != ACTION_FIRE) return
        val isSnooze = intent.getBooleanExtra("snooze", false)
        val isTest = intent.getBooleanExtra("test", false)
        val app = context.applicationContext
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = SettingsStore.get(app)
                val dao = AppDatabase.get(app).dao()
                val s = store.current.reminder
                val now = System.currentTimeMillis()

                if (isTest) {
                    // 只发通知，不动状态机、不计入统计
                    val ok = Notify.sed(app, 52, false, "sed_test")
                    store.noteFire(
                        "sed_test", now, ok,
                        Notify.blockReason(app) ?: "系统没接收这条通知"
                    )
                    return@launch
                }

                when (type) {
                    ReminderScheduler.TYPE_SED -> {
                        if (!s.sedOn) return@launch
                        val elapsed = if (store.sedLastResetAt > 0) {
                            ((now - store.sedLastResetAt) / 60_000L).toInt().coerceAtLeast(s.sedInterval)
                        } else s.sedInterval
                        val ok = Notify.sed(app, elapsed, s.sedSilent)
                        store.noteFire(
                            type, now, ok,
                            Notify.blockReason(app, if (s.sedSilent) Notify.CH_SILENT else Notify.CH_ALERT)
                                ?: "系统没接收这条通知"
                        )
                        if (!isSnooze) {
                            // 状态机：提醒即视为「又坐了一轮」，下次从此刻重新计时
                            store.sedLastResetAt = now
                            store.bumpFired(ReminderScheduler.TYPE_SED)
                        }
                    }

                    ReminderScheduler.TYPE_WATER -> {
                        if (!s.waterOn) return@launch
                        val consumed = ReminderScheduler.todayWater(dao)
                        val left = s.waterGoal - consumed
                        if (left <= 0) {
                            store.bumpFired(ReminderScheduler.TYPE_WATER)
                            return@launch
                        }
                        Notify.water(app, consumed, s.waterGoal, s.waterCup, s.waterSilent).let { ok ->
                            store.noteFire(
                                type, now, ok,
                                Notify.blockReason(app, if (s.waterSilent) Notify.CH_SILENT else Notify.CH_ALERT)
                                    ?: "系统没接收这条通知"
                            )
                        }
                        if (!isSnooze) store.bumpFired(ReminderScheduler.TYPE_WATER)
                    }

                    ReminderScheduler.TYPE_CKIN -> {
                        if (!s.ckinOn) return@launch
                        if (ReminderScheduler.hasLogToday(dao)) return@launch
                        val ok = Notify.checkin(app, "补一笔今天的记录，别让这本账断掉。")
                        store.noteFire(
                            type, now, ok,
                            Notify.blockReason(app) ?: "系统没接收这条通知"
                        )
                        if (!isSnooze) store.bumpFired(ReminderScheduler.TYPE_CKIN)
                    }
                }
                ReminderScheduler.rescheduleNow(app)
            } catch (t: Throwable) {
                // 静默失败：提醒链路不应让 App 崩溃
            } finally {
                pending.finish()
            }
        }
    }
}

/** 通知上的动作按钮 */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val type = intent.getStringExtra("type") ?: ""
        val app = context.applicationContext
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = SettingsStore.get(app)
                val dao = AppDatabase.get(app).dao()
                val s = store.current.reminder
                val now = System.currentTimeMillis()

                // 测试通知的动作只清通知，不影响统计和目标状态
                if (type.endsWith("_test")) {
                    Notify.cancel(app, Notify.ID_SED)
                    return@launch
                }

                when (action) {
                    Notify.ACT_UP -> {
                        store.sedLastResetAt = now
                        store.bumpActed()
                        Notify.cancel(app, Notify.ID_SED)
                    }

                    Notify.ACT_DRINK -> {
                        val ml = s.waterCup.toDouble()
                        dao.upsertLog(
                            LogEntry(
                                id = UUID.randomUUID().toString(),
                                activityId = "water",
                                value = ml,
                                unit = "ml",
                                at = now,
                                source = "reminder"
                            )
                        )
                        store.bumpActed()
                        Notify.cancel(app, Notify.ID_WATER)
                    }

                    Notify.ACT_SNOOZE -> {
                        ReminderScheduler.snooze(app, type.ifEmpty { ReminderScheduler.TYPE_SED }, 15)
                        store.bumpActed()
                        when (type) {
                            ReminderScheduler.TYPE_WATER -> Notify.cancel(app, Notify.ID_WATER)
                            ReminderScheduler.TYPE_SED -> Notify.cancel(app, Notify.ID_SED)
                            else -> Notify.cancel(app, Notify.ID_CKIN)
                        }
                    }

                    Notify.ACT_MUTE -> {
                        store.muteToday(type.ifEmpty { ReminderScheduler.TYPE_SED })
                        when (type) {
                            ReminderScheduler.TYPE_WATER -> Notify.cancel(app, Notify.ID_WATER)
                            ReminderScheduler.TYPE_SED -> Notify.cancel(app, Notify.ID_SED)
                            else -> Notify.cancel(app, Notify.ID_CKIN)
                        }
                    }

                    Notify.ACT_OPEN_RECORD -> {
                        Notify.cancel(app, Notify.ID_CKIN)
                        store.bumpActed()
                        val i = Intent(app, com.dongzhang.app.MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("open", "record")
                        }
                        app.startActivity(i)
                    }
                }
                ReminderScheduler.rescheduleNow(app)
            } catch (t: Throwable) {
                // ignore
            } finally {
                pending.finish()
            }
        }
    }
}

/** 重启、更新、改时区后闹钟会全部丢失，必须重排 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> ReminderScheduler.reschedule(context)
        }
    }
}
