package com.dongzhang.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.ui.theme.DongTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * 日轮：一圈只讲一件事——**今天动到参照的几成**。
 *
 * 三条老实话，写在代码里免得以后被改回去：
 * 1. 环上的弧长 = 真实比例，不是装饰。原来那圈 34/30/22 的三段色纯属好看，
 *    属于「假数据可视化」——用户会把它当指标读，读到的是假的。
 * 2. 分母必须由调用方给定，并且**在界面上写出来**（见 RecordScreen 的「参照」小字）。
 *    没设目标的人占多数，不能让环永远停在 0，也不能偷偷换一个用户不知道的分母。
 * 3. 弧的端点用「外圈 35% 透明 + 内芯亮色」两个圆收口（Takram 的手感），
 *    比单纯圆头更明确地告诉眼睛「到这里为止」。
 */
@Composable
fun DayRing(
    progress: Float,
    value: String,
    unit: String = "",
    /** 分母（参照值）。给了就写成「1/2」——弧长对不对，用户自己能算 */
    denominator: String? = null,
    color: Color = DongTheme.colors.sage,
    size: Dp = 92.dp,
    stroke: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val c = DongTheme.colors
    // 和列表里的小环共用一个动画：初值直接到位，只有数值真的变了才补一段过渡。
    // 用 animateFloatAsState 的话，LazyColumn 滚回来会从 0 重新长一遍。
    val p = animateProgressOnce(progress)
    // 中心数字跟着环一起缩放，换尺寸不用再手调字号
    val valueSp = (size.value * 0.33f).sp
    val unitSp = (size.value * 0.098f).coerceIn(8.5f, 11f).sp

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            // 留 2dp 给端点圆头，否则满环时白点会顶到画布边上被裁掉半个
            val r = (this.size.minDimension - sw) / 2f - 2.dp.toPx()
            val mid = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(c.line, r, mid, style = Stroke(sw))
            if (p > 0.002f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * p,
                    useCenter = false,
                    topLeft = Offset(mid.x - r, mid.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
                val a = Math.toRadians((-90f + 360f * p).toDouble())
                val e = Offset(mid.x + r * cos(a).toFloat(), mid.y + r * sin(a).toFloat())
                drawCircle(color.copy(alpha = 0.35f), sw * 0.62f, e)
                drawCircle(if (c.isDark) Color(0xFFEAF4EC) else Color.White, sw * 0.32f, e)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = TextStyle(
                        fontSize = valueSp,
                        fontWeight = FontWeight.SemiBold,
                        // 等宽数字：数值增减时中心不左右抖
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.text,
                )
                if (denominator != null) {
                    Text(
                        text = "/$denominator",
                        style = TextStyle(
                            fontSize = (size.value * 0.155f).sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.muted,
                        modifier = Modifier.padding(bottom = (size.value * 0.055f).dp, start = 1.dp),
                    )
                }
            }
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    style = TextStyle(
                        fontSize = unitSp,
                        letterSpacing = 0.6.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.muted,
                )
            }
        }
    }
}
