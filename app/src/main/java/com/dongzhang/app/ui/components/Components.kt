package com.dongzhang.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.ui.theme.DongTheme
import com.dongzhang.app.ui.theme.LocalExtendedColors
import com.dongzhang.app.ui.theme.isDarkSurface
import kotlin.math.max
import kotlin.math.roundToInt

// ============================================================
// 基础容器
// ============================================================

/**
 * 玻璃卡片（老接口）。新代码用 Layout.kt 里的 AppCard；
 * 这里保持一致观感 —— 浅色半透明白、深色白色微光，让底下的极光透上来。
 */
@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    padding: Dp = 14.dp,
    bottomPadding: Dp? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isDarkSurface()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (dark) Color.White.copy(alpha = 0.048f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
            )
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.10f)
                else LocalExtendedColors.current.cardBorder.copy(alpha = 0.9f),
                shape
            )
            .padding(
                start = padding,
                top = padding,
                end = padding,
                bottom = bottomPadding ?: padding
            ),
        content = content
    )
}

/** 小一号的 section 标题。间距和 [SectionHeader] 同一套：上 24 / 下 10，
 *  调用处不要再垫 Spacer —— 之前几处在外面又加了 8~20dp，一页里有的宽有的窄。 */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, bottom = 10.dp, top = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp
        )
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

// ============================================================
// 徽标里的几何符号
// ============================================================

/**
 * 圆形徽标 / 按钮里的小符号。
 *
 * 为什么不用 Text：字体行框带 ascent / descent，符号字面天然偏下（✓ ! ＋ ‹ 全都这样），
 * 以前靠 offset(y = -1.5.dp) 一个个补，尺寸一变就又不准了。
 * 这里全部用 Canvas 按几何位置画，圆心 = 画布中心，任何尺寸都是正的。
 */
enum class Glyph { Check, Bang, Plus, Back, Forward, TriangleDown, TriangleUp }

@Composable
fun GlyphIcon(
    glyph: Glyph,
    color: Color,
    modifier: Modifier = Modifier,
    strokeRatio: Float = 0.115f
) {
    Canvas(modifier) {
        val s = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sw = s * strokeRatio
        when (glyph) {
            Glyph.Check -> {
                // 三段折线的墨迹框在 ±0.185 附近，所以视觉重心正好落在圆心
                val a = Offset(cx - s * 0.22f, cy + s * 0.01f)
                val b = Offset(cx - s * 0.06f, cy + s * 0.17f)
                val c2 = Offset(cx + s * 0.23f, cy - s * 0.17f)
                drawLine(color, a, b, sw, StrokeCap.Round)
                drawLine(color, b, c2, sw, StrokeCap.Round)
            }
            Glyph.Bang -> {
                drawLine(
                    color,
                    Offset(cx, cy - s * 0.20f),
                    Offset(cx, cy + s * 0.05f),
                    sw,
                    StrokeCap.Round
                )
                drawCircle(color, sw * 0.58f, Offset(cx, cy + s * 0.17f))
            }
            Glyph.Plus -> {
                drawLine(
                    color,
                    Offset(cx - s * 0.24f, cy),
                    Offset(cx + s * 0.24f, cy),
                    sw,
                    StrokeCap.Round
                )
                drawLine(
                    color,
                    Offset(cx, cy - s * 0.24f),
                    Offset(cx, cy + s * 0.24f),
                    sw,
                    StrokeCap.Round
                )
            }
            Glyph.Back -> {
                drawLine(
                    color,
                    Offset(cx + s * 0.10f, cy - s * 0.19f),
                    Offset(cx - s * 0.10f, cy),
                    sw,
                    StrokeCap.Round
                )
                drawLine(
                    color,
                    Offset(cx - s * 0.10f, cy),
                    Offset(cx + s * 0.10f, cy + s * 0.19f),
                    sw,
                    StrokeCap.Round
                )
            }
            // 展开/收起的三角：实心，几何居中
            Glyph.TriangleDown, Glyph.TriangleUp -> {
                val dir = if (glyph == Glyph.TriangleDown) 1f else -1f
                val h = s * 0.34f
                val path = Path().apply {
                    moveTo(cx - s * 0.26f, cy - h * 0.5f * dir)
                    lineTo(cx + s * 0.26f, cy - h * 0.5f * dir)
                    lineTo(cx, cy + h * 0.55f * dir)
                    close()
                }
                drawPath(path, color)
            }
            Glyph.Forward -> {
                drawLine(
                    color,
                    Offset(cx - s * 0.10f, cy - s * 0.19f),
                    Offset(cx + s * 0.10f, cy),
                    sw,
                    StrokeCap.Round
                )
                drawLine(
                    color,
                    Offset(cx + s * 0.10f, cy),
                    Offset(cx - s * 0.10f, cy + s * 0.19f),
                    sw,
                    StrokeCap.Round
                )
            }
        }
    }
}

