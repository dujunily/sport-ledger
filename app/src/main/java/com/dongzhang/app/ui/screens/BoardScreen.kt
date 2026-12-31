package com.dongzhang.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.DemoBanner
import com.dongzhang.app.ui.components.EmptyState
import com.dongzhang.app.ui.components.GlassBackButton
import com.dongzhang.app.ui.components.GlassTopBar
import com.dongzhang.app.ui.components.LogRow
import com.dongzhang.app.ui.components.bottomBarInset
import com.dongzhang.app.ui.components.topBarInset
import com.dongzhang.app.ui.theme.LocalExtendedColors
import com.dongzhang.app.ui.theme.paletteColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 月历格子：44dp 高（课时簿打卡日历同款），数字和状态点都有地方放 */
private val DayCellHeight = 44.dp

/** 本月按运动聚合出的一行：哪项运动、几次、合计多少量、占比多少 */
private data class RowItem(val a: ActivityDef, val count: Int, val total: String, val ratio: Float)

/**
 * 看板：照课时簿「打卡日历」的结构 ——
 * 月历卡常驻顶部（可整体收起），下面一个独立的 LazyColumn 依次放
 * 当天记录、本月汇总、近 6 个月。滑动平滑的关键是月历不在列表里：
 * 列表自己滚，月历靠 NestedScroll 消费掉的那部分滚动量跟手收放，
 * 高度变化只重测量收起那一个节点，不触发整页重组。
 */
