package com.dongzhang.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.ui.theme.LocalAccentTheme
import com.dongzhang.app.ui.theme.DongTheme
import com.dongzhang.app.ui.theme.LocalExtendedColors
import com.dongzhang.app.ui.theme.isDarkSurface

/**
 * HyperOS 4 风格的一层「极光」底色。
 *
 * 玻璃之所以像玻璃，前提是背景本身有颜色和层次。这里用几枚大半径径向渐变光斑
 * （主色 + 两枚副色）缓慢漂移，上面所有半透明的 bar / card 都会透出这层颜色，
 * 形成磨砂玻璃的观感，而不是一块死灰的蒙层。
 *
 * 关键约束：光斑颜色必须先和底色**混一遍**再画。直接用主题色画在深色底上，
 * 会在左上角糊出一大团荧光污渍。
 */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    val dark = isDarkSurface()
    val accent = LocalAccentTheme.current
    val base = MaterialTheme.colorScheme.background
    val primary = if (dark) accent.darkPrimary else accent.lightPrimary

    val transition = rememberInfiniteTransition(label = "aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 42_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "phase",
    )

    Canvas(modifier = modifier.fillMaxSize().background(base)) {
        val w = size.width
        val h = size.height
        val strength = if (dark) 0.13f else 0.26f

        fun soften(color: Color, keep: Float): Color = lerp(base, color, keep)

        fun blob(cx: Float, cy: Float, radius: Float, color: Color, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = alpha),
                        color.copy(alpha = alpha * 0.42f),
                        color.copy(alpha = alpha * 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
        }

        blob(-w * 0.10f + phase * w * 0.06f, -h * 0.05f + phase * h * 0.02f, w * 0.68f, soften(primary, 0.58f), strength)
        blob(w * 1.06f - phase * w * 0.07f, h * 0.12f + phase * h * 0.02f, w * 0.54f, soften(accent.auraB, 0.50f), strength * 0.62f)
        blob(w * 0.80f + phase * w * 0.05f, h * 1.05f - phase * h * 0.03f, w * 0.62f, soften(accent.auraC, 0.50f), strength * 0.55f)
        blob(w * 0.04f, h * 0.60f + phase * h * 0.03f, w * 0.44f, soften(accent.auraB, 0.40f), strength * 0.32f)
    }
}

/** 顶部玻璃条的内容高度（不含状态栏），列表预留内边距时用 */
val TopBarContentHeight: Dp = 62.dp

/** 状态栏高度 + 玻璃条高度，列表顶部要留这么多，内容才会从玻璃下面滑过 */
@Composable
fun topBarInset(): Dp {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    return statusBar + TopBarContentHeight
}

/** 只有状态栏的留白 —— 页面自己画标题（PageHeader）时用 */
@Composable
fun statusTopInset(extra: Dp = 8.dp): Dp {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    return statusBar + extra
}

/** 底部悬浮玻璃导航条自身的高度（整圆角胶囊） */
val NavBarContentHeight: Dp = 56.dp

/** 悬浮条离屏幕底边的距离（不含系统手势条） */
val NavBarFloatGap: Dp = 10.dp

/** 有底部导航的页面，列表底部留白。中央动作球要探出胶囊上沿，多留一档。 */
@Composable
fun bottomBarInset(extra: Dp = 20.dp): Dp {
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return NavBarContentHeight + NavBarFloatGap + navBar + extra
}

/** 没有底部导航的二级页，列表底部留白 */
@Composable
fun pageBottomInset(extra: Dp = 24.dp): Dp {
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return navBar + extra
}

