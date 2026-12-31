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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.BottomSheet
import com.dongzhang.app.ui.components.Chip
import com.dongzhang.app.ui.components.MonthCalendar
import com.dongzhang.app.ui.components.NumberPad
import com.dongzhang.app.ui.components.PrimaryButton
import com.dongzhang.app.ui.components.SheetHeader
import com.dongzhang.app.ui.theme.DongTheme

/** 快捷区除了喝水之外，再放几项运动。4 列两行正好 8 格，一屏装得下不用滚 */
private const val QuickSportCount = 7

/**
 * 记一笔。两段式：先选运动，再填量。
 *
 * 填量这一步不再把「换一个运动」放在最底下 —— 它就在标题下面一排，
 * 想换哪项点一下即可，不用滑到最后、也不会因为滚动把数字键顶走。
 * 保存按钮钉在抽屉底部（见 BottomSheet 的 footer 槽位）。
 */
@Composable
fun AddLogSheet(
    visible: Boolean,
    state: AppUiState,
    editing: LogEntry?,
    presetActivityId: String? = null,
    presetDay: Long? = null,
    onDismiss: () -> Unit,
    onSave: (activityId: String, value: Double, unit: String, at: Long, note: String) -> Unit,
    onUpdate: (LogEntry) -> Unit,
    onDelete: (String) -> Unit,
    onNewActivity: () -> Unit
) {
    val c = DongTheme.colors
    var step by remember { mutableStateOf(1) }
    var actId by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var at by remember { mutableStateOf(T.now()) }
    var note by remember { mutableStateOf("") }
    var showCal by remember { mutableStateOf(false) }
    /** 时间选择器：±15 分钟只够挪一格，要记「今早 8:20 那一杯」必须能直接挑几点几分 */
    var showTime by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }
    var inputDirty by remember { mutableStateOf(false) }
    // 时间是不是被手动改过：改过就认用户的，没改过就一路跟着当前时间走
    var timeDirty by remember { mutableStateOf(false) }

    // 这项运动在这个单位下最近一次记的数：数量每次都不一样，默认带上上次的，改一两个数字就行
    fun lastValueOf(id: String, u: String): Double? = state.logs
        .filter { !it.deleted && it.activityId == id && it.unit == u }
        .maxByOrNull { it.at }?.value

    LaunchedEffect(visible, editing, presetActivityId, presetDay, state.activities.size) {
        if (visible) {
            showTime = false
            // 指定了哪一天就记在哪一天，没指定就是**现在这一次打开的现在**。
            // 以前只有 presetDay != null 才刷，普通记一笔就一直挂着第一次组合时的时间，
            // App 开了一上午，记一笔还是早上那会儿 —— 不动它就该是当下。
            val base = presetDay?.let { T.startOfDay(it) + 12 * 3_600_000L } ?: T.now()
            if (editing != null) {
                step = 2
                actId = editing.activityId
                input = Fmt.v(editing.value)
                unit = editing.unit
                at = editing.at
                timeDirty = true
                note = editing.note
                showCal = false
                showNote = editing.note.isNotBlank()
                inputDirty = false
            } else if (presetActivityId != null) {
                // 从打卡格点进来：直接跳到填量这一步
                val a = state.activities.firstOrNull { it.id == presetActivityId }
                if (a != null) {
                    actId = a.id
                    unit = a.defaultUnit
                    input = lastValueOf(a.id, a.defaultUnit)?.let { Fmt.v(it) } ?: ""
                    at = base
                    timeDirty = presetDay != null
                    note = ""
                    showNote = false
                    step = 2
                    inputDirty = false
                }
                showCal = false
            } else {
                // 每一次打开都是新的：不记住上一次选了哪项运动。
                // 记一笔是高频动作，留着上次的选择看着像「省一步」，实际经常记错项目——
                // 上次记的是喝水，这次想记深蹲，一开就是喝水的界面，很容易直接按下去。
                at = base
                timeDirty = presetDay != null
                step = 1
                actId = ""
                input = ""
                unit = ""
                note = ""
                showCal = false
                showNote = false
                inputDirty = false
            }
        }
    }

    val activity: ActivityDef? = state.activities.firstOrNull { it.id == actId }
    val value = input.toDoubleOrNull()

    // 这一项最近几次记过的数：数量每次都不一样，但常在那几个值上打转，点一下比敲键盘快
    val recentValues = remember(activity?.id, unit, state.logs) {
        val a = activity ?: return@remember emptyList<Double>()
        state.logs
            .filter { !it.deleted && it.activityId == a.id && it.unit == unit }
            .sortedByDescending { it.at }
            .take(12)
            .map { it.value }
            .distinct()
            .take(3)
    }

    // 换运动时：单位跟着换、数量带该项上次的数
    fun pick(a: ActivityDef) {
        actId = a.id
        unit = a.defaultUnit
        input = lastValueOf(a.id, a.defaultUnit)?.let { Fmt.v(it) } ?: ""
        // 挑运动也要花几秒，没手动改过时间就顺手把「现在」续上
        if (!timeDirty) at = T.now()
        inputDirty = false
        showCal = false
    }

    BottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        footer = if (step == 2 && activity != null) {
            {
                PrimaryButton(
                    if (editing == null) "保存" else "保存修改",
                    enabled = value != null && value > 0
                ) {
                    val v = value ?: return@PrimaryButton
                    val a = activity ?: return@PrimaryButton
                    if (editing != null) {
                        onUpdate(editing.copy(value = v, unit = unit, at = at, note = note))
                    } else {
                        onSave(a.id, v, unit, at, note)
                    }
                    input = ""
                    note = ""
                    inputDirty = false
                    step = 1
                    onDismiss()
                }
                if (editing != null) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.coral.copy(alpha = 0.12f))
                            .clickable {
                                onDelete(editing.id)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "删除这条记录",
                            color = c.coral,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        } else null
    ) {
        if (step == 1) {
            SheetHeader("记一笔", "点一下就开始填，数量默认带上次的") { onDismiss() }

            // 选运动这一段和「设目标」共用同一个组件：同样的搜索框、同样的快捷区、
            // 同样的紧凑网格。两处只学一套就够，不用各记一遍。
            ActivityPickerBody(
                activities = state.activities.filter { !it.archived },
                waterId = state.waterId,
                onPick = { pick(it); step = 2 }
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface2)
                    .clickable { onNewActivity() }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("＋ 新建自定义运动", color = c.text2, fontSize = 12.sp)
            }
        } else {
            val a = activity
            SheetHeader(
                a?.name ?: "记录",
                editing?.let { "改一下数量、单位或时间" } ?: "填数量，默认带上次的数"
            ) { onDismiss() }

            if (a != null) {
                // ---------- 换一项运动：就在标题下面，不用滑到最后 ----------
                val switchable = state.activities.filter { !it.archived }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    switchable.forEach { item ->
                        val on = item.id == a.id
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (on) c.accentSoft else c.surface2)
                                .border(
                                    1.dp,
                                    if (on) c.accent.copy(alpha = 0.45f) else c.line,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { pick(item) }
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
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.surface2)
                            .border(1.dp, c.line, RoundedCornerShape(16.dp))
                            .clickable { step = 1 }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("更多 ›", color = c.muted, fontSize = 11.5.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // ---------- 数值 ----------
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        if (input.isEmpty()) "0" else input,
                        color = if (input.isEmpty()) c.muted else c.text,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.6).sp
                    )
                    Text(
                        unit,
                        color = c.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    if (input.isNotEmpty()) {
                        Text(
                            "清空",
                            color = c.muted,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { input = "" }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                // 常用值 + 单位，同一行放得下就一行
                if (recentValues.isNotEmpty() || a.unitList.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (recentValues.isNotEmpty()) {
                            Text("常用", color = c.muted, fontSize = 10.sp)
                            recentValues.forEach { v ->
                                Chip(Fmt.v(v), input.toDoubleOrNull() == v) {
                                    input = Fmt.v(v)
                                    inputDirty = false
                                }
                            }
                        }
                        if (a.unitList.size > 1) {
                            // 数值和单位长得一样容易看混，中间插一根竖线分开
                            Box(
                                Modifier
                                    .padding(horizontal = 4.dp)
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(c.line)
                            )
                            a.unitList.forEach { u ->
                                Chip(u, u == unit) {
                                    if (u != unit) {
                                        unit = u
                                        // 换单位就是换了个量纲，带上这个单位上次的数
                                        input = lastValueOf(a.id, u)?.let { Fmt.v(it) } ?: ""
                                        inputDirty = false
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // ---------- 时间：日期可点开月历，时间是 15 分钟步进 ----------
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface2)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCal = !showCal },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("时间", color = c.muted, fontSize = 11.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            dateLabel(at),
                            color = c.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(if (showCal) " ▴" else " ▾", color = c.accent, fontSize = 8.5.sp)
                    }
                    StepBtn("−") { at = (at - 15 * 60_000L).coerceAtMost(T.now()); timeDirty = true }
                    // 几点几分可以点开直接挑：补记「今早那一杯」的时候，
                    // 只有 ±15 分钟的按钮得按十几次才挪得过去
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showTime = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            T.hhmm(at),
                            color = c.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(" ▾", color = c.accent, fontSize = 8.5.sp)
                    }
                    StepBtn("+") { at = (at + 15 * 60_000L).coerceAtMost(T.now()); timeDirty = true }
                }

                if (showCal) {
                    Spacer(Modifier.height(8.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface2)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        MonthCalendar(at, onSelect = {
                            at = it
                            timeDirty = true
                            showCal = false
                        })
                    }
                }

                if (showTime) {
                    TimePickerDialog(
                        initialHour = T.toDateTime(at).hour,
                        initialMinute = T.toDateTime(at).minute,
                        onDismiss = { showTime = false },
                        onConfirm = { hour, minute ->
                            // 选到「未来的时间」没意义：记的是已经做过的事，最多就是现在
                            at = T.atMinuteOfDay(T.startOfDay(at), hour * 60 + minute)
                                .coerceAtMost(T.now())
                            timeDirty = true
                            showTime = false
                        }
                    )
                }

                // ---------- 备注：默认收起，省得占掉数字键的位置 ----------
                Spacer(Modifier.height(8.dp))
                if (!showNote) {
                    Text(
                        "＋ 加一句备注",
                        color = c.muted,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showNote = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface2)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        if (note.isEmpty()) {
                            Text("备注（可空）：三分线外 / 腿练得有点重", color = c.muted, fontSize = 11.sp)
                        }
                        BasicTextField(
                            value = note,
                            onValueChange = { note = it },
                            textStyle = TextStyle(color = c.text, fontSize = 11.5.sp),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // ---------- 键盘 ----------
                NumberPad(
                    onDigit = { d ->
                        input = when {
                            !inputDirty -> d
                            input.length < 7 -> if (input == "0") d else input + d
                            else -> input
                        }
                        inputDirty = true
                    },
                    onDot = {
                        if (!input.contains(".")) input =
                            if (input.isEmpty() || !inputDirty) "0." else "$input."
                        inputDirty = true
                    },
                    onBackspace = {
                        input = if (input.length <= 1) "" else input.dropLast(1)
                        inputDirty = true
                    }
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun StepBtn(text: String, onClick: () -> Unit) {
    val c = DongTheme.colors
    Box(
        Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.surface3)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.text2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private fun dateLabel(at: Long): String {
    val day = T.startOfDay(at)
    val today = T.todayStart()
    return when (day) {
        today -> "今天"
        T.plusDays(today, -1) -> "昨天"
        T.plusDays(today, -2) -> "前天"
        else -> {
            val d = T.toDate(at)
            "${d.monthValue}月${d.dayOfMonth}日 ${T.weekdayCn(at)}"
        }
    }
}

/**
 * 几点几分的选择器。24 小时制：动账记的是「今天做了什么」，上下午切换只会多一步误操作。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val picker = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TimePicker(state = picker)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    TextButton(onClick = { onConfirm(picker.hour, picker.minute) }) { Text("确定") }
                }
            }
        }
    }
}
