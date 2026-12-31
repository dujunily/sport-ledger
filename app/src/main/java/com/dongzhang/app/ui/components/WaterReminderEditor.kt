package com.dongzhang.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.data.ReminderSettings
import com.dongzhang.app.ui.theme.DongTheme

/**
 * 喝水提醒的设置抽屉。**头部标题和底部「完成」都固定**，只有中间那一堆选项滚。
 *
 * 以前标题和按钮跟着内容一起滚，选项一多就得先滚到底才能点「完成」，
 * 滚到一半也不知道自己在改什么。现在滚多少，头上「喝水提醒」这五个字都在。
 *
 * 提醒中心和新加的「喝水」设置页共用这一个，改一处两边都生效。
 */
@Composable
fun WaterReminderSheet(
    visible: Boolean,
    rem: ReminderSettings,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val c = DongTheme.colors
    BottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        header = {
            SheetHeader("喝水提醒", "按剩余量排期，快达标就不吵了") { onDismiss() }
        },
        footer = {
            PrimaryButton("完成") { onDismiss() }
            Spacer(Modifier.height(8.dp))
            Text(
                "整点提醒（9:00、10:00…）之所以烦：它不知道你下午才开始喝。按剩余量排期就不会。",
                color = c.muted,
                fontSize = 9.5.sp,
                lineHeight = 16.sp
            )
        }
    ) {
        SettingRow("每日目标", "常见参考是体重 × 30 ml", trailing = {
            // 跟「喝水」设置页用同一个 NumberStepRow：既能点 +/- 快调，
            // 也能直接敲数字。原来这里挂的是 StepValue —— 那是个 ±30 分钟
            // 的时间步进器，拿来调 ml 只能一下下点，想设 1750 根本没法输。
            NumberStepRow(
                value = rem.waterGoal,
                onValue = { v -> onUpdate { it.copy(waterGoal = v) } },
                step = 200,
                range = 0..5000
            )
        })
        SettingRow("单次记录量", trailing = {
            Segmented(listOf("100", "150", "200", "250"), when (rem.waterCup) {
                100 -> 0; 150 -> 1; 200 -> 2; else -> 3
            }) { idx -> onUpdate { it.copy(waterCup = listOf(100, 150, 200, 250)[idx]) } }
        })
        SettingRow("提醒节奏", "智能 = 剩余量 ÷ 剩余时间", trailing = {
            Segmented(listOf("智能", "均匀"), if (rem.waterSmart) 0 else 1) { idx ->
                onUpdate { it.copy(waterSmart = idx == 0) }
            }
        })
        SettingRow("生效时段", "夜里不提醒，半夜被叫醒最烦", trailing = {
            TimeRangeStepper(rem.waterFrom, rem.waterTo) { from, to ->
                onUpdate { it.copy(waterFrom = from, waterTo = to) }
            }
        })
        SettingRow(
            "午休静音", "12:30–13:30 不发提醒",
            trailing = { Toggle(rem.waterLunchBreak) { v -> onUpdate { it.copy(waterLunchBreak = v) } } }
        )
        SettingRow("每日上限", trailing = {
            Segmented(listOf("6", "8", "10"), when (rem.waterCap) {
                6 -> 0; 8 -> 1; else -> 2
            }) { idx -> onUpdate { it.copy(waterCap = listOf(6, 8, 10)[idx]) } }
        })
        SettingRow("达标后停止", "只发一条祝贺，不继续提醒", trailing = {
            Toggle(rem.waterStopWhenDone) { v -> onUpdate { it.copy(waterStopWhenDone = v) } }
        })
        SettingRow("静音模式", "打开后只振动不响铃", trailing = {
            Toggle(rem.waterSilent) { v -> onUpdate { it.copy(waterSilent = v) } }
        })
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * 数字一行：左边减、右边加，中间那个数**可以直接改**。
 *
 * 只给加减按钮的话，从 2000 调到 1800 要按两下，调到 1750 就没辙了；
 * 只给输入框的话，调 100 也要拉键盘。两个都给才顺手。
 */
@Composable
fun NumberStepRow(
    value: Int,
    onValue: (Int) -> Unit,
    modifier: Modifier = Modifier,
    step: Int = 100,
    range: IntRange = 0..5000,
    unit: String = "ml",
    unsetLabel: String = "未设"
) {
    val c = DongTheme.colors
    // 输入框自己持有一份文本：一聚焦就把旧数清掉等着你输新的，
    // 不然光标落在末尾，输 1800 会接成 21001800。失焦时还没输就自动回填原值，
    // 所以「点一下看看」不会把目标弄丢。
    var text by remember { mutableStateOf(if (value <= 0) "" else value.toString()) }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (!editing) text = if (value <= 0) "" else value.toString()
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StepBox("−") { onValue((value - step).coerceIn(range)) }
        Spacer(Modifier.width(8.dp))
        // 中间这块和左右两个 26dp 的步进键**同高、同一条中线**：
        // 以前它是「数字和 ml 底对齐」，数字行框比 ml 高，底一对齐整体就往下掉
        // 差不多 4dp，看着像数字自己坐歪了。现在定高 + 垂直居中，数字、占位符、
        // 单位、左右加减键全在同一条线上。
        Row(
            Modifier
                .height(26.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(c.surface2)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = text,
                onValueChange = { s ->
                    val raw = s.filter { it.isDigit() }.take(5)
                    text = raw
                    onValue((raw.toIntOrNull() ?: 0).coerceIn(range))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = TextStyle(
                    color = c.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                cursorBrush = SolidColor(c.accent),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) {
                            Text(unsetLabel, color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        inner()
                    }
                },
                modifier = Modifier
                    .width(52.dp)
                    .onFocusChanged { st ->
                        editing = st.isFocused
                        if (st.isFocused) text = ""
                        else if (text.isEmpty()) text = if (value <= 0) "" else value.toString()
                    }
            )
            Text(
                " $unit",
                color = c.muted,
                fontSize = 10.5.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        StepBox("+") {
            val base = if (value <= 0) 0 else value
            onValue((base + step).coerceIn(range))
        }
    }
}

@Composable
private fun StepBox(glyph: String, onClick: () -> Unit) {
    val c = DongTheme.colors
    Box(
        Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.surface2)
            .border(1.dp, c.line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 时段选择：起止各一个步进器，中间一条横线 */
@Composable
fun TimeRangeStepper(from: Int, to: Int, onChange: (Int, Int) -> Unit) {
    val c = DongTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepValue(hm(from)) { delta -> onChange((from + delta).coerceIn(0, to - 60), to) }
        Text("–", color = c.muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 5.dp))
        StepValue(hm(to)) { delta -> onChange(from, (to + delta).coerceIn(from + 60, 24 * 60)) }
    }
}

@Composable
fun StepValue(text: String, onStep: (Int) -> Unit) {
    val c = DongTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)
                .clickable { onStep(-30) },
            contentAlignment = Alignment.Center
        ) { GlyphIcon(Glyph.Back, c.muted, Modifier.size(11.dp), strokeRatio = 0.16f) }
        Text(
            text,
            color = c.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 5.dp)
        )
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)
                .clickable { onStep(30) },
            contentAlignment = Alignment.Center
        ) { GlyphIcon(Glyph.Forward, c.muted, Modifier.size(11.dp), strokeRatio = 0.16f) }
    }
}

private fun hm(minutes: Int): String = String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60)
