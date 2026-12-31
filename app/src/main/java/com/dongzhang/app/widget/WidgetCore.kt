package com.dongzhang.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import com.dongzhang.app.MainActivity
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.AppDatabase
import com.dongzhang.app.data.AppSettings
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.data.SettingsStore
import com.dongzhang.app.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 组件动作。组件里的点击全部走本地广播，不经过 Activity，所以点一下就落库。 */
internal const val ACT_ADD = "com.dongzhang.app.widget.ADD"
internal const val ACT_WATER = "com.dongzhang.app.widget.WATER"
internal const val EXTRA_ID = "activity_id"
internal const val EXTRA_ML = "ml"
internal const val EXTRA_VALUE = "value"
internal const val EXTRA_UNIT = "unit"
internal const val EXTRA_OPEN = "open"
internal const val EXTRA_DAY = "day_start"

/** 组件配色。和 ui/theme/Theme.kt 里的 DongColors 保持一致，改主题时记得同步。 */
internal object Pal {
    const val DARK_TEXT = 0xFFF2F5F7.toInt()
    const val DARK_TEXT2 = 0xFFA7B2BE.toInt()
    const val DARK_MUTED = 0xFF6E7A87.toInt()
    const val DARK_TRACK = 0x33FFFFFF

    const val LIGHT_TEXT = 0xFF11161B.toInt()
    const val LIGHT_TEXT2 = 0xFF4C5763.toInt()
    const val LIGHT_MUTED = 0xFF8A96A3.toInt()
    const val LIGHT_TRACK = 0x1F11161B
}

internal data class Snap(
    val activities: List<ActivityDef>,
    val todayLogs: List<LogEntry>,
    val recentLogs: List<LogEntry>,
    val settings: AppSettings,
    val isDark: Boolean
) {
    val accent: Int get() = settings.appearance.accent.color(isDark).toArgb()
    val text: Int get() = if (isDark) Pal.DARK_TEXT else Pal.LIGHT_TEXT
    val text2: Int get() = if (isDark) Pal.DARK_TEXT2 else Pal.LIGHT_TEXT2
    val muted: Int get() = if (isDark) Pal.DARK_MUTED else Pal.LIGHT_MUTED
    val track: Int get() = if (isDark) Pal.DARK_TRACK else Pal.LIGHT_TRACK
}

internal object WidgetData {

    suspend fun load(ctx: Context): Snap {
        val dao = AppDatabase.get(ctx).dao()
        val acts = dao.activitiesOnce().filter { !it.archived }
        val todayStart = T.todayStart()
        // 近 30 天足够算出「常用运动」，也能覆盖今天
        val logs = dao.logsSince(todayStart - 30L * 86_400_000L)
        val settings = SettingsStore.get(ctx).current
        val dark = when (settings.appearance.mode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        return Snap(
            activities = acts,
            todayLogs = logs.filter { it.at >= todayStart },
            recentLogs = logs,
            settings = settings,
            isDark = dark
        )
    }

    /** 快记格子：用户自己选过的就按他选的顺序；没选过就按近 30 天记得最多的排 */
    fun quickPicks(ctx: Context, s: Snap, n: Int): List<ActivityDef> {
        val pool = s.activities.filter { !ActivityKind.isHabit(it.kind) }
        val saved = WidgetPrefs.picks(ctx)
        if (saved.isNotEmpty()) {
            val byId = pool.associateBy { it.id }
            // 配置里可能有已经被删掉的运动，过滤掉；一个都不剩就退回自动排
            val picked = saved.mapNotNull { byId[it] }
            if (picked.isNotEmpty()) return picked.take(n)
        }
        return autoPicks(s, pool, n)
    }

    private fun autoPicks(s: Snap, pool: List<ActivityDef>, n: Int): List<ActivityDef> {
        val counts = HashMap<String, Int>()
        s.recentLogs.forEach { counts[it.activityId] = (counts[it.activityId] ?: 0) + 1 }
        return pool
            .sortedWith(compareByDescending<ActivityDef> { counts[it.id] ?: 0 }.thenBy { it.sortOrder })
            .take(n)
    }


    /** 今天某项运动的量，只用默认单位，多单位时最多拼两个 */
    fun todayValue(s: Snap, a: ActivityDef): String {
        val mine = s.todayLogs.filter { it.activityId == a.id }
        if (mine.isEmpty()) return "—"
        val byUnit = mine.groupBy { it.unit }.mapValues { e -> e.value.sumOf { it.value } }
        val order = listOf(a.defaultUnit) + byUnit.keys.filter { it != a.defaultUnit }
        return order.filter { byUnit.containsKey(it) }.take(2)
            .joinToString(" · ") { "${Fmt.v(byUnit[it]!!)} $it" }
    }

    /** 格子里的数字，单位放名字后面，避免窄格子里换行 */
    fun todayNumber(s: Snap, a: ActivityDef): String {
        val sum = s.todayLogs
            .filter { it.activityId == a.id && it.unit == a.defaultUnit }
            .sumOf { it.value }
        return if (sum <= 0.0) "—" else Fmt.v(sum)
    }

    fun waterMl(s: Snap): Int = s.todayLogs
        .filter { it.activityId == "water" }
        .sumOf { if (it.unit == "杯") it.value * s.settings.reminder.waterCup else it.value }
        .toInt()

    /** 「今日 N 笔」只数运动，喝水不算——跟首页概览、看板保持一致 */
    fun todayCount(s: Snap): Int {
        val sportIds = s.activities.filter { !ActivityKind.isHabit(it.kind) }.map { it.id }.toSet()
        return s.todayLogs.count { it.activityId in sportIds }
    }
}

/** 上一次操作的提示，5 分钟内显示在快记组件标题右侧 */
internal object WidgetPrefs {
    private const val FILE = "dongzhang_widget"
    private const val KEY_PICKS = "picks"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun note(ctx: Context, text: String) {
        sp(ctx).edit()
            .putString("last", text)
            .putLong("last_at", System.currentTimeMillis())
            .apply()
    }