@Composable
fun BoardScreen(
    state: AppUiState,
    onOpenTrend: (String) -> Unit,
    onOpenDataSource: () -> Unit,
    onOpenDay: (Long) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    val now = T.now()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 0 = 本月，1 = 上月……不能翻到未来的月份
    var back by remember { mutableIntStateOf(0) }
    // 日历里选中的那天（epoch 毫秒）。翻月就重新定：本月默认停在今天，
    // 翻到以前的月份选 1 号——当天卡永远有话可说，「回到今天」按钮也自然出现
    var selectedDay by remember { mutableLongStateOf(T.todayStart()) }
    val thisMonthStart = remember(now) { T.monthStart(now) }
    val start = remember(thisMonthStart, back) { T.plusMonths(thisMonthStart, -back.toLong()) }
    val end = remember(start) { T.plusMonths(start, 1) }
    LaunchedEffect(back) {
        selectedDay = if (back == 0) T.todayStart()
        else T.plusMonths(thisMonthStart, -back.toLong())
    }

    val alive = remember(state.logs) { state.logs.filter { !it.deleted } }
    val sports = remember(state.activities) {
        state.activities.filter { !ActivityKind.isHabit(it.kind) && !it.archived }
    }
    // 喝水是自己的领域：看板的打卡/天数/连击/月历只认运动，
    // 不然喝水记多了，整块「动了多少」都被喝水撑起来，运动的量反而看不见
    val sportIds = remember(sports) { sports.map { it.id }.toSet() }
    val monthSportLogs = remember(alive, sportIds, start, end) {
        alive.filter { it.at in start until end && it.activityId in sportIds }
    }

    val activeDays = remember(monthSportLogs) {
        monthSportLogs.map { T.startOfDay(it.at) }.distinct().size
    }
    val kindCount = remember(monthSportLogs, sports) {
        monthSportLogs.mapNotNull { l -> sports.firstOrNull { it.id == l.activityId } }
            .distinctBy { it.id }
            .size
    }
    val longest = remember(monthSportLogs) {
        val days = monthSportLogs.map { T.startOfDay(it.at) }.distinct().sorted()
        var best = 0
        var cur = 0
        var prev: Long? = null
        days.forEach { d ->
            cur = if (prev != null && T.daysBetween(prev!!, d) == 1L) cur + 1 else 1
            if (cur > best) best = cur
            prev = d
        }
        best
    }

    val prevStart = remember(start) { T.plusMonths(start, -1) }
    val prevCount = remember(alive, sportIds, prevStart, start) {
        alive.count { it.at in prevStart until start && it.activityId in sportIds }
    }

    val byDay = remember(monthSportLogs) {
        monthSportLogs.groupingBy { T.toDate(it.at).dayOfMonth }.eachCount()
    }

    // 选中的那天的运动记录（当天卡用）
    val dayLogs = remember(alive, sportIds, selectedDay) {
        if (selectedDay < 0) emptyList()
        else alive.filter { it.activityId in sportIds && T.startOfDay(it.at) == selectedDay }
            .sortedByDescending { it.at }
    }

    val items = remember(monthSportLogs, sports) {
        val grouped = monthSportLogs.groupBy { it.activityId }
            .mapNotNull { (id, ls) ->
                val a = sports.firstOrNull { it.id == id } ?: return@mapNotNull null
                val total = ls.groupBy { it.unit }
                    .map { (u, es) -> "${Fmt.v(es.sumOf { e -> e.value })} $u" }
                    .joinToString(" · ")
                Triple(a, ls.size, total)
            }
            .sortedByDescending { it.second }
        val max = grouped.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        grouped.map { (a, n, total) -> RowItem(a, n, total, n.toFloat() / max) }
    }

    // ================= 月历收放（照课时簿打卡日历） =================
    // 月历收起多少 px：0 = 完全展开，collapseMaxPx = 只剩月份那一条。
    // 用 Animatable 存这个值是为了让高度只在测量阶段被读到（见 collapsingHeight），
    // 拖动时不用重组整页 —— 列表不会出现"每帧重排"。
    val collapse = remember { Animatable(0f) }
    // 会被收掉的那块（星期表头 + 格子 + 图例）的自然高度，由子布局量回来
    var calendarBodyPx by remember { mutableFloatStateOf(0f) }
    val collapseMaxPx = calendarBodyPx
    val collapseFraction by remember {
        derivedStateOf {
            if (collapseMaxPx <= 0f) 0f else (collapse.value / collapseMaxPx).coerceIn(0f, 1f)
        }
    }
    val calendarCollapsed by remember { derivedStateOf { collapseFraction > 0.5f } }

    /** 手离开屏幕后把月历停到"全开 / 全收"两端，别卡在半中间 */
    fun settle(velocityY: Float = 0f) {
        val max = collapseMaxPx
        if (max <= 0f) return
        val target = when {
            velocityY < -180f -> max
            velocityY > 180f -> 0f
            collapse.value >= max / 2f -> max
            else -> 0f
        }
        if (target != collapse.value) {
            scope.launch {
                collapse.animateTo(
                    target,
                    spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.5f),
                )
            }
        }
    }

    // 月历跟着手指收放：往下翻先把日历收起来再让列表滚，往回翻到列表顶部再放出日历。
    // 全部走"消费滚动量"的方式，所以手势是连续的、跟手的。
    val nestedScroll = remember(listState, collapseMaxPx, scope) {
        object : NestedScrollConnection {
            /** 返回本次真的拿去收/放日历的位移（符号与 available 一致） */
            private fun take(deltaY: Float): Float {
                val max = collapseMaxPx
                if (max <= 0f) return 0f
                val current = collapse.value
                val next = (current - deltaY).coerceIn(0f, max)
                if (next != current) scope.launch { collapse.snapTo(next) }
                return -(next - current)
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // 往下看后面的内容：先收日历
                return if (available.y < 0f) Offset(0f, take(available.y)) else Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // 列表已经到顶还在往回拽：这才轮到日历放出来
                return if (available.y > 0f && !listState.canScrollBackward) {
                    Offset(0f, take(available.y))
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                settle(available.y)
                return Velocity.Zero // 不吃掉惯性，列表照常甩
            }
        }
    }

    // 慢慢拖到一半松手不一定产生 fling：收起量一段时间不再变化就停到全开或全收
    LaunchedEffect(collapseMaxPx, scope) {
        snapshotFlow { collapse.value }
            .distinctUntilChanged()
            .collectLatest {
                delay(140)
                settle()
            }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topBarInset() + 2.dp)
                .nestedScroll(nestedScroll),
        ) {
            // ---------- 月历卡：常驻顶部，位置永远不动 ----------
            AppCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                MonthHeader(
                    label = "${T.toDate(start).year} 年 ${T.toDate(start).monthValue} 月",
                    collapsed = calendarCollapsed,
                    collapseFraction = { collapseFraction },
                    onPrev = { if (back < 24) back++ },
                    onNext = { if (back > 0) back-- },
                    onToggle = {
                        scope.launch {
                            collapse.animateTo(
                                if (calendarCollapsed) 0f else collapseMaxPx,
                                tween(240),
                            )
                        }
                    },
                )
                // 唯一会被收掉的部分：外层先按自然高度量一次（高度无限），
                // 再把多出来的部分剪掉。高度连续变化 + 内容同时淡出，是"让位"而不是"消失"
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .graphicsLayer { alpha = (1f - collapseFraction * 1.6f).coerceIn(0f, 1f) }
                        .collapsingHeight { (collapseMaxPx - collapse.value).coerceAtLeast(0f) },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { calendarBodyPx = it.height.toFloat() },
                    ) {
                        Spacer(Modifier.height(8.dp))
                        WeekdayHeader()
                        Spacer(Modifier.height(4.dp))
                        CalendarGrid(
                            start = start,
                            byDay = byDay,
                            selectedDay = selectedDay,
                            today = now,
                            onSelect = { selectedDay = it },
                        )
                        Spacer(Modifier.height(8.dp))
                        LegendRow(days = activeDays)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---------- 当天 / 本月 / 趋势：单独一个 LazyColumn 承担滚动 ----------
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (onBack == null) bottomBarInset() else 40.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.isDemo) {
                    item(key = "demo") {
                        DemoBanner(
                            text = "演示数据 · 这里的统计来自示例账本",
                            onExit = onOpenDataSource
                        )
                    }
                }

                // 第一块：选中那天的全部记录
                item(key = "day-card") {
                    DayCard(
                        selectedDay = selectedDay,
                        today = now,
                        logs = dayLogs,
                        sports = sports,
                        onOpenDay = onOpenDay,
                        onBackToToday = {
                            back = 0
                            selectedDay = T.todayStart()
                        },
                    )
                }

                // 第二块：整月的账，跟着上面的月份一起翻
                item(key = "month-card") {
                    MonthCard(
                        monthValue = T.toDate(start).monthValue,
                        count = monthSportLogs.size,
                        activeDays = activeDays,
                        kindCount = kindCount,
                        longest = longest,
                        prevCount = prevCount,
                        items = items,
                        onOpenTrend = onOpenTrend,
                    )
                }

                // 第三块：近 6 个月
                item(key = "trend-card") {
                    AppCard {
                        val series = remember(alive, sportIds, thisMonthStart) {
                            (5 downTo 0).map { k ->
                                val s = T.plusMonths(thisMonthStart, -k.toLong())
                                val e = T.plusMonths(s, 1)
                                alive.count { it.at in s until e && it.activityId in sportIds }.toDouble()
                            }
                        }
                        val labels = remember(thisMonthStart) {
                            (5 downTo 0).map { k ->
                                "${T.toDate(T.plusMonths(thisMonthStart, -k.toLong())).monthValue}月"
                            }
                        }
                        SixMonthBars(
                            values = series,
                            labels = labels,
                            highlightIndex = (5 - back).coerceIn(0, 5)
                        )
                    }
                }
            }
        }

        GlassTopBar(
            title = "看板",
            subtitle = "这个月动了多少",
            modifier = Modifier.align(Alignment.TopCenter),
            scrollBack = { listState.canScrollBackward },
            leading = if (onBack != null) {
                { GlassBackButton(onBack) }
            } else null,
        )
    }
}

