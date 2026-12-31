package com.dongzhang.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================
// 主题色板 —— 与「课时簿」共用同一套语言：暖白底、暖橙主色、玻璃卡片
// ============================================================

/**
 * 一套主题色 = 亮色/深色两组主色 + 用于极光背景的两枚副色。
 *
 * 只改主色（primary 系列），中性底色保持一致 —— 换色不会让界面失去质感，
 * 也不会出现「换了个色结果整屏发灰」的情况。
 */
enum class AccentTheme(
    val key: String,
    val label: String,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    /** 极光背景的第二/第三色（只影响玻璃后面的光斑） */
    val auraB: Color,
    val auraC: Color,
) {
    ORANGE(
        key = "orange", label = "暖橙",
        lightPrimary = Color(0xFFFF8A4C), lightOnPrimary = Color(0xFF4A2008),
        lightContainer = Color(0xFFFFE3D2), lightOnContainer = Color(0xFF3A1B08),
        darkPrimary = Color(0xFFFFB088), darkOnPrimary = Color(0xFF3A1B08),
        darkContainer = Color(0xFF5C3218), darkOnContainer = Color(0xFFFFDCC8),
        auraB = Color(0xFFFFC46B), auraC = Color(0xFFFF7AA8),
    ),
    CORAL(
        key = "coral", label = "珊瑚",
        lightPrimary = Color(0xFFE8654F), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFFDE0DA), lightOnContainer = Color(0xFF40120B),
        darkPrimary = Color(0xFFFF9E8C), darkOnPrimary = Color(0xFF40120B),
        darkContainer = Color(0xFF5A2318), darkOnContainer = Color(0xFFFFDAD3),
        auraB = Color(0xFFFFA46B), auraC = Color(0xFFF26D9C),
    ),
    PINK(
        key = "pink", label = "樱粉",
        lightPrimary = Color(0xFFD95C8C), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFFBDCE8), lightOnContainer = Color(0xFF3D0E22),
        darkPrimary = Color(0xFFFFA0BF), darkOnPrimary = Color(0xFF3D0E22),
        darkContainer = Color(0xFF5A1C31), darkOnContainer = Color(0xFFFFD9E4),
        auraB = Color(0xFFFFB3C7), auraC = Color(0xFFC58BF0),
    ),
    VIOLET(
        key = "violet", label = "紫罗兰",
        lightPrimary = Color(0xFF7C6BD6), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFE7E3FB), lightOnContainer = Color(0xFF221A4C),
        darkPrimary = Color(0xFFB9ADF2), darkOnPrimary = Color(0xFF221A4C),
        darkContainer = Color(0xFF332A5E), darkOnContainer = Color(0xFFE7E3FB),
        auraB = Color(0xFFB18CF0), auraC = Color(0xFF6BB6F0),
    ),
    BLUE(
        key = "blue", label = "靛蓝",
        lightPrimary = Color(0xFF3E7BD6), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFDEE9FB), lightOnContainer = Color(0xFF0F2440),
        darkPrimary = Color(0xFFA2C2F5), darkOnPrimary = Color(0xFF0F2440),
        darkContainer = Color(0xFF16304F), darkOnContainer = Color(0xFFDEE9FB),
        auraB = Color(0xFF6BA8F0), auraC = Color(0xFF6BD0E0),
    ),
    TEAL(
        key = "teal", label = "青碧",
        lightPrimary = Color(0xFF2FA6B8), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFD7EEF2), lightOnContainer = Color(0xFF06323A),
        darkPrimary = Color(0xFF7FD3DF), darkOnPrimary = Color(0xFF06323A),
        darkContainer = Color(0xFF0D3B44), darkOnContainer = Color(0xFFD7EEF2),
        auraB = Color(0xFF63D6C0), auraC = Color(0xFF6BB6F0),
    ),
    GREEN(
        key = "green", label = "松绿",
        lightPrimary = Color(0xFF4C9A6A), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFDDEFE3), lightOnContainer = Color(0xFF0D2A18),
        darkPrimary = Color(0xFF8FD3AC), darkOnPrimary = Color(0xFF0D2A18),
        darkContainer = Color(0xFF16351F), darkOnContainer = Color(0xFFDDEFE3),
        auraB = Color(0xFFA5D46B), auraC = Color(0xFF63CBB0),
    ),
    LIME(
        key = "lime", label = "青柠",
        lightPrimary = Color(0xFF6C9100), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFEAF2D3), lightOnContainer = Color(0xFF1C2600),
        darkPrimary = Color(0xFFC6F24E), darkOnPrimary = Color(0xFF1C2600),
        darkContainer = Color(0xFF3C4A16), darkOnContainer = Color(0xFFEAF2D3),
        auraB = Color(0xFFD6E86B), auraC = Color(0xFF63CBB0),
    ),
    GRAPHITE(
        key = "graphite", label = "石墨",
        lightPrimary = Color(0xFF6E6459), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFE7E1DA), lightOnContainer = Color(0xFF201A14),
        darkPrimary = Color(0xFFC4B8AB), darkOnPrimary = Color(0xFF201A14),
        darkContainer = Color(0xFF3A322A), darkOnContainer = Color(0xFFEDE6DF),
        auraB = Color(0xFFC9B9A4), auraC = Color(0xFFA8A69E),
    ),

    /**
     * 跟随系统：Android 12+ 取系统动态配色（Material You），低版本回落到中性靛蓝。
     * 默认选项 —— 用户装上 App 不该被硬塞一套橙色。
     */
    SYSTEM(
        key = "system", label = "跟随系统",
        lightPrimary = Color(0xFF4C5FD5), lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFE1E4FF), lightOnContainer = Color(0xFF121A5C),
        darkPrimary = Color(0xFFBCC2FF), darkOnPrimary = Color(0xFF14205F),
        darkContainer = Color(0xFF2B3573), darkOnContainer = Color(0xFFE1E4FF),
        auraB = Color(0xFF8FA2F5), auraC = Color(0xFF7FB2F5),
    ),
    ;

    /** 设置页色卡上显示的颜色 */
    val swatch: Color get() = lightPrimary

    /** 按明暗取当前主色 —— 桌面组件这类拿不到 CompositionLocal 的地方用 */
    fun color(dark: Boolean): Color = if (dark) darkPrimary else lightPrimary

    companion object {
        val default: AccentTheme = SYSTEM

        /**
         * 老版本存的是枚举名（LIME / BLUE / …），新版存 key。
         * 两种都认，认不出来就回落到默认 —— 升级不该让用户的外观设置失效。
         */
        fun of(key: String?): AccentTheme {
            if (key.isNullOrBlank()) return default
            entries.firstOrNull { it.key == key }?.let { return it }
            return entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: default
        }
    }
}

