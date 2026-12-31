package com.dongzhang.app.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ReminderSettings
import com.dongzhang.app.reminder.Notify
import com.dongzhang.app.reminder.ReminderScheduler
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.BottomSheet
import com.dongzhang.app.ui.components.Glyph
import com.dongzhang.app.ui.components.GlyphBadge
import com.dongzhang.app.ui.components.GlyphIcon
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.PrimaryButton
import com.dongzhang.app.ui.components.SectionTitle
import com.dongzhang.app.ui.components.Segmented
import com.dongzhang.app.ui.components.SettingRow
import com.dongzhang.app.ui.components.SheetHeader
import com.dongzhang.app.ui.components.SurfaceCard
import com.dongzhang.app.ui.components.Toggle
import com.dongzhang.app.ui.components.WaterReminderSheet
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.ui.theme.DongTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RemindersScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onUnmuteAll: () -> Unit
) {
    val c = DongTheme.colors
    val ctx = LocalContext.current
    val rem = state.settings.reminder
    var sheet by remember { mutableStateOf<String?>(null) }

    // 抽屉一律默认收着。以前从首页「去设定」过来会带 initialSheet 自动弹开，
    // 而那个标记没被消费掉，下次再进提醒中心又自己弹一次，像卡住了。

    // 系统弹过一次「不再询问」之后，再请求权限会立刻被拒（回调 false 且不弹窗）。
    // 那种情况下只能去系统设置页开，所以请求没拿到就直接跳过去，别让用户干点按钮。
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) openNotificationSettings(ctx)
    }

    // 进页面 / 从系统设置页回来时刷新一次：权限和闹钟状态都会变，
    // 不刷新的话刚开完权限，页面还显示着「未开启」
    var diag by remember { mutableStateOf<ReminderScheduler.Diag?>(null) }
    val am = remember { ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager }
    val pm = remember { ctx.getSystemService(Context.POWER_SERVICE) as PowerManager }
    var notifOk by remember { mutableStateOf(Notify.canPost(ctx)) }
    var exactOk by remember {
        mutableStateOf(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true)
    }
    var batteryOk by remember { mutableStateOf(pm.isIgnoringBatteryOptimizations(ctx.packageName)) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    DisposableEffect(lifecycleOwner) {
        val refresh = {
            notifOk = Notify.canPost(ctx)
            exactOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
            batteryOk = pm.isIgnoringBatteryOptimizations(ctx.packageName)
            scope.launch(Dispatchers.IO) {
                val d = ReminderScheduler.snapshot(ctx)
                withContext(Dispatchers.Main) { diag = d }
            }
        }
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        refresh()
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val rate = if (state.settings.fired > 0)
        (state.settings.acted.toFloat() / state.settings.fired * 100).toInt().coerceIn(0, 100) else 0

    // 抽屉开着的时候，返回键只收抽屉，不动页面。
    // 这一页是二级页（栈里有东西），App 那层统一的 handler 会因为 routeStack.size > 1 而启用；
    // 不在这里挡一下的话，按返回键会连页面一起退掉、直接掉回设置页 —— 弹窗像是被跳过去了。
    // BackHandler 是后注册的先响应，写在页面内部，优先级天然高于 App 那层。
    BackHandler(enabled = sheet != null) { sheet = null }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = statusTopInset(), bottom = pageBottomInset(20.dp))
        ) {
            PageHeader("提醒中心", "只在有用的时候打扰你", onBack)

            // 响应率
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.surface)
                    .border(1.dp, c.accent.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Text("响应率", color = c.muted, fontSize = 9.5.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "$rate",
                        color = c.accent,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.2).sp
                    )
                    Text("%", color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp, start = 2.dp))
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (state.settings.fired == 0) "共 0 次"
                        else "共 ${state.settings.fired} 次 · 响应 ${minOf(state.settings.acted, state.settings.fired)} 次",
                        color = c.muted,
                        fontSize = 9.5.sp,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        state.settings.fired == 0 -> "还没有发出过提醒。开着提醒，到点就会有通知。"
                        rate >= 60 -> "响应率不错。连续忽略 3 次会自动静默当天，不会一直烦你。"
                        rate >= 30 -> "有一部分提醒来得不是时候。可以缩短生效时段，或者把间隔调长。"
                        else -> "响应率偏低，说明提醒没帮上忙。建议先把久坐关掉，只留喝水。"
                    },
                    color = c.text2,
                    fontSize = 10.5.sp,
                    lineHeight = 17.sp
                )
            }

            // 三张卡
            Spacer(Modifier.height(12.dp))
            ReminderCard(
                emoji = "🪑",
                title = "久坐提醒",
                sub = if (rem.sedOn) "每 ${rem.sedInterval} 分钟 · 起身即重置"
                else "已关闭 · 默认关闭，需要你主动打开",
                checked = rem.sedOn,
                meta = if (rem.sedOn) listOf(
                    "每 ${rem.sedInterval} 分钟",
                    "${hm(rem.sedFrom)}–${hm(rem.sedTo)}",
                    if (rem.sedWeekdayOnly) "工作日" else "每天",
                    if (rem.sedLunchBreak) "午休不打扰" else "午休照常提醒",
                    "上限 ${rem.sedCap} 次"
                ) else listOf("建议先设 45 分钟", "可随时打开"),
                onToggle = { v -> onUpdate { it.copy(sedOn = v) } },
                onSettings = { sheet = "sed" }
            )
            ReminderCard(
                emoji = "💧",
                title = "喝水提醒",
                sub = when {
                    rem.waterGoal <= 0 -> "先设一个每日目标，设了才会提醒"
                    rem.waterOn -> "按剩余量排期，达标即停"
                    else -> "已关闭"
                },
                checked = rem.waterOn,
                meta = buildList {
                    add(if (rem.waterGoal > 0) "目标 ${rem.waterGoal} ml" else "还没设目标")
                    add("${hm(rem.waterFrom)}–${hm(rem.waterTo)}")
                    if (rem.waterLunchBreak) add("午休不打扰")
                    add("单次 ${rem.waterCup} ml")
                    add("上限 ${rem.waterCap} 次")
                },
                onToggle = { v -> onUpdate { it.copy(waterOn = v) } },
                onSettings = { sheet = "water" }
            )
            ReminderCard(
                emoji = "🌙",
                title = "补记提醒",
                sub = "每天 ${hm(rem.ckinAt)} · 今天还没记才提醒",
                checked = rem.ckinOn,
                meta = listOf(hm(rem.ckinAt), "没记录才发", "可一键补记"),
                onToggle = { v -> onUpdate { it.copy(ckinOn = v) } },
                onSettings = null
            )

            // 现场：现在到底排没排、上一次到点通知发没发出去
            SectionTitle("提醒现场")
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                DiagRow("💧", "喝水", diag?.waterAt ?: 0L, diag?.waterWhy ?: "读取中…")
                DiagRow("🪑", "久坐", diag?.sedAt ?: 0L, diag?.sedWhy ?: "读取中…")
                DiagRow("🌙", "补记", diag?.ckinAt ?: 0L, diag?.ckinWhy ?: "读取中…")
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(c.line)
                )
                val fireAt = diag?.fireAt ?: 0L
                val fireLine = when {
                    fireAt == 0L -> "还没有任何提醒到过点。闹钟一到点，这里就会出现记录。"
                    diag?.fireOk == true -> "上次到点 ${T.md(fireAt)} ${T.hhmm(fireAt)} · 通知已发出"
                    else -> "上次到点 ${T.md(fireAt)} ${T.hhmm(fireAt)} · 通知没发出：" +
                        (diag?.fireMiss?.ifBlank { "原因未知" } ?: "原因未知")
                }
                Text(
                    fireLine,
                    color = if (fireAt > 0 && diag?.fireOk == false) c.amber else c.text2,
                    fontSize = 10.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(vertical = 11.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "「没排上」是排期的问题（时段、目标、上限）；「到点了但没发出」是系统的问题（权限、渠道、省电策略）。" +
                    "两行分开看，才知道该改设置还是改系统。",
                color = c.muted,
                fontSize = 9.5.sp,
                lineHeight = 16.sp
            )

            // 体检
            SectionTitle("提醒体检 · 到点不响多半是这四项")
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
                CheckRow(
                    ok = notifOk,
                    title = "通知权限",
                    hint = "没有它就发不出任何通知",
                    actionText = if (notifOk) "已开启" else "去开启",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifOk) {
                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openNotificationSettings(ctx)
                        }
                    }
                )
                CheckRow(
                    ok = exactOk,
                    title = "精确闹钟",
                    hint = "不开会被系统延迟几分钟到几十分钟",
                    actionText = if (exactOk) "已允许" else "去开启",
                    onClick = { openExactAlarmSettings(ctx) }
                )
                CheckRow(
                    ok = batteryOk,
                    title = "电池优化",
                    hint = "省电策略要设为「无限制」，否则后台闹钟会被杀掉",
                    actionText = if (batteryOk) "已豁免" else "去设置",
                    onClick = { openBatterySettings(ctx) }
                )
                CheckRow(
                    ok = false,
                    title = "自启动（小米等国产系统）",
                    hint = "重启后要能自己恢复提醒，需在系统里允许自启动",
                    actionText = "去查看",
                    onClick = { openAppDetails(ctx) }
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "这四项是安卓上提醒失效的绝大部分原因。App 只能检测状态、不能替你打开，所以做成一眼能看完的体检页。" +
                    "说实话：安卓上没有任何方案能 100% 准时，能做的是把误差压到 1–2 分钟，并让失败看得见。",
                color = c.muted,
                fontSize = 9.5.sp,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(12.dp))
            com.dongzhang.app.ui.components.GhostButton(
                "10 秒后发一条测试通知",
                Modifier.fillMaxWidth()
            ) {
                if (!notifOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                com.dongzhang.app.reminder.ReminderScheduler.testIn(ctx, 10)
                android.widget.Toast
                    .makeText(ctx, "10 秒后会弹一条通知，可以锁屏等一下", android.widget.Toast.LENGTH_SHORT)
                    .show()
            }
            Spacer(Modifier.height(8.dp))
            // 上一条是「闹钟到点→通知」整条链路（10 秒延迟），
            // 这一条跳过闹钟直接发通知，用来区分「闹钟没响」和「通知发不出去」
            com.dongzhang.app.ui.components.GhostButton(
                "立刻发一条喝水通知",
                Modifier.fillMaxWidth()
            ) {
                if (!notifOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return@GhostButton
                }
                val goal = rem.waterGoal.takeIf { it > 0 } ?: 1500
                val ok = Notify.water(ctx, diag?.waterToday ?: 0, goal, rem.waterCup, rem.waterSilent)
                android.widget.Toast.makeText(
                    ctx,
                    if (ok) "已发出，看通知栏"
                    else "没发出去：${Notify.blockReason(ctx) ?: "未知原因"}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "这条测试会真的走一遍闹钟和通知，用来确认系统没把你的提醒吃掉。",
                color = c.muted,
                fontSize = 9.sp
            )

            if (state.settings.fired > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "重置今日静音（被「今天别再提」压住的提醒会恢复）",
                    color = c.accent,
                    fontSize = 10.5.sp,
                    modifier = Modifier.clickable { onUnmuteAll() }
                )
            }
        }

        BottomSheet(visible = sheet == "sed", onDismiss = { sheet = null }) {
            SheetHeader("久坐提醒", "起身即重置计时，不是死板定时器") { sheet = null }
            SettingRow(
                "提醒间隔",
                "久坐的健康阈值一般在 45–60 分钟",
                trailing = {
                    Segmented(
                        listOf("30", "45", "60", "90"),
                        listOf(30, 45, 60, 90).indexOf(rem.sedInterval).coerceAtLeast(0)
                    ) { idx ->
                        onUpdate { it.copy(sedInterval = listOf(30, 45, 60, 90)[idx]) }
                    }
                }
            )
            SettingRow("生效时段", trailing = {
                TimeRangeStepper(rem.sedFrom, rem.sedTo) { from, to ->
                    onUpdate { it.copy(sedFrom = from, sedTo = to) }
                }
            })
            SettingRow("生效日", trailing = {
                // 只有「工作日 / 每天」两档：原来的「周末」实际等于「每天」，文案和行为对不上
                Segmented(
                    listOf("工作日", "每天"),
                    if (rem.sedWeekdayOnly) 0 else 1
                ) { idx ->
                    onUpdate { it.copy(sedWeekdayOnly = idx == 0) }
                }
            })
            SettingRow(
                "午休静音", "12:30–13:30 不提醒，午睡起来后重新开始计时",
                trailing = { Toggle(rem.sedLunchBreak) { v -> onUpdate { it.copy(sedLunchBreak = v) } } }
            )
            SettingRow(
                "每日上限",
                trailing = {
                    Segmented(listOf("4", "6", "8"), when (rem.sedCap) {
                        4 -> 0; 6 -> 1; else -> 2
                    }) { idx -> onUpdate { it.copy(sedCap = listOf(4, 6, 8)[idx]) } }
                }
            )
            SettingRow(
                "静音模式", "打开后只振动不响铃。开会时用，平时建议关着",
                trailing = { Toggle(rem.sedSilent) { v -> onUpdate { it.copy(sedSilent = v) } } }
            )
            Spacer(Modifier.height(6.dp))
            PrimaryButton("完成") { sheet = null }
            Spacer(Modifier.height(8.dp))
            Text(
                "通知会带三个动作：起来了 / 再坐 10 分钟 / 今天不提醒。有「再坐 10 分钟」这一档，你才不会去关总开关。",
                color = c.muted,
                fontSize = 9.5.sp,
                lineHeight = 16.sp
            )
        }

        WaterReminderSheet(
            visible = sheet == "water",
            rem = rem,
            onUpdate = onUpdate,
            onDismiss = { sheet = null }
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ReminderCard(
    emoji: String,
    title: String,
    sub: String,
    checked: Boolean,
    meta: List<String>,
    onToggle: (Boolean) -> Unit,
    onSettings: (() -> Unit)?
) {
    val c = DongTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(17.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(c.surface2),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 15.sp) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Text(sub, color = c.muted, fontSize = 9.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(8.dp))
            Toggle(checked, onToggle)
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            meta.forEach { m ->
                Text(
                    m,
                    color = c.text2,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.surface2)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
        if (onSettings != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "调整设置 ›",
                color = c.muted,
                fontSize = 10.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSettings() }
                    .padding(top = 2.dp)
            )
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun CheckRow(
    ok: Boolean,
    title: String,
    hint: String,
    actionText: String,
    onClick: () -> Unit
) {
    val c = DongTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ✓ / ! 用几何路径画，不靠 offset 修字体偏移
        GlyphBadge(
            glyph = if (ok) Glyph.Check else Glyph.Bang,
            size = 16.dp,
            bg = if (ok) c.accentSoft else c.amber.copy(alpha = 0.16f),
            fg = if (ok) c.accent else c.amber
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text2, fontSize = 12.sp)
            Text(hint, color = c.muted, fontSize = 9.sp)
        }
        Text(
            actionText,
            color = if (ok) c.muted else c.accent,
            fontSize = 10.sp,
            fontWeight = if (ok) FontWeight.Normal else FontWeight.Bold
        )
    }
}

