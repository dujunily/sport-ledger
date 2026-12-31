package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dongzhang.app.core.DavDirs
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.EntryRow
import com.dongzhang.app.ui.components.GlassBackButton
import com.dongzhang.app.ui.components.GlassTopBar
import com.dongzhang.app.ui.components.SectionHeader
import com.dongzhang.app.ui.components.StatusPill
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.topBarInset
import com.dongzhang.app.ui.theme.LocalExtendedColors
import com.dongzhang.app.widget.WidgetPin

/**
 * 设置页：数据源、提醒、外观、组件、同步与备份。
 * 「我的」那页只留跟人有关的内容，机器的事归这里管。
 */
@Composable
fun SettingsScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenDataSource: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val ctx = LocalContext.current
    val widgetTitles = remember(ctx) { WidgetPin.titles(ctx) }
    val rem = state.settings.reminder

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = pageBottomInset())
        ) {
            item { Spacer(Modifier.height(topBarInset())) }

            item { SectionHeader(title = "提醒与外观") }
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    EntryRow(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "提醒中心",
                        subtitle = "久坐${if (rem.sedOn) "开" else "关"} · " +
                            "喝水${if (rem.waterOn) "开" else "关"} · " +
                            "补记${if (rem.ckinOn) "开" else "关"}",
                        onClick = onOpenReminders,
                        showDivider = true
                    )
                    EntryRow(
                        icon = Icons.Rounded.Palette,
                        title = "主题外观",
                        subtitle = "${state.settings.appearance.accent.label} · " +
                            state.settings.appearance.mode.label,
                        onClick = onOpenAppearance,
                        showDivider = true
                    )
                    EntryRow(
                        icon = Icons.Rounded.Widgets,
                        title = "桌面小组件",
                        subtitle = widgetTitles.ifBlank { "记一笔 · 最近记录 · 喝水" },
                        onClick = onOpenWidgets
                    )
                }
            }

            item { SectionHeader(title = "数据") }
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    EntryRow(
                        icon = Icons.Rounded.Dataset,
                        title = "数据源",
                        subtitle = if (state.isDemo) "演示数据 · ${state.demoStats.brief}"
                        else "我的数据 · ${state.mineStats.brief}",
                        iconTint = if (state.isDemo) ext.demo else MaterialTheme.colorScheme.primary,
                        trailing = {
                            StatusPill(
                                text = if (state.isDemo) "演示" else "我的",
                                color = if (state.isDemo) ext.demo else MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = onOpenDataSource,
                        showDivider = true
                    )
                    EntryRow(
                        icon = Icons.Rounded.CloudSync,
                        title = "同步与备份",
                        subtitle = when {
                            state.settings.syncOn && state.settings.lastSyncAt > 0 ->
                                "坚果云 ${DavDirs.displayFor(state.settings.syncPhone)} · 上次同步 " +
                                    "${T.md(state.settings.lastSyncAt)} ${T.hhmm(state.settings.lastSyncAt)}"
                            state.settings.syncOn -> "坚果云 ${DavDirs.displayFor(state.settings.syncPhone)} · 已连接，尚未同步"
                            else -> "本地存储 · 可开启坚果云备份"
                        },
                        onClick = onOpenSync
                    )
                }
            }

            item { SectionHeader(title = "本地数据") }
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    InfoRow("我的记录", "${state.mineStats.logs} 条")
                    // 演示那一行只在真的开着演示时才占位置，否则这就是个普通 App
                    if (state.isDemo || state.demoStats.logs > 0) {
                        InfoRow("演示记录", "${state.demoStats.logs} 条")
                    }
                    InfoRow(
                        "体重记录",
                        "${
                            state.metrics.count {
                                it.kind == "weight" && !it.deleted &&
                                    !com.dongzhang.app.data.DemoIds.isDemo(it.id)
                            }
                        } 条"
                    )
                    InfoRow("身高", if (state.height > 0) "${Fmt.v(state.height)} cm" else "未填", last = true)
                }
            }

            item { SectionHeader(title = "关于") }
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    EntryRow(
                        icon = Icons.Rounded.Info,
                        title = "关于动账",
                        subtitle = "版本 ${versionName()} · 检查更新与隐私说明",
                        onClick = onOpenAbout
                    )
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    "本地优先 · 数据只存在这台手机，开了同步也只推到你自己的坚果云。" +
                        if (state.isDemo) "\n演示数据不进备份、不进组件、也不发提醒。" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(20.dp))
            }
        }

        GlassTopBar(
            title = "设置",
            subtitle = "数据源 · 提醒 · 外观 · 组件",
            leading = { GlassBackButton(onBack) }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String, last: Boolean = false) {
    val ext = LocalExtendedColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!last) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ext.cardBorder.copy(alpha = 0.7f))
            )
        }
    }
}

/** 从 PackageManager 读版本号，不依赖 BuildConfig 开关 */
@Composable
private fun versionName(): String {
    val ctx = LocalContext.current
    return remember(ctx) {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "—"
        } catch (_: Exception) {
            "—"
        }
    }
}
