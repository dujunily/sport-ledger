package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.DavDirs
import com.dongzhang.app.core.T
import com.dongzhang.app.data.SyncLogEntity
import com.dongzhang.app.sync.SyncPhase
import com.dongzhang.app.sync.SyncStatus
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.SectionTitle
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.ui.theme.LocalExtendedColors

/**
 * 同步详情与日志。照课时簿的分工：主同步页只留「账号 + 立即同步 + 开关」，
 * 状态细节和历史日志都收在这里——平时不用看，排查「刚才那笔传上去没有」时才进来。
 * 日志只落本机 Room（最近 200 条，展示最近 20 条），不上传。
 */
@Composable
fun SyncDetailScreen(
    state: AppUiState,
    syncStatus: SyncStatus,
    logs: List<SyncLogEntity>,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val ext = LocalExtendedColors.current
    val s = state.settings

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = statusTopInset(), bottom = pageBottomInset(24.dp))
    ) {
        PageHeader(
            title = "同步详情",
            sub = "坚果云 WebDAV · 日志仅保存在本机",
            onBack = onBack,
        )

        AppCard {
            Text(
                text = syncLabel(syncStatus),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (syncStatus.message.isNotBlank()) {
                Text(
                    syncStatus.message,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            KeyValueRow(
                "待上传",
                if (syncStatus.pendingCount > 0) "${syncStatus.pendingCount} 条" else "无",
            )
            KeyValueRow(
                "上次成功",
                if (syncStatus.lastSuccessAt > 0) T.relative(syncStatus.lastSuccessAt) else "从未",
            )
            KeyValueRow(
                "同步游标",
                if (s.lastSyncAt > 0) "${T.md(s.lastSyncAt)} ${T.hhmm(s.lastSyncAt)}" else "未建立",
            )
            KeyValueRow("手机名称", s.syncPhone.ifBlank { "未填" })
            KeyValueRow("云端目录", DavDirs.displayFor(s.syncPhone))

            if (syncStatus.phase == SyncPhase.AUTH_FAILED) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "坚果云必须用「应用密码」：网页端 → 账户信息 → 安全选项 → 添加应用密码。登录密码会一直 401。",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSyncNow,
                enabled = syncStatus.phase != SyncPhase.SYNCING,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (syncStatus.phase == SyncPhase.SYNCING) "同步中…" else "立即同步")
            }
        }

        SectionTitle(text = "最近 20 条同步日志")
        if (logs.isEmpty()) {
            Text(
                text = "还没有同步记录",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            AppCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    logs.forEach { log ->
                        val color = when (log.level) {
                            "ERROR" -> ext.danger
                            "WARN" -> ext.warning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "${T.md(log.at)} ${T.hhmm(log.at)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(86.dp),
                            )
                            Text(
                                text = log.message,
                                fontSize = 12.sp,
                                color = color,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
