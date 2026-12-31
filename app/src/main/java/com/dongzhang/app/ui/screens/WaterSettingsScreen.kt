package com.dongzhang.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ReminderSettings
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.NumberStepRow
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.SectionHeader
import com.dongzhang.app.ui.components.Segmented
import com.dongzhang.app.ui.components.SettingRow
import com.dongzhang.app.ui.components.Toggle
import com.dongzhang.app.ui.components.WaterReminderSheet
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.ui.theme.LocalExtendedColors

/**
 * 喝水：自己的一整页。目标、单次记录量、提醒都在这儿改，不用去提醒中心翻。
 *
 * 首页饮水卡片上的「去设定」以前是直接跳提醒中心的 —— 提醒中心是管三类提醒的
 * 地方，从「喝水」点进去却落在久坐那张卡上面，第一眼对不上。喝水现在有独立的一页。
 */
@Composable
fun WaterSettingsScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onOpenLogs: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val rem = state.settings.reminder
    val todayStart = T.todayStart()

    // 抽屉只活在这一页里：页面退栈就跟着没了，下次进来不会自己弹开
    var showSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = showSheet) { showSheet = false }

    val drunk = remember(state.logs, state.waterId, todayStart) {
        state.logs.filter { !it.deleted && it.activityId == state.waterId && it.at >= todayStart }
            .sumOf { it.value }.toInt()
    }
    val ratio = if (rem.waterGoal > 0) (drunk.toFloat() / rem.waterGoal).coerceIn(0f, 1f) else 0f

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = statusTopInset(), bottom = pageBottomInset(20.dp))
        ) {
            PageHeader("喝水", "目标、单次量和提醒", onBack)

            // ---------- 今天 ----------
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(ext.info.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = ext.info,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "$drunk",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (rem.waterGoal > 0) " / ${rem.waterGoal} ml" else " ml",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(ext.chartGrid)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(ratio)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ext.info)
                            )
                        }
                    }
                }
            }

            // ---------- 目标 ----------
            // section 的间距跟设置页、我的页用同一套：上一张卡到标题 24、标题到卡 10。
            // 以前这里是 SectionTitle 外面再垫一个 20dp，上下加起来 36 / 18，
            // 比别的页面宽出一截，一屏只放得下两块。
            SectionHeader(title = "目标")
            AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                SettingRow(
                    "每日目标",
                    "常见参考是体重 × 30 ml",
                    trailing = {
                        NumberStepRow(
                            value = rem.waterGoal,
                            onValue = { v -> onUpdate { it.copy(waterGoal = v) } },
                            step = 100,
                            range = 0..5000
                        )
                    }
                )
                SettingRow(
                    "单次记录量",
                    "首页饮水卡片上「＋」一次加多少",
                    trailing = {
                        Segmented(listOf("100", "150", "200", "250"), when (rem.waterCup) {
                            100 -> 0; 150 -> 1; 200 -> 2; else -> 3
                        }) { idx -> onUpdate { it.copy(waterCup = listOf(100, 150, 200, 250)[idx]) } }
                    }
                )
            }

            // ---------- 提醒 ----------
            SectionHeader(title = "提醒")
            AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "喝水提醒",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (rem.waterGoal <= 0) "先设每日目标才会提醒"
                            else if (rem.waterOn) "按剩余量排期，达标即停"
                            else "已关闭",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Toggle(rem.waterOn) { v -> onUpdate { it.copy(waterOn = v) } }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .clickable { showSheet = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "提醒怎么发 ›",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${hm(rem.waterFrom)}–${hm(rem.waterTo)} · 单日上限 ${rem.waterCap} 次",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.5.sp
                    )
                }
            }

            // ---------- 记录 ----------
            SectionHeader(title = "记录")
            AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLogs() }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "喝水记录",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "按天分组，每天带合计",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Text(
                        "查看 ›",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        WaterReminderSheet(
            visible = showSheet,
            rem = rem,
            onUpdate = onUpdate,
            onDismiss = { showSheet = false }
        )
    }
}

private fun hm(minutes: Int): String = String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60)
