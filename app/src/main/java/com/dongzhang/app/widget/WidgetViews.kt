package com.dongzhang.app.widget

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.dongzhang.app.R
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T

/** 三个组件的 RemoteViews 拼装。所有文字颜色、背景都在这里按当前主题覆盖掉。 */
internal object WidgetViews {

    /**
     * 唯一的组件渲染入口：预览（App 内）和真机桌面更新都走这里，
     * 保证「面板里看到的」和「钉到桌面上的」是同一份代码画出来的。
     */
    fun render(ctx: Context, s: Snap, cls: Class<*>, size: Pair<Int, Int>): RemoteViews? =
        when (cls) {
            QuickLogWidget::class.java -> quick(ctx, s, size)
            TodayWidget::class.java -> today(ctx, s, size)
            WaterWidget::class.java -> water(ctx, s, size)
            else -> null
        }

    private val chipIds = intArrayOf(
        R.id.q_chip1, R.id.q_chip2, R.id.q_chip3, R.id.q_chip4,
        R.id.q_chip5, R.id.q_chip6, R.id.q_chip7, R.id.q_chip8
    )
    private val emojiIds = intArrayOf(
        R.id.q_emoji1, R.id.q_emoji2, R.id.q_emoji3, R.id.q_emoji4,
        R.id.q_emoji5, R.id.q_emoji6, R.id.q_emoji7, R.id.q_emoji8
    )
    private val nameIds = intArrayOf(
        R.id.q_name1, R.id.q_name2, R.id.q_name3, R.id.q_name4,
        R.id.q_name5, R.id.q_name6, R.id.q_name7, R.id.q_name8
    )
    private val valueIds = intArrayOf(
        R.id.q_value1, R.id.q_value2, R.id.q_value3, R.id.q_value4,
        R.id.q_value5, R.id.q_value6, R.id.q_value7, R.id.q_value8
    )

    private val rowIds = intArrayOf(R.id.t_row1, R.id.t_row2, R.id.t_row3)
    private val tEmojiIds = intArrayOf(R.id.t_emoji1, R.id.t_emoji2, R.id.t_emoji3)
    private val tNameIds = intArrayOf(R.id.t_name1, R.id.t_name2, R.id.t_name3)
    private val tValueIds = intArrayOf(R.id.t_value1, R.id.t_value2, R.id.t_value3)

    private fun cardBg(dark: Boolean) =
        if (dark) R.drawable.bg_widget_card_dark else R.drawable.bg_widget_card_light

    // ---------------- 快记 ----------------

    fun quick(ctx: Context, s: Snap, size: Pair<Int, Int>): RemoteViews {
        val (wDp, hDp) = size
        val dark = s.isDark
        val v = RemoteViews(ctx.packageName, R.layout.widget_quick)

        v.setInt(R.id.q_root, "setBackgroundResource", cardBg(dark))
        v.setOnClickPendingIntent(R.id.q_root, WidgetIntents.openApp(ctx))

        v.setTextColor(R.id.q_title, s.text2)
        // 标题 → App 的「记一笔」，想填任意数字或改日期走这条
        v.setOnClickPendingIntent(R.id.q_title, WidgetIntents.openNewAdd(ctx))

        // 右上角 → 今天的记录，点任意一条就能改
        val note = WidgetPrefs.recentNote(ctx)
        v.setTextViewText(
            R.id.q_status,
            note.ifEmpty { "今日 ${WidgetData.todayCount(s)} 笔 ›" }
        )
        v.setTextColor(R.id.q_status, if (note.isEmpty()) s.muted else s.accent)
        v.setOnClickPendingIntent(R.id.q_status, WidgetIntents.openDay(ctx, T.todayStart()))

        // 宽 4 格放 4 列 8 个，窄了退到 2 列 4 个；第 3、4 列直接 GONE，剩下的自动等分
        val cols = if (wDp >= 230) 4 else 2
        val items = WidgetData.quickPicks(ctx, s, cols * 2)
        val big = hDp >= 170
        val chipBg = if (dark) R.drawable.bg_widget_chip_dark else R.drawable.bg_widget_chip_light

        // 只选了一两个运动时把第二行收掉，让剩下的格子长高，不留一条空带
        val singleRow = items.isNotEmpty() && items.size <= cols
        v.setViewVisibility(R.id.q_row2, if (singleRow) View.GONE else View.VISIBLE)

        for (slot in 0 until 8) {
            val row = slot / 4
            val col = slot % 4
            val item = if (col < cols) items.getOrNull(row * cols + col) else null
            if (col >= cols) {
                // 窄版只留两列，剩下的让位给保留的两列
                v.setViewVisibility(chipIds[slot], View.GONE)
                continue
            }
            if (item == null) {
                // 单行时让它让位，剩下的格子等分整行；双行时留空位，两行宽度才一致
                v.setViewVisibility(chipIds[slot], if (singleRow) View.GONE else View.INVISIBLE)
                continue
            }
            v.setViewVisibility(chipIds[slot], View.VISIBLE)
            v.setInt(chipIds[slot], "setBackgroundResource", chipBg)

            v.setTextViewText(emojiIds[slot], item.icon)
            v.setTextViewText(nameIds[slot], "${item.name} ${WidgetSteps.short(WidgetPrefs.step(ctx, item.id, item.defaultUnit))}")
            v.setTextColor(nameIds[slot], s.muted)
            v.setTextViewText(valueIds[slot], WidgetData.todayNumber(s, item))
            v.setTextColor(valueIds[slot], s.accent)

            v.setTextViewTextSize(emojiIds[slot], TypedValue.COMPLEX_UNIT_SP, if (big) 16f else 13f)
            v.setTextViewTextSize(valueIds[slot], TypedValue.COMPLEX_UNIT_SP, if (big) 14f else 11.5f)
            v.setTextViewTextSize(nameIds[slot], TypedValue.COMPLEX_UNIT_SP, if (big) 9.5f else 8f)

            // 点一下直接按步长落库，不跳 App
            v.setOnClickPendingIntent(
                chipIds[slot],
                WidgetIntents.quick(
                    ctx,
                    item.id,
                    WidgetPrefs.step(ctx, item.id, item.defaultUnit),
                    item.defaultUnit
                )
            )
        }
        return v
    }

