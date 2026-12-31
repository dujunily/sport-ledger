package com.dongzhang.app.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.BottomSheet
import com.dongzhang.app.ui.components.PrimaryButton
import com.dongzhang.app.ui.components.SheetHeader
import com.dongzhang.app.ui.theme.DongTheme

/**
 * 某一天的记录。桌面组件点「昨天 / 前天」就直接落到这里，不用自己翻日历。
 */
@Composable
fun DaySheet(
    visible: Boolean,
    state: AppUiState,
    dayStart: Long,
    onDismiss: () -> Unit,
    onAddHere: (Long) -> Unit,
    onEdit: (LogEntry) -> Unit
) {
    val c = DongTheme.colors
    val day = state.logs
        .filter { T.startOfDay(it.at) == dayStart && !it.deleted }
        .sortedByDescending { it.at }

    /* 三段的高度各归各的：日期钉在顶上，记录自己在中间滚，「记一笔」钉在底下。
       以前整张抽屉一滚到底，记录一多按钮就被顶出屏幕，得先滑到底才能补记。 */
    BottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        header = {
            SheetHeader(
                title = "${T.md(dayStart)} · ${T.weekdayCn(dayStart)}",
                sub = if (day.isEmpty()) "这天还没有记录" else "共 ${day.size} 笔 · 点一条就能改",
                onClose = onDismiss
            )
        },
        footer = {
            PrimaryButton(
                text = if (day.isEmpty()) "这天记一笔" else "再记一笔",
                onClick = { onAddHere(dayStart) }
            )
        }
    ) {
        if (day.isEmpty()) {
            // 空的时候也要撑一点高度，否则抽屉只剩头尾两截，看着像个断掉的框
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("这天还没有记录", color = c.muted, fontSize = 12.sp)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                day.forEach { log ->
                    val a = state.activity(log.activityId)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(c.surface2)
                            .clickable { onEdit(log) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(a?.icon ?: "·", fontSize = 16.sp)
                        Column(Modifier.weight(1f).padding(start = 9.dp)) {
                            Text(
                                a?.name ?: "已删除的运动",
                                color = c.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                T.hhmm(log.at) + if (log.note.isNotBlank()) " · ${log.note}" else "",
                                color = c.muted,
                                fontSize = 9.5.sp
                            )
                        }
                        Text(
                            "${Fmt.v(log.value)} ${log.unit}",
                            color = c.accent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