/**
 * 沉浸式顶部玻璃条：内容从它下面滑过，它本身只是一层会呼吸的雾。
 *
 * 透明度分布是「上薄、中厚、下化」：静止时通透，滚动时才加厚挡住滑上来的行文字；
 * 底边永远化到全透明，内容「化」进玻璃里，不留硬边。
 *
 * [scrollBack] 传 `{ listState.canScrollBackward }`，顶栏自己盯着滚动位置决定厚薄。
 */
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    elevated: Boolean = false,
    scrollBack: (() -> Boolean)? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val scrolled by if (scrollBack != null) {
        remember(scrollBack) { derivedStateOf { scrollBack() } }
    } else {
        remember { mutableStateOf(false) }
    }
    val isElevated = elevated || scrolled

    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val dark = isDarkSurface()
    // 顶栏玻璃用**背景色**而不是 surface 白：加厚时看起来像内容被底色吃掉，而不是贴了条白板
    val overlay = scheme.background
    // 没有实时模糊时，顶栏静止状态也要足够厚：薄了会看到卡片文字从标题底下穿过去。
    val topAlpha by animateFloatAsState(
        targetValue = when {
            isElevated -> 0.97f
            dark -> 0.86f
            else -> 0.88f
        },
        animationSpec = tween(260),
        label = "topAlpha",
    )
    val midAlpha by animateFloatAsState(
        targetValue = when {
            isElevated -> 0.98f
            dark -> 0.90f
            else -> 0.94f
        },
        animationSpec = tween(260),
        label = "midAlpha",
    )

    Box(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to overlay.copy(alpha = topAlpha),
                    0.90f to overlay.copy(alpha = midAlpha),
                    0.97f to overlay.copy(alpha = midAlpha * 0.72f),
                    1f to Color.Transparent,
                ),
            )
            if (isElevated) {
                drawLine(
                    color = accent.copy(alpha = if (dark) 0.10f else 0.05f),
                    start = Offset(0f, size.height - 1f),
                    end = Offset(size.width, size.height - 1f),
                    strokeWidth = 1f,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(TopBarContentHeight)
                .padding(start = if (leading == null) 16.dp else 2.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
    }
}

/**
 * 悬浮玻璃胶囊按钮：主要动作用主色实底，次要动作用玻璃描边。
 */
@Composable
fun GlassFab(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    val shape = RoundedCornerShape(20.dp)
    val base = if (dark) Color(0xFF24262D) else Color.White
    val topAlpha = if (dark) 0.94f else 0.84f
    val bottomAlpha = if (dark) 0.86f else 0.66f
    val edge = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.80f)
    val content = if (primary) Color.White else scheme.primary
    val fill = if (primary) {
        Brush.verticalGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.88f)))
    } else {
        Brush.verticalGradient(listOf(base.copy(alpha = topAlpha), base.copy(alpha = bottomAlpha)))
    }

    Row(
        modifier = modifier
            .height(50.dp)
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.50f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.42f else 0.12f),
            )
            .clip(shape)
            .background(fill)
            .border(1.dp, if (primary) Color.Transparent else edge, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = content,
        )
    }
}

/** 二级页面的返回键，统一 48dp 触控区 */
@Composable
fun GlassBackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
    }
}

/**
 * 底部悬浮玻璃导航（什么值得买那种胶囊 + 右端独立圆形动作键）。
 *
 * 结构上就两层：
 * 1. 一条**整圆角胶囊**（radius = 高度/2），半透明，内容能从它下面滑过去；
 * 2. 右端一颗**独立的圆形动作键**，比 tab 大一圈、实心主色、自带投影，
 *    压在胶囊右端的上面 —— 它是「平面外的动作」，不是第 N 个 tab。
 *
 * 选中态不用色块背景，只提亮图标和文字（和参考一致：灰 → 亮），
 * 因为胶囊本身的圆角已经很强，再加色块会显得脏。
 */
@Composable
fun GlassNavBar(
    items: List<GlassNavItem>,
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    action: GlassNavAction? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val shape = CircleShape

    /* 透明度对着课时簿那条调：太实（0.95+）就是一根白条，玻璃感全无；
       太透（<0.5）底下卡片的文字会清楚透出来，没有真模糊的时候会显脏。
       深色要更实一些：深底 + 浅字，透出两成就够让「700 ml」和 tab 文字叠在一起。
       玻璃感靠这一层透 + 上沿的渐隐带 + 1dp 高光边一起给，不是靠压成实心。 */
    val glassBase = if (dark) Color(0xFF24262D) else Color.White
    val topAlpha = if (dark) 0.93f else 0.80f
    val bottomAlpha = if (dark) 0.86f else 0.66f
    val edge = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.75f)

    // 进场：整条从下面浮上来
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val rise by animateDpAsState(if (shown) 0.dp else 28.dp, tween(420), label = "navRise")
    val fade by animateFloatAsState(if (shown) 1f else 0f, tween(420), label = "navFade")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = rise.toPx()
                alpha = fade
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // 底部渐隐带：胶囊做透以后，滚动到底的卡片标题会直接压在 tab 文字上。
        // 用一层极淡的背景色渐变把内容"化"掉，胶囊本身仍然是透的（照课时簿）。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(NavBarContentHeight + NavBarFloatGap + navBarInset + 30.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to scheme.background.copy(alpha = if (dark) 0.42f else 0.28f),
                        // 最底下压得住：手势条那一条下面露出半行字最难看
                        1f to scheme.background.copy(alpha = if (dark) 0.96f else 0.88f),
                    ),
                ),
        )

        // 两颗独立的形状：左边一条装 tab 的胶囊，右边一颗动作圆扣，中间留缝，不连在一起
        Row(
            modifier = Modifier
                .padding(bottom = navBarInset + NavBarFloatGap)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(NavBarContentHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .shadow(
                        elevation = 16.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.16f),
                        spotColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.13f),
                    )
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                glassBase.copy(alpha = topAlpha),
                                glassBase.copy(alpha = bottomAlpha),
                            )
                        )
                    )
                    .border(1.dp, edge, shape)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    NavItem(
                        item = item,
                        selected = currentRoute == item.route,
                        onClick = { onSelect(item.route) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (action != null) {
                Spacer(Modifier.width(NavActionGap))
                ActionBall(action = action)
            }
        }
    }
}

