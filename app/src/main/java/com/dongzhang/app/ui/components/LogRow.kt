package com.dongzhang.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.ui.theme.paletteColor

/**
 * 一条记录。首页和「全部记录」页共用同一个模板 ——
 * 两处各写一份，早晚会长得不一样。
 */
@Composable
fun LogRow(
    log: LogEntry,
    activity: ActivityDef?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(paletteColor(log.activityId).copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(activity?.icon ?: "•", fontSize = 15.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                activity?.name ?: "已删除的运动",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                buildString {
                    append(T.relativeDay(log.at)).append(" ").append(T.hhmm(log.at))
                    if (log.note.isNotBlank()) append(" · ").append(log.note)
                },
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "${Fmt.v(log.value)} ${log.unit}",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
