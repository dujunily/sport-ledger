package com.dongzhang.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.dongzhang.app.core.T
import com.dongzhang.app.sync.SyncPhase
import com.dongzhang.app.sync.SyncStatus
import com.dongzhang.app.ui.theme.LocalExtendedColors

/**
 * 同步状态的那句人话。
 *
 * 和课时簿保持同一套口径：状态一眼能读懂，点一下就进同步页。
 * 「已同步 · 3 分钟前」比「上次同步 10-31 17:02」更有用——用户想知道的是
 * 「我的数据是不是安全的」，不是时间戳。
 */
fun syncLabel(status: SyncStatus, configured: Boolean): String {
    if (!configured && status.phase == SyncPhase.NOT_CONFIGURED) return "未配置同步"
    return when (status.phase) {
        SyncPhase.SYNCED -> "已同步 · ${syncRelative(status.lastSuccessAt)}"
        SyncPhase.SYNCING -> "同步中…"
        SyncPhase.OFFLINE -> if (status.pendingCount > 0) "离线 · 待上传 ${status.pendingCount} 条" else "离线"
        SyncPhase.CONFLICT -> if (status.conflictCount > 0) "同步冲突 ${status.conflictCount} 条" else "同步未完成"
        SyncPhase.AUTH_FAILED -> "认证失败"
        SyncPhase.SERVER_ERROR -> "同步异常"
        SyncPhase.SPACE_FULL -> "空间不足"
        SyncPhase.UPGRADE_REQUIRED -> "需升级 App"
        SyncPhase.NOT_CONFIGURED -> "未配置同步"
    }
}

/** 上次成功同步离现在多久。给不出就显示日期，总比空白强。 */
private fun syncRelative(at: Long): String {
    if (at <= 0L) return "尚未同步"
    val diff = T.now() - at
    if (diff < 0) return "刚刚"
    val min = diff / 60_000L
    return when {
        min < 1 -> "刚刚"
        min < 60 -> "${min} 分钟前"
        min < 60 * 24 -> "${min / 60} 小时前"
        min < 60 * 24 * 7 -> "${min / (60 * 24)} 天前"
        else -> T.md(at)
    }
}

@Composable
fun syncColor(status: SyncStatus, configured: Boolean): Color {
    val ext = LocalExtendedColors.current
    if (!configured) return MaterialTheme.colorScheme.onSurfaceVariant
    return when (status.phase) {
        SyncPhase.SYNCED -> ext.success
        SyncPhase.SYNCING -> ext.info
        SyncPhase.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
        SyncPhase.CONFLICT -> ext.warning
        SyncPhase.AUTH_FAILED, SyncPhase.SERVER_ERROR, SyncPhase.SPACE_FULL, SyncPhase.UPGRADE_REQUIRED -> ext.danger
        SyncPhase.NOT_CONFIGURED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * 顶栏右上角那颗同步状态胶囊。
 *
 * 同步中显示转圈，其它状态显示一个状态色的圆点；整颗可点，进同步页。
 * 未配置也要能看见（灰点 + 「未配置同步」）——否则用户根本不知道有这功能。
 */
@Composable
fun SyncStatusChip(
    status: SyncStatus,
    configured: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = syncColor(status, configured)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (status.phase == SyncPhase.SYNCING) {
            CircularProgressIndicator(
                modifier = Modifier.size(10.dp),
                strokeWidth = 1.5.dp,
                color = color,
            )
        } else {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = syncLabel(status, configured),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
        )
    }
}