    fun recentNote(ctx: Context): String {
        val p = sp(ctx)
        if (System.currentTimeMillis() - p.getLong("last_at", 0L) > 5 * 60_000L) return ""
        return p.getString("last", "") ?: ""
    }

    /** 用户自己挑的格子，按挑选的先后排。空 = 按「最近记得最多」自动排。 */
    fun picks(ctx: Context): List<String> =
        (sp(ctx).getString(KEY_PICKS, "") ?: "")
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun setPicks(ctx: Context, ids: List<String>) {
        sp(ctx).edit().putString(KEY_PICKS, ids.joinToString(",")).apply()
    }

    fun resetPicks(ctx: Context) {
        sp(ctx).edit().remove(KEY_PICKS).apply()
    }

    /** 格子每点一次记多少。没配过就按单位给个像样的默认值。 */
    fun step(ctx: Context, activityId: String, unit: String): Double {
        val v = sp(ctx).getFloat("step_$activityId", 0f).toDouble()
        return if (v > 0) v else WidgetSteps.default(unit)
    }

    fun setStep(ctx: Context, activityId: String, value: Double) {
        sp(ctx).edit().putFloat("step_$activityId", value.toFloat()).apply()
    }
}

/**
 * 格子的步长。不同运动的合理「一次量」差得远：
 * 投篮一次记 10 个球、快走一次记 1000 步、喝水一次 200ml。
 */
internal object WidgetSteps {

    fun options(unit: String): List<Double> = when (unit) {
        "次", "个" -> listOf(1.0, 5.0, 10.0, 20.0, 50.0)
        "组", "局", "场", "层", "杯", "块" -> listOf(1.0, 2.0, 3.0, 5.0, 10.0)
        "步" -> listOf(500.0, 1000.0, 2000.0, 3000.0, 5000.0)
        "分钟" -> listOf(5.0, 10.0, 15.0, 20.0, 30.0, 45.0, 60.0)
        "秒" -> listOf(15.0, 30.0, 45.0, 60.0, 90.0, 120.0)
        "公里" -> listOf(1.0, 2.0, 3.0, 5.0, 10.0)
        "米" -> listOf(100.0, 200.0, 500.0, 1000.0, 1500.0)
        "ml" -> listOf(100.0, 150.0, 200.0, 250.0, 300.0, 500.0)
        "小时" -> listOf(1.0, 2.0, 4.0, 6.0, 8.0)
        else -> listOf(1.0, 2.0, 5.0, 10.0, 20.0)
    }

    fun default(unit: String): Double = when (unit) {
        "次", "个" -> 10.0
        "步" -> 1000.0
        "分钟" -> 10.0
        "秒" -> 30.0
        "公里" -> 1.0
        "米" -> 100.0
        "ml" -> 200.0
        else -> 1.0
    }

    /** 点药丸时切到下一个候选，到底了回到第一个 */
    fun next(unit: String, current: Double): Double {
        val opts = options(unit)
        val i = opts.indexOfFirst { it == current }
        return if (i < 0) default(unit) else opts[(i + 1) % opts.size]
    }

    /** 格子里能塞下的短写法：+10 / +1k */
    fun short(step: Double): String =
        if (step >= 1000.0) "+" + Fmt.v(step / 1000.0) + "k" else "+" + Fmt.v(step)
}

internal object WidgetIntents {