private val ActionBallSize = 58.dp

/** 胶囊和动作圆扣之间的缝：两者是分开的两个形状，不能连成一条 */
private val NavActionGap = 10.dp

/** 右端动作圆扣：实心主色 + 投影 + 按压回弹 */
@Composable
private fun ActionBall(action: GlassNavAction, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkSurface()
    // 墨绿底（跟随系统 / 石墨）时，＋ 与导航标记保持同一套语义绿；
    // 其余主题仍跟 accent，免得暖橙主题里蹦出个绿球
    val tinted = scheme.background == Color(0xFF121915)
    val ballColor = if (tinted) DongTheme.colors.sage else scheme.primary
    val onBall = if (tinted) DongTheme.colors.bg else scheme.onPrimary
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(0.55f, 900f), label = "ballScale")

    Box(
        modifier = modifier
            .size(ActionBallSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 16.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.18f),
                spotColor = ballColor.copy(alpha = if (dark) 0.5f else 0.4f),
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        ballColor,
                        ballColor.copy(alpha = 0.88f),
                    )
                )
            )
            .border(
                2.dp,
                if (dark) Color(0xFF23262C) else Color.White.copy(alpha = 0.95f),
                CircleShape
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = action.onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            action.icon,
            contentDescription = action.label,
            tint = onBall,
            modifier = Modifier.size(24.dp),
        )
    }
}

data class GlassNavAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * 导航图标的几何标记。
 *
 * 三个 tab 用三种基本形区分（圆 / 方 / 环），不依赖图标字体也不依赖 emoji：
 * 形状本身就够辨识，选中时统一变鼠尾草绿。加图标资源反而是负担 ——
 * material-icons-extended 全量进包 12MB，这里一行 Canvas 就够了。
 */
enum class NavMark { Dot, Square, Ring }

data class GlassNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    /** 非空时用几何标记代替 icon */
    val mark: NavMark? = null,
    /** 待办数，>0 时图标右上角挂一个小圆点 */
    val badge: Int = 0,
)

@Composable
private fun NavItem(
    item: GlassNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val sage = DongTheme.colors.sage
    val tint by animateColorAsState(
        targetValue = if (selected) sage else scheme.onSurfaceVariant.copy(alpha = 0.9f),
        label = "navTint",
    )
    // 选中态铺满整格：只提亮文字根本看不出来，尤其深色下。
    // 但不再用主色实心填充 —— 实心块会把胶囊压成一排按钮，也跟下面那个「＋」抢注意力；
    // 改成 14% 的同色底，选中的是「这一格被点亮」，不是「这里有个按钮」。
    val bg by animateColorAsState(
        targetValue = Color.Transparent,
        label = "navBg",
    )
    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.TopEnd) {
                if (item.mark != null) {
                    NavMarkGlyph(item.mark, tint, Modifier.size(21.dp))
                } else {
                    Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(21.dp))
                }
                if (item.badge > 0) {
                    Box(
                        modifier = Modifier
                            .offset(x = 5.dp, y = (-3).dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.label,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = tint,
                maxLines = 1,
            )
        }
    }
}

/** 三个导航标记：实心圆 / 圆角方 / 空心环，尺寸都压在 21dp 格子里 */
@Composable
private fun NavMarkGlyph(mark: NavMark, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        when (mark) {
            NavMark.Dot -> drawCircle(tint, size.minDimension * 0.15f, c)
            NavMark.Square -> {
                val side = size.minDimension * 0.30f
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(c.x - side / 2f, c.y - side / 2f),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(side * 0.30f),
                )
            }
            NavMark.Ring -> drawCircle(
                color = tint,
                radius = size.minDimension * 0.16f,
                center = c,
                style = Stroke(width = size.minDimension * 0.075f),
            )
        }
    }
}

/** 玻璃胶囊分段控件 */
@Composable
fun SegmentedPill(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalExtendedColors.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ext.mutedSurface.copy(alpha = 0.72f))
            .border(1.dp, ext.cardBorder.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
            .padding(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) scheme.surface else Color.Transparent,
                label = "segBg",
            )
            val fg by animateColorAsState(
                targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
                label = "segFg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = fg,
                )
            }
        }
    }
}

/** 「我的」页面里的一行入口 */
@Composable
fun EntryRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconTint: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    showDivider: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background((iconTint ?: scheme.primary).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint ?: scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
            trailing?.invoke()
            if (trailing == null) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = scheme.outline,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp)
                    .height(1.dp)
                    .background(LocalExtendedColors.current.cardBorder.copy(alpha = 0.7f)),
            )
        }
    }
}

/** 圆点色卡（主题色选择器用） */
@Composable
fun ColorDot(color: Color, selected: Boolean, size: Int = 36) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f) else Color.Transparent,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size((size * 0.5f).dp),
            )
        }
    }
}