    // ---------------- 最近：三天回顾，点某天看当天 ----------------

    fun today(ctx: Context, s: Snap, size: Pair<Int, Int>): RemoteViews {
        val dark = s.isDark
        val v = RemoteViews(ctx.packageName, R.layout.widget_today)

        v.setInt(R.id.t_root, "setBackgroundResource", cardBg(dark))
        v.setOnClickPendingIntent(R.id.t_root, WidgetIntents.openApp(ctx))

        val now = T.now()
        v.setTextColor(R.id.t_title, s.text)
        v.setTextViewText(R.id.t_date, "${T.mdShort(now)} ${T.weekdayCn(now)}")
        v.setTextColor(R.id.t_date, s.muted)
        v.setTextViewText(R.id.t_total, "看哪天 ›")
        v.setTextColor(R.id.t_total, s.accent)

        val names = arrayOf("今天", "昨天", "前天")
        for (i in 0 until 3) {
            val dayStart = T.plusDays(now, -i.toLong())
            val list = s.recentLogs.filter { T.startOfDay(it.at) == dayStart }
            v.setViewVisibility(rowIds[i], View.VISIBLE)

            val head = list.firstOrNull()?.let { s.activities.firstOrNull { a -> a.id == it.activityId } }
            v.setTextViewText(tEmojiIds[i], head?.icon ?: "·")
            v.setTextViewText(tNameIds[i], names[i])
            v.setTextColor(tNameIds[i], if (i == 0) s.text else s.text2)

            val kinds = list.map { it.activityId }.distinct().size
            v.setTextViewText(
                tValueIds[i],
                if (list.isEmpty()) "没记" else "${list.size} 笔 · $kinds 项"
            )
            v.setTextColor(tValueIds[i], if (list.isEmpty()) s.muted else s.accent)

            v.setOnClickPendingIntent(rowIds[i], WidgetIntents.openDay(ctx, dayStart))
        }

        v.setTextViewText(R.id.t_water, "点某一天 → 看那天的记录")
        v.setTextColor(R.id.t_water, s.muted)
        return v
    }

    // ---------------- 喝水：2×2，两个一键按钮 ----------------

    /** 两个按钮各加多少。固定值，不跟用户的「一杯多少 ml」走 */
    private val WATER_STEPS = intArrayOf(100, 200)

    fun water(ctx: Context, s: Snap, size: Pair<Int, Int>): RemoteViews {
        val (wDp, hDp) = size
        val dark = s.isDark
        val v = RemoteViews(ctx.packageName, R.layout.widget_water)

        v.setInt(R.id.w_root, "setBackgroundResource", cardBg(dark))
        v.setOnClickPendingIntent(R.id.w_root, WidgetIntents.openApp(ctx))

        val ml = WidgetData.waterMl(s)
        val goal = s.settings.reminder.waterGoal
        val cup = s.settings.reminder.waterCup.coerceAtLeast(100)
        val ratio = if (goal > 0) (ml.toFloat() / goal).coerceIn(0f, 1f) else 0f

        v.setTextColor(R.id.w_title, s.text)
        // 2×2 时右上角只放「今日几杯」，有目标就放进度
        v.setTextViewText(
            R.id.w_amount,
            if (goal > 0) "$ml / $goal" else "${ml / cup} 杯"
        )
        v.setTextColor(R.id.w_amount, s.accent)

        val density = ctx.resources.displayMetrics.density
        // 左右各 12dp padding
        val barW = ((wDp - 24).coerceAtLeast(40) * density).toInt()
        val barH = (6 * density).toInt()
        v.setImageViewBitmap(R.id.w_bar, WidgetBitmap.bar(barW, barH, ratio, s.accent, s.track))

        v.setTextViewText(R.id.w_big, Fmt.v(ml.toDouble()))
        v.setTextColor(R.id.w_big, s.accent)
        v.setTextColor(R.id.w_unit, s.muted)

        // 2×2 只有 110dp 高，第三行小字会把按钮顶起来；拉高到一整个方块以上才显示
        val tall = hDp >= 140
        v.setViewVisibility(R.id.w_bigsub, if (tall) View.VISIBLE else View.GONE)
        if (tall) {
            val left = (goal - ml).coerceAtLeast(0)
            v.setTextViewText(
                R.id.w_bigsub,
                when {
                    goal <= 0 -> "还没有目标"
                    left == 0 -> "今日达标"
                    else -> "还差 $left ml"
                }
            )
            v.setTextColor(R.id.w_bigsub, s.muted)
        }

        // +100 / +200：两个按钮各自落库，互不影响
        val btnIds = intArrayOf(R.id.w_add100, R.id.w_add)
        val btnBg = if (dark) R.drawable.bg_widget_btn_dark else R.drawable.bg_widget_btn_light
        for (i in WATER_STEPS.indices) {
            val id = btnIds[i]
            val step = WATER_STEPS[i]
            v.setInt(id, "setBackgroundResource", btnBg)
            v.setTextViewText(id, "+$step")
            v.setTextColor(id, s.accent)
            v.setOnClickPendingIntent(id, WidgetIntents.water(ctx, step))
        }
        return v
    }
}
