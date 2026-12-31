package com.dongzhang.app.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.GOAL_PERIODS
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.Presets
import com.dongzhang.app.data.describe
import com.dongzhang.app.data.periodLabel
import com.dongzhang.app.ui.components.BottomSheet
import com.dongzhang.app.ui.components.Chip
import com.dongzhang.app.ui.components.PrimaryButton
import com.dongzhang.app.ui.components.SheetHeader
import com.dongzhang.app.ui.components.Toggle
import com.dongzhang.app.ui.theme.DongTheme

private val UNIT_PRESETS = listOf("次", "个", "组", "分钟", "公里", "步", "秒", "米", "层", "小时", "ml", "杯", "局", "场", "洞", "回合")

@Composable
private fun Field(
    label: String,
    value: String,
    placeholder: String = "",
    numeric: Boolean = false,
    onChange: (String) -> Unit
) {
    val c = DongTheme.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(label, color = c.muted, fontSize = 9.5.sp, letterSpacing = 0.4.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(c.surface2)
                .border(1.dp, c.line, RoundedCornerShape(11.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(placeholder, color = c.muted, fontSize = 12.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = c.text, fontSize = 12.5.sp),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** 新建 / 编辑运动 */
@Composable
fun ActivityEditorSheet(
    visible: Boolean,
    editing: ActivityDef?,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, unit: String, extra: String, kind: String) -> Unit,
    onUpdate: (ActivityDef) -> Unit,
    onDelete: (String) -> Unit
) {
    val c = DongTheme.colors
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🏀") }
    var unit by remember { mutableStateOf("次") }
    var extra by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(ActivityKind.CARDIO) }

    LaunchedEffect(visible, editing) {
        if (visible) {
            if (editing != null) {
                name = editing.name
                emoji = editing.emoji
                unit = editing.defaultUnit
                extra = editing.unitList.drop(1).firstOrNull() ?: ""
                kind = if (editing.kind in ActivityKind.order) editing.kind else ActivityKind.CARDIO
            } else {
                name = ""
                emoji = "🏀"
                unit = "次"
                extra = ""
                kind = ActivityKind.CARDIO
            }
        }
    }

    BottomSheet(visible, onDismiss) {
        SheetHeader(
            if (editing == null) "新建运动" else "编辑运动",
            "自定义运动的本质就是：名称 + 图标 + 单位"
        ) { onDismiss() }

        Field("名称", name, "例如：投篮、爬楼、拉伸") { name = it }

        Text("分类", color = c.muted, fontSize = 9.5.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActivityKind.selectable.forEach { k ->
                Chip(ActivityKind.label(k), k == kind) { kind = k }
            }
        }
        Spacer(Modifier.height(8.dp))

        Text("图标", color = c.muted, fontSize = 9.5.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            "下面挑不到合适的，就直接在输入框里贴一个；留空则用名字首字当图标。",
            color = c.muted,
            fontSize = 9.sp,
            lineHeight = 15.sp
        )
        Spacer(Modifier.height(7.dp))

        // 当前图标预览 + 任意 emoji 输入
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (emoji.isBlank()) c.accentSoft else c.surface2)
                    .border(
                        1.dp,
                        if (emoji.isBlank()) c.accent.copy(alpha = 0.5f) else c.line,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    emoji.trim().ifEmpty { name.trim().take(1).ifEmpty { "·" } },
                    fontSize = if (emoji.isBlank()) 18.sp else 21.sp,
                    fontWeight = if (emoji.isBlank()) FontWeight.Bold else FontWeight.Normal,
                    color = if (emoji.isBlank()) c.accent else c.text
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(c.surface2)
                    .border(1.dp, c.line, RoundedCornerShape(11.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (emoji.isEmpty()) {
                    Text(
                        "留空 · 用「${name.trim().take(1).ifEmpty { "·" }}」当图标",
                        color = c.muted,
                        fontSize = 11.sp
                    )
                }
                BasicTextField(
                    value = emoji,
                    onValueChange = { emoji = it },
                    singleLine = true,
                    textStyle = TextStyle(color = c.text, fontSize = 13.sp),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "清空",
                color = c.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { emoji = "" }
            )
        }

        Spacer(Modifier.height(10.dp))
        Presets.emojiGroups.forEach { (group, list) ->
            Text(group, color = c.muted, fontSize = 9.sp, modifier = Modifier.padding(vertical = 3.dp))
            list.chunked(8).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { e ->
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (e == emoji) c.accentSoft else c.surface2)
                                .border(
                                    1.dp,
                                    if (e == emoji) c.accent.copy(alpha = 0.6f) else c.line,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(e, fontSize = 17.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Text("主单位", color = c.muted, fontSize = 9.5.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Column {
                UNIT_PRESETS.chunked(5).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { u ->
                            Chip(u, u == unit) { unit = u }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        Text("备用单位（可选）", color = c.muted, fontSize = 9.5.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            "同一项运动允许两种量法：投篮既能记 120 次，也能记 30 分钟。",
            color = c.muted,
            fontSize = 9.sp,
            lineHeight = 15.sp
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("", "分钟", "组", "次").forEach { u ->
                Chip(if (u.isEmpty()) "不要" else u, u == extra) { extra = u }
            }
        }

        Spacer(Modifier.height(14.dp))
        PrimaryButton(if (editing == null) "创建" else "保存", enabled = name.isNotBlank()) {
            if (editing != null) {
                onUpdate(
                    editing.copy(
                        name = name,
                        emoji = emoji,
                        kind = kind,
                        defaultUnit = unit,
                        units = if (extra.isBlank()) unit else "$unit,$extra"
                    )
                )
            } else {
                onSave(name, emoji, unit, extra, kind)
            }
            onDismiss()
        }
        if (editing != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(c.coral.copy(alpha = 0.13f))
                    .clickable {
                        onDelete(editing.id)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("删除这项运动（历史记录会保留）", color = c.coral, fontSize = 11.5.sp)
            }
        }
    }
}

/** 快捷区除了喝水之外，再放几项运动。4 列两行正好 8 格，一屏装得下不用滚 */
private const val QuickSportCount = 7

/**
 * 选运动的**内容**：搜索框 + 快捷区 + 全部运动。
 *
 * 「记一笔」和「设目标」共用这一份，两处的布局和手感必须一模一样——
 * 之前各写一套，格子大小、分组方式、排序都不一样，学会了一个还得再学另一个。
 *
 * 搜索框放在这里而不是各自的外层：两处都不该记住上一次的搜索词，
 * 组件跟着抽屉一起销毁重建，每次打开自然就是空的。
 */
@Composable
fun ActivityPickerBody(
    activities: List<ActivityDef>,
    waterId: String,
    goals: Map<String, List<Goal>> = emptyMap(),
    showGoalMark: Boolean = false,
    onPick: (ActivityDef) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = DongTheme.colors
    var query by remember { mutableStateOf("") }
    val q = query.trim()

    val matched = remember(activities, q) {
        if (q.isEmpty()) activities
        else activities.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.icon.contains(q, ignoreCase = true) ||
                ActivityKind.label(it.kind).contains(q, ignoreCase = true) ||
                it.unitList.any { u -> u.contains(q, ignoreCase = true) }
        }
    }

    Column(modifier.fillMaxWidth()) {
        // ---------- 搜索 ----------
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(c.surface2)
                .border(1.dp, c.line, RoundedCornerShape(11.dp))
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🔍", fontSize = 12.sp)
            Spacer(Modifier.width(7.dp))
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) {
                    Text("搜运动名、单位、分类", color = c.muted, fontSize = 11.5.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = c.text, fontSize = 11.5.sp),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (q.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(
                    "清空",
                    color = c.accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { query = "" }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        // ---------- 搜索中：只列结果 ----------
        if (q.isNotEmpty()) {
            Text(
                if (matched.isEmpty()) "没找到「$q」" else "找到 ${matched.size} 项",
                color = c.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )
            if (matched.isEmpty()) {
                Text(
                    "换个词试试，或者先去「我的运动」里新建这项。",
                    color = c.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 14.dp)
                )
            } else {
                matched.chunked(4).forEach { row ->
                    CompactGridRow(row, goals, showGoalMark, onPick)
                    Spacer(Modifier.height(6.dp))
                }
            }
            return@Column
        }

        // ---------- 快捷：喝水固定第一格，顺序跟「我的运动」 ----------
        val quickPicks = remember(activities, waterId) {
            buildList {
                activities.firstOrNull { it.id == waterId }?.let { add(it) }
                activities
                    .filter { !it.archived && it.id != waterId && !ActivityKind.isHabit(it.kind) }
                    .take(QuickSportCount)
                    .forEach { add(it) }
            }
        }
        if (quickPicks.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 2.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("快捷", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text("顺序跟着「我的运动」走", color = c.muted.copy(alpha = 0.75f), fontSize = 9.sp)
            }
            // 快捷区和下面的「全部运动」用**同一套** CompactGridRow。
            // 以前快捷格子是独立的大卡片（18sp 图标 + 9dp 内边距 + 第三行「已设/未设」），
            // 八格占了快三分之一屏，把下面的列表全挤到折叠线以外。
            // 现在两处一模一样大，一眼看过去就是同一片网格，不用再来回适应两种尺寸。
            quickPicks.chunked(4).forEach { row ->
                CompactGridRow(row, goals, showGoalMark, onPick)
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(10.dp))
        }

        // ---------- 全部运动：按分类分组，4 列紧凑网格 ----------
        // 以前是 3 列大格子，二十项运动要滚三屏，找一项得滑半天。
        // 缩到 4 列、格子压扁，一屏能看两屏的量。
        Text(
            "全部运动",
            color = c.muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
        )
        val groups = remember(activities) {
            buildList {
                ActivityKind.order.forEach { k ->
                    val list = activities.filter { it.kind == k }
                    if (list.isNotEmpty()) add(ActivityKind.label(k) to list)
                }
                val rest = activities.filter { it.kind !in ActivityKind.order }
                if (rest.isNotEmpty()) add("其他" to rest)
            }
        }
        groups.forEach { (label, list) ->
            Text(
                label,
                color = c.muted,
                fontSize = 9.5.sp,
                modifier = Modifier.padding(start = 2.dp, top = 6.dp, bottom = 5.dp)
            )
            list.chunked(4).forEach { row ->
                CompactGridRow(row, goals, showGoalMark, onPick)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

/** 一行最多四格的紧凑网格。设目标时顺带把「已设」标记出来 */
@Composable
private fun CompactGridRow(
    row: List<ActivityDef>,
    goals: Map<String, List<Goal>>,
    showGoalMark: Boolean,
    onPick: (ActivityDef) -> Unit
) {
    val c = DongTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        row.forEach { a ->
            val mark = if (showGoalMark) goals[a.id] else null
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (mark != null) c.accentSoft else c.surface2)
                    .border(
                        1.dp,
                        if (mark != null) c.accent.copy(alpha = 0.4f) else c.line,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onPick(a) }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(a.icon, fontSize = 15.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    a.name,
                    color = c.text,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                if (showGoalMark) {
                    Text(
                        mark?.firstOrNull()?.periodLabel()?.let { "$it✓" } ?: "—",
                        color = if (mark != null) c.accent else c.muted.copy(alpha = 0.5f),
                        fontSize = 8.sp
                    )
                }
            }
        }
        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** 选一项运动来设目标。外壳跟「记一笔」第一步完全一致，内容共用 ActivityPickerBody。 */
@Composable
fun ActivityPickerSheet(
    visible: Boolean,
    title: String,
    subtitle: String,
    activities: List<ActivityDef>,
    goals: Map<String, List<Goal>>,
    waterId: String,
    onDismiss: () -> Unit,
    onPick: (ActivityDef) -> Unit
) {
    BottomSheet(visible, onDismiss) {
        SheetHeader(title, subtitle) { onDismiss() }
        Spacer(Modifier.height(8.dp))
        ActivityPickerBody(
            activities = activities.filter { !it.archived },
            waterId = waterId,
            goals = goals,
            showGoalMark = true,
            onPick = onPick
        )
    }
}

/**
 * 新建目标时默认按什么周期算。
 * 喝水这类天天做的默认「每日」，打篮球这种一周几次的默认「每周」——
 * 猜错了改一下也就一秒，但猜对了能少一步。
 */
private fun defaultPeriodFor(activity: ActivityDef?, waterId: String): String =
    if (activity != null && (activity.id == waterId || ActivityKind.isHabit(activity.kind))) "day"
    else "week"

/**
 * 目标编辑。
 *
 * 每日 / 每周 / 每月是**三件事**：一项运动可以同时有「每天喝 1800ml」「每周打 3 次球」
 * 「每月跑 50 公里」三个目标，各自按自己的周期算进度。所以这里用三个周期页签，
 * 切到哪档就编辑哪档，保存只写这一档，另外两档不受影响。
 */
@Composable
fun GoalEditorSheet(
    visible: Boolean,
    activity: ActivityDef?,
    /** 这项运动已经设过的目标（三个周期各至多一个） */
    goals: List<Goal>,
    waterId: String = "",
    activities: List<ActivityDef> = emptyList(),
    onSwitch: (ActivityDef) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (target: Double, unit: String, period: String, metric: String) -> Unit,
    onRemove: (period: String) -> Unit
) {
    val c = DongTheme.colors
    var targetText by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("次") }
    var period by remember { mutableStateOf("week") }
    var metric by remember { mutableStateOf("amount") }
    val periodLabel = when (period) { "day" -> "每日"; "month" -> "每月"; else -> "每周" }
    val periodHint = when (period) {
        "day" -> "每天 0 点清零。喝水、吃药这种天天要做的选它。"
        "month" -> "每月 1 号清零。适合看一整月的总量。"
        else -> "周一 0 点清零。打篮球、跑步这种一周几次的选它。"
    }
    /** 当前这一档已经设过的目标 */
    val current = goals.firstOrNull { it.period == period }

    /** 切档位就重新载入这一档的目标：三档各自独立，互不覆盖 */
    fun loadCurrent() {
        val g = goals.firstOrNull { it.period == period }
        targetText = g?.target?.let { Fmt.v(it) } ?: ""
        unit = g?.unit ?: activity?.defaultUnit ?: "次"
        metric = g?.metric ?: "amount"
    }

    LaunchedEffect(visible, activity, goals, waterId) {
        if (visible) {
            // 进来先看已设过的档位；一个都没设就按运动类型猜一个（喝水→每日，其余→每周）
            period = goals.firstOrNull()?.period ?: defaultPeriodFor(activity, waterId)
            loadCurrent()
        }
    }

        BottomSheet(visible, onDismiss) {
        SheetHeader(
            "${activity?.icon ?: ""} ${activity?.name ?: ""} 的目标",
            "先说清按什么周期算，再填要达成的数"
        ) { onDismiss() }

        // ---------- 换一项运动：就在标题下面，不用退回去重选 ----------
        // 和「记一笔」第二步那排一样，只是这里不带「更多 ›」——退回上一排就在下面已有全量列表
        val switchable = activities.filter { !it.archived }
        if (switchable.size > 1) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                switchable.forEach { item ->
                    val on = item.id == activity?.id
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (on) c.accentSoft else c.surface2)
                            .border(
                                1.dp,
                                if (on) c.accent.copy(alpha = 0.45f) else c.line,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { if (!on) onSwitch(item) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.icon, fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            item.name,
                            color = if (on) c.accent else c.text2,
                            fontSize = 11.5.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Text("算什么", color = c.muted, fontSize = 9.5.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("累计量", metric == "amount") { metric = "amount" }
            Chip("打卡天数", metric == "days") {
                metric = "days"
                if (period == "day") period = "week"
            }
        }

        Spacer(Modifier.height(11.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("按多久算", color = c.muted, fontSize = 9.5.sp)
            Spacer(Modifier.weight(1f))
            Text("各档互不覆盖", color = c.muted.copy(alpha = 0.75f), fontSize = 8.5.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GOAL_PERIODS.forEach { p ->
                // 打卡天数按「每天」算没有意义，置灰但不隐藏——
                // 藏起来用户会以为这一档没了
                val off = metric == "days" && p == "day"
                PeriodButton(
                    text = when (p) { "day" -> "每日"; "month" -> "每月"; else -> "每周" },
                    selected = period == p,
                    hasGoal = goals.any { it.period == p },
                    enabled = !off,
                    modifier = Modifier.weight(1f)
                ) {
                    if (off) return@PeriodButton
                    period = p
                    loadCurrent()
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(periodHint, color = c.muted, fontSize = 9.sp, lineHeight = 15.sp)

        Spacer(Modifier.height(12.dp))
        Field(
            "${periodLabel}要达成",
            targetText,
            if (metric == "days") "例如 20" else "例如 800",
            numeric = true
        ) { s ->
            targetText = s.filter { it.isDigit() || it == '.' }
        }

        if (metric == "amount") {
            Spacer(Modifier.height(6.dp))
            Text("单位", color = c.muted, fontSize = 9.5.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (activity?.unitList ?: listOf(unit)).forEach { u ->
                    Chip(u, u == unit) { unit = u }
                }
            }
        } else {
            Spacer(Modifier.height(6.dp))
            Text(
                "打卡天数只数「有记录的天数」，一天记几次都算 1 天。",
                color = c.muted,
                fontSize = 9.sp,
                lineHeight = 15.sp
            )
        }

        Spacer(Modifier.height(14.dp))
        val t = targetText.toDoubleOrNull()
        PrimaryButton(
            if (current != null) "保存${periodLabel}目标" else "设定${periodLabel}目标",
            enabled = t != null && t > 0
        ) {
            val target = t ?: return@PrimaryButton
            onSave(
                target,
                if (metric == "days") "天" else unit,
                period,
                metric
            )
            onDismiss()
        }
        if (current != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(c.surface2)
                    .clickable { onRemove(period); onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Text("删除${periodLabel}目标", color = c.text2, fontSize = 11.5.sp)
            }
        }
    }
}

/**
 * 周期档位：比 Chip 大一圈，周期是设目标时最关键的一步，值得占地方。
 * 已设过目标的档位右上角点一个小勾，三个维度各自有没有设一眼看清。
 */
@Composable
private fun PeriodButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    hasGoal: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val c = DongTheme.colors
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) c.accentSoft else c.surface2)
            .border(
                1.dp,
                if (selected) c.accent.copy(alpha = 0.5f * alpha) else c.line.copy(alpha = alpha),
                RoundedCornerShape(11.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                color = (if (selected) c.accent else c.text2).copy(alpha = alpha),
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            if (hasGoal) {
                Spacer(Modifier.width(3.dp))
                Text(
                    "✓",
                    color = c.accent.copy(alpha = alpha),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** 记体重 */
@Composable
fun WeightSheet(
    visible: Boolean,
    lastWeight: Double?,
    onDismiss: () -> Unit,
    onSave: (Double, Boolean) -> Unit
) {
    val c = DongTheme.colors
    var text by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            text = lastWeight?.let { Fmt.v(it) } ?: ""
            reference = false
            dirty = false
        }
    }

    BottomSheet(visible, onDismiss) {
        SheetHeader("记录体重", "同一个条件下的数字才有可比性") { onDismiss() }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                if (text.isEmpty()) "0.0" else text,
                color = if (text.isEmpty()) c.muted else c.text,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp
            )
            Text("kg", color = c.muted, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
        }
        com.dongzhang.app.ui.components.NumberPad(
            onDigit = { d ->
                text = when {
                    !dirty -> d
                    text.length < 6 -> if (text == "0") d else text + d
                    else -> text
                }
                dirty = true
            },
            onDot = {
                if (!text.contains(".")) text = if (text.isEmpty() || !dirty) "0." else "$text."
                dirty = true
            },
            onBackspace = {
                text = if (text.length <= 1) "" else text.dropLast(1)
                dirty = true
            }
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface2)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("这是晚上称的（参考值）", color = c.text2, fontSize = 11.5.sp)
                Text("参考值不会进 7 日均线，避免把曲线带歪", color = c.muted, fontSize = 9.sp)
            }
            Toggle(reference) { reference = it }
        }
        Spacer(Modifier.height(12.dp))
        val v = text.toDoubleOrNull()
        PrimaryButton("保存", enabled = v != null && v > 20 && v < 300) {
            val w = v ?: return@PrimaryButton
            onSave(w, reference)
            onDismiss()
        }
    }
}

/** 设置身高。只影响 BMI，填一次就够。 */
@Composable
fun HeightSheet(
    visible: Boolean,
    current: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    val c = DongTheme.colors
    var text by remember { mutableStateOf("") }
    var dirty by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            text = if (current > 0) Fmt.v(current).removeSuffix(".0") else ""
            dirty = false
        }
    }

    BottomSheet(visible, onDismiss) {
        SheetHeader("身高", "只用来算 BMI，填一次就够") { onDismiss() }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                if (text.isEmpty()) "—" else text,
                color = if (text.isEmpty()) c.muted else c.text,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp
            )
            Text("cm", color = c.muted, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
        }
        com.dongzhang.app.ui.components.NumberPad(
            onDigit = { d ->
                text = when {
                    !dirty -> d
                    text.length < 3 -> if (text == "0") d else text + d
                    else -> text
                }
                dirty = true
            },
            onDot = {},
            onBackspace = {
                text = if (text.length <= 1) "" else text.dropLast(1)
                dirty = true
            }
        )
        Spacer(Modifier.height(12.dp))
        val v = text.toDoubleOrNull()
        PrimaryButton("保存", enabled = v != null && v > 80 && v < 250) {
            val h = v ?: return@PrimaryButton
            onSave(h)
            onDismiss()
        }
    }
}

/** 体重目标。起点 + 目标两个数，起点默认取第一条（或当前）体重。 */
@Composable
fun BodyGoalSheet(
    visible: Boolean,
    current: Double?,
    first: Double?,
    goal: com.dongzhang.app.data.BodyGoal?,
    onDismiss: () -> Unit,
    onSave: (start: Double, target: Double) -> Unit,
    onRemove: () -> Unit
) {
    val c = DongTheme.colors
    var startText by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(1) }   // 0=起点 1=目标
    // 第一次按键覆盖预填值，之后再按键才是追加
    var startDirty by remember { mutableStateOf(false) }
    var targetDirty by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            val s = goal?.takeIf { it.startWeight > 0 }?.startWeight ?: first ?: current ?: 0.0
            val t = goal?.takeIf { it.targetWeight > 0 }?.targetWeight
                ?: if (s > 0) s - 3 else 0.0
            startText = if (s > 0) Fmt.v(s) else ""
            targetText = if (t > 0) Fmt.v(t) else ""
            editing = 1
            startDirty = false
            targetDirty = false
        }
    }

    BottomSheet(visible, onDismiss) {
        SheetHeader("体重目标", "起点和终点定了，才推得出达成日期") { onDismiss() }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GoalField("起点", startText, editing == 0, Modifier.weight(1f)) { editing = 0 }
            GoalField("目标", targetText, editing == 1, Modifier.weight(1f)) { editing = 1 }
        }

        Spacer(Modifier.height(10.dp))
        val delta = (startText.toDoubleOrNull() ?: 0.0) - (targetText.toDoubleOrNull() ?: 0.0)
        Text(
            when {
                delta > 0.05 -> "要减 ${Fmt.v(delta)} kg"
                delta < -0.05 -> "要增 ${Fmt.v(-delta)} kg"
                else -> "起点和目标还没填完"
            },
            color = if (kotlin.math.abs(delta) > 0.05) c.muted else c.amber,
            fontSize = 10.sp
        )

        Spacer(Modifier.height(14.dp))
        com.dongzhang.app.ui.components.NumberPad(
            onDigit = { d ->
                if (editing == 0) {
                    startText = when {
                        !startDirty -> d
                        startText.length < 5 -> if (startText == "0") d else startText + d
                        else -> startText
                    }
                    startDirty = true
                } else {
                    targetText = when {
                        !targetDirty -> d
                        targetText.length < 5 -> if (targetText == "0") d else targetText + d
                        else -> targetText
                    }
                    targetDirty = true
                }
            },
            onDot = {
                if (editing == 0) {
                    if (!startText.contains(".")) startText = if (startText.isEmpty() || !startDirty) "0." else "$startText."
                    startDirty = true
                } else {
                    if (!targetText.contains(".")) targetText = if (targetText.isEmpty() || !targetDirty) "0." else "$targetText."
                    targetDirty = true
                }
            },
            onBackspace = {
                if (editing == 0) {
                    startText = if (startText.length <= 1) "" else startText.dropLast(1)
                    startDirty = true
                } else {
                    targetText = if (targetText.length <= 1) "" else targetText.dropLast(1)
                    targetDirty = true
                }
            }
        )

        Spacer(Modifier.height(12.dp))
        val s = startText.toDoubleOrNull()
        val t = targetText.toDoubleOrNull()
        val valid = s != null && t != null && s in 20.0..300.0 && t in 20.0..300.0 &&
            kotlin.math.abs(s - t) > 0.05
        PrimaryButton("保存目标", enabled = valid) {
            onSave(s ?: return@PrimaryButton, t ?: return@PrimaryButton)
            onDismiss()
        }
        if (goal != null && (goal.startWeight > 0 || goal.targetWeight > 0)) {
            Spacer(Modifier.height(8.dp))
            com.dongzhang.app.ui.components.GhostButton("删除这个目标", Modifier.fillMaxWidth()) {
                onRemove()
                onDismiss()
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "起点建议填第一次记录时的体重。改了起点，进度条会跟着重算，但历史记录不动。",
            color = c.muted,
            fontSize = 9.5.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun GoalField(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = DongTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) c.accentSoft else c.surface2)
            .border(
                1.dp,
                if (active) c.accent.copy(alpha = 0.6f) else c.line,
                RoundedCornerShape(13.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, color = if (active) c.accent else c.muted, fontSize = 9.5.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                if (value.isEmpty()) "—" else value,
                color = if (value.isEmpty()) c.muted else c.text,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.8).sp
            )
            Text("kg", color = c.muted, fontSize = 10.sp, modifier = Modifier.padding(start = 3.dp, bottom = 4.dp))
        }
    }
}