/** 带底色的圆形状态徽标（体检项的对勾 / 感叹号这类） */
@Composable
fun GlyphBadge(
    glyph: Glyph,
    size: Dp,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    glyphRatio: Float = 0.62f
) {
    Box(
        modifier.size(size).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center
    ) {
        GlyphIcon(glyph, fg, Modifier.size(size * glyphRatio))
    }
}

/**
 * 圆/方块徽标里的文字（首字、emoji、序号）。
 *
 * 三件事一起做，字面才真的落在正中间：
 * 1. includeFontPadding = false，去掉字体自带的上下额外行距；
 * 2. 行高收成字号本身，再用 LineHeightStyle 上下都裁掉，行框 = 字面框；
 * 3. 显式 textAlign = Center + 居中布局，左右按字宽对称。
 * 之前序号「1」偏下偏左，就是缺了第 1、2 步。
 */
@Composable
fun GlyphText(
    text: String,
    color: Color = Color.Unspecified,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Bold
) {
    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        textAlign = TextAlign.Center,
        style = TextStyle(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeight = fontSize,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both
            )
        ),
        modifier = modifier
    )
}

/**
 * 全 App 统一的列表模块「展开 / 收起」按钮：
 * 顶部分隔线 + 居中文案 + 箭头，一种交互到处都用。
 *
 * 常规用法（就地展开）：
 *   collapsed → 「展开其余 N 项 ▾」  expanded → 「收起 ▴」，可带 expandedNote 说明
 * 跳页用法（如「我的 · 我的运动」的查看全部）：
 *   传 navLabel，文案恒定、箭头是 ›，表示点了会进新页面而不是就地展开
 *
 * 版式：自己是卡片最后一块，上下留白都在组件里算好，
 * 所以卡片结尾若用它，请把卡片自身的底部内边距传 0（bottomPadding = 0.dp），
 * 这样不管卡片原本是 14dp 还是 2dp 内边距，五种卡片看起来完全一样。
 */