    fun openApp(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .setData(Uri.parse("dongzhang://widget"))
        return PendingIntent.getActivity(
            ctx, 9001, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 点格子：直接进 App 的「记一笔」，运动已选好，停在填量那一步 */
    fun openAdd(ctx: Context, activityId: String): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .setData(Uri.parse("dongzhang://widget/add/$activityId"))
            .putExtra(EXTRA_OPEN, "add")
            .putExtra(EXTRA_ID, activityId)
        return PendingIntent.getActivity(
            ctx, 5000 + activityId.hashCode(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 点某一天：进 App 看那天的记录 */
    fun openDay(ctx: Context, dayStart: Long): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .setData(Uri.parse("dongzhang://widget/day/$dayStart"))
            .putExtra(EXTRA_OPEN, "day")
            .putExtra(EXTRA_DAY, dayStart)
        return PendingIntent.getActivity(
            ctx, (7000 + dayStart / 86_400_000L % 10_000).toInt(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 点标题：进 App 的「记一笔」第一步，自己挑运动、填任意数字 */
    fun openNewAdd(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .setData(Uri.parse("dongzhang://widget/new"))
            .putExtra(EXTRA_OPEN, "new")
        return PendingIntent.getActivity(
            ctx, 5001, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 点格子：按步长直接落库，不打开 App */
    fun quick(ctx: Context, activityId: String, value: Double, unit: String): PendingIntent {
        val i = Intent(ctx, WidgetActionReceiver::class.java)
            .setAction(ACT_ADD)
            .putExtra(EXTRA_ID, activityId)
            .putExtra(EXTRA_VALUE, value.toFloat())
            .putExtra(EXTRA_UNIT, unit)
        // 用 activityId 的 hash 当 requestCode，不同运动的点击不会互相覆盖
        return PendingIntent.getBroadcast(
            ctx, activityId.hashCode(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun water(ctx: Context, ml: Int): PendingIntent {
        val i = Intent(ctx, WidgetActionReceiver::class.java)
            .setAction(ACT_WATER)
            // data 带上 ml，两个按钮才是两个真正独立的 PendingIntent
            .setData(Uri.parse("dongzhang://widget/water/$ml"))
            .putExtra(EXTRA_ML, ml)
        // requestCode 也带上 ml，双保险
        return PendingIntent.getBroadcast(
            ctx, 9000 + ml.coerceIn(0, 900), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/** 进度条用位图现画，这样颜色能跟着主题色走（RemoteViews 没法给 ProgressBar 上色） */
internal object WidgetBitmap {

    fun bar(widthPx: Int, heightPx: Int, ratio: Float, accent: Int, track: Int): Bitmap {
        val w = widthPx.coerceIn(1, 4000)
        val h = heightPx.coerceIn(1, 200)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = h / 2f
        paint.color = track
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
        if (ratio > 0f) {
            paint.color = accent
            val fill = (w * ratio.coerceIn(0f, 1f)).coerceAtLeast(h.toFloat()).coerceAtMost(w.toFloat())
            canvas.drawRoundRect(RectF(0f, 0f, fill, h.toFloat()), radius, radius, paint)
        }
        return bmp
    }
}

/** 组件刷新的唯一入口：数据、主题、运动库任何一处变了都调它 */
object Widgets {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAll(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch { runCatching { renderAll(app) } }
    }

    suspend fun renderAll(ctx: Context) {
        val snap = runCatching { WidgetData.load(ctx) }.getOrNull() ?: return
        val mgr = AppWidgetManager.getInstance(ctx) ?: return

        // 面板列出来的组件 = 这里刷新的组件，两边同一份清单
        val pins = WidgetPin.items(ctx)
        if (pins.isEmpty()) {
            WidgetPin.classes().forEach { cls ->
                idsOf(ctx, mgr, cls).forEach { id ->
                    runCatching {
                        WidgetViews.render(ctx, snap, cls, sizeOf(mgr, id, 250, 110))
                            ?.let { mgr.updateAppWidget(id, it) }
                    }
                }
            }
            return
        }

        pins.forEach { pin ->
            idsOf(ctx, mgr, pin.cls).forEach { id ->
                val size = sizeOf(mgr, id, pin.minW, pin.minH)
                runCatching {
                    WidgetViews.render(ctx, snap, pin.cls, size)?.let { mgr.updateAppWidget(id, it) }
                }
            }
        }
    }

    private fun idsOf(ctx: Context, mgr: AppWidgetManager, cls: Class<*>): IntArray =
        runCatching { mgr.getAppWidgetIds(ComponentName(ctx, cls)) }.getOrDefault(IntArray(0))

    private fun sizeOf(mgr: AppWidgetManager, id: Int, defW: Int, defH: Int): Pair<Int, Int> {
        val o = runCatching { mgr.getAppWidgetOptions(id) }.getOrNull()
        val w = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val h = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        return (if (w > 0) w else defW) to (if (h > 0) h else defH)
    }
}
