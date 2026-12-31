package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Analytics
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.data.describe
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.CardDivider
import com.dongzhang.app.ui.components.DayRing
import com.dongzhang.app.ui.components.ExpandToggle
import com.dongzhang.app.ui.components.DemoBanner
import com.dongzhang.app.ui.components.GlassTopBar
import com.dongzhang.app.ui.components.LogRow
import com.dongzhang.app.ui.components.GoalRing
import com.dongzhang.app.ui.components.SectionHeader
import com.dongzhang.app.ui.components.WaterWave
import com.dongzhang.app.ui.components.WeekStrip
import com.dongzhang.app.ui.components.bottomBarInset
import com.dongzhang.app.ui.components.topBarInset
import com.dongzhang.app.ui.theme.LocalExtendedColors
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 记录页（首页）。只做一件事：让「今天动过什么」在两秒内记上。
 *
 * 版式的三条硬规矩（对齐靠规矩，不靠手感）：
 * 1. 全页只有两条竖线：页边距 16dp（卡片、section 标题、页头共用），卡内 16dp 内边距；
 * 2. 一屏只允许一层卡：卡里不再套带描边的卡，分区用 1dp 分割线；
 * 3. 竖向节奏 12（卡内）→ 24（卡到 section）→ 10（标题到卡），比例拉开才读得出层级。
 */
