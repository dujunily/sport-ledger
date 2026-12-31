package com.dongzhang.app.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.ui.components.BottomSheet
import com.dongzhang.app.ui.components.GlyphText
import com.dongzhang.app.ui.components.SheetHeader
import com.dongzhang.app.ui.theme.DongTheme
import com.dongzhang.app.widget.WidgetPin
import com.dongzhang.app.widget.WidgetPrefs
import com.dongzhang.app.widget.WidgetPreview
import com.dongzhang.app.widget.WidgetSteps
import com.dongzhang.app.widget.Widgets
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 一个组件最多能放几格：宽度够是 4 列 × 2 行 */
private const val MAX_PICKS = 8

/**
 * 桌面组件入口。Android 8 起可以直接「钉」一个组件到桌面；
 * 小米桌面不支持时会退化成提示用户长按桌面添加。
 *
 * 「记一笔」的格子归用户自己管：放哪几个运动、每点一次加多少，都在这里配。
 */
@Composable
fun WidgetSheet(
    visible: Boolean,
    activities: List<ActivityDef>,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val c = DongTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val supported = WidgetPin.supported(ctx)

    // 组件清单从系统注册的 provider 读：名字、尺寸都和桌面上真能加到的一致
    val items = remember(visible) { WidgetPin.items(ctx) }

    // 空 = 自动排（近 30 天记得最多的在前）
    var picks by remember(visible) { mutableStateOf(WidgetPrefs.picks(ctx)) }
    // 步长的本地镜像，改完要立刻重绘药丸
    var steps by remember(visible) { mutableStateOf<Map<String, Double>>(emptyMap()) }
    // 运动库有二三十项，默认收起来，免得一进来就是一条长列表
    var expand by remember(visible) { mutableStateOf(false) }
    var rev by remember { mutableIntStateOf(0) }

    fun stepOf(a: ActivityDef): Double = steps[a.id] ?: WidgetPrefs.step(ctx, a.id, a.defaultUnit)

    fun push() {
        rev++
        Widgets.refreshAll(ctx)
    }

    fun toggle(a: ActivityDef) {
        val next = if (picks.contains(a.id)) picks - a.id else picks + a.id
        if (next.size > MAX_PICKS) {
            onToast("最多 $MAX_PICKS 个，先取消一个再选")
            return
        }
        picks = next
        WidgetPrefs.setPicks(ctx, next)
        push()
    }

    fun cycleStep(a: ActivityDef) {
        val v = WidgetSteps.next(a.defaultUnit, stepOf(a))
        WidgetPrefs.setStep(ctx, a.id, v)
        steps = steps + (a.id to v)
        push()
    }

    // 喝水有独立组件，其他习惯（睡眠）也能当格子用
    val pool = remember(activities) { activities.filter { it.id != "water" && !it.archived } }

    BottomSheet(visible = visible, onDismiss = onDismiss) {
        SheetHeader(
            title = "桌面组件",
            sub = "点格子直接落库，不用进 App",
            onClose = onDismiss
        )

        Spacer(Modifier.height(10.dp))

        // 真实尺寸渲染，所见即在桌面上的样子。尺寸和标题都跟着 provider 走
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEachIndexed { i, item ->
                if (i > 0) Spacer(Modifier.height(6.dp))
                PreviewLabel("${item.title} · ${item.sizeLabel}")
                WidgetPreview(
                    item.cls,
                    item.minW.coerceAtMost(260),
                    item.minH,
                    rev
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surface2)
                        .padding(start = 13.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            item.desc,
                            color = c.muted,
                            fontSize = 9.5.sp,
                            lineHeight = 14.sp,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.accentSoft)
                            .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable {
                                val before = WidgetPin.placed(ctx, item.cls)
                                val ok = WidgetPin.request(ctx, item.cls)
                                scope.launch {
                                    // 小米桌面不弹确认框，直接落桌面；给它一点时间再回读
                                    var after = before
                                    var i = 0
                                    while (i < 12 && after <= before) {
                                        delay(250)
                                        after = WidgetPin.placed(ctx, item.cls)
                                        i++
                                    }
                                    onToast(
                                        when {
                                            after > before -> "已在桌面第 ${after} 个位置上，退出 App 就能看到"
                                            ok && supported -> "桌面没接住请求，长按桌面空白 → 小部件 → 全部应用 → 安卓小部件"
                                            supported -> "桌面没响应，长按桌面空白 → 小部件 → 全部应用 → 安卓小部件"
                                            else -> "这台桌面不支持主动添加，长按桌面空白 → 小部件 里手动加"
                                        }
                                    )
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Text(
                            "添加到桌面",
                            color = c.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // ---------------- 格子配置 ----------------
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.surface2)
                .clickable { expand = !expand }
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "「记一笔」的格子",
                    color = c.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (picks.isEmpty()) "按最近 30 天记得最多的自动排"
                    else "已选 ${picks.size} 个 · 顺序就是点选的先后",
                    color = c.muted,
                    fontSize = 9.5.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Text(
                if (expand) "收起 ⌃" else "去挑格子 ›",
                color = c.accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (expand) {
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "点一行选中或取消；右边的「+10」是每点一次记多少，点它能换。",
                    color = c.muted,
                    fontSize = 9.5.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                if (picks.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(c.surface2)
                            .border(1.dp, c.line, RoundedCornerShape(9.dp))
                            .clickable {
                                picks = emptyList()
                                WidgetPrefs.resetPicks(ctx)
                                push()
                                onToast("格子已交回自动排")
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("恢复自动", color = c.text2, fontSize = 10.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                pool.forEach { a ->
                    val idx = picks.indexOf(a.id)
                    val on = idx >= 0
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) c.accentSoft else c.surface2)
                            .border(
                                1.dp,
                                if (on) c.accent.copy(alpha = 0.45f) else c.line,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { toggle(a) }
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(if (on) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                                .border(1.dp, if (on) c.accent else c.line2, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            // 序号用几何居中的文字：关掉字体的上下留白，行高收成字号，
                            // 否则「1」会整体偏下、左右也不对称
                            if (on) {
                                GlyphText(
                                    text = "${idx + 1}",
                                    color = c.onAccent,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Spacer(Modifier.width(9.dp))
                        Text(a.icon, fontSize = 14.sp)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            a.name,
                            color = if (on) c.text else c.text2,
                            fontSize = 12.5.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                        Text(
                            " ${a.defaultUnit}",
                            color = c.muted,
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                        Spacer(Modifier.weight(1f))
                        StepPill(
                            text = WidgetSteps.short(stepOf(a)),
                            on = on
                        ) { cycleStep(a) }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Tip("点格子 = 直接记一次，按右边的步长加。投篮点一下 +10 次，连点两下就是 20 次。")
            Tip("要填任意数字（比如「投篮 47 次」）或者改日期，点组件左上角「记一笔」进 App。")
            Tip("记错了？点组件右上角「今日 N 笔 ›」，今天的记录都在里面，点一条就能改或删。")
            Tip("「最近」三行是今天/昨天/前天，点某一行看那天的记录，看完还能补记一笔。")
            Tip("格子最多 8 个；组件拉窄了只显示前 4 个。")
        }

        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "小米 / HyperOS 手动添加路径：长按桌面空白 → 小部件 → 全部应用 → 拉到最底「安卓小部件」→ 动账。",
                color = c.text2,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
            Text(
                "澎湃把「小米小部件」和「安卓原生组件」分成两个池子。小米小部件要接入小米的规范并过审上架才能进「小部件中心」，自用 App 走的是原生组件这条路，功能完全一样。",
                color = c.muted,
                fontSize = 9.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun StepPill(text: String, on: Boolean, onClick: () -> Unit) {
    val c = DongTheme.colors
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (on) c.accent else c.surface3)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text,
            color = if (on) c.onAccent else c.text2,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PreviewLabel(text: String) {
    val c = DongTheme.colors
    Text(
        text,
        color = c.muted,
        fontSize = 9.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 2.dp)
    )
}

@Composable
private fun Tip(text: String) {
    val c = DongTheme.colors
    Row(verticalAlignment = Alignment.Top) {
        Text("·", color = c.accent, fontSize = 10.sp, modifier = Modifier.padding(end = 6.dp))
        Text(text, color = c.text2, fontSize = 10.sp, lineHeight = 15.sp)
    }
}
