package com.dongzhang.app.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.dongzhang.app.MainActivity
import com.dongzhang.app.R

object Notify {

    const val CH_ALERT = "dongzhang_alert"
    const val CH_SILENT = "dongzhang_silent"

    const val ID_SED = 101
    const val ID_WATER = 102
    const val ID_CKIN = 103

    const val ACT_UP = "com.dongzhang.app.action.SED_UP"
    const val ACT_DRINK = "com.dongzhang.app.action.DRINK"
    const val ACT_SNOOZE = "com.dongzhang.app.action.SNOOZE"
    const val ACT_MUTE = "com.dongzhang.app.action.MUTE"
    const val ACT_OPEN_RECORD = "com.dongzhang.app.action.OPEN_RECORD"

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return

        val alert = NotificationChannel(CH_ALERT, "运动与饮水提醒", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "久坐、喝水、补记提醒。会在到点时提醒你。"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 120, 90, 120)
            setShowBadge(true)
        }
        val silent = NotificationChannel(CH_SILENT, "静默提醒", NotificationManager.IMPORTANCE_LOW).apply {
            description = "只振动不出声，开会时不打断别人。"
            enableVibration(true)
            setSound(null, null)
            setShowBadge(false)
        }
        nm.createNotificationChannel(alert)
        nm.createNotificationChannel(silent)
    }

    /**
     * 通知到底能不能发出去。
     *
     * 三道闸：系统开关 → 运行时权限（Android 13+）→ 渠道重要性被用户调到「无」。
     * 最后一道最容易漏：用户在系统设置里把渠道关了，前两道都过，通知还是不出，
     * 而 App 这边看起来一切正常。
     */
    fun canPost(ctx: Context, channel: String = CH_ALERT): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = nm.getNotificationChannel(channel)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    /** 出不了通知时，说清是哪一道闸挡的 */
    fun blockReason(ctx: Context, channel: String = CH_ALERT): String? {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return "拿不到通知服务"
        if (!nm.areNotificationsEnabled()) return "系统里把本应用的通知关了"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return "没授予通知权限"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = nm.getNotificationChannel(channel)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) {
                return "通知渠道「${ch.name}」被关了"
            }
        }
        return null
    }

    private fun action(ctx: Context, action: String, type: String, req: Int, label: String): Notification.Action {
        val i = Intent(ctx, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra("type", type)
            data = Uri.parse("dongzhang://act/$action/$type")
        }
        val pi = PendingIntent.getBroadcast(
            ctx, req, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Action.Builder(null, label, pi).build()
    }

    private fun openApp(ctx: Context, req: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open", "record")
        }
        return PendingIntent.getActivity(
            ctx, req, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun builder(ctx: Context, channel: String): Notification.Builder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(ctx, channel)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(ctx)
        }
    }

    /** 返回是否真的发出去了 —— 没发出去要让调用方知道，否则「提醒不响」无从查起 */
    private fun post(ctx: Context, id: Int, n: Notification): Boolean {
        if (!canPost(ctx)) return false
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching { nm.notify(id, n); true }.getOrDefault(false)
    }

    /** 久坐提醒。返回是否真的发出去了 */
    fun sed(ctx: Context, minutes: Int, silent: Boolean, actionType: String = "sed"): Boolean {
        val b = builder(ctx, if (silent) CH_SILENT else CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle("坐够 $minutes 分钟了")
            .setContentText("起来走两步，接杯水也算。")
            .setContentIntent(openApp(ctx, 201))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(action(ctx, ACT_UP, actionType, 301, "起来了"))
            .addAction(action(ctx, ACT_SNOOZE, actionType, 302, "再坐 10 分钟"))
            .addAction(action(ctx, ACT_MUTE, actionType, 303, "今天不提醒"))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !silent) {
            b.setVibrate(longArrayOf(0, 120, 90, 120))
        }
        return post(ctx, ID_SED, b.build())
    }

    /** 喝水提醒：报进度，不下命令。返回是否真的发出去了 */
    fun water(ctx: Context, consumed: Int, goal: Int, cup: Int, silent: Boolean): Boolean {
        val left = (goal - consumed).coerceAtLeast(0)
        val b = builder(ctx, if (silent) CH_SILENT else CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle("今天还差 $left ml")
            .setContentText("已喝 $consumed / $goal ml，按节奏现在该来一杯。")
            .setContentIntent(openApp(ctx, 202))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(action(ctx, ACT_DRINK, "water", 311, "喝了 ${cup}ml"))
            .addAction(action(ctx, ACT_SNOOZE, "water", 312, "稍后 15 分钟"))
            .addAction(action(ctx, ACT_MUTE, "water", 313, "今天不提醒"))
        return post(ctx, ID_WATER, b.build())
    }

    /** 补记提醒。返回是否真的发出去了 */
    fun checkin(ctx: Context, hint: String): Boolean {
        val b = builder(ctx, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle("今天还没记")
            .setContentText(hint)
            .setContentIntent(openApp(ctx, 203))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .addAction(action(ctx, ACT_OPEN_RECORD, "ckin", 321, "去记一笔"))
            .addAction(action(ctx, ACT_MUTE, "ckin", 322, "今天不提醒"))
        return post(ctx, ID_CKIN, b.build())
    }

    fun cancel(ctx: Context, id: Int) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.cancel(id) }
    }
}