@Composable
fun ExpandToggle(
    expanded: Boolean,
    hiddenCount: Int = 0,
    modifier: Modifier = Modifier,
    expandedNote: String? = null,
    navLabel: String? = null,
    /** 分隔线起点缩进：卡片里上面的行分隔线是缩进的（比如记录行 62dp），
        这条也照着缩，否则一条通到边的线和上面缩进的线接不上，看着突兀 */
    dividerIndent: Dp = 0.dp,
    onClick: () -> Unit
) {
    val c = DongTheme.colors
    Column(modifier.fillMaxWidth()) {
        // 与最后一条记录之间留一点，分隔线才不会贴着字
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .padding(start = dividerIndent)
                .fillMaxWidth()
                .height(1.dp)
                .background(c.line)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (navLabel != null) {
                // 跳页型：文案固定，箭头是 ›
                Text(
                    navLabel,
                    color = c.accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(3.dp))
                GlyphIcon(Glyph.Forward, c.accent, Modifier.size(8.dp), strokeRatio = 0.22f)
            } else {
                // 就地展开型：文案随状态切换
                Text(
                    if (expanded) {
                        if (expandedNote != null) "$expandedNote · 收起" else "收起"
                    } else "展开剩余 $hiddenCount 项",
                    color = c.accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(5.dp))
                // 三角也用 Canvas 画：字体缺字回退会让行高虚高，把整条留白撑歪
                GlyphIcon(
                    if (expanded) Glyph.TriangleUp else Glyph.TriangleDown,
                    c.accent,
                    Modifier.size(7.dp)
                )
            }
        }
        // 文字上下留白完全对称（都是 10dp），卡片底部内边距按约定传 0，
        // 这样正文内边距各不相同的卡片，展开条看起来才真正一致
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(if (enabled) scheme.primary else scheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(if (dark) Color.White.copy(alpha = 0.06f) else LocalExtendedColors.current.mutedSurface)
            .border(1.dp, LocalExtendedColors.current.cardBorder, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

// ============================================================
// 进度环
// ============================================================

/**
 * 进度值动画：**首次出现直接到位**，只有数值真的变了才补一段过渡。
 *
 * 之前用 animateFloatAsState：LazyColumn 里一行滚出屏幕再滚回来，
 * 组件重新组合、动画从 0 重新「生长」一遍——滚动列表时每个环都停在半截，
 * 看上去就是「运动图标的外圈不完整」。列表页面的环宁可少个开场动画，
 * 也不能让人以为环是坏的。
 */
@Composable
fun animateProgressOnce(progress: Float): Float {
    val target = progress.coerceIn(0f, 1f)
    val anim = remember { Animatable(target) }
    LaunchedEffect(target) {
        if (anim.value != target) anim.animateTo(target, tween(600))
    }
    return anim.value
}

@Composable
fun ProgressRing(
    progress: Float,
    size: Dp = 62.dp,
    stroke: Dp = 6.dp,
    color: Color? = null,
    track: Color? = null,
    content: @Composable () -> Unit = {}
) {
    val c = DongTheme.colors
    val p = animateProgressOnce(progress)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val inset = sw / 2
            drawArc(
                color = track ?: c.accentTrack,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - sw, this.size.height - sw),
                style = Stroke(sw, cap = StrokeCap.Round)
            )
            if (p > 0.001f) {
                drawArc(
                    color = color ?: c.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * p,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - sw, this.size.height - sw),
                    style = Stroke(sw, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

/**
 * 单个目标的进度环。
 * 没达成时环里是这个运动的图标、环按进度走；达成后整圈点亮、底环换成同色淡底。
 * 环的几何在两种状态下完全一致，行与行之间不会一个大一个小。
 */
@Composable
fun GoalRing(
    ratio: Float,
    color: Color,
    done: Boolean,
    icon: String,
    iconIsLetter: Boolean = false,
    size: Dp = 36.dp,
    stroke: Dp = 4.dp
) {
    val c = DongTheme.colors
    val p = animateProgressOnce(ratio)
    val ringColor = if (done) c.accent else color
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val inset = sw / 2
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            /* 「达成」以前是在主环外面再垫一圈更粗的光晕。那圈的外沿半径是
               「主环半径 + 半个笔宽」，已经超出画布，Canvas 会把超出部分裁掉，
               上下左右各削一刀，只剩四段斜弧——这就是用户看到的「外环不完整」。
               环越小裁得越狠：首页目标那儿的环只有 30dp，比「我的」页的小一截，
               所以在首页最明显。

               现在改成把**底环**换成同色淡底：几何和未达成时完全一样（环不会忽大忽小），
               但整圈读起来是「点亮」的，也不会有任何一笔被裁。 */
            drawArc(
                color = if (done) ringColor.copy(alpha = 0.22f) else c.surface3,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(sw)
            )
            if (p > 0.002f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    // 达成就直接满圈：这一行滚进屏幕时动画会重新跑一遍，
                    // 中间帧在环上留个口子，看起来像「缺了一块」
                    sweepAngle = 360f * if (done) 1f else p,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(sw, cap = StrokeCap.Round)
                )
            }
        }
        when {
            // 达成不再画对勾：对勾把运动图标顶掉，圆环里空一块看着像缺口。
            // 达成感交给环本身：整圈进度 + 同色淡底 + 描边色切主题色，图标还是原来的。
            iconIsLetter -> Box(
                Modifier
                    .size(size - stroke * 2.6f)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphText(icon, color, (size.value * 0.36f).sp)
            }
            else -> GlyphText(icon, fontSize = (size.value * 0.42f).sp)
        }
    }
}

/**
 * 目标列表里的一行：左边一个进度环，右边名称 + 数值。
 * 环本身就说明了进度，不再重复画一条进度条。
 */
@Composable
fun GoalRingRow(
    icon: String,
    iconIsLetter: Boolean,
    name: String,
    valueText: String,
    ratio: Float,
    color: Color,
    done: Boolean,
    sub: String? = null,
    ringSize: Dp = 34.dp
) {
    val c = DongTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GoalRing(
            ratio = ratio,
            color = color,
            done = done,
            icon = icon,
            iconIsLetter = iconIsLetter,
            size = ringSize,
            stroke = 3.6.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                if (done) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "已达成",
                        color = c.accent,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(c.accentSoft)
                            .padding(horizontal = 4.dp, vertical = 1.5.dp)
                    )
                }
            }
            if (!sub.isNullOrEmpty()) {
                Text(sub, color = c.muted, fontSize = 9.5.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            valueText,
            color = if (done) c.accent else c.text2,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 一条带标签的进度条 */
@Composable
fun ProgressRow(
    emoji: String,
    name: String,
    valueText: String,
    ratio: Float,
    color: Color,
    done: Boolean = false
) {
    val c = DongTheme.colors
    val p = animateProgressOnce(ratio)
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 12.sp)
            Spacer(Modifier.width(6.dp))
            Text(name, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            if (done) {
                Spacer(Modifier.width(5.dp))
                Text("✓", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Text(valueText, color = if (done) c.accent else c.text2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(c.surface3)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(p)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (done) c.accent else color)
            )
        }
    }
}

// ============================================================
// 柱状图
// ============================================================

@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    goal: Double? = null,
    height: Dp = 132.dp,
    modifier: Modifier = Modifier,
    highlightIndex: Int = values.lastIndex
) {
    val c = DongTheme.colors
    val mx = max(1.0, max(values.maxOrNull() ?: 0.0, goal ?: 0.0))
    val goalRatio = if (goal != null && goal > 0) (goal / mx).toFloat().coerceIn(0f, 1f) else null

    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(height)) {
            Canvas(Modifier.fillMaxSize()) {
                val n = max(1, values.size)
                val slot = size.width / n
                val barW = slot * 0.52f
                values.forEachIndexed { i, v ->
                    val h = if (v <= 0) 3.dp.toPx() else (v / mx).toFloat() * (size.height - 6.dp.toPx())
                    val left = i * slot + (slot - barW) / 2
                    val top = size.height - h
                    drawRoundRect(
                        color = if (v <= 0) c.surface3 else if (i == highlightIndex) c.accent else c.accent.copy(alpha = 0.34f),
                        topLeft = Offset(left, top),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2, barW / 2)
                    )
                }
                if (goalRatio != null) {
                    val y = size.height - goalRatio * (size.height - 6.dp.toPx())
                    drawLine(
                        color = c.accent.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                }
            }
            if (goalRatio != null && goal != null) {
                Text(
                    "目标 ${Fmt.v(goal)}",
                    color = c.accent,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = ((1f - goalRatio) * height.value).dp - 12.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, lb ->
                Text(
                    lb,
                    color = if (i == highlightIndex) c.text2 else c.muted,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }
        }
    }
}

// ============================================================
// 折线图（体重）
// ============================================================

data class LinePoint(val x: Float, val y: Float)

@Composable
fun WeightChart(
    days: List<com.dongzhang.app.core.DayWeight>,
    height: Dp = 150.dp,
    modifier: Modifier = Modifier
) {
    val c = DongTheme.colors
    val values = days.mapNotNull { it.ma }
    if (values.size < 2) {
        Box(
            modifier.fillMaxWidth().height(height),
            contentAlignment = Alignment.Center
        ) {
            Text("数据还太少，再记几天就能画出趋势", color = c.muted, fontSize = 11.sp)
        }
        return
    }
    val mx = values.max()
    val mn = values.min()
    val span = max(0.4, mx - mn)
    val top = mx + span * 0.16
    val bottom = mn - span * 0.16

    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(height)) {
            Canvas(Modifier.fillMaxSize()) {
                val padL = 30.dp.toPx()
                val padR = 8.dp.toPx()
                val padT = 10.dp.toPx()
                val padB = 8.dp.toPx()
                val w = size.width - padL - padR
                val h = size.height - padT - padB
                val n = days.size
                fun px(i: Int): Float = padL + w * (i.toFloat() / max(1, n - 1))
                fun py(v: Double): Float = padT + ((top - v) / (top - bottom)).toFloat() * h

                // 网格 3 条
                for (g in 0..2) {
                    val v = top - (top - bottom) * (g / 2.0)
                    val y = py(v)
                    drawLine(
                        color = c.line,
                        start = Offset(padL, y),
                        end = Offset(size.width - padR, y),
                        strokeWidth = 1f
                    )
                }

                // 实测散点
                days.forEachIndexed { i, d ->
                    val v = d.value ?: return@forEachIndexed
                    if (d.reference) return@forEachIndexed
                    drawCircle(
                        color = c.text2.copy(alpha = 0.30f),
                        radius = 1.6.dp.toPx(),
                        center = Offset(px(i), py(v))
                    )
                }

                // 均线路径
                val path = Path()
                var started = false
                var firstIdx = -1
                var lastIdx = -1
                days.forEachIndexed { i, d ->
                    val v = d.ma ?: return@forEachIndexed
                    if (!started) {
                        path.moveTo(px(i), py(v))
                        firstIdx = i
                        started = true
                    } else {
                        path.lineTo(px(i), py(v))
                    }
                    lastIdx = i
                }
                if (started && lastIdx > firstIdx) {
                    val area = Path().apply {
                        addPath(path)
                        lineTo(px(lastIdx), size.height - padB)
                        lineTo(px(firstIdx), size.height - padB)
                        close()
                    }
                    drawPath(
                        area,
                        brush = Brush.verticalGradient(
                            listOf(c.accent.copy(alpha = 0.22f), c.accent.copy(alpha = 0f))
                        )
                    )
                    drawPath(
                        path,
                        color = c.accent,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val lastV = days[lastIdx].ma ?: 0.0
                    drawCircle(c.accent.copy(alpha = 0.20f), 6.dp.toPx(), Offset(px(lastIdx), py(lastV)))
                    drawCircle(c.accent, 3.2.dp.toPx(), Offset(px(lastIdx), py(lastV)))
                }
            }
            Text(
                String.format(java.util.Locale.US, "%.1f", top),
                color = c.muted,
                fontSize = 8.sp,
                modifier = Modifier.align(Alignment.TopStart)
            )
            Text(
                String.format(java.util.Locale.US, "%.1f", bottom),
                color = c.muted,
                fontSize = 8.sp,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}

// ============================================================
// 交互控件
// ============================================================

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val t by animateFloatAsState(if (checked) 1f else 0f, tween(200), label = "sw")
    Box(
        Modifier
            .width(44.dp)
            .height(26.dp)
            .clip(CircleShape)
            .background(if (checked) scheme.primary else scheme.surfaceVariant)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .padding(horizontal = 3.dp)
                .offset(x = (t * 18).dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) scheme.onPrimary else scheme.outline)
        )
    }
}

