package com.dongzhang.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.dongzhang.app.WidgetLink
import com.dongzhang.app.core.Fmt
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.ui.components.AuroraBackground
import com.dongzhang.app.ui.components.GlassNavAction
import com.dongzhang.app.ui.components.GlassNavBar
import com.dongzhang.app.ui.components.NavMark
import com.dongzhang.app.ui.components.GlassNavItem
import com.dongzhang.app.ui.screens.ActivitiesScreen
import com.dongzhang.app.ui.screens.AppearanceScreen
import com.dongzhang.app.ui.screens.BoardScreen
import com.dongzhang.app.ui.screens.BodyScreen
import com.dongzhang.app.ui.screens.DataSourceScreen
import com.dongzhang.app.ui.screens.MeScreen
import com.dongzhang.app.ui.screens.RecordScreen
import com.dongzhang.app.ui.screens.RecordsScreen
import com.dongzhang.app.ui.screens.RemindersScreen
import com.dongzhang.app.ui.screens.AboutScreen
import com.dongzhang.app.ui.screens.SettingsScreen
import com.dongzhang.app.ui.screens.SyncDetailScreen
import com.dongzhang.app.ui.screens.SyncScreen
import com.dongzhang.app.ui.screens.TrendScreen
import com.dongzhang.app.ui.screens.WaterLogScreen
import com.dongzhang.app.ui.screens.WaterSettingsScreen
import com.dongzhang.app.ui.sheets.ActivityEditorSheet
import com.dongzhang.app.ui.sheets.ActivityPickerSheet
import com.dongzhang.app.ui.sheets.AddLogSheet
import com.dongzhang.app.ui.sheets.BodyGoalSheet
import com.dongzhang.app.ui.sheets.DaySheet
import com.dongzhang.app.ui.sheets.GoalEditorSheet
import com.dongzhang.app.ui.sheets.HeightSheet
import com.dongzhang.app.ui.sheets.WeightSheet
import com.dongzhang.app.ui.sheets.WidgetSheet
import com.dongzhang.app.update.ApkInstaller
import com.dongzhang.app.ui.theme.DongzhangTheme
import kotlinx.coroutines.delay

@Composable
fun AppRoot(vm: AppViewModel, link: WidgetLink? = null, onLinkDone: () -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val appearance = state.settings.appearance
    DongzhangTheme(mode = appearance.mode, accent = appearance.accent) {
        AppContent(vm, state, link, onLinkDone)
    }
}