@Composable
private fun TimeRangeStepper(from: Int, to: Int, onChange: (Int, Int) -> Unit) {
    val c = DongTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepValue(hm(from)) { delta -> onChange((from + delta).coerceIn(0, to - 60), to) }
        Text("–", color = c.muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 5.dp))
        StepValue(hm(to)) { delta -> onChange(from, (to + delta).coerceIn(from + 60, 24 * 60)) }
    }
}

@Composable
private fun StepValue(text: String, onStep: (Int) -> Unit) {
    val c = DongTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)
                .clickable { onStep(-30) },
            contentAlignment = Alignment.Center
        ) { GlyphIcon(Glyph.Back, c.muted, Modifier.size(11.dp), strokeRatio = 0.16f) }
        Text(
            text,
            color = c.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 5.dp)
        )
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)
                .clickable { onStep(30) },
            contentAlignment = Alignment.Center
        ) { GlyphIcon(Glyph.Forward, c.muted, Modifier.size(11.dp), strokeRatio = 0.16f) }
    }
}

/** 一行现场：排在什么时候；没排就说清为什么不排 */
@Composable
private fun DiagRow(emoji: String, title: String, at: Long, why: String) {
    val c = DongTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 13.sp)
        Spacer(Modifier.width(9.dp))
        Text(title, color = c.text2, fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            if (at > 0L) "${dayWord(at)} ${T.hhmm(at)}" else why,
            color = if (at > 0L) c.accent else c.muted,
            fontSize = 10.5.sp,
            fontWeight = if (at > 0L) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

private fun dayWord(at: Long): String {
    val today = T.startOfDay(System.currentTimeMillis())
    return when {
        at < today + 86_400_000L -> "今天"
        at < today + 2 * 86_400_000L -> "明天"
        else -> T.md(at)
    }
}

private fun hm(minutes: Int): String = String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

private fun openNotificationSettings(ctx: Context) {
    val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { ctx.startActivity(i) }
}

private fun openExactAlarmSettings(ctx: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val i = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${ctx.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(i) }.onFailure { openAppDetails(ctx) }
    } else {
        openAppDetails(ctx)
    }
}

private fun openBatterySettings(ctx: Context) {
    val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:${ctx.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { ctx.startActivity(i) }.onFailure { openAppDetails(ctx) }
}

private fun openAppDetails(ctx: Context) {
    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${ctx.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { ctx.startActivity(i) }
}
