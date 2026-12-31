package com.dongzhang.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.CardDivider
import com.dongzhang.app.ui.components.GlassBackButton
import com.dongzhang.app.ui.components.GlassTopBar
import com.dongzhang.app.ui.components.LogRow
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.topBarInset

/**
 * 喝水记录：只列喝水的那部分，按天分组，每天带一个当天合计。
 *
 * 喝水是独立的一块，不该和运动混在「全部记录」里翻（一天能记六七次，
 * 运动的记录全被冲到下面去了）。入口在首页饮水卡片上，返回退一格回首页。
 */
@Composable
fun WaterLogScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onEdit: (LogEntry) -> Unit
) {
    val listState = rememberLazyListState()

    val rows = remember(state.logs, state.waterId) {
        state.logs
            .filter { !it.deleted && it.activityId == state.waterId }
            .sortedByDescending { it.at }
    }
    val total = remember(rows) { rows.sumOf { it.value } }
    val byDay = remember(rows) { rows.groupBy { T.startOfDay(it.at) } }
    val days = remember(byDay) { byDay.keys.sortedDescending() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = pageBottomInset())
        ) {
            item { Spacer(Modifier.height(topBarInset())) }

            if (days.isEmpty()) {
                item {
                    AppCard {
                        Text(
                            "还没有喝水记录。回首页点饮水卡片上的「＋」就能记。",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            days.forEach { day ->
                val list = byDay[day].orEmpty()
                val sum = list.sumOf { it.value }
                val unit = list.firstOrNull()?.unit ?: "ml"
                item(key = "h$day") {
                    Row(
                        Modifier
                            .padding(top = 20.dp, bottom = 8.dp, start = 2.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            T.relativeDay(day).let {
                                if (it == "今天" || it == "昨天") "$it · ${T.md(day)}" else T.md(day)
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${list.size} 次 · ${Fmt.v(sum)} $unit",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
                item(key = "c$day") {
                    AppCard(contentPadding = PaddingValues(0.dp)) {
                        list.forEachIndexed { i, log ->
                            LogRow(log, state.activity(log.activityId)) { onEdit(log) }
                            if (i != list.lastIndex) CardDivider(startIndent = 62.dp)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }

        GlassTopBar(
            title = "喝水记录",
            subtitle = if (rows.isEmpty()) null else "共 ${rows.size} 条 · 合计 ${Fmt.v(total)} ml",
            scrollBack = { listState.canScrollBackward },
            leading = { GlassBackButton(onBack) }
        )
    }
}