// ================= 月历 =================

/** 月份行：‹ 2026 年 11 月 › ∧。收起箭头角度跟着收起进度连续转 */
@Composable
private fun MonthHeader(
    label: String,
    collapsed: Boolean,
    collapseFraction: () -> Float,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggle: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "上个月")
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "下个月")
        }
        IconButton(onClick = onToggle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = if (collapsed) "展开日历" else "收起日历",
                modifier = Modifier.graphicsLayer {
                    rotationZ = 180f * (1f - collapseFraction().coerceIn(0f, 1f))
                },
            )
        }
    }
}

@Composable
private fun WeekdayHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 月历格子。视觉方向 C：**不用方块，用墨点**。
 *
 * 三种状态各有一套语法，互不借用：
 * - 选中日：27dp 圆环描边 + 12% 填充（圆圈是「这里被按住了」）
 * - 今天（未选中）：数字用 sage 半粗，不铺底
 * - 有运动：数字下面一个 3dp 墨点。**没运动也占位**（画成透明），
 *   否则同一行里有的数字高有的低，扫一眼像排版错位
 *
 * 原来的「圆角方块 + 描边」在 24dp 圆角卡片里太像按钮，跟下面的记录行抢注意力，
 * 所以这一版把它彻底去掉了。
 */
@Composable
private fun CalendarGrid(
    start: Long,
    byDay: Map<Int, Int>,
    selectedDay: Long,
    today: Long,
    onSelect: (Long) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sage = LocalExtendedColors.current.success
    val first = T.toDate(start)
    val days = first.lengthOfMonth()
    val lead = first.dayOfWeek.value - 1   // 周一开头
    val weeks = (lead + days + 6) / 7
    val todayDom = T.toDate(today).dayOfMonth

    Column {
        for (w in 0 until weeks) {
            Row(Modifier.fillMaxWidth()) {
                for (d in 0..6) {
                    val idx = w * 7 + d
                    val dayNo = idx - lead + 1
                    if (dayNo in 1..days) {
                        val n = byDay[dayNo] ?: 0
                        val dayStart = T.plusDays(start, (dayNo - 1).toLong())
                        val future = dayStart > T.todayStart()
                        val picked = selectedDay == dayStart
                        val isToday = T.toDate(today) == first && dayNo == todayDom
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(DayCellHeight)
                                .padding(vertical = 6.dp)
                                // 点某天 → 下面当天卡换成那天的记录；未来的日子不能选
                                .clickable(enabled = !future) { onSelect(dayStart) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (picked) sage.copy(alpha = 0.12f) else Color.Transparent
                                    )
                                    .then(
                                        if (picked) Modifier.border(1.2.dp, sage, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNo",
                                        style = TextStyle(
                                            fontSize = 11.5.sp,
                                            fontWeight = if (picked || isToday) FontWeight.SemiBold
                                            else FontWeight.Normal,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = when {
                                            future -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                                            picked -> scheme.onSurface
                                            isToday -> sage
                                            else -> scheme.onSurface
                                        },
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    // 有运动就在数字下面点一个墨点，没有也占位
                                    Box(
                                        Modifier
                                            .size(3.dp)
                                            .clip(CircleShape)
                                            .background(if (n > 0) sage else Color.Transparent)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f).height(DayCellHeight))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendRow(days: Int) {
    val sage = LocalExtendedColors.current.success
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(sage)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                if (days > 0) "有运动 · $days 天" else "有运动",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ================= 当天 =================

/**
 * 选中那天的记录卡：头部写清「哪一天 / 几条」，下面一行一条，
 * 行与行用细线分开。点行还是打开当天的详情抽屉（那里能补记、能改）。
 */
@Composable
private fun DayCard(
    selectedDay: Long,
    today: Long,
    logs: List<LogEntry>,
    sports: List<ActivityDef>,
    onOpenDay: (Long) -> Unit,
    onBackToToday: () -> Unit,
) {
    val d = if (selectedDay < 0) T.toDate(today) else T.toDate(selectedDay)
    val isToday = selectedDay == T.todayStart()
    val total = logs.groupBy { it.unit }
        .map { (u, es) -> "${Fmt.v(es.sumOf { e -> e.value })} $u" }
        .joinToString(" · ")

    AppCard(contentPadding = PaddingValues(0.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${d.monthValue}月${d.dayOfMonth}日 周" + "一二三四五六日"[d.dayOfWeek.value - 1],
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (isToday) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    "今天",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Text(
                        text = when {
                            selectedDay < 0 -> "在上方日历选一天，看那天的记录"
                            logs.isEmpty() -> "没有记录"
                            else -> "${logs.size} 条记录" + if (total.isNotBlank()) " · $total" else ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selectedDay >= 0 && !isToday) {
                    TextButton(onClick = onBackToToday) {
                        Text("回到今天")
                    }
                }
            }
        }
        if (selectedDay >= 0) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (logs.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.EventAvailable,
                    title = "这天没有运动",
                    description = "点右下角「记一笔」补一条，或在上方日历换一天看看。",
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                logs.forEachIndexed { index, log ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 62.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    LogRow(
                        log = log,
                        activity = sports.firstOrNull { it.id == log.activityId },
                        onClick = { onOpenDay(selectedDay) },
                    )
                }
            }
        }
    }
}

// ================= 本月 =================

/**
 * 整月的账：先看这个月一共动了多少次，再往下按运动拆开。
 * 月份跟着日历一起翻，回看上个月、上上个月都是同一块内容。
 */
@Composable
private fun MonthCard(
    monthValue: Int,
    count: Int,
    activeDays: Int,
    kindCount: Int,
    longest: Int,
    prevCount: Int,
    items: List<RowItem>,
    onOpenTrend: (String) -> Unit,
) {
    val ext = LocalExtendedColors.current
    AppCard {
        Column {
            Text(
                "$monthValue 月已动",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "$count",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    " 次",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Text(
                "$activeDays 天有记录 · $kindCount 种运动 · 最长连击 $longest 天",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    count == 0 && prevCount == 0 -> "这个月还没有记录，回首页点「＋」记第一笔。"
                    count == 0 -> "这个月还没有记录。上个月有 $prevCount 次。"
                    prevCount == 0 -> "比上个月多 $count 次，是个新起点。"
                    count > prevCount -> "比上个月的 $prevCount 次多 ${count - prevCount} 次。"
                    count == prevCount -> "和上个月一样，都是 $prevCount 次。"
                    else -> "比上个月的 $prevCount 次少 ${prevCount - count} 次。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (items.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                EmptyState(
                    icon = Icons.Rounded.Insights,
                    title = "这个月还没有运动记录",
                    description = "回到首页点格子就能记上，喝水这类习惯不算在这里。"
                )
            } else {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                items.forEachIndexed { i, item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenTrend(item.a.id) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(paletteColor(item.a.id).copy(alpha = 0.13f)),
                            contentAlignment = Alignment.Center
                        ) { Text(item.a.icon, fontSize = 14.sp) }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    item.a.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "${item.count} 次",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            // 单色 3dp：这条只表达「次数占比」，不表达「是哪项运动」——
                            // 身份由左边的 emoji 和名字负责。以前每项一个颜色，
                            // 五条彩条并排像调色盘，反而看不出谁多谁少
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ext.chartGrid)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(item.ratio.coerceIn(0.06f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(ext.success.copy(alpha = 0.75f))
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            item.total,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (i != items.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 43.dp)
                                .height(1.dp)
                                .background(ext.cardBorder.copy(alpha = 0.7f))
                        )
                    }
                }
            }
        }
    }
}

/**
 * 让这块的可用高度按 [heightPx] 走：子内容照自然高度量一次（不受挤压），
 * 然后按 [heightPx] 报告自己的高度，多出来的部分被剪掉。
 * 关键：heightPx 在测量阶段读，拖动时只有这一个节点重新测量，跟手。
 */
private fun Modifier.collapsingHeight(heightPx: () -> Float): Modifier = this.then(
    Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
        )
        val h = heightPx().roundToInt().coerceAtLeast(0)
        layout(placeable.width, h) {
            placeable.place(0, 0)
        }
    },
)

/** 近六个月柱状：给本月一个参照，柱子上标数值 */
@Composable
private fun SixMonthBars(
    values: List<Double>,
    labels: List<String>,
    highlightIndex: Int
) {
    val ext = LocalExtendedColors.current
    val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    Row(
        Modifier
            .fillMaxWidth()
            .height(112.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEachIndexed { i, v ->
            val hi = i == highlightIndex
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "${v.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (hi) FontWeight.Bold else FontWeight.Normal,
                    color = if (hi) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((72 * (v / max)).dp.coerceAtLeast(3.dp))
                        .clip(RoundedCornerShape(3.dp))
                        // 本月实心、往月半透明、0 值留一条 3dp 基线：
                        // 全是灰柱的时候，看不见的那几个月会被读成"没有这个月"
                        .background(
                            when {
                                v <= 0.0 -> ext.chartGrid
                                hi -> ext.success
                                else -> ext.success.copy(alpha = 0.45f)
                            }
                        )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    labels[i],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hi) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
