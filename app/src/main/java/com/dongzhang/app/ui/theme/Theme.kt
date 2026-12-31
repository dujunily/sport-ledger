package com.dongzhang.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** 深色模式策略：跟随系统 / 强制浅色 / 强制深色 */
enum class ThemeMode(val key: String, val label: String, val desc: String) {
    SYSTEM("system", "跟随系统", "系统切换深色时一起变"),
    LIGHT("light", "浅色", "白天户外看得更清"),
    DARK("dark", "深色", "夜间和低光环境省眼"),
    ;

    companion object {
        fun of(key: String?): ThemeMode = entries.firstOrNull { it.key == key || it.name == key } ?: SYSTEM
    }
}

private fun lightScheme(accent: AccentTheme) = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = accent.lightOnPrimary,
    primaryContainer = accent.lightContainer,
    onPrimaryContainer = accent.lightOnContainer,
    secondary = Color(0xFF7C6A58),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E5D9),
    onSecondaryContainer = Color(0xFF2C2117),
    tertiary = Color(0xFF4C9A6A),
    onTertiary = Color.White,
    background = Color(0xFFFAF8F5),
    // 暖墨而不是纯黑：白卡 + 纯黑字在暖白底上冷暖打架
    onBackground = Color(0xFF1C1917),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFF6F2EC),
    onSurfaceVariant = Color(0xFF6B6259),
    surfaceContainer = Color(0xFFF6F2EC),
    surfaceContainerHigh = Color(0xFFF1ECE4),
    surfaceTint = accent.lightPrimary,
    outline = Color(0xFFDDD5CB),
    outlineVariant = Color(0xFFEDE7DF),
    error = Color(0xFFD6403A),
    onError = Color.White,
    errorContainer = Color(0xFFFCE9E7),
    onErrorContainer = Color(0xFF4A120E),
    inverseSurface = Color(0xFF322C26),
    inverseOnSurface = Color(0xFFF7F1EA),
)

/**
 * 深色色板走 HyperOS 的石墨路线：**冷灰**而不是暖棕。
 *
 * 之前用暖棕叠暖橙极光，整屏像蒙了层咖啡渣；
 * 深色下背景必须去饱和、偏冷，主题色只作为「高光」出现，不能染满整块底。
 *
 * 「跟随系统 / 石墨」两套额外走**墨绿黑**（视觉方向 C）：
 * 绿底和暖橙、松绿、青碧、石墨都处得来，唯独和樱粉、紫罗兰会有轻微色相顶撞，
 * 所以只在这两套「本身没有强烈色相」的主题上用，别的主题仍是中性石墨。
 * 注意：这里只改颜色，系统栏仍是全透明 + 图标跟深浅色，沉浸式一点没动。
 */
private fun darkScheme(accent: AccentTheme): ColorScheme {
    val tinted = accent == AccentTheme.SYSTEM || accent == AccentTheme.GRAPHITE
    // 墨绿黑的四个中性位：#121915 / #1B231E / #212B24 / #2A352C
    val bg = if (tinted) Color(0xFF121915) else Color(0xFF0E1013)
    val onBg = if (tinted) Color(0xFFEDEDE4) else Color(0xFFF2F3F5)
    val surf = if (tinted) Color(0xFF1B231E) else Color(0xFF191C21)
    val surfVar = if (tinted) Color(0xFF212B24) else Color(0xFF22262C)
    val onSurfVar = if (tinted) Color(0xFF9BA89C) else Color(0xFFA8ACB4)
    val outlineCol = if (tinted) Color(0xFF2A352C) else Color(0xFF3A3F48)
    val outlineVar = if (tinted) Color(0xFF263028) else Color(0xFF2E333B)
    return darkColorScheme(
        primary = accent.darkPrimary,
        onPrimary = accent.darkOnPrimary,
        primaryContainer = accent.darkContainer,
        onPrimaryContainer = accent.darkOnContainer,
        secondary = Color(0xFFB9BCC6),
        onSecondary = Color(0xFF23242A),
        secondaryContainer = Color(0xFF2C2E35),
        onSecondaryContainer = Color(0xFFD9DBE1),
        tertiary = Color(0xFF5DBB85),
        onTertiary = Color(0xFF0A2A18),
        background = bg,
        onBackground = onBg,
        surface = surf,
        onSurface = onBg,
        surfaceVariant = surfVar,
        onSurfaceVariant = onSurfVar,
        surfaceContainer = surf,
        surfaceContainerHigh = surfVar,
        surfaceTint = accent.darkPrimary,
        // 描边必须落在背景 1.3:1 左右：再暗就「消失」，再亮就变成线框 UI
        outline = outlineCol,
        outlineVariant = outlineVar,
        error = Color(0xFFC9737A),
        onError = Color(0xFF2E1113),
        errorContainer = Color(0xFF3A1E1B),
        onErrorContainer = Color(0xFFFFDAD4),
        inverseSurface = Color(0xFFF2F3F5),
        inverseOnSurface = Color(0xFF1B1C21),
    )
}

/**
 * 老组件的取色接口。
 *
 * 界面上有几十处 `DongTheme.colors.xxx`，一条条改成 MaterialTheme 既慢又容易漏。
 * 这里把这套字段整体映射到新的 Material3 色板：老代码不改也能吃到暖白底 + 玻璃卡片的新观感，
 * 新写的界面直接用 MaterialTheme / Glass 组件。等页面逐页重写完，这个类可以整体删掉。
 */
