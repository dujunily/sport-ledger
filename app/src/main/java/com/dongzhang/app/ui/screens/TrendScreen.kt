package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Analytics
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.Period
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.BarChart
import com.dongzhang.app.ui.components.Chip
import com.dongzhang.app.ui.components.EmptyHint
import com.dongzhang.app.ui.components.ExpandToggle
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.Segmented
import com.dongzhang.app.ui.components.SurfaceCard
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.ui.theme.DongTheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TrendScreen(state: AppUiState, initialActivityId: String? = null, onBack: () -> Unit) {
    val c = DongTheme.colors
    val candidates = remember(state.activities) { state.activities }

    var actId by rememberSaveable {
        mutableStateOf(
            initialActivityId
                ?: candidates.firstOrNull { it.id == "basket" }?.id
                ?: candidates.firstOrNull()?.id
                ?: ""
        )
    }
    // 从看板点某一项进来时要落在那项上，不能沿用上一次看的运动
    LaunchedEffect(initialActivityId) {
        if (initialActivityId != null) actId = initialActivityId
    }
    var periodIdx by rememberSaveable { mutableIntStateOf(0) }
    if (candidates.none { it.id == actId } && candidates.isNotEmpty()) {
        actId = candidates.first().id
    }
    val activity: ActivityDef? = candidates.firstOrNull { it.id == actId }
    if (activity == null) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            PageHeader("趋势", "还没有可分析的运动", onBack)
            EmptyHint("先记几笔再来")
        }
        return
    }

    val period = when (periodIdx) {
        0 -> Period.WEEK
        1 -> Period.MONTH
        else -> Period.YEAR
    }
    val goal = state.goal(activity.id)
    val unit = goal?.unit ?: activity.defaultUnit
    val logs = state.logs

    val buckets = remember(logs, activity.id, unit, periodIdx) {
        Analytics.buckets(logs, activity.id, unit, period)
    }
    val values = buckets.map { it.value }
    val sum = values.sum()
    val (from, to) = Analytics.periodRange(period)
    val (pFrom, pTo) = Analytics.previousRange(period)
    val prevSum = Analytics.sum(logs, activity.id, unit, pFrom, pTo)
    val delta = if (prevSum > 0) ((sum - prevSum) / prevSum * 100).roundToInt() else null
    val rate = if (goal != null && goal.metric == "amount" && goal.target > 0) {
        (sum / goal.target * 100).roundToInt()
    } else null
    val streak = Analytics.streak(logs, activity.id)

    val goalLine = if (goal != null && goal.metric == "amount") {
        when {
            goal.period == "day" && period == Period.WEEK -> goal.target
            goal.period == "week" && period == Period.WEEK -> goal.target
            goal.period == "week" && period == Period.MONTH -> goal.target * 4
            goal.period == "week" && period == Period.YEAR -> goal.target * 52
            goal.period == "day" && period == Period.MONTH -> goal.target * 30
            goal.period == "day" && period == Period.YEAR -> goal.target * 365
            else -> null
        }
    } else null

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = statusTopInset(), bottom = pageBottomInset(40.dp))
    ) {
        PageHeader("趋势", "只统计「${unit}」为单位的记录", onBack)

        // 运动选择
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            candidates.forEach { a ->
                Chip(a.icon + " " + a.name, a.id == activity.id) { actId = a.id }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 周期
        val periodLabels = listOf("周", "月", "年")
        Segmented(periodLabels, periodIdx, Modifier.fillMaxWidth(), even = true) { periodIdx = it }

        Spacer(Modifier.height(10.dp))

        // 图表
        SurfaceCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${activity.icon} ${activity.name}",
                    color = c.text2,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    when (period) {
                        Period.WEEK -> "${T.md(from)} 起"
                        Period.MONTH -> "${T.toDate(from).monthValue} 月"
                        Period.YEAR -> "${T.toDate(from).year} 年"
                    },
                    color = c.muted,
                    fontSize = 9.5.sp
                )
            }
            Spacer(Modifier.height(12.dp))
            BarChart(
                values = values,
                labels = buckets.map { it.label },
                goal = goalLine,
                height = 130.dp
            )
        }

        // 三个统计
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard(
                Modifier.weight(1f),
                value = Fmt.v(sum),
                unit = unit,
                label = "本期总量",
                extra = delta?.let { if (it >= 0) "+$it%" else "$it%" },
                extraColor = if ((delta ?: 0) >= 0) c.accent else c.coral
            )
            StatCard(
                Modifier.weight(1f),
                value = rate?.toString() ?: "—",
                unit = if (rate != null) "%" else "",
                label = "目标达成率"
            )
            StatCard(
                Modifier.weight(1f),
                value = streak.toString(),
                unit = "天",
                label = "连续记录"
            )
        }

        // 构成
        val dist = remember(logs, state.activities, from, to) {
            Analytics.distribution(logs, state.activities, from, to)
        }
        if (dist.size > 1) {
            Spacer(Modifier.height(12.dp))
            // 结尾如果带展开条，卡片自身底部内边距交还给 ExpandToggle 统一处理
            SurfaceCard(bottomPadding = if (dist.size > 5) 0.dp else 14.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("这${period.label}的运动构成", color = c.text2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("按记录条数占比", color = c.muted, fontSize = 9.sp)
                }
                Spacer(Modifier.height(12.dp))
                // 彩条
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(c.surface3)
                ) {
                    val total = dist.sumOf { it.second }.coerceAtLeast(1)
                    dist.forEachIndexed { i, (a, v) ->
                        Box(
                            Modifier
                                .weight((v.toFloat() / total).coerceAtLeast(0.04f))
                                .fillMaxHeight()
                                // 最后一段不留尾巴，彩条才和卡片右边齐平
                                .padding(end = if (i == dist.lastIndex) 0.dp else 2.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(a.color))
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                // 和首页各模块同一套规矩：默认 5 项，多的收进统一的展开按钮
                var distExpanded by remember { mutableStateOf(false) }
                (if (distExpanded) dist else dist.take(5)).forEach { (a, v) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(7.dp).height(7.dp).clip(RoundedCornerShape(2.dp)).background(Color(a.color)))
                        Spacer(Modifier.width(7.dp))
                        Text(a.name, color = c.text2, fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "$v 次记录",
                            color = c.muted,
                            fontSize = 10.sp
                        )
                    }
                }
                if (dist.size > 5) {
                    ExpandToggle(
                        expanded = distExpanded,
                        hiddenCount = dist.size - 5,
                        onClick = { distExpanded = !distExpanded }
                    )
                }
            }
        }

        // 洞察
        Spacer(Modifier.height(12.dp))
        val insight = remember(sum, prevSum, rate, goal, periodIdx, activity.id) {
            buildInsight(
                activityName = activity.name,
                unit = unit,
                sum = sum,
                prevSum = prevSum,
                rate = rate,
                goalTarget = goal?.target,
                periodLabel = period.label,
                buckets = buckets,
                streak = streak
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.accent.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text("本期洞察", color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(6.dp))
            Text(insight, color = c.text2, fontSize = 11.5.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    value: String,
    unit: String,
    label: String,
    extra: String? = null,
    extraColor: Color? = null
) {
    val c = DongTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
                maxLines = 1
            )
            if (unit.isNotEmpty()) {
                Text(unit, color = c.muted, fontSize = 8.5.sp, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = c.muted, fontSize = 9.sp, maxLines = 1)
            if (extra != null) {
                Spacer(Modifier.width(4.dp))
                Text(extra, color = extraColor ?: c.muted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * 洞察文案：只报事实与对比，不下命令、不制造负罪感。
 */
private fun buildInsight(
    activityName: String,
    unit: String,
    sum: Double,
    prevSum: Double,
    rate: Int?,
    goalTarget: Double?,
    periodLabel: String,
    buckets: List<com.dongzhang.app.core.Bucket>,
    streak: Int
): androidx.compose.ui.text.AnnotatedString {
    val sb = buildAnnotatedString {
        if (sum <= 0.0) {
            append("这${periodLabel}还没有 $activityName 的记录。点下面的 ＋ 记一笔，趋势才有东西可画。")
            return@buildAnnotatedString
        }
        append("这${periodLabel}$activityName 累计 ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${Fmt.v(sum)} $unit") }
        if (prevSum > 0) {
            val d = ((sum - prevSum) / prevSum * 100).roundToInt()
            when {
                abs(d) <= 3 -> append("，与上一${periodLabel}基本持平。")
                d > 0 -> append("，比上一${periodLabel}多 ")
                else -> append("，比上一${periodLabel}少 ")
            }
            if (abs(d) > 3) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${abs(d)}%") }
                append("。")
            }
        } else {
            append("，是这条曲线的新起点。")
        }

        if (rate != null && goalTarget != null) {
            when {
                rate >= 150 -> {
                    append("目标已被大幅超出（")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${rate}%") }
                    append("），可以把目标上调到 ${Fmt.v(Math.ceil(sum / 100) * 100)} $unit 左右，让曲线继续往上。")
                }
                rate >= 100 -> append("目标已达成，可以考虑把目标上调 10%。")
                else -> {
                    append("距离目标还差 ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append("${Fmt.v(goalTarget - sum)} $unit")
                    }
                    append("。")
                }
            }
        }

        val zero = buckets.indexOfLast { it.value <= 0.0 }
        if (zero >= 0 && zero != buckets.lastIndex) {
            append(" ${buckets[zero].label} 是最近断档的位置。")
        }
        if (streak >= 3) {
            append(" 已连续 $streak 天有记录，这本账没断。")
        }
    }
    return sb
}
