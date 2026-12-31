package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.ColorDot
import com.dongzhang.app.ui.components.GlassBackButton
import com.dongzhang.app.ui.components.GlassTopBar
import com.dongzhang.app.ui.components.SectionHeader
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.topBarInset
import com.dongzhang.app.ui.theme.AccentTheme
import com.dongzhang.app.ui.theme.LocalExtendedColors
import com.dongzhang.app.ui.theme.ThemeMode
import com.dongzhang.app.ui.theme.isDarkSurface

/**
 * 外观：显示模式 + 主题色。
 *
 * 主题色只改主色那一组，中性底色始终是同一套暖白 / 冷灰 ——
 * 换色只换「高光的颜色」，不会换出一屏不认识的界面。
 */
@Composable
fun AppearanceScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onMode: (ThemeMode) -> Unit,
    onAccent: (AccentTheme) -> Unit
) {
    val app = state.settings.appearance
    val ext = LocalExtendedColors.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = pageBottomInset())
        ) {
            item { Spacer(Modifier.height(topBarInset())) }

            item { SectionHeader(title = "显示模式") }
            item {
                AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    ThemeMode.entries.forEachIndexed { i, m ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onMode(m) }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    m.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    m.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (m == app.mode) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .border(
                                        if (m == app.mode) 1.dp else 1.5.dp,
                                        if (m == app.mode) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (m == app.mode) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        if (i != ThemeMode.entries.lastIndex) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(ext.cardBorder.copy(alpha = 0.7f))
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "主题色",
                    subtitle = "「跟随系统」在 Android 12+ 会取壁纸配色"
                )
            }
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        AccentTheme.entries.chunked(4).forEach { rowItems ->
                            Row(Modifier.fillMaxWidth()) {
                                rowItems.forEach { a ->
                                    AccentSwatch(
                                        accent = a,
                                        selected = a == app.accent,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onAccent(a) }
                                    )
                                }
                                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            item { SectionHeader(title = "预览") }
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "强调色",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "进度条、按钮、图表都用它",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "800 次",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ext.chartGrid)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.62f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "主题色只影响强调部分，不改背景和文字，任何配色下对比度都够。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        GlassTopBar(
            title = "外观",
            subtitle = "${app.mode.label} · ${app.accent.label}",
            leading = { GlassBackButton(onBack) }
        )
    }
}

@Composable
private fun AccentSwatch(
    accent: AccentTheme,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val dark = isDarkSurface()
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ColorDot(
            color = if (dark) accent.darkPrimary else accent.lightPrimary,
            selected = selected,
            size = 38
        )
        Spacer(Modifier.height(6.dp))
        Text(
            accent.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
