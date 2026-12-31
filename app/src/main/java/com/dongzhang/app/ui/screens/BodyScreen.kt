package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Analytics
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.EmptyHint
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.PrimaryButton
import com.dongzhang.app.ui.components.Segmented
import com.dongzhang.app.ui.components.SurfaceCard
import com.dongzhang.app.ui.components.WeightChart
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.ui.theme.DongTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun BodyScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onRecordWeight: () -> Unit,
    onEditGoal: () -> Unit
) {
    val c = DongTheme.colors
    var rangeIdx by rememberSaveable { mutableIntStateOf(1) }
    val days = when (rangeIdx) {
        0 -> 30
        1 -> 90
        else -> 365
    }
    val series = remember(state.metrics, days) { Analytics.weightSeries(state.metrics, days) }
    val current = Analytics.latestWeight(state.metrics)
    val values = series.mapNotNull { it.value }
    val first = values.firstOrNull()
    val bg = state.bodyGoal
    val bmi = Analytics.bmi(current, state.height)
    val weekly = remember(series) { Analytics.weeklyChange(series) }
    val plateau = remember(series) { Analytics.isPlateau(Analytics.weightSeries(state.metrics, 400)) }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = statusTopInset(), bottom = pageBottomInset(24.dp))
    ) {
        PageHeader(
            "体重趋势",
            if (values.isEmpty()) "还没有体重记录" else "${values.size} 次记录 · 7 日均线",
            onBack
        )

        if (values.isEmpty()) {
            SurfaceCard {
                EmptyHint("体重是噪声最大的指标。\n晨起、排尿后、空腹、同一台秤 —— 记满一周才看得出方向。")
                Spacer(Modifier.height(8.dp))
                PrimaryButton("记录今天的体重", onClick = onRecordWeight)
            }
            return@Column
        }

        // ---------- 当前 ----------
        SurfaceCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("当前体重", color = c.muted, fontSize = 9.5.sp, letterSpacing = 0.6.sp)
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 3.dp)) {
                        Text(
                            Fmt.v(current ?: 0.0),
                            color = c.text,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1.4).sp
                        )
                        Text("kg", color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 5.dp))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    val delta = if (current != null && first != null) current - first else 0.0
                    Text(
                        Fmt.signed(delta, " kg"),
                        color = if (delta > 0.05) c.amber else c.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "较 ${if (days == 365) "一年前" else "$days 天前"}",
                        color = c.muted,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // ---------- 折线 ----------
        SurfaceCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("7 日均线", color = c.text2, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Segmented(listOf("30 天", "90 天", "1 年"), rangeIdx) { rangeIdx = it }
            }
            Spacer(Modifier.height(10.dp))
            WeightChart(series, height = 148.dp)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    if (days == 365) "近一年" else T.md(T.plusDays(T.todayStart(), -(days - 1).toLong())),
                    color = c.muted,
                    fontSize = 8.5.sp
                )
                Spacer(Modifier.weight(1f))
                Text("今天", color = c.muted, fontSize = 8.5.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        // ---------- 三卡 ----------
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat(
                Modifier.weight(1f),
                bmi?.let { Fmt.v(it) } ?: "—",
                "",
                "BMI" + (bmi?.let { " · " + Analytics.bmiLabel(it) } ?: ""),
                c
            )
            MiniStat(
                Modifier.weight(1f),
                weekly?.let { Fmt.signed(it) } ?: "—",
                if (weekly != null) "kg" else "",
                "近 7 天均值",
                c
            )
            val pct = weekly?.let { if (current != null && current > 0) it / current * 100 else null }
            MiniStat(
                Modifier.weight(1f),
                pct?.let { String.format(Locale.US, "%.1f", abs(it)) } ?: "—",
                if (pct != null) "%" else "",
                "周变化率",
                c
            )
        }

        // ---------- 目标 ----------
        Spacer(Modifier.height(10.dp))
        val hasGoal = bg != null && bg.targetWeight > 0.0 && bg.startWeight > 0.0
        SurfaceCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("体重目标", color = c.text2, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(
                    if (hasGoal) "修改 ›" else "去设置 ›",
                    color = c.accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onEditGoal() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            if (!hasGoal) {
                Text(
                    "还没设体重目标。设了起点和目标，这里会按当前速率推算达成日期。",
                    color = c.muted,
                    fontSize = 10.sp,
                    lineHeight = 17.sp
                )
            } else {
                val cur = current ?: bg!!.startWeight
                val total = (bg!!.startWeight - bg!!.targetWeight).coerceAtLeast(0.1)
                val done = bg.startWeight - cur
                val ratio = (done / total).coerceIn(0.0, 1.0)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("目标 ${Fmt.v(bg.targetWeight)} kg", color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        etaText(cur, bg.targetWeight, weekly),
                        color = c.muted,
                        fontSize = 9.5.sp
                    )
                }
                Spacer(Modifier.height(9.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surface3)) {
                    Box(
                        Modifier
                            .fillMaxWidth(ratio.toFloat())
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(c.accent)
                    )
                }
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("起点 ${Fmt.v(bg.startWeight)} kg", color = c.muted, fontSize = 9.sp)
                    Spacer(Modifier.weight(1f))
                    val left = cur - bg.targetWeight
                    Text(
                        if (left > 0) "还差 ${Fmt.v(left)} kg" else "已低于目标 ${Fmt.v(abs(left))} kg",
                        color = c.muted,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // ---------- 洞察 ----------
        Spacer(Modifier.height(10.dp))
        val insight = remember(series, weekly, plateau, current, bg) {
            buildBodyInsight(days, current, first, weekly, plateau, bg?.targetWeight ?: 0.0)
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

        Spacer(Modifier.height(14.dp))
        PrimaryButton("记录今天的体重", onClick = onRecordWeight)
        Spacer(Modifier.height(10.dp))
        Text(
            "晨起、排尿后、空腹、同一台秤 —— 四个条件一致，两个数字之间的差才有意义。" +
                "晚上也能记，但会标成「参考」，不进 7 日均线。",
            color = c.muted,
            fontSize = 9.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun MiniStat(modifier: Modifier, value: String, unit: String, label: String, c: com.dongzhang.app.ui.theme.DongColors) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
            if (unit.isNotEmpty()) {
                Text(unit, color = c.muted, fontSize = 8.5.sp, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(label, color = c.muted, fontSize = 8.5.sp, maxLines = 1)
    }
}

private fun etaText(cur: Double, target: Double, weekly: Double?): String {
    val left = cur - target
    if (left <= 0) return "目标已达成"
    if (weekly == null || weekly > -0.02) return "暂无可推算的下降速率"
    val weeks = left / (-weekly)
    if (weeks > 104) return "按当前速率超过两年"
    val d = T.toDate(T.now()).plusDays(ceil(weeks * 7).toLong())
    val ds = if (d.year == T.toDate(T.now()).year) "${d.monthValue}-${d.dayOfMonth}"
    else "${d.year}-${d.monthValue}-${d.dayOfMonth}"
    return "按当前节奏 $ds 达成 · 约 ${ceil(weeks).toInt()} 周"
}

private fun buildBodyInsight(
    days: Int,
    current: Double?,
    first: Double?,
    weekly: Double?,
    plateau: Boolean,
    target: Double
): String {
    if (current == null) return "还没有体重记录。"
    val sb = StringBuilder()
    if (plateau) {
        sb.append("近 3 周均值变化不到 0.12 kg，属于平台期。可能是摄入跟着下降了，也可能是训练量不够 —— 这本账只记了运动那半，另一半我看不到。")
    } else if (weekly == null) {
        sb.append("记录还不够两周，暂时算不出稳定的速率。再记几天就能看到方向。")
    } else if (weekly < -0.05) {
        val pct = weekly / current * 100
        sb.append("近 7 天均值 ${Fmt.v(current + weekly)} kg，较前 7 天 ${Fmt.signed(weekly)} kg，折算每周 ${String.format(Locale.US, "%.1f", abs(pct))}%。")
        when {
            abs(pct) > 1.2 -> sb.append("掉得比 1% 快，这个速度通常保不住，也容易掉肌肉。")
            abs(pct) < 0.3 -> sb.append("节奏偏稳，属于可以长期维持的区间。")
            else -> sb.append("落在安全区间（每周 0.3–1.2%），继续保持。")
        }
    } else if (weekly > 0.05) {
        val pct = weekly / current * 100
        sb.append("近 7 天均值较前 7 天 ${Fmt.signed(weekly)} kg。")
        if (abs(pct) < 1) sb.append("幅度在噪声范围内，先不用管。") else sb.append("已经超出正常波动，可以回看这一周的训练和作息。")
    } else {
        sb.append("体重近两周基本没动。")
    }
    if (first != null) {
        val total = current - first
        if (abs(total) >= 0.7) {
            sb.append(" 与${if (days == 365) "一年前" else "$days 天前"}相比，合计 ${Fmt.signed(total)} kg。")
        }
    }
    if (target > 0 && current > target) {
        sb.append(" 距目标还差 ${Fmt.v(current - target)} kg。")
    }
    return sb.toString()
}