@Immutable
data class DongColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val line: Color,
    val line2: Color,
    val text: Color,
    val text2: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val accentTrack: Color,
    val blue: Color,
    val amber: Color,
    val coral: Color,
    /** 视觉方向 C 的四色语义：运动 / 目标累计 / 饮水 / 警示。
     *  固定色相，**不跟 accent 主题走** —— 换到暖橙主题时状态色不能跟着变橙，
     *  否则「已达成」和品牌色、"支出"语义会撞在一起。 */
    val sage: Color,
    val clay: Color,
    val water: Color,
    val berry: Color,
    val shadow: Color
)

private fun bridge(
    dark: Boolean,
    background: Color,
    surface: Color,
    variant: Color,
    outlineVariant: Color,
    outline: Color,
    onBackground: Color,
    onSurfaceVariant: Color,
    primary: Color,
    onPrimary: Color,
    ext: ExtendedColors,
): DongColors {
    // 墨绿黑底（跟随系统 / 石墨）时，卡内块与描边一起偏绿；其余主题仍走中性石墨，
    // 否则樱粉主题会挂上一圈绿边。判断依据就是底色本身，不再往 bridge 里塞 accent。
    val tinted = dark && background == Color(0xFF121915)
    return DongColors(
        isDark = dark,
        bg = background,
        surface = surface,
        surface2 = if (tinted) Color(0xFF212B24) else ext.mutedSurface,
        surface3 = when {
            tinted -> Color(0xFF2A352C)
            dark -> Color(0xFF2A2F37)
            else -> Color(0xFFEFE9E1)
        },
        line = if (tinted) Color(0xFF2A352C) else ext.cardBorder,
        line2 = outline,
        text = onBackground,
        text2 = onSurfaceVariant,
        muted = if (dark) Color(0xFF8C9099) else Color(0xFF79726A),
        accent = primary,
        onAccent = onPrimary,
        accentSoft = primary.copy(alpha = if (dark) 0.14f else 0.11f),
        accentTrack = primary.copy(alpha = if (dark) 0.18f else 0.15f),
        blue = ext.info,
        amber = ext.warning,
        coral = ext.danger,
        // 四色语义直接复用 ExtendedColors：全 App 只有一套语义色，不再另起一套
        sage = ext.success,
        clay = ext.warning,
        water = ext.info,
        berry = ext.danger,
        shadow = Color(0x33000000),
    )
}

val LocalDong = staticCompositionLocalOf { bridge(false, Color.White, Color.White, Color.White, Color.White, Color.White, Color.Black, Color.Gray, Color.Black, Color.White, LightExtended) }

object DongTheme {
    val colors: DongColors
        @Composable get() = LocalDong.current
}

@Composable
fun DongzhangTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    accent: AccentTheme = AccentTheme.default,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    // 「跟随系统」主题色：Android 12+ 直接取系统动态配色（Material You）
    val dynamicScheme = remember(accent, darkTheme, context) {
        if (accent == AccentTheme.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrNull()
        } else {
            null
        }
    }

    val colorScheme = remember(accent, darkTheme, dynamicScheme) {
        val base = if (darkTheme) darkScheme(accent) else lightScheme(accent)
        if (dynamicScheme == null) {
            base
        } else {
            // 只接管主色这一组，中性底色仍用调好的板子：
            // 动态配色跟着壁纸走，若连 background 都交给它，深色底会跟着壁纸变脏。
            base.copy(
                primary = dynamicScheme.primary,
                onPrimary = dynamicScheme.onPrimary,
                primaryContainer = dynamicScheme.primaryContainer,
                onPrimaryContainer = dynamicScheme.onPrimaryContainer,
                surfaceTint = dynamicScheme.primary,
            )
        }
    }

    val extended = if (darkTheme) DarkExtended else LightExtended
    val bridgeColors = bridge(
        dark = darkTheme,
        background = colorScheme.background,
        surface = colorScheme.surface,
        variant = colorScheme.surfaceVariant,
        outlineVariant = colorScheme.outlineVariant,
        outline = colorScheme.outline,
        onBackground = colorScheme.onBackground,
        onSurfaceVariant = colorScheme.onSurfaceVariant,
        primary = colorScheme.primary,
        onPrimary = colorScheme.onPrimary,
        ext = extended,
    )

    SystemBarsAppearance(dark = darkTheme)

    CompositionLocalProvider(
        LocalExtendedColors provides extended,
        LocalAccentTheme provides accent,
        LocalDong provides bridgeColors,
        // MaterialTheme 自己不提供 LocalContentColor（默认是 Color.Black）。
        // 界面里大量 Text() 不带 color，深色下就成了黑底黑字 —— 标题、运动名整套消失。
        LocalContentColor provides colorScheme.onSurface,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

/**
 * 沉浸式系统栏：状态栏和导航栏都全透明，图标明暗跟随主题。
 * 真正「沉浸」的部分由页面自己把内容画到系统栏下面（见 ui/components/Glass.kt）。
 */
@Composable
private fun SystemBarsAppearance(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

/** 当前是否深色（用于极光背景取色，避免被强制浅色时取错） */
@Composable
fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
