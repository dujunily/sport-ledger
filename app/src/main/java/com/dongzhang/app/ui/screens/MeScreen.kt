package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Analytics
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.describe
import com.dongzhang.app.sync.SyncStatus
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.DemoBanner
import com.dongzhang.app.ui.components.EntryRow
import com.dongzhang.app.ui.components.ExpandToggle
import com.dongzhang.app.ui.components.GlassTopBar
import com.dongzhang.app.ui.components.GoalRing
import com.dongzhang.app.ui.components.SectionHeader
import com.dongzhang.app.ui.components.StatusPill
import com.dongzhang.app.ui.components.SyncStatusChip
import com.dongzhang.app.ui.components.bottomBarInset
import com.dongzhang.app.ui.components.topBarInset
import com.dongzhang.app.ui.theme.LocalAccentTheme
import com.dongzhang.app.ui.theme.LocalExtendedColors

/**
 * 我的：身体、目标、运动库，以及右上角的同步状态和设置入口。
 *
 * 「数据源 / 提醒中心 / 桌面小组件 / 主题外观」这些偏设置的入口**不在这里**——
 * 以前「我的」里有一整个「数据」模块跟设置页重复，两处都得维护、还互相打架。
 * 现在统一收到设置页，「我的」只留跟「我这个人」直接相关的东西。
 *
 * 和记录页一样，内容从顶部玻璃条下面滑过；统计数字用同一套 StatTile，
 * 免得每页的数字长得都不一样。
 */