@Composable
fun Segmented(
    options: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    even: Boolean = false,
    onSelect: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    val outer = RoundedCornerShape(50)
    val inner = RoundedCornerShape(50)
    Row(
        modifier
            .clip(outer)
            .background(if (dark) Color.White.copy(alpha = 0.06f) else LocalExtendedColors.current.mutedSurface)
            .border(1.dp, LocalExtendedColors.current.cardBorder, outer)
            .padding(3.dp)
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selectedIndex
            Box(
                Modifier
                    .then(if (even) Modifier.weight(1f) else Modifier)
                    .clip(inner)
                    .background(
                        when {
                            !on -> Color.Transparent
                            dark -> Color.White.copy(alpha = 0.12f)
                            else -> scheme.surface
                        }
                    )
                    .clickable { onSelect(i) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (on) scheme.onSurface else scheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SettingRow(
    label: String,
    sub: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = scheme.onSurface, fontSize = 13.5.sp)
            if (sub != null) {
                Text(
                    sub,
                    color = scheme.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        trailing()
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(
                if (selected) scheme.primary.copy(alpha = 0.14f)
                else if (isDarkSurface()) Color.White.copy(alpha = 0.06f)
                else LocalExtendedColors.current.mutedSurface
            )
            .border(
                1.dp,
                if (selected) scheme.primary.copy(alpha = 0.45f) else LocalExtendedColors.current.cardBorder,
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

// ============================================================
// 底部抽屉
// ============================================================

/**
 * 底部抽屉。
 *
 * 有 [footer] 时按钮区**钉在底部**，只有上面的内容滚动 ——
 * 按钮跟着内容一起滚出去，用户填完还得先滑到底才能保存，是最常见的糟糕体验。
 */
@Composable
fun BottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    /** 不随内容滚动的头部。日期、标题这类「这抽屉是干嘛的」的信息放这儿 */
    header: (@Composable ColumnScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible, enter = fadeIn(tween(160)), exit = fadeOut(tween(200))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (dark) 0.62f else 0.34f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }
        AnimatedVisibility(
            visible,
            enter = slideInVertically(tween(300)) { it },
            exit = slideOutVertically(tween(240)) { it }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 700.dp)
                    .clip(shape)
                    .background(scheme.surface)
                    .border(
                        1.dp,
                        if (dark) Color.White.copy(alpha = 0.10f) else LocalExtendedColors.current.cardBorder,
                        shape
                    )
                    // 键盘弹出时把整张抽屉顶起来，别让按钮压在键盘底下
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                Box(
                    Modifier
                        .padding(top = 8.dp, bottom = 6.dp)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color.White.copy(alpha = 0.18f) else scheme.outline)
                        .align(Alignment.CenterHorizontally)
                )
                if (header != null) {
                    // 固定头部：中间那堆记录滚多远，日期始终在最上面
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp)
                    ) { header() }
                }
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, bottom = if (footer == null) 26.dp else 0.dp)
                ) {
                    content()
                }
                if (footer != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(scheme.surface)
                            .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp)
                    ) {
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
fun SheetHeader(title: String, sub: String? = null, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = scheme.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp
            )
            if (sub != null) {
                Text(
                    sub,
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (dark) Color.White.copy(alpha = 0.08f) else LocalExtendedColors.current.mutedSurface)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Text("✕", color = scheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

/** 页面标题栏 */
@Composable
fun PageHeader(
    title: String,
    sub: String,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color.White.copy(alpha = 0.08f) else LocalExtendedColors.current.mutedSurface)
                    .border(1.dp, LocalExtendedColors.current.cardBorder, CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                GlyphIcon(Glyph.Back, scheme.onSurface, Modifier.size(15.dp), strokeRatio = 0.14f)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = scheme.onSurface,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp
            )
            Text(
                sub,
                color = scheme.onSurfaceVariant,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        trailing?.invoke()
    }
}

/** 空状态 */
@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().padding(vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = scheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

/** 大数字 + 单位 */
@Composable
fun BigNumber(value: String, unit: String, color: Color? = null, numberSize: Int = 30) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            value,
            color = color ?: scheme.onSurface,
            fontSize = numberSize.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1).sp
        )
        Text(
            unit,
            color = scheme.onSurfaceVariant,
            fontSize = (numberSize * 0.36f).sp,
            modifier = Modifier.padding(start = 3.dp, bottom = 4.dp)
        )
    }
}

