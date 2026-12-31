package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.GlassBackButton
import com.dongzhang.app.ui.components.GlassTopBar
import com.dongzhang.app.ui.components.SectionHeader
import com.dongzhang.app.ui.components.StatusPill
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.topBarInset
import com.dongzhang.app.ui.theme.LocalExtendedColors

/**
 * 数据源：同一个库里并存的两套账，这里决定「现在看哪一套」。
 *
 * 为什么不做成「演示用完就删」：试用完要么删掉自己刚试录的东西，
 * 要么带着假账继续记。两套都留着、只切视角，谁都不用牺牲。
 */
@Composable
fun DataSourceScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onResetDemo: () -> Unit,
    onClearMine: () -> Unit
) {
    val ext = LocalExtendedColors.current
    var confirmReset by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = pageBottomInset())
        ) {
            item { Spacer(Modifier.height(topBarInset())) }

            // ---------- 我的数据 ----------
            item { SectionHeader(title = "当前账本") }
            item {
                AppCard(
                    onClick = { if (state.isDemo) onToggleDemo(false) },
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceIcon(
                            icon = true,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "我的数据",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!state.isDemo) {
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(
                                        text = "使用中",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                state.mineStats.brief,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "你自己记的账。只有这一套会进备份、上桌面组件、发提醒。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 清空只在真有记录时出现：空账本上摆一个「清空」纯属吓人
                    if (state.mineStats.logs > 0) {
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(ext.cardBorder.copy(alpha = 0.7f))
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = ext.danger,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "清空我的记录",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "删掉全部运动和喝水记录，从今天重新记；体重和运动项目保留",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!confirmClear) {
                                PillButton("清空", ext.danger) { confirmClear = true }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PillButton("取消", MaterialTheme.colorScheme.onSurfaceVariant) {
                                        confirmClear = false
                                    }
                                    PillButton("确认清空", ext.danger) {
                                        confirmClear = false
                                        onClearMine()
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---------- 演示数据 ----------
            item { SectionHeader(title = "演示数据", subtitle = "示例账本，随便改，不影响你的记录") }
            item {
                AppCard(contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceIcon(icon = false, color = ext.demo)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "使用演示数据",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (state.isDemo) {
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(text = "使用中", color = ext.demo)
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (state.demoStats.present) state.demoStats.brief
                                else "打开后会铺一份六周的示例记录",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.isDemo,
                            onCheckedChange = onToggleDemo,
                            colors = SwitchDefaults.colors(checkedTrackColor = ext.demo)
                        )
                    }

                    if (state.isDemo) {
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(ext.cardBorder.copy(alpha = 0.7f))
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = ext.demo,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "重置演示数据",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "在演示里试乱了就重来一份，自己的记录不受影响",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!confirmReset) {
                                PillButton("重置", ext.demo) { confirmReset = true }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PillButton("取消", MaterialTheme.colorScheme.onSurfaceVariant) {
                                        confirmReset = false
                                    }
                                    PillButton("确认重置", ext.danger) {
                                        confirmReset = false
                                        onResetDemo()
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---------- 说明 ----------
            item {
                Spacer(Modifier.height(6.dp))
                AppCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        "两套数据分开存",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "切换不改任何数据：切走再切回来，两边都还是原样。",
                        "演示记录带固定标记，不会混进你的统计、备份和桌面组件。",
                        "提醒只认真实数据 —— 演示模式下发通知会让人分不清哪个是真的。",
                        "想彻底清掉演示：关掉开关即可，它不会自动回来。"
                    ).forEach { line ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(
                                "·",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        GlassTopBar(
            title = "数据源",
            subtitle = if (state.isDemo) "演示数据 · 示例账本" else "我的数据 · 只有这一套进备份",
            leading = { GlassBackButton(onBack) }
        )
    }
}

@Composable
private fun SourceIcon(icon: Boolean, color: Color) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (icon) Icons.Rounded.Person else Icons.Rounded.Science,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun PillButton(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}