val LocalAccentTheme = staticCompositionLocalOf { AccentTheme.default }

// ============================================================
// 扩展语义色
// ============================================================

data class ExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    /** 运动量（主动作数）—— 国内习惯：涨用红，这里表示「动起来了」，用主色系 */
    val up: Color,
    val cardBorder: Color,
    val chartGrid: Color,
    val mutedSurface: Color,
    /** 演示数据的标识色 */
    val demo: Color,
    val demoContainer: Color,
)

val LightExtended = ExtendedColors(
    // 视觉方向 C 的语义四色（浅色版）：运动=松绿、目标=陶土、饮水=水蓝、警示=莓红
    // 白底上全部 ≥4.5:1，不能再亮，否则 10sp 的小字直接糊掉
    success = Color(0xFF4C9A6A),
    successContainer = Color(0xFFE3F4E8),
    warning = Color(0xFFA85F35),
    warningContainer = Color(0xFFFDF0DC),
    info = Color(0xFF2F7F8F),
    infoContainer = Color(0xFFE4F1F3),
    danger = Color(0xFFB04A54),
    dangerContainer = Color(0xFFFBE9EA),
    up = Color(0xFFC23B35),
    // 描边对白卡 1.3:1 左右：低于 1.2 会「消失」，高于 1.6 就变成线框 UI
    cardBorder = Color(0xFFE6DED4),
    chartGrid = Color(0xFFEAE3DA),
    mutedSurface = Color(0xFFF4EFE8),
    demo = Color(0xFF6B4EE6),
    demoContainer = Color(0xFFEFEBFF),
)

val DarkExtended = ExtendedColors(
    // 视觉方向 C 的语义四色（深色版）：鼠尾草绿 / 陶土 / 水蓝 / 莓红
    // 在墨绿黑 #121915 上对比度 7.9 / 6.3 / 7.9 / 5.2，做 9~10sp 的元信息也读得清
    success = Color(0xFF8FB89A),
    successContainer = Color(0xFF1E2E24),
    warning = Color(0xFFD08A62),
    warningContainer = Color(0xFF33251B),
    info = Color(0xFF74B6C4),
    infoContainer = Color(0xFF16262B),
    danger = Color(0xFFC9737A),
    dangerContainer = Color(0xFF33201F),
    up = Color(0xFFFF8E7E),
    // 中性色统一走冷灰，避免和暖色主色打架
    cardBorder = Color(0xFF2E333B),
    chartGrid = Color(0xFF262A31),
    mutedSurface = Color(0xFF22262C),
    demo = Color(0xFFB9A8FF),
    demoContainer = Color(0xFF2A2440),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtended }

/** 多项运动并排时的配色（图表、堆叠条） */
val ActivityPalette = listOf(
    Color(0xFFFF8A4C),
    Color(0xFF7C6BD6),
    Color(0xFF2FA6B8),
    Color(0xFFE0A020),
    Color(0xFFD96B4A),
    Color(0xFF4C9A6A),
    Color(0xFF3E7BD6),
    Color(0xFFD95C8C),
)

/** 给一项运动挑一个稳定的颜色：同 id 每次都是同一色 */
fun paletteColor(seed: String): Color {
    if (seed.isEmpty()) return ActivityPalette.first()
    val h = seed.fold(7) { acc, ch -> acc * 31 + ch.code }
    return ActivityPalette[(h % ActivityPalette.size + ActivityPalette.size) % ActivityPalette.size]
}

// ============================================================
// 形状 / 字体
// ============================================================

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val base = Typography()

val AppTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 16.sp),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)