@Composable
fun RecordScreen(
    state: AppUiState,
    onOpenBoard: () -> Unit,
    onOpenAdd: () -> Unit,
    onOpenForm: (String) -> Unit,
    onAddWater: (Int) -> Unit,
    onEditLog: (LogEntry) -> Unit,
    onOpenBody: () -> Unit,
    onOpenDataSource: () -> Unit,
    onSetWaterGoal: () -> Unit,
    onOpenAllRecords: () -> Unit = {},
    onOpenWaterLogs: () -> Unit = {},
    onOpenDay: (Long) -> Unit = {},
    onTryDemo: () -> Unit = {}
) {
    val ext = LocalExtendedColors.current
    val now = T.now()
    val logs = state.logs
    val todayStart = T.todayStart()
    val monthStart = T.monthStart(now)

    val listState = rememberLazyListState()

    val alive = remember(logs) { logs.filter { !it.deleted } }
    // 喝水是自己的领域：这里概览只讲运动，别让喝水的次数把运动的次数稀释掉
    val sportIds = remember(state.activities) {
        state.activities.filter { !ActivityKind.isHabit(it.kind) }.map { it.id }.toSet()
    }
    val sportLogs = remember(alive, sportIds) { alive.filter { it.activityId in sportIds } }
    // 「今天 N 条」也只数运动：喝水在下面「饮水」那一块单独有进度，
    // 混进这个数里的话，喝两口水数字就涨，运动的量反而看不出来
    val todayLogs = remember(sportLogs, todayStart) { sportLogs.filter { it.at >= todayStart } }
    val monthCount = remember(sportLogs, monthStart) { sportLogs.count { it.at >= monthStart } }
    // 一周日期条要的是「哪几天动过」，用日粒度去重；本周天数也直接数这个集合，
    // 两处口径一致，不会出现「条上 4 个点、右边写 5 天」
    val weekActiveDays = remember(sportLogs, todayStart) {
        val monday = T.weekStart(now)
        sportLogs.filter { it.at >= monday }.map { T.startOfDay(it.at) }.toSet()
    }
    val weekDays = weekActiveDays.size

    // ---------- 今日参照 ----------
    // 环的分母只能用「本周非今天」的日均条数：用户没给「每天要动几条」这种目标，
    // 而那才是他真实的节奏。没有历史（本周第一天）才退到今天的条数，
    // 兜底也必须写在界面上（refText），不能让环凭空满格或凭空空着。
    val priorDays = remember(sportLogs, todayStart) {
        val monday = T.weekStart(now)
        sportLogs.filter { it.at >= monday && it.at < todayStart }
            .map { T.startOfDay(it.at) }.distinct().size
    }
    val priorPerDay = remember(sportLogs, todayStart, priorDays) {
        if (priorDays <= 0) 0f else {
            val monday = T.weekStart(now)
            sportLogs.count { it.at >= monday && it.at < todayStart }.toFloat() / priorDays
        }
    }
    val refCount = if (priorDays > 0) {
        ceil(priorPerDay).toInt().coerceAtLeast(1)
    } else {
        todayLogs.size.coerceAtLeast(1)
    }
    val todayRatio = (todayLogs.size.toFloat() / refCount).coerceIn(0f, 1f)
    // 副行照设计稿写「N 条记录」，分母挪进环里（1/2）——
    // 信息一样多，但环里的分母能被弧长验证，比一行小字更经得起看。
    // 本周第一天没有基线，就不给分母：宁可不写，也不编一个"目标"
    val refText = when {
        todayLogs.isEmpty() -> "今天还没动"
        // 周一（或空账初期）没有基线可比，环里也没有分母：
        // 这时候写「1 条记录」会和环里的 1 撞在一起，说明不了任何事
        priorDays <= 0 -> "本周第一天"
        else -> "${todayLogs.size} 条记录"
    }
    val ringDenom = if (priorDays > 0 && todayLogs.isNotEmpty()) "$refCount" else null

    // 「在练项目」跟着「本月」一起算：三个数同源，跨月时不会互相打架。
    // 以前这里是近 30 天滚动窗口，看着像跟旁边的周/月一个口径，
    // 实际不是——10/31 那种跨周跨月的日子，几个数怎么都对不上。
    val activeCount = remember(sportLogs, monthStart) {
        sportLogs.filter { it.at >= monthStart }.map { it.activityId }.distinct().count()
    }

    // ---------- 目标 ----------
    // 运动 × 周期：一项运动可以同时有每日 / 每周 / 每月三个目标，每个都单独算进度
    val goalRows = remember(state.goals, state.activities) {
        state.activities.flatMap { a -> (state.goals[a.id] ?: emptyList()).map { g -> a to g } }
    }
    val doneCount = goalRows.count { (a, g) ->
        val p = Analytics.progress(logs, a, g)
        p.target > 0 && p.current >= p.target
    }
    val goalSorted = remember(goalRows, logs) {
        goalRows.sortedWith(
            // 达成的排前面：用户回首页第一眼要看的是「今天已经完成了什么」。
            // 之前写成 compareByDescending(达成?0:1)，达成反而沉底，被 take(4) 截掉看不见。
            compareBy<Pair<ActivityDef, Goal>> { (a, g) ->
                val p = Analytics.progress(logs, a, g)
                if (p.target > 0 && p.current >= p.target) 0 else 1
            }.thenByDescending { (a, g) -> Analytics.progress(logs, a, g).ratio }
        )
    }

    // ---------- 饮水 ----------
    val waterGoal = state.settings.reminder.waterGoal
    val waterCup = state.settings.reminder.waterCup
    val waterToday = remember(logs, state.waterId) {
        Analytics.todaySum(logs, state.waterId, "ml").toInt()
    }
    // 今天喝了几口（次数，不是总量）：喝水记录入口上要带这个数
    val waterCount = remember(logs, state.waterId, todayStart) {
        logs.count { !it.deleted && it.activityId == state.waterId && it.at >= todayStart }
    }
    val wRatio = if (waterGoal > 0) (waterToday.toFloat() / waterGoal).coerceIn(0f, 1f) else 0f

    // 最近记录同理：这是「最近练了什么」，喝水不算练，不该占这里的位子
    val sortedLogs = remember(sportLogs) { sportLogs.sortedByDescending { it.at } }
    val shownLogs = remember(sortedLogs) { sortedLogs.take(6) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomBarInset())
        ) {
            item { Spacer(Modifier.height(topBarInset())) }

            if (state.isDemo) {
                item {
                    DemoBanner(
                        text = "演示数据 · 这里的记录都是示例，切回「我的数据」不会混在一起",
                        onExit = onOpenDataSource
                    )
                }
            }

            // ================= 本周 =================
            // 页头只写「今天」，这一周过得怎么样没有任何地方讲得出来。
            // 一排点 + 七个字，扫一眼就知道这周断没断。
            item {
                WeekStrip(
                    activeDays = weekActiveDays,
                    today = todayStart,
                    onDayClick = onOpenDay,
                )
                // 周条到第一张卡也走 14dp：和卡与卡之间一个数，
                // 页面纵向只有 14（同级）/ 24（换分区）两档
                Spacer(Modifier.height(14.dp))
            }

            // ================= 今日概览 =================
            // 这里没有「运动」这种卡外标题：卡里已经有「今日运动」。
            // 外面再写一遍，等于同一个层级说两次，页面读起来是"标题—标题—内容"
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // 环 = 今日条数 / 参照条数。分母写在右边小字里，让人看得见它是什么，
                        // 而不是「不知道为什么就是半圈」
                        DayRing(
                            progress = todayRatio,
                            value = "${todayLogs.size}",
                            unit = "条",
                            denominator = ringDenom,
                            color = ext.success,
                            size = 88.dp,
                        )
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "今日运动",
                                fontSize = 10.5.sp,
                                letterSpacing = 1.2.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                refText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                StatCell("$weekDays", "天", "本周", ext.success)
                                StatCell("$monthCount", "次", "本月", ext.warning)
                                StatCell("$activeCount", "项", "在练", ext.info)
                            }
                        }
                    }
                }
            }

            // ================= 饮水 =================
            // 两张卡之间只靠 14dp 分开：同级的模块不靠标题分隔，靠间距
            item { Spacer(Modifier.height(14.dp)) }
            item {
                AppCard(contentPadding = PaddingValues(0.dp)) {
                    Column {
                        // 头部只放「这是什么」和「记了几次」，目标量让位给下面的数字行
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "饮水",
                                fontSize = 10.5.sp,
                                letterSpacing = 1.2.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                when {
                                    waterGoal <= 0 -> "还没设目标"
                                    waterCount > 0 -> "今天 $waterCount 次 · 目标 $waterGoal ml"
                                    else -> "今天还没记 · 目标 $waterGoal ml"
                                },
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 2.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                "$waterToday",
                                style = TextStyle(
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                // 数字用正文色，水色只留给水和那个 65%：
                                // 大数字染成青色，整张卡片就没有一处是"安静的"
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (waterGoal > 0) " / $waterGoal ml" else " ml",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 5.dp, start = 3.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            if (waterGoal > 0) {
                                Text(
                                    "${(wRatio * 100).roundToInt()}%",
                                    style = TextStyle(
                                        fontSize = 9.5.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                        }
                        // 水位：面积高度就是完成度，比一条 4dp 直线说得清「喝到哪了」。
                        // 没设目标就不画：分母是 0 的水位只能靠编，宁可这块不出现
                        if (waterGoal > 0) {
                            WaterWave(pct = wRatio, height = 66.dp, color = ext.info)
                        }
                        // 还差多少 + 快捷记一杯：都放在水面下方，拇指不用回顶部
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                when {
                                    waterGoal <= 0 -> "先设一个每日目标"
                                    waterToday > waterGoal -> "已达成 · 多 ${waterToday - waterGoal} ml"
                                    waterToday == waterGoal -> "刚好够今天的 $waterGoal ml"
                                    else -> "还差 ${waterGoal - waterToday} ml"
                                },
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(waterCup / 2, waterCup).distinct().forEach { ml ->
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(ext.info.copy(alpha = 0.14f))
                                            .clickable { onAddWater(ml) }
                                            .padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            "+$ml",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ext.info
                                        )
                                    }
                                }
                            }
                        }
                        // 两个入口都常驻：设了目标之后也要能改目标、翻喝水记录。
                        // 以前「去设定」只在没目标时出现，设完就消失了，想改只能去设置里翻
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (waterGoal > 0) "每日目标 $waterGoal ml ›" else "设了目标才会按时间提醒 ›",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSetWaterGoal() }
                                    .padding(vertical = 8.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "喝水记录 ›",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ext.info,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenWaterLogs() }
                                    .padding(vertical = 8.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }

            // ================= 记录 =================
            item {
                SectionHeader(
                    title = "最近记录",
                    subtitle = if (sortedLogs.isEmpty()) null else "共 ${sortedLogs.size} 条，点一条可改"
                )
            }

            if (shownLogs.isEmpty()) {
                item {
                    AppCard {
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                if (state.isDemo) "演示账本里今天还没有记录。"
                                else "这本账还是空的。点右下角的「＋」记第一笔。",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item {
                    AppCard(contentPadding = PaddingValues(0.dp)) {
                        shownLogs.forEachIndexed { i, log ->
                            LogRow(log, state.activity(log.activityId)) { onEditLog(log) }
                            if (i != shownLogs.lastIndex) CardDivider(startIndent = 62.dp)
                        }
                        // 折叠的这部分：展开不在原地铺开，直接进「全部记录」页
                        if (sortedLogs.size > shownLogs.size) {
                            ExpandToggle(
                                expanded = false,
                                navLabel = "展开全部 ${sortedLogs.size} 条",
                                dividerIndent = 62.dp,
                                onClick = onOpenAllRecords
                            )
                        }
                    }
                }
            }

            // ================= 目标 =================
            if (goalRows.isNotEmpty()) {
                item {
                    SectionHeader(title = "目标", subtitle = "$doneCount/${goalRows.size} 达成")
                }
                item {
                    AppCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                        // 和别的折叠列表一个规矩：默认 4 项，多的收进统一的展开条
                        var goalsExpanded by remember { mutableStateOf(false) }
                        val rows = if (goalsExpanded) goalSorted else goalSorted.take(4)
                        rows.forEachIndexed { i, (a, g) ->
                            val p = Analytics.progress(logs, a, g)
                            val done = p.target > 0 && p.current >= p.target
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenForm(a.id) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GoalRing(
                                    ratio = p.ratio.toFloat(),
                                    color = Color(a.color),
                                    done = done,
                                    icon = a.icon,
                                    iconIsLetter = a.iconIsLetter,
                                    size = 30.dp,
                                    stroke = 3.2.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        a.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                    Text(
                                        g.describe(),
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${Fmt.v(p.current)} / ${Fmt.v(p.target)} ${p.unit}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (done) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (i != rows.lastIndex) CardDivider(startIndent = 42.dp)
                        }
                        if (goalSorted.size > 4) {
                            ExpandToggle(
                                expanded = goalsExpanded,
                                hiddenCount = goalSorted.size - 4,
                                dividerIndent = 42.dp
                            ) { goalsExpanded = !goalsExpanded }
                        }
                    }
                }
            }

            // ================= 身体 =================
            item {
                Spacer(Modifier.height(20.dp))
                AppCard(
                    onClick = onOpenBody,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("身体", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                when {
                                    state.weight == null -> "还没记录体重"
                                    state.height <= 0 -> "填了身高就能算 BMI"
                                    else -> Analytics.bmi(state.weight!!, state.height)
                                        ?.let { "BMI ${Fmt.v(it)} · ${Analytics.bmiLabel(it)}" } ?: "还没记录"
                                },
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            state.weight?.let { "${Fmt.v(it)} kg" } ?: "去记录",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        GlassTopBar(
            title = if (state.isDemo) "今天 · 演示" else "今天",
            subtitle = "${T.md(now)} ${T.weekdayCn(now)} · ${T.toDate(now).year}",
            scrollBack = { listState.canScrollBackward }
        )
    }
}

/**
 * 概览里的一个数：值 + 单位 + 说明。
 *
 * 值用 17sp 半粗、单位 9sp、说明 9sp 全灰——三层字号把「3」和「天」分开，
 * 以前全部一样大，一行字读起来像句号没打完。颜色由调用方给语义色
 * （本周 sage / 本月 clay / 在练 water），**不跟主题走**。
 */
@Composable
private fun StatCell(value: String, unit: String, label: String, color: Color) {
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = color
            )
            Text(
                text = unit,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
            )
        }
        Text(
            text = label,
            fontSize = 9.sp,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 1.dp)
        )
    }
}