@Composable
private fun AppContent(
    vm: AppViewModel,
    state: AppUiState,
    link: WidgetLink? = null,
    onLinkDone: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val syncUi by vm.syncUi.collectAsStateWithLifecycle()
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
    val syncLogs by vm.syncLogs.collectAsStateWithLifecycle(initialValue = emptyList())

    // 回到前台时拉一次同步：刚同步过且本地没改动会自己跳过，不会白跑一趟网络
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) vm.onForeground()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // 三个主 tab：记录 / 看板 / 我的。二级页走 route
    var tab by rememberSaveable { mutableStateOf("record") }
    /**
     * 二级页的**返回栈**，用「/」拼成一个字符串存（这样 rememberSaveable
     * 不用为 List 单独写 Saver，页面名里也不可能出现「/」）。
     *
     * 以前只有一个 route 字符串，back() 一律弹回「我的」：
     * 设置 → 提醒中心 → 返回，人直接掉回我的页，得再点一次齿轮才回得去设置。
     */
    var routeStackRaw by rememberSaveable { mutableStateOf("main") }
    // 读一次就拆一次。routeStackRaw 是 State，它一变这里就跟着重算，不用自己同步
    val routeStack: List<String> = routeStackRaw.split("/")
    val route: String = routeStack.last()
    fun goTo(r: String) {
        routeStackRaw = if (routeStackRaw.isEmpty()) r else "$routeStackRaw/$r"
    }
    fun goHome() {
        routeStackRaw = "main"
    }
    fun popRoute() {
        val s = routeStackRaw.split("/")
        routeStackRaw = if (s.size > 1) s.dropLast(1).joinToString("/") else "main"
    }
    // 从看板点进某项运动的趋势，返回时由栈退一格回到看板（不用额外记标记：
    // 看板是当前 tab，退到 main 之后 tab 还是 board，自然就落在看板上）
    var trendActivity by remember { mutableStateOf<String?>(null) }

    var showAdd by remember { mutableStateOf(false) }
    var addPreset by remember { mutableStateOf<String?>(null) }
    var addDay by remember { mutableStateOf<Long?>(null) }
    var showDay by remember { mutableStateOf<Long?>(null) }
    var editingLog by remember { mutableStateOf<LogEntry?>(null) }
    var showActivity by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<ActivityDef?>(null) }
    var goalActivity by remember { mutableStateOf<ActivityDef?>(null) }
    var showGoalPicker by remember { mutableStateOf(false) }
    var showWeight by remember { mutableStateOf(false) }
    var showHeight by remember { mutableStateOf(false) }
    var showBodyGoal by remember { mutableStateOf(false) }
    var showWidgets by remember { mutableStateOf(false) }

    var toast by remember { mutableStateOf<ToastMsg?>(null) }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(if (toast?.action != null) 3600 else 2200)
            toast = null
        }
    }

    fun showToast(msg: String) {
        toast = ToastMsg(msg)
    }

    /**
     * 返回键落在二级页上：从栈里退一格。
     * 设置 → 提醒中心 → 返回，落在设置上，不是直接弹回「我的」。
     *
     * 栈里只剩主界面时这个方法不会被调用（handler 那时不启用），
     * 返回键直接交给系统退出 App。
     */
    fun back() {
        popRoute()
        trendActivity = null
    }

    // 组件点进来：要么直接记一笔，要么看某天的记录
    LaunchedEffect(link) {
        when (link) {
            is WidgetLink.Add -> {
                tab = "record"
                goHome()
                editingLog = null
                addDay = null
                addPreset = link.activityId
                showAdd = true
                onLinkDone()
            }
            is WidgetLink.New -> {
                tab = "record"
                goHome()
                editingLog = null
                addDay = null
                addPreset = null
                showAdd = true
                onLinkDone()
            }
            is WidgetLink.Day -> {
                tab = "record"
                goHome()
                showDay = link.dayStart
                onLinkDone()
            }
            null -> Unit
        }
    }

    // ── 返回键只有一个入口，优先级在这里写死 ──
    // 之前是三个 BackHandler 各管一摊，而 OnBackPressedDispatcher 是**后注册的先响应**，
    // 于是写在最后的那条 `route != "main"` 抢在弹窗前面：
    // 在「我的」页（tab != record）打开记一笔，按返回键直接把页面弹走，弹窗纹丝不动。
    // 合成一个 handler，从上往下逐层收，就不存在谁抢谁的问题。
    val sheetOpen = showAdd || showActivity || goalActivity != null || showGoalPicker ||
        showWeight || showBodyGoal || showHeight || showWidgets
    val dayOpen = showDay != null
    // 底部三个 tab 是**平级切换，不是往下钻一层**，所以 tab 不进返回栈、也不参与返回键。
    // 曾经把 `tab != "record"` 塞进 enabled，想着「非首页按返回先回首页」，结果是：
    // 进 App 在记录页 → 点底栏切到看板 → 按返回，人又被扔回记录页，像被拽回去一样；
    // 而 handler 还把这次返回吞掉了，App 反倒退不出去。现在站在主界面上按返回就是退出，
    // 跟系统行为一致。只有二级页（栈里有东西）才会被拦下来退一格。
    BackHandler(enabled = sheetOpen || dayOpen || routeStack.size > 1) {
        when {
            // 目标那条线有两层弹窗（选运动 → 填目标），从里往外收，别一下全关掉。
            // 正常流程里选完运动就已经把 picker 关了，这层只是兜底——
            // 哪天改成两层并存，返回键也能一层一层退出来
            goalActivity != null -> goalActivity = null
            showGoalPicker -> showGoalPicker = false
            sheetOpen -> {
                showAdd = false
                showActivity = false
                showWeight = false
                showBodyGoal = false
                showHeight = false
                showWidgets = false
            }
            dayOpen -> showDay = null
            else -> back()
        }
    }

    Box(Modifier.fillMaxSize()) {
        // 极光底：所有玻璃卡片的「透光来源」，缺了它界面就是一块死灰
        AuroraBackground()

        when (route) {
            "main" -> when (tab) {
                "board" -> BoardScreen(
                    state = state,
                    onOpenTrend = { id ->
                        trendActivity = id
                        goTo("trend")
                    },
                    onOpenDay = { day -> showDay = day },
                    onOpenDataSource = { goTo("datasource") }
                )
                "me" -> MeScreen(
                    state = state,
                    onOpenBody = { goTo("body") },
                    onAddWeight = { showWeight = true },
                    onEditBodyGoal = { showBodyGoal = true },
                    onEditGoal = { goalActivity = it },
                    onAddGoal = { showGoalPicker = true },
                    onEditActivity = { editingActivity = it; showActivity = true },
                    onAddActivity = { editingActivity = null; showActivity = true },
                    onOpenAllActivities = { goTo("activities") },
                    onOpenSync = { goTo("sync") },
                    syncStatus = syncStatus,
                    // 填了账号就算「已配置」：状态胶囊要能早点露出来，
                    // 别等第一次同步成功才出现——那样用户根本不知道有同步这回事
                    syncConfigured = state.settings.syncUser.isNotBlank() &&
                        state.settings.syncPass.isNotBlank(),
                    onOpenSettings = { goTo("settings") },
                    onOpenDataSource = { goTo("datasource") },
                    onEditHeight = { showHeight = true }
                )
                else -> RecordScreen(
                    state = state,
                    onOpenBoard = { tab = "board" },
                    onOpenAdd = { addPreset = null; editingLog = null; showAdd = true },
                    onOpenForm = { id ->
                        editingLog = null
                        addPreset = id
                        showAdd = true
                    },
                    onAddWater = { ml ->
                        vm.addWater(ml)
                        showToast(if (state.isDemo) "已记 $ml ml（演示数据）" else "已记 $ml ml")
                    },
                    onEditLog = { l -> addPreset = null; editingLog = l; showAdd = true },
                    onOpenBody = { goTo("body") },
                    onOpenDataSource = { goTo("datasource") },
                    // 喝水有自己的一页，不再往提醒中心里跳
                    onSetWaterGoal = { goTo("watersettings") },
                    onOpenAllRecords = { goTo("records") },
                    onOpenWaterLogs = { goTo("waterlogs") },
                    // 日期条点某天 → 复用看板那套 DaySheet，能直接看到并补记那天的记录
                    onOpenDay = { day -> showDay = day },
                    onTryDemo = {
                        vm.setDemoEnabled(true)
                        showToast("已切到演示数据，随时能切回来")
                    }
                )
            }
            "trend" -> TrendScreen(
                state = state,
                initialActivityId = trendActivity,
                onBack = { back() }
            )
            "board" -> BoardScreen(
                state = state,
                onOpenTrend = { id ->
                    trendActivity = id
                    goTo("trend")
                },
                onOpenDay = { day -> showDay = day },
                onOpenDataSource = { goTo("datasource") }
            )
            "records" -> RecordsScreen(
                state = state,
                onBack = { back() },
                onEdit = { l -> editingLog = l; showAdd = true }
            )
            "waterlogs" -> WaterLogScreen(
                state = state,
                onBack = { back() },
                onEdit = { l -> editingLog = l; showAdd = true }
            )
            "body" -> BodyScreen(
                state = state,
                onBack = { back() },
                onRecordWeight = { showWeight = true },
                onEditGoal = { showBodyGoal = true }
            )
            "reminders" -> RemindersScreen(
                state = state,
                onBack = { back() },
                onUpdate = { vm.updateReminder(it) },
                onUnmuteAll = { vm.unmuteAll(); showToast("已恢复今日提醒") }
            )
            "watersettings" -> WaterSettingsScreen(
                state = state,
                onBack = { back() },
                onUpdate = { vm.updateReminder(it) },
                onOpenLogs = { goTo("waterlogs") }
            )
            "appearance" -> AppearanceScreen(
                state = state,
                onBack = { back() },
                onMode = { vm.setThemeMode(it) },
                onAccent = { vm.setAccent(it) }
            )
            "settings" -> SettingsScreen(
                state = state,
                onBack = { back() },
                onOpenReminders = { goTo("reminders") },
                onOpenAppearance = { goTo("appearance") },
                onOpenWidgets = { showWidgets = true },
                onOpenSync = { goTo("sync") },
                onOpenDataSource = { goTo("datasource") },
                onOpenAbout = { goTo("about") }
            )
            "datasource" -> DataSourceScreen(
                state = state,
                onBack = { back() },
                onToggleDemo = { vm.setDemoEnabled(it) },
                onResetDemo = { vm.resetDemoData(); showToast("演示数据已重置") },
                onClearMine = { vm.clearMyLogs(); showToast("已清空记录，从今天重新开始") }
            )
            "sync" -> SyncScreen(
                state = state,
                syncUi = syncUi,
                syncStatus = syncStatus,
                onBack = { back() },
                onSaveAccount = { user, pass, phone -> vm.saveSyncAccount(user, pass, phone) },
                onSavePhone = { vm.setSyncPhone(it); showToast("手机名称已改为 $it") },
                onSyncNow = { vm.syncNow() },
                onSetWifiOnly = { vm.setSyncWifiOnly(it) },
                onSetBackupEncryption = { on, pass -> vm.setBackupEncryption(on, pass) },
                onOpenSyncDetail = { goTo("syncdetail") },
                onExport = {
                    vm.exportJson { path ->
                        showToast(if (path != null) "已导出到 $path" else "导出失败，检查存储权限")
                    }
                },
                onSignOut = { vm.signOutSync() },
            )
            "about" -> AboutScreen(
                syncUi = syncUi,
                configured = state.settings.syncOn &&
                    state.settings.syncUser.isNotBlank() &&
                    state.settings.syncPass.isNotBlank(),
                onBack = { back() },
                onCheckUpdate = { vm.checkUpdate() },
                onInstallUpdate = { vm.installUpdate(it) },
                onPublishUpdate = { vm.publishUpdate(it); showToast("已发布到云端") },
                onRefreshPermission = { vm.refreshInstallPermission() },
                onOpenInstallPermission = { openInstallPermission(ctx) },
            )
            "syncdetail" -> SyncDetailScreen(
                state = state,
                syncStatus = syncStatus,
                logs = syncLogs,
                onBack = { back() },
                onSyncNow = { vm.syncNow() },
            )
            "activities" -> ActivitiesScreen(
                state = state,
                onBack = { back() },
                onEdit = { a -> editingActivity = a; showActivity = true },
                onAdd = { editingActivity = null; showActivity = true },
                onReorder = {
                    vm.reorderActivities(it)
                    showToast("顺序已保存")
                }
            )
        }

        // 悬浮玻璃导航：三个 tab + 中央独立的「记一笔」动作球
        if (route == "main") {
            GlassNavBar(
                items = listOf(
                    GlassNavItem("record", "记录", Icons.Rounded.Bolt, NavMark.Dot),
                    GlassNavItem("board", "看板", Icons.Rounded.BarChart, NavMark.Square),
                    GlassNavItem("me", "我的", Icons.Rounded.Person, NavMark.Ring),
                ),
                currentRoute = tab,
                onSelect = { tab = it },
                action = GlassNavAction("记一笔", Icons.Rounded.Add) {
                    addPreset = null
                    addDay = null
                    editingLog = null
                    showAdd = true
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // ---------- 抽屉 ----------
        AddLogSheet(
            visible = showAdd,
            state = state,
            editing = editingLog,
            presetActivityId = addPreset,
            presetDay = addDay,
            onDismiss = {
                showAdd = false
                addPreset = null
                addDay = null
                editingLog = null
            },
            onSave = { id, v, unit, at, note ->
                vm.addLog(id, v, unit, at, note)
                showToast("已记录 ${Fmt.v(v)} $unit")
            },
            onUpdate = { vm.updateLog(it); showToast("已更新") },
            onDelete = { vm.deleteLog(it); showToast("已删除") },
            onNewActivity = {
                showAdd = false
                editingActivity = null
                showActivity = true
            }
        )

        DaySheet(
            visible = showDay != null,
            state = state,
            dayStart = showDay ?: 0L,
            onDismiss = { showDay = null },
            onAddHere = { day ->
                showDay = null
                editingLog = null
                addPreset = null
                addDay = day
                showAdd = true
            },
            onEdit = { log ->
                showDay = null
                addPreset = null
                addDay = null
                editingLog = log
                showAdd = true
            }
        )

        ActivityEditorSheet(
            visible = showActivity,
            editing = editingActivity,
            onDismiss = { showActivity = false },
            onSave = { name, emoji, unit, extra, kind ->
                vm.addActivity(name, emoji, unit, extra, kind)
                showToast("已创建「$name」")
            },
            onUpdate = { vm.updateActivity(it); showToast("已保存") },
            onDelete = { vm.deleteActivity(it); showToast("已删除该项运动") }
        )

        ActivityPickerSheet(
            visible = showGoalPicker,
            title = "给哪项运动设目标",
            subtitle = "已设过的会标出来，点进去可以改",
            activities = state.activities,
            goals = state.goals,
            waterId = state.waterId,
            onDismiss = { showGoalPicker = false },
            onPick = { showGoalPicker = false; goalActivity = it }
        )

        GoalEditorSheet(
            visible = goalActivity != null,
            activity = goalActivity,
            // 这项运动在三个周期下的目标都传进去：每日 / 每周 / 每月各自独立
            goals = goalActivity?.let { state.goals[it.id] } ?: emptyList(),
            waterId = state.waterId,
            activities = state.activities,
            onSwitch = { goalActivity = it },
            onDismiss = { goalActivity = null },
            onSave = { target, unit, period, metric ->
                val a = goalActivity ?: return@GoalEditorSheet
                vm.setGoal(a.id, metric, target, unit, period)
                showToast("${if (period == "day") "每日" else if (period == "month") "每月" else "每周"}目标已保存")
            },
            onRemove = { period ->
                goalActivity?.let { vm.removeGoal(it.id, period) }
                showToast("目标已删除")
            }
        )

        WeightSheet(
            visible = showWeight,
            lastWeight = state.weight,
            onDismiss = { showWeight = false },
            onSave = { kg, ref ->
                vm.addWeight(kg, ref)
                showToast(if (ref) "已记录参考值 ${Fmt.v(kg)} kg" else "已记录 ${Fmt.v(kg)} kg")
            }
        )

        BodyGoalSheet(
            visible = showBodyGoal,
            current = state.weight,
            first = state.metrics
                .filter { it.kind == "weight" && !it.reference }
                .minByOrNull { it.at }?.value,
            goal = state.bodyGoal,
            onDismiss = { showBodyGoal = false },
            onSave = { start, target ->
                vm.setBodyGoal(start, target)
                showToast("体重目标已保存")
            },
            onRemove = {
                vm.setBodyGoal(0.0, 0.0)
                showToast("体重目标已删除")
            }
        )

        HeightSheet(
            visible = showHeight,
            current = state.height,
            onDismiss = { showHeight = false },
            onSave = { cm ->
                vm.setHeight(cm)
                showToast("身高已设为 ${Fmt.v(cm)} cm")
            }
        )

        WidgetSheet(
            visible = showWidgets,
            activities = state.activities,
            onDismiss = { showWidgets = false },
            onToast = { showToast(it) }
        )

        // ---------- Toast ----------
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                Modifier
                    .navigationBarsPadding()
                    .padding(bottom = if (route == "main") 96.dp else 26.dp, start = 32.dp, end = 32.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE62A2C33))
                    .padding(
                        start = 16.dp,
                        end = if (toast?.action != null) 8.dp else 16.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        toast?.text ?: "",
                        color = Color(0xFFF6F6F7),
                        fontSize = 12.5.sp,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    val msg = toast
                    if (msg?.action != null) {
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    msg.onAction?.invoke()
                                    toast = null
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                msg.action,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * 底部浮出来的一条提示。带 action 时右边多一个可点的按钮。
 */
private data class ToastMsg(
    val text: String,
    val action: String? = null,
    val onAction: (() -> Unit)? = null
)

/** 跳系统「安装未知应用」授权页。小米等 ROM 可能改成自家页面，失败就兜到应用详情页 */
private fun openInstallPermission(ctx: Context) {
    runCatching { ctx.startActivity(ApkInstaller.permissionIntent(ctx)) }
        .onFailure {
            runCatching {
                ctx.startActivity(
                    android.content.Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + ctx.packageName)
                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
}
