package com.dongzhang.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.dongzhang.app.R
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.AppDatabase
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.data.SettingsStore
import com.dongzhang.app.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.xmlpull.v1.XmlPullParser
import java.util.UUID

// ============================================================
// 三个组件。onUpdate / 尺寸变化统一走 Widgets.renderAll，
// 数据和主题一变就整体重排，逻辑只有一份。
// ============================================================

class QuickLogWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.refreshAll(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        Widgets.refreshAll(context)
    }
}

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.refreshAll(context)
    }
}

class WaterWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.refreshAll(context)
    }
}

// ============================================================
// 点击处理：直接写库，然后立刻重排版面，全程不打开 App
// ============================================================

class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext
        val activityId = intent.getStringExtra(EXTRA_ID)
        val ml = intent.getIntExtra(EXTRA_ML, 0)
        val extraValue = intent.getFloatExtra(EXTRA_VALUE, 0f).toDouble()
        val extraUnit = intent.getStringExtra(EXTRA_UNIT)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACT_ADD -> if (activityId != null) addStep(app, activityId, extraValue, extraUnit)
                    ACT_WATER -> addWater(app, if (ml > 0) ml else SettingsStore.get(app).current.reminder.waterCup)
                }
                Widgets.renderAll(app)
                ReminderScheduler.reschedule(app)
            } catch (_: Throwable) {
                // 组件点击失败不该炸出对话框，静默即可
            } finally {
                pending.finish()
            }
        }
    }

    /** 按步长记一笔：投篮点一下 +10 次，快走点一下 +1000 步 */
    private suspend fun addStep(ctx: Context, activityId: String, value: Double, unit: String?) {
        val dao = AppDatabase.get(ctx).dao()
        val activity = dao.activitiesOnce().firstOrNull { it.id == activityId && !it.archived } ?: return
        val v = if (value > 0) value else 1.0
        val u = unit?.takeIf { it.isNotBlank() } ?: activity.defaultUnit
        dao.upsertLog(
            LogEntry(
                id = UUID.randomUUID().toString(),
                activityId = activity.id,
                value = v,
                unit = u,
                at = T.now(),
                note = "",
                source = "widget"
            )
        )
        WidgetPrefs.note(ctx, "已记 ${activity.name} +${Fmt.v(v)} $u")
        buzz(ctx)
    }

    private suspend fun addWater(ctx: Context, ml: Int) {
        if (ml <= 0) return
        AppDatabase.get(ctx).dao().upsertLog(
            LogEntry(
                id = UUID.randomUUID().toString(),
                activityId = "water",
                value = ml.toDouble(),
                unit = "ml",
                at = T.now(),
                note = "组件记录",
                source = "widget"
            )
        )
        WidgetPrefs.note(ctx, "已喝水 +$ml ml")
        buzz(ctx)
    }

    private fun buzz(ctx: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Vibrator::class.java)
            } ?: return
            if (!vibrator.hasVibrator()) return
            vibrator.vibrate(VibrationEffect.createOneShot(16, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}

// ============================================================
// 「添加到桌面」：系统支持就直接钉一个，不支持就让用户去桌面长按
// ============================================================

object WidgetPin {

    /**
     * 一个组件条目。名字取自 manifest 里 receiver 的 label，
     * 尺寸取自它自己的 appwidget-provider 配置——也就是桌面真正会拿到的那份，
     * 所以面板里写的「4×2」和钉到桌面上的大小是同一个来源，不会再对不上。
     */
    data class Item(
        val title: String,
        val desc: String,
        val cls: Class<*>,
        val cols: Int,
        val rows: Int,
        val minW: Int,
        val minH: Int
    ) {
        /** 面板和预览标题里的「4×2」 */
        val sizeLabel: String get() = "${cols}×${rows}"
    }

    /** 类 + 它的 provider 配置 + 面板文案，顺序就是面板顺序 */
    private data class Spec(
        val cls: Class<*>,
        val xml: Int,
        val desc: String,
        val fallbackTitle: String
    )

    private val specs = listOf(
        Spec(
            QuickLogWidget::class.java, R.xml.widget_quick_info,
            "8 个运动格子，点一下直接落库；格子和每次加多少都能自己配", "记一笔"
        ),
        Spec(
            TodayWidget::class.java, R.xml.widget_today_info,
            "今天/昨天/前天各几笔，点某一天看当天的记录", "最近"
        ),
        Spec(
            WaterWidget::class.java, R.xml.widget_water_info,
            "进度条 + 两档一键记录，+100 / +200 点了就落库", "喝水"
        )
    )

    private const val NS = "http://schemas.android.com/apk/res/android"

    /** 系统读不准的地方（不同 ROM 会乱填 minWidth），直接读自己的 xml 最稳 */
    private data class SizeMeta(val cols: Int, val rows: Int, val minW: Int, val minH: Int)

    /** 桌面按 (dp + 30) / 70 算占几格，配置里没写 targetCell 时用它兜底 */
    private fun gridCells(dp: Int): Int = ((dp + 30) / 70).coerceIn(1, 6)

    /**
     * 从 xml 里读 dp 值。不能只砍 "dp" 后缀——aapt 把 dimension 编译成
     * "110.0dip" 这种形式，砍后缀后 toFloatOrNull() 直接失败返回 0，
     * 于是尺寸退回兜底值，标签写 2×2、预览却按 4 列宽画。
     */
    private fun dpOf(raw: String?): Int {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return 0
        val num = Regex("""\d+(\.\d+)?""").find(s)?.value ?: return 0
        return num.toFloatOrNull()?.toInt() ?: 0
    }

    private fun readSize(ctx: Context, xml: Int): SizeMeta {
        var minW = 0
        var minH = 0
        var cellW = 0
        var cellH = 0
        runCatching {
            val p = ctx.resources.getXml(xml)
            var ev = p.next()
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name == "appwidget-provider") {
                    minW = dpOf(p.getAttributeValue(NS, "minWidth"))
                    minH = dpOf(p.getAttributeValue(NS, "minHeight"))
                    cellW = dpOf(p.getAttributeValue(NS, "targetCellWidth"))
                    cellH = dpOf(p.getAttributeValue(NS, "targetCellHeight"))
                }
                ev = p.next()
            }
            p.close()
        }
        val w = minW.takeIf { it > 0 } ?: 250
        val h = minH.takeIf { it > 0 } ?: 110
        return SizeMeta(
            cols = cellW.takeIf { it > 0 } ?: gridCells(w),
            rows = cellH.takeIf { it > 0 } ?: gridCells(h),
            minW = w,
            minH = h
        )
    }

    /** 组件在系统小部件列表里显示的名字，就是 manifest 里 receiver 的 label */
    private fun receiverLabel(ctx: Context, cls: Class<*>): String? = runCatching {
        val pm = ctx.packageManager
        val cn = ComponentName(ctx, cls)
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getReceiverInfo(cn, PackageManager.ComponentInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getReceiverInfo(cn, 0)
        }
        info.loadLabel(pm).toString().takeIf { it.isNotBlank() }
    }.getOrNull()

    /** 已开发好的组件清单：程序里定义了几个，面板就列几个，文案尺寸都同源 */
    fun items(ctx: Context): List<Item> = specs.map { spec ->
        val size = readSize(ctx, spec.xml)
        Item(
            title = receiverLabel(ctx, spec.cls) ?: spec.fallbackTitle,
            desc = spec.desc,
            cls = spec.cls,
            cols = size.cols,
            rows = size.rows,
            minW = size.minW,
            minH = size.minH
        )
    }

    /** 设置页副标题用：和系统小部件列表里的名字一字不差 */
    fun titles(ctx: Context): String =
        items(ctx).joinToString(" · ") { it.title }

    /** 已开发好的组件类，顺序固定。渲染循环用 */
    fun classes(): List<Class<*>> = specs.map { it.cls }

    fun supported(ctx: Context): Boolean = runCatching {
        AppWidgetManager.getInstance(ctx)?.isRequestPinAppWidgetSupported == true
    }.getOrDefault(false)

    fun request(ctx: Context, cls: Class<*>): Boolean = runCatching {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return false
        mgr.requestPinAppWidget(ComponentName(ctx, cls), null, null)
    }.getOrDefault(false)

    /** 当前已经落在桌面上的这个组件的实例数。用来判断「钉」到底成没成。 */
    fun placed(ctx: Context, cls: Class<*>): Int = runCatching {
        AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, cls)).size
    }.getOrDefault(0)
}