@Composable
fun MeScreen(
    state: AppUiState,
    onOpenBody: () -> Unit,
    onAddWeight: () -> Unit,
    onEditBodyGoal: () -> Unit,
    onEditGoal: (ActivityDef) -> Unit,
    onAddGoal: () -> Unit,
    onEditActivity: (ActivityDef) -> Unit,
    onAddActivity: () -> Unit,
    onOpenAllActivities: () -> Unit,
    onOpenSync: () -> Unit,
    /** 右上角那颗同步状态胶囊读的实时状态，和同步页共用一份总线 */
    syncStatus: SyncStatus = SyncStatus(),
    syncConfigured: Boolean = false,
    onOpenSettings: () -> Unit,
    onOpenDataSource: () -> Unit,
    onEditHeight: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val accentTheme = LocalAccentTheme.current
    val weight = state.weight
    val bmi = state.bmi
    val bg = state.bodyGoal
    val logs = state.logs

    // 目标摊平成「运动 × 周期」：同一项运动的「每日」和「每周」是两个目标，
    // 进度各算各的，列表里也就各占一行
    val goalRows = remember(state.goals, state.activities) {
        state.activities.flatMap { a -> (state.goals[a.id] ?: emptyList()).map { g -> a to g } }
    }
    val listState = rememberLazyListState()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = bottomBarInset()
            )
        ) {
            item { Spacer(Modifier.height(topBarInset())) }

            if (state.isDemo) {
                item {
                    DemoBanner(
                        text = "演示数据 · 现在看到的是示例账本，你的记录还在，切回去就能看",
                        onExit = onOpenDataSource
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            // ---------- 身体档案 ----------
            item {
                SectionHeader(
                    title = "身体档案",
                    action = {
                        Text(
                            "看趋势 ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenBody)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                )
            }
            item {
                AppCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BodyCell(
                            label = "身高",
                            value = if (state.height > 0) Fmt.v(state.height) else "—",
                            unit = "cm",
                            modifier = Modifier.weight(1f),
                            onClick = onEditHeight
                        )
                        BodyCell(
                            label = "体重",
                            value = weight?.let { Fmt.v(it) } ?: "—",
                            unit = "kg",
                            modifier = Modifier.weight(1f),
                            onClick = onAddWeight
                        )
                        BodyCell(
                            label = "BMI",
                            value = bmi?.let { Fmt.v(it) } ?: "—",
                            unit = bmi?.let { Analytics.bmiLabel(it) } ?: "",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (bg != null && bg.startWeight > 0 && bg.targetWeight > 0 && weight != null) {
                        Spacer(Modifier.height(14.dp))
                        val total = (bg.startWeight - bg.targetWeight).coerceAtLeast(0.1)
                        val done = bg.startWeight - weight
                        val ratio = (done / total).coerceIn(0.0, 1.0)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "目标 ${Fmt.v(bg.targetWeight)} kg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (done >= 0) "已减 ${Fmt.v(done)} kg" else "距起点 +${Fmt.v(-done)} kg",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (done >= 0) MaterialTheme.colorScheme.primary else ext.warning
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(ext.chartGrid)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(ratio.toFloat())
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryPill("记体重", Modifier.weight(1f), onClick = onAddWeight)
                        GhostPill("体重目标", Modifier.weight(1f), onClick = onEditBodyGoal)
                    }
                }
            }

            // ---------- 目标 ----------
            item {
                SectionHeader(
                    title = "目标",
                    subtitle = if (goalRows.isEmpty()) null else "${goalRows.size} 个目标在进行",
                    action = {
                        Text(
                            "＋ 新目标",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onAddGoal() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                )
            }
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    if (goalRows.isEmpty()) {
                        Text(
                            "还没有目标。给一项运动定个量，记录页才有进度环。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        // 一项运动可以同时有每日 / 每周 / 每月三个目标，各自一行、各自算进度
                        goalRows.forEachIndexed { i, (a, g) ->
                            val p = Analytics.progress(logs, a, g)
                            val done = p.target > 0 && p.current >= p.target
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onEditGoal(a) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GoalRing(
                                    ratio = p.ratio.toFloat(),
                                    color = Color(a.color),
                                    done = done,
                                    icon = a.icon,
                                    iconIsLetter = a.iconIsLetter,
                                    size = 32.dp,
                                    stroke = 3.4.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        a.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                    Text(
                                        g.describe(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${Fmt.v(p.current)} / ${Fmt.v(p.target)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (done) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (i != goalRows.lastIndex) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 44.dp)
                                        .height(1.dp)
                                        .background(ext.cardBorder.copy(alpha = 0.7f))
                                )
                            }
                        }
                    }
                }
            }

            // ---------- 我的运动 ----------
            item {
                SectionHeader(
                    title = "我的运动",
                    subtitle = "共 ${state.activities.size} 项",
                    action = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "＋ 新建",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onAddActivity() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                            Text(
                                "排序 ›",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenAllActivities() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                )
            }
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    state.activities.take(6).forEachIndexed { i, a ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEditActivity(a) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.mutedSurface),
                                contentAlignment = Alignment.Center
                            ) { Text(a.icon, fontSize = 14.sp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    a.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "单位：" + a.unitList.joinToString(" / "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                ActivityKind.label(a.kind),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ActivityKind.isHabit(a.kind)) ext.info
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (i != state.activities.take(6).lastIndex) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 44.dp)
                                    .height(1.dp)
                                    .background(ext.cardBorder.copy(alpha = 0.7f))
                            )
                        }
                    }
                    if (state.activities.size > 6) {
                        // 跳页型展开条：和首页「最近记录」、趋势页用的是同一个组件
                        ExpandToggle(
                            expanded = false,
                            navLabel = "查看全部 ${state.activities.size} 项",
                            dividerIndent = 44.dp,
                            onClick = onOpenAllActivities
                        )
                    }
                }
            }


            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    if (state.isDemo) {
                        "本地优先 · 没有账号 · 数据只在你手机上\n演示数据和自己的记录分开存，随时能切"
                    } else {
                        "本地优先 · 没有账号 · 数据只在你手机上\n开了同步也只是推到你自己的坚果云"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(20.dp))
            }
        }

        GlassTopBar(
            title = "我的",
            subtitle = if (state.isDemo) "演示数据 · 不是你的记录" else "身体、目标、运动库",
            scrollBack = { listState.canScrollBackward },
            actions = {
                // 同步状态放最右：数据有没有传上去，是这一页最该一眼看到的事
                SyncStatusChip(
                    status = syncStatus,
                    configured = syncConfigured,
                    onClick = onOpenSync,
                    modifier = Modifier.padding(end = 4.dp)
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "设置",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}

@Composable
private fun BodyCell(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 2.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (unit.isNotEmpty()) {
                Text(
                    unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 3.dp, bottom = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun PrimaryPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
private fun GhostPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ext = LocalExtendedColors.current
    Box(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ext.mutedSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
