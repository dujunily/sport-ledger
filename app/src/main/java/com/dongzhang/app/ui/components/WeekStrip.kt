package com.dongzhang.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.T
import com.dongzhang.app.ui.theme.DongTheme

/**
 * 一周日期条：一~日七个字，哪天动过就在字下面点一个墨点，今天那个字提亮。
 *
 * 为什么不写数字：这一条要回答的是「这周哪天动过、今天周几」，
 * 日期有页头的「11月23日」在讲了，再来七个数字是重复信息。
 * 点比数字快——眼睛扫一排点就知道这周断了几天。
 *
 * 空的日子也画一个透明占位。少画一个点会让整排高低不齐，
 * 那种「差一格」的错位比缺信息更扎眼。
 */
@Composable
fun WeekStrip(
    activeDays: Set<Long>,
    today: Long,
    modifier: Modifier = Modifier,
    /** 点某一天 → 看那天的记录（复用看板的 DaySheet）。未来的日子不可点 */
    onDayClick: (Long) -> Unit = {},
) {
    val c = DongTheme.colors
    val monday = T.weekStart(today)
    val letters = "一二三四五六日"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        for (i in 0..6) {
            val day = T.plusDays(monday, i.toLong())
            val isToday = day == today
            val active = day in activeDays
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    // 触控区撑到 38dp 高：只有字和点那 24dp 的话，
                    // 拇指基本点不中，一排点就成了"看得见按不着"的东西
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = day <= today) { onDayClick(day) }
                    .padding(vertical = 7.dp),
            ) {
                Text(
                    text = letters[i].toString(),
                    fontSize = 10.5.sp,
                    // 不写 lineHeight 会继承正文的 24sp：字只有 10.5sp，
                    // 上下却各留 6dp 空气，整条被撑成一指宽
                    lineHeight = 13.sp,
                    letterSpacing = 0.4.sp,
                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        isToday -> c.sage
                        day > today -> c.muted.copy(alpha = 0.45f)
                        else -> c.muted
                    },
                )
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                active -> c.sage
                                isToday -> c.sage.copy(alpha = 0.45f)
                                // 没动过的日子也要留得下一点影子：
                                // 用 line 色（几乎是底色）等于这一格什么都没有
                                else -> c.muted.copy(alpha = 0.42f)
                            }
                        )
                )
            }
        }
    }
}
