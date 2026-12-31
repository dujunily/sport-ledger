package com.dongzhang.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.dongzhang.app.ui.theme.DongTheme
import kotlin.math.PI
import kotlin.math.sin

private const val TWO_PI = (PI * 2.0).toFloat()

/** 一个屏幕宽里有几个波峰。少一点更像"水面"，太密像布纹 */
private const val WAVES = 2.6f

/**
 * 水位：**面积高度就是完成度**，不是装饰。
 *
 * 为什么不用直线进度条：喝水的量本来就是个「液体」的隐喻，一条 4dp 的直线
 * 既说不出「还差多少」，也说不出「已经喝到什么位置」。水面能。
 *
 * 两处细节：
 * - 后层相位错开 + 透明度更低，水面才不是一张会动的纸片；
 * - `pct = 0` 就真的不画水。给 0 画一条"薄薄的水"是最容易被记住的假数据。
 */
@Composable
fun WaterWave(
    pct: Float,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
    color: Color = DongTheme.colors.water,
) {
    // 无限动画只在页面可见时跑。切到别的 tab、按 home、息屏都必须停，
    // 否则后台每帧重绘，比省几 MB 包体更值钱。
    val lineColor = DongTheme.colors.line
    // 水位点在浅色主题下必须用纯白才浮得出来，深色下反而白点最容易读
    val dotColor = Color.White.copy(alpha = 0.92f)
    val owner = LocalLifecycleOwner.current
    val lifeState by owner.lifecycle.currentStateAsState()
    val visible = lifeState.isAtLeast(Lifecycle.State.STARTED)
    val phase = if (visible) {
        val transition = rememberInfiniteTransition(label = "water-wave")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
            label = "phase",
        )
        v
    } else {
        0f
    }

    Canvas(modifier.fillMaxWidth().height(height)) {
        val h = size.height
        val w = size.width
        val p = pct.coerceIn(0f, 1f)
        // 空的时候也要让人看出「这里是个水缸」：一层 5% 的水色 + 缸口 1dp 底线。
        // 只留一块纯白/纯黑的留白，会被当成「这里是不是没渲染出来」——
        // 这不是「画假的进度」，缸体本身是容器，不是数据。
        drawRect(color.copy(alpha = 0.05f))
        drawLine(
            color = lineColor,
            start = androidx.compose.ui.geometry.Offset(0f, h - 0.5.dp.toPx()),
            end = androidx.compose.ui.geometry.Offset(w, h - 0.5.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
        if (p <= 0.001f) return@Canvas
        // 只喝了一口也给一条能看见的水位线，但**不给它编造高度**：
        // 最多压到离底 3dp，比例感仍然是 0 附近
        val y = (h * (1f - p)).coerceAtMost(h - 3.dp.toPx())
        // 振幅和波长：2.6dp/3.2 波峰在 66dp 的缸里几乎看不出起伏，像一张平贴的色块。
        // 4.2dp + 2.6 波峰才读得出"水面"，又不会把 65% 的水位读成 55%
        val amp = 4.2.dp.toPx()

        drawPath(wavePath(y + 4.dp.toPx(), amp * 0.85f, phase + 0.35f), color.copy(alpha = 0.18f))
        drawPath(
            wavePath(y, amp, phase),
            Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.62f), color.copy(alpha = 0.10f)),
                startY = y,
                endY = h,
            ),
        )
        // 水面右端一个小亮点：给「现在到这儿了」一个可指的位置。
        // 它跟着正弦走，所以不会在动的时候浮在水面上方
        val dotX = w - 14.dp.toPx()
        val dotY = y + sin(dotX / w * TWO_PI * WAVES + phase * TWO_PI) * amp
        drawCircle(dotColor, 2.8.dp.toPx(), Offset(dotX, dotY))
    }
}

/** 一条正弦水面，闭合到画布底部 */
private fun DrawScope.wavePath(yBase: Float, amp: Float, phase: Float): Path {
    val w = size.width
    val h = size.height
    val step = 3.dp.toPx()
    val path = Path()
    path.moveTo(0f, yBase + sin(phase * TWO_PI) * amp)
    var x = 0f
    while (x < w) {
        x = (x + step).coerceAtMost(w)
        val yy = yBase + sin(x / w * TWO_PI * WAVES + phase * TWO_PI) * amp
        path.lineTo(x, yy)
    }
    path.lineTo(w, h)
    path.lineTo(0f, h)
    path.close()
    return path
}