/** 数字输入键盘 */
@Composable
fun NumberPad(
    onDigit: (String) -> Unit,
    onDot: () -> Unit,
    onBackspace: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "⌫")
    )
    Column(Modifier.fillMaxWidth()) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { key ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(50.dp)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (dark) Color.White.copy(alpha = 0.06f)
                                else LocalExtendedColors.current.mutedSurface
                            )
                            .clickable {
                                when (key) {
                                    "." -> onDot()
                                    "⌫" -> onBackspace()
                                    else -> onDigit(key)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            key,
                            color = scheme.onSurface,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

fun ratioText(v: Double, max: Int): String = "${v.roundToInt()}/$max"

// ============================================================
// 月历（选日期用，内联展开，不嵌套抽屉）
// ============================================================

@Composable
fun MonthCalendar(
    selectedAt: Long,
    modifier: Modifier = Modifier,
    allowFuture: Boolean = false,
    onSelect: (Long) -> Unit
) {
    val c = DongTheme.colors
    val selDate = remember(selectedAt) { com.dongzhang.app.core.T.toDate(selectedAt) }
    var ym by remember(selectedAt) {
        androidx.compose.runtime.mutableIntStateOf(selDate.year * 100 + selDate.monthValue)
    }
    val year = ym / 100
    val month = ym % 100
    val first = java.time.LocalDate.of(year, month, 1)
    val lead = first.dayOfWeek.value - 1          // 周一起始
    val len = first.lengthOfMonth()
    val today = java.time.LocalDate.now()
    val rows = (lead + len + 6) / 7

    Column(modifier.fillMaxWidth()) {
        // 月份切换
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            MonthNav("‹") { ym = if (month == 1) (year - 1) * 100 + 12 else ym - 1 }
            Text(
                "${year}年 ${month}月",
                color = c.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            MonthNav("›") { ym = if (month == 12) (year + 1) * 100 + 1 else ym + 1 }
        }
        // 星期表头
        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                Text(
                    it,
                    color = c.muted,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // 日期格子
        repeat(rows) { r ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val dayNum = r * 7 + col - lead + 1
                    if (dayNum !in 1..len) {
                        Box(Modifier.weight(1f).height(34.dp))
                    } else {
                        val d = java.time.LocalDate.of(year, month, dayNum)
                        val isSel = d == selDate
                        val isToday = d == today
                        val disabled = !allowFuture && d.isAfter(today)
                        Column(
                            Modifier
                                .weight(1f)
                                .height(34.dp)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    when {
                                        isSel -> c.accent
                                        isToday -> c.accentSoft
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable(enabled = !disabled) {
                                    val minute = com.dongzhang.app.core.T.minuteOfDay(selectedAt)
                                    onSelect(com.dongzhang.app.core.T.startOfDay(d) + minute * 60_000L)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "$dayNum",
                                color = when {
                                    isSel -> c.onAccent
                                    disabled -> c.muted.copy(alpha = 0.35f)
                                    isToday -> c.accent
                                    else -> c.text2
                                },
                                fontSize = 11.5.sp,
                                fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthNav(text: String, onClick: () -> Unit) {
    val c = DongTheme.colors
    Box(
        Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(c.surface2)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.text2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}


/**
 * 齿轮图标（Canvas 自绘，颜色跟主题走）：
 * 外环一圈 + 8 根短齿 + 中心留孔，画出来就是个干净的设置齿轮。
 */
@Composable
fun GearIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 21.dp) {
    Canvas(modifier.size(size)) {
        val stroke = 1.9.dp.toPx()
        val rOut = this.size.minDimension / 2f - stroke / 2f - 0.6.dp.toPx()
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        // 齿：8 根，从外环再往外伸一小截
        repeat(8) { i ->
            rotate(i * 45f, pivot = c) {
                drawLine(
                    color = tint,
                    start = Offset(c.x, c.y - rOut),
                    end = Offset(c.x, c.y - rOut - 2.2.dp.toPx()),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
        // 外环
        drawCircle(
            color = tint,
            radius = rOut,
            center = c,
            style = Stroke(stroke)
        )
        // 中孔
        drawCircle(
            color = tint,
            radius = rOut * 0.42f,
            center = c,
            style = Stroke(stroke)
        )
    }
}
