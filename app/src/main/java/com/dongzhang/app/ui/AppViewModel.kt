package com.dongzhang.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dongzhang.app.core.Exporter
import com.dongzhang.app.core.DavDirs
import com.dongzhang.app.core.T
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.data.AppDatabase
import com.dongzhang.app.data.AppSettings
import com.dongzhang.app.data.BodyGoal
import com.dongzhang.app.data.BodyMetric
import com.dongzhang.app.data.DataSource
import com.dongzhang.app.data.DataStats
import com.dongzhang.app.data.DemoIds
import com.dongzhang.app.data.DemoSeed
import com.dongzhang.app.data.GOAL_PERIODS
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.data.SettingsStore
import com.dongzhang.app.reminder.ReminderScheduler
import com.dongzhang.app.sync.DavConfig
import com.dongzhang.app.sync.DavException
import com.dongzhang.app.sync.DavAuthException
import com.dongzhang.app.sync.DavClient
import com.dongzhang.app.sync.SyncEngine
import com.dongzhang.app.sync.DavServerException
import com.dongzhang.app.sync.DavSpaceException
import com.dongzhang.app.sync.DavUpgradeException
import com.dongzhang.app.sync.SyncScheduler
import com.dongzhang.app.sync.SyncStatus
import com.dongzhang.app.sync.SyncStatusHolder
import com.dongzhang.app.update.ApkInstaller
import com.dongzhang.app.update.RemoteUpdate
import com.dongzhang.app.update.UpdateCheck
import com.dongzhang.app.update.UpdateRepository
import com.dongzhang.app.ui.theme.AccentTheme
import com.dongzhang.app.ui.theme.ThemeMode
import com.dongzhang.app.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AppUiState(
    val loading: Boolean = true,
    val activities: List<ActivityDef> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    /**
     * 目标按「运动 id → 这项运动的目标们」存。
     * 一项运动可以同时有每日 / 每周 / 每月三个目标，所以这里是列表不是单个。
     */
    val goals: Map<String, List<Goal>> = emptyMap(),
    val metrics: List<BodyMetric> = emptyList(),
    val bodyGoal: BodyGoal? = null,
    val settings: AppSettings = AppSettings(),
    /** 当前看的是哪一套：我的数据 / 演示数据 */
    val source: DataSource = DataSource.MINE,
    val mineStats: DataStats = DataStats(),
    val demoStats: DataStats = DataStats()
) {
    val isDemo: Boolean get() = source.isDemo

    /** 喝水在演示套里是另一项运动，界面统一从这儿取 id */
    val waterId: String get() = source.waterId

    fun activity(id: String): ActivityDef? = activities.firstOrNull { it.id == id }

    /** 这项运动在指定周期下的目标。没传周期就取第一个（按 日→周→月 排好的） */
    fun goal(id: String, period: String? = null): Goal? {
        val all = goals[id] ?: return null
        return if (period == null) all.firstOrNull() else all.firstOrNull { it.period == period }
    }

    /** 这项运动一共设了几个目标（三个周期各算一个） */
    fun goalCount(id: String): Int = goals[id]?.size ?: 0
    val weight: Double?
        // 同一刻可能存过多条（老数据），取 at 最新、再取改动最新的那条
        get() = metrics.filter { it.kind == "weight" && !it.deleted }
            .maxWithOrNull(compareBy<BodyMetric> { it.at }.thenBy { it.updatedAt })?.value
    val height: Double get() = settings.height
    val bmi: Double?
        get() {
            val w = weight ?: return null
            val h = height / 100.0
            if (h <= 0) return null
            return w / (h * h)
        }
}

/** 同步页的运行状态：只关心「正在做什么」和「刚发生了什么」 */
/** 同步页的运行状态：只关心「正在做什么」和「刚发生了什么」 */
data class SyncUi(
    val busy: Boolean = false,
    val verifying: Boolean = false,
    val notice: String? = null,
    val noticeOk: Boolean = true,
    /** 测试连接的结论，单独放：它和「同步结果」是两件事，不该互相覆盖 */
    val testResult: String? = null,
    val testOk: Boolean = true,
    val checkingUpdate: Boolean = false,
    val updateCheck: UpdateCheck? = null,
    val updating: Boolean = false,
    val updateProgress: Float = 0f,
    /** 没开「安装未知应用」授权，需要跳系统设置 */
    val needInstallPermission: Boolean = false,
    /** 更新自己的提示。和 [notice] 分开：同步的结果不该出现在「关于」页，反之亦然 */
    val updateMessage: String? = null,
    val updateOk: Boolean = true,
    /** 回到前台要重读：授权页改完权限，值就变了 */
    val canInstall: Boolean = false,
)

private data class Core(
    val activities: List<ActivityDef>,
    val logs: List<LogEntry>,
    val goals: Map<String, List<Goal>>,
    val metrics: List<BodyMetric>,
    val bodyGoal: BodyGoal?
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).dao()
    private val store = SettingsStore.get(app)
    private val ctx = app.applicationContext

    private val core = combine(
        dao.activities(),
        dao.logs(),
        dao.goals(),
        dao.metrics(),
        dao.bodyGoal()
    ) { acts, logs, goals, metrics, bg ->
        // 目标按运动分组，周期内固定按 日→周→月 排，界面顺序才稳定
        Core(
            acts, logs,
            goals.groupBy { it.activityId }.mapValues { (_, v) ->
                v.sortedBy { GOAL_PERIODS.indexOf(it.period).let { if (it < 0) 99 else it } }
            },
            metrics, bg
        )
    }

    /**
     * 同一个库里躺着两套数据，这里按 [AppSettings.source] 只把其中一套交给界面。
     * 归属只看 id 前缀：用户把示例项改名、改图标，也还认得出是哪一套。
     */
    val state: StateFlow<AppUiState> = combine(core, store.state) { c, s ->
        val demo = s.source.isDemo
        val activities = c.activities.filter { DemoIds.isDemo(it.id) == demo }
        val activityIds = activities.map { it.id }.toSet()
        val logs = c.logs.filter { DemoIds.isDemo(it.id) == demo && it.activityId in activityIds }
        AppUiState(
            loading = false,
            activities = activities,
            logs = logs,
            // 目标按运动分组，跟着活动一起过滤；周期是主键的一部分，不用单独滤
            goals = c.goals.filterKeys { it in activityIds },
            metrics = c.metrics.filter { DemoIds.isDemo(it.id) == demo },
            // 体重目标是单行记录，没有 id 可打标：演示套里就不显示
            bodyGoal = if (demo) null else c.bodyGoal,
            settings = s,
            source = s.source,
            mineStats = statsOf(c.logs, c.activities, demo = false),
            demoStats = statsOf(c.logs, c.activities, demo = true)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    /** 一套数据的规模：设置页与清空确认框都靠它说话 */
    private fun statsOf(
        logs: List<LogEntry>,
        activities: List<ActivityDef>,
        demo: Boolean
    ): DataStats {
        val rows = logs.filter { DemoIds.isDemo(it.id) == demo && !it.deleted }
        return DataStats(
            activities = activities.count { DemoIds.isDemo(it.id) == demo && !it.archived },
            logs = rows.size,
            days = rows.map { T.startOfDay(it.at) }.distinct().size,
            firstAt = rows.minOfOrNull { it.at } ?: 0L,
            lastAt = rows.maxOfOrNull { it.at } ?: 0L
        )
    }

    // ---------------- 记录 ----------------

    /** 返回新记录的 id，界面上「撤销」要用它把刚记的这条删掉 */
    fun addLog(
        activityId: String,
        value: Double,
        unit: String,
        at: Long = T.now(),
        note: String = ""
    ): String {
        val id = store.current.source.newId()
        viewModelScope.launch {
            dao.upsertLog(
                LogEntry(
                    id = id,
                    activityId = activityId,
                    value = value,
                    unit = unit,
                    at = at,
                    note = note
                )
            )
            ReminderScheduler.reschedule(ctx)
            Widgets.refreshAll(ctx)
        }
        return id
        kickSync()
    }

    fun updateLog(entry: LogEntry) {
        viewModelScope.launch {
            dao.upsertLog(entry.copy(updatedAt = T.now()))
            ReminderScheduler.reschedule(ctx)
            Widgets.refreshAll(ctx)
        }
        kickSync()
    }

    fun deleteLog(id: String) {
        viewModelScope.launch {
            dao.deleteLog(id, T.now())
            ReminderScheduler.reschedule(ctx)
            Widgets.refreshAll(ctx)
        }
        kickSync()
    }

    fun addWater(ml: Int) {
        addLog(store.current.source.waterId, ml.toDouble(), "ml", T.now(), "快捷记录")
        kickSync()
    }

    /**
     * 清空我自己记的全部记录（运动 + 喝水），演示套不受影响。
     *
     * 正式启用前清一次测试数据时用：留下的都是试出来的脏记录，
     * 一条条删太慢，而它们会影响「连续多少天」「本月在练几项」这些统计。
     * 体重记录不在这里 —— 那是身体数据，跟「今天动没动」不是一回事。
     */
    fun clearMyLogs() {
        viewModelScope.launch {
            dao.tombstoneAllMyLogs(T.now())
            ReminderScheduler.reschedule(ctx)
            Widgets.refreshAll(ctx)
        }
        kickSync()
    }

    // ---------------- 数据源（我的 / 演示） ----------------

    fun setDemoEnabled(on: Boolean) {
        store.setDemoEnabled(on)
        if (on) viewModelScope.launch { ensureDemoSeeded() }
        ReminderScheduler.reschedule(ctx)
        Widgets.refreshAll(ctx)
    }

    /** 演示套没有数据就先铺一份；已经有就什么都不做，不会覆盖用户在演示里的改动 */
    private suspend fun ensureDemoSeeded() {
        val existing = dao.activitiesOnce().filter { DemoIds.isDemo(it.id) }
        if (existing.isNotEmpty()) return
        dao.seedDemo(
            activities = DemoSeed.activities(),
            goals = DemoSeed.goals(),
            logs = DemoSeed.logs(),
            metrics = DemoSeed.weights(),
        )
        Widgets.refreshAll(ctx)
    }

    /** 清掉演示套并重新铺一份新的：用户在演示里试坏了，重置比解释快 */
    fun resetDemoData() {
        viewModelScope.launch {
            dao.purgeDemo()
            ensureDemoSeeded()
            Widgets.refreshAll(ctx)
        }
    }

    // ---------------- 运动定义 ----------------

    fun addActivity(name: String, emoji: String, unit: String, extraUnits: String = "", kind: String = ActivityKind.CARDIO) {
        viewModelScope.launch {
            val units = if (extraUnits.isBlank()) unit else "$unit,$extraUnits"
            val maxOrder = (state.value.activities.maxOfOrNull { it.sortOrder } ?: 0) + 1
            dao.upsertActivity(
                ActivityDef(
                    id = store.current.source.newActivityId(),
                    name = name,
                    emoji = emoji.ifBlank { "\uD83C\uDFC1" },
                    kind = kind,
                    defaultUnit = unit,
                    units = units,
                    color = 0xFFC6F24E.toInt(),
                    sortOrder = maxOrder
                )
            )
            Widgets.refreshAll(ctx)
        }
        kickSync()
    }

    fun updateActivity(a: ActivityDef) {
        viewModelScope.launch {
            dao.upsertActivity(a.copy(updatedAt = T.now()))
            Widgets.refreshAll(ctx)
        }
        kickSync()
    }

    /**
     * 运动排序：按传进来的顺序重写 sortOrder。
     * 这个顺序会被记一笔、桌面组件默认格子、首页快捷区共用。
     */
    fun reorderActivities(ordered: List<ActivityDef>) {
        viewModelScope.launch {
            val ts = T.now()
            ordered.forEachIndexed { i, a ->
                if (a.sortOrder != i) {
                    dao.upsertActivity(a.copy(sortOrder = i, updatedAt = ts))
                }
            }
            Widgets.refreshAll(ctx)
        }
        kickSync()
    }

    fun deleteActivity(id: String) {
        viewModelScope.launch {
            val ts = T.now()
            // 归档 + 墓碑：云端同步的是全量快照，真删会在下一次同步被拉回来
            dao.archiveActivity(id, ts)
            // 这项运动的目标可能有每日 / 每周 / 每月三个，一并删掉
            dao.deleteGoalsOf(id, ts)
            dao.deleteActivity(id, ts)
            Widgets.refreshAll(ctx)
        }
        kickSync()
    }

    // ---------------- 目标 ----------------

    fun setGoal(activityId: String, metric: String, target: Double, unit: String, period: String) {
        viewModelScope.launch {
            dao.upsertGoal(
                Goal(
                    activityId = activityId,
                    metric = metric,
                    target = target,
                    unit = unit,
                    period = period,
                    updatedAt = T.now()
                )
            )
        }
        kickSync()
    }

    /** 只删指定周期的那一个目标，另外两个周期的目标留着 */
    fun removeGoal(activityId: String, period: String) {
        viewModelScope.launch { dao.deleteGoalOfPeriod(activityId, period, T.now()) }
        kickSync()
    }

    // ---------------- 身体 ----------------

    fun addWeight(kg: Double, reference: Boolean = false, at: Long = T.now()) {
        viewModelScope.launch {
            val dayStart = T.startOfDay(at)
            val dayEnd = dayStart + 86_400_000L
            // 正式值统一记在当天早上 7 点，参考值记真实时刻；两者同一天各只留一条，
            // 再记就覆盖当天那条——否则同刻多条按 at 排序分不出先后，看起来就像「没生效」
            val sameDay = dao.metricsBetween("weight", dayStart, dayEnd)
                .filter { it.reference == reference }
            val normalizedAt = if (reference) at else dayStart + 7 * 3_600_000L
            val existing = sameDay.maxByOrNull { it.updatedAt }
            if (existing != null) {
                dao.upsertMetric(
                    existing.copy(value = kg, at = normalizedAt, updatedAt = T.now())
                )
            } else {
                dao.upsertMetric(
                    BodyMetric(
                        id = store.current.source.newId(),
                        kind = "weight",
                        value = kg,
                        at = normalizedAt,
                        reference = reference
                    )
                )
            }
            // 首次记录体重时，把起点自动设成第一条体重
            val bg = state.value.bodyGoal
            if (bg != null && bg.startWeight <= 0.0) {
                dao.upsertBodyGoal(bg.copy(startWeight = kg, targetWeight = if (bg.targetWeight > 0) bg.targetWeight else kg - 3))
            }
        }
        kickSync()
    }

    fun deleteWeight(id: String) {
        viewModelScope.launch { dao.deleteMetric(id, T.now()) }
        kickSync()
    }

    fun setBodyGoal(start: Double, target: Double) {
        viewModelScope.launch { dao.upsertBodyGoal(BodyGoal(1, start, target, T.now())) }
        kickSync()
    }

    fun setHeight(cm: Double) = store.setHeight(cm)

    // ---------------- 外观 ----------------

    fun setThemeMode(mode: ThemeMode) {
        store.setThemeMode(mode)
        Widgets.refreshAll(ctx)
    }

    fun setAccent(accent: AccentTheme) {
        store.setAccent(accent)
        Widgets.refreshAll(ctx)
    }

    // ---------------- 提醒 ----------------

    fun updateReminder(transform: (com.dongzhang.app.data.ReminderSettings) -> com.dongzhang.app.data.ReminderSettings) {
        store.updateReminder(transform)
        ReminderScheduler.reschedule(ctx)
        Widgets.refreshAll(ctx)
    }

    fun unmuteAll() {
        store.unmuteAll()
        ReminderScheduler.reschedule(ctx)
    }

    fun rescheduleReminders() = ReminderScheduler.reschedule(ctx)

    // ---------------- 云同步（坚果云 WebDAV） ----------------
    //
    // 与课时簿的差别只有一处：课时簿是一家人的同一本账，所有设备抢同一个文件；
    // 动账是各记各的，云端按「手机名称」分目录，谁填了哪个名字，那个目录就是他的数据。
    // 合并算法、冲突判定、ETag 乐观锁、退避重试全都一样。

    private val engine = SyncEngine(dao, store)
    private val scheduler = SyncScheduler(ctx, engine, store)
    private val updater = UpdateRepository(ctx, store)

    /** 同步状态由引擎写、界面读，两边通过这一个总线 */
    val syncStatus: StateFlow<SyncStatus> = SyncStatusHolder.state

    private val _syncUi = MutableStateFlow(SyncUi())
    val syncUi: StateFlow<SyncUi> = _syncUi.asStateFlow()

    init {
        // 数据加载完再动同步，否则第一轮会拿空库去覆盖云端
        viewModelScope.launch {
            state.first { !it.loading }
            scheduler.ensurePeriodicWork()
            scheduler.startPolling()
            if (store.current.syncOn) {
                scheduler.syncNow("launch", quiet = true, minIntervalMs = 60_000L)
            }
        }
        // 冷启动重排一次提醒：进程被系统杀掉、或者上一次排期算错，
        // 只有这里能兜住 —— 否则要等到下次记一笔才会恢复
        ReminderScheduler.reschedule(ctx)
    }

    /** 回前台：立刻拉一次，但 60 秒内同步过且本地没改动就跳过 */
    fun onForeground() {
        // 顺手把提醒重排：跨天之后残留的旧闹钟在这里被换掉，
        // 被系统清掉的（强行停止、省电策略）也在这里补回来
        ReminderScheduler.reschedule(ctx)
        if (!store.current.syncOn) return
        scheduler.syncNow("foreground", quiet = true, minIntervalMs = 60_000L)
    }

    /** 任何一次写入之后调用：攒 8 秒再发，连着记三笔只同步一次 */
    private fun kickSync() {
        scheduler.requestSync()
    }

    /** 界面上显示「数据放在云端哪个目录」 */
    fun currentFolder(): String = DavDirs.displayFor(store.current.syncPhone)

    private fun readable(e: Throwable, what: String): String = when (e) {
        is DavAuthException -> "认证失败：请用坚果云「应用密码」，不是登录密码"
        is DavSpaceException -> "坚果云空间不足，请清理"
        is DavServerException -> "坚果云服务异常（${e.code}）"
        is DavUpgradeException -> "云端数据由更新版本写入，请升级 App"
        is DavException -> e.message ?: "$what 失败"
        is java.net.UnknownHostException -> "连不上坚果云，检查网络或服务器地址"
        is java.net.SocketTimeoutException -> "连接超时，稍后再试"
        is javax.net.ssl.SSLException -> "HTTPS 握手失败，检查服务器地址"
        else -> e.message ?: "$what 失败"
    }

    /** 保存账号：密码对不对当场告诉用户，别等到同步时才报错。服务器地址不用填，走坚果云默认 */
    fun saveSyncAccount(user: String, pass: String, phone: String) {
        val url = store.current.syncUrl.ifBlank { DavConfig.DEFAULT_URL }
        viewModelScope.launch {
            _syncUi.value = SyncUi(verifying = true)
            // 先落盘：即使连不通，用户填的内容也不该丢
            store.setSyncAccount(url, user, pass, phone, verified = false)
            if (user.isBlank() || pass.isBlank()) {
                _syncUi.value = SyncUi(notice = "账号和应用密码都要填", noticeOk = false)
                return@launch
            }
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    DavClient.openSession(DavConfig(url, user, pass, DavDirs.pathFor(phone)))
                        .testConnection()
                }
            }
            res.onSuccess { code ->
                when (code) {
                    207 -> {
                        store.setSyncAccount(url, user, pass, phone, verified = true)
                        _syncUi.value = SyncUi(
                            notice = "连接成功 · 数据放在 ${DavDirs.displayFor(phone)}",
                            noticeOk = true,
                            testResult = "连接成功（PROPFIND 207）",
                            testOk = true,
                        )
                        // 配好就立刻同步一轮：把云端已有的数据合进来，而不是等下一次
                        store.setSyncAuto(true)
                        scheduler.ensurePeriodicWork()
                        scheduler.startPolling()
                        scheduler.syncNow("after-setup")
                    }
                    401 -> _syncUi.value = SyncUi(
                        notice = "认证失败（401）：请用坚果云「应用密码」，不是登录密码",
                        noticeOk = false, testResult = "401 认证失败", testOk = false,
                    )
                    403 -> _syncUi.value = SyncUi(
                        notice = "无权限（403）：检查账号状态",
                        noticeOk = false, testResult = "403 无权限", testOk = false,
                    )
                    else -> _syncUi.value = SyncUi(
                        notice = "连接失败（HTTP $code）",
                        noticeOk = false, testResult = "HTTP $code", testOk = false,
                    )
                }
            }.onFailure {
                val msg = readable(it, "连接")
                _syncUi.value = SyncUi(notice = msg, noticeOk = false, testResult = msg, testOk = false)
            }
        }
    }

    /** 改手机名称 = 换云端目录：同一台机器换名字会重新开始同步，旧目录的数据还在云上 */
    fun setSyncPhone(phone: String) {
        store.setSyncPhone(phone)
        _syncUi.value = SyncUi(
            notice = "手机名称已改，数据改放到 ${DavDirs.displayFor(phone)}",
            noticeOk = true,
        )
        scheduler.syncNow("phone-changed")
    }

    /** 仅 Wi-Fi 同步：改完立刻重新注册后台任务，新约束马上生效 */
    fun setSyncWifiOnly(on: Boolean) {
        store.setSyncWifiOnly(on)
        scheduler.ensurePeriodicWork()
    }

    /**
     * 备份加密。开关切换后立刻同步一轮：
     * 开 → 把 data.enc 传上去并清掉明文 data.json；关 → 重新传明文。
     * 没填口令就开启，等于白开（引擎会按「没加密」处理），这里直接拦下。
     */
    fun setBackupEncryption(enabled: Boolean, passphrase: String) {
        val pass = passphrase.trim()
        if (enabled && pass.isBlank()) {
            _syncUi.value = SyncUi(notice = "先填写备份口令，再打开加密开关", noticeOk = false)
            return
        }
        store.setBackupEncryption(enabled, pass)
        _syncUi.value = SyncUi(
            notice = if (enabled) "备份加密已开启，正在把加密版传上云端" else "备份加密已关闭，正在恢复明文备份",
            noticeOk = true,
        )
        if (store.current.syncOn) scheduler.syncNow("backup-encryption")
    }

    /** 同步详情页的日志流：只读最近 20 条 */
    val syncLogs = dao.observeSyncLogs()

    fun syncNow() = scheduler.syncNow("manual")

    fun signOutSync() {
        scheduler.cancelAll()
        store.signOutSync()
        SyncStatusHolder.reset()
        _syncUi.value = SyncUi(notice = "已断开坚果云，本地数据没动", noticeOk = true)
    }

    // ---------------- 应用内更新 ----------------
    // 更新包在**固定公共目录** /dongzhang/update/，和账本数据分开：
    // 所有设备共用同一份，按手机名称分开的话每换一台设备就得重传一次。

    /** 从授权页回来后调：重读「安装未知应用」权限 */
    fun refreshInstallPermission() {
        _syncUi.value = _syncUi.value.copy(canInstall = ApkInstaller.canInstall(ctx))
    }

    fun checkUpdate() {
        viewModelScope.launch {
            _syncUi.value = _syncUi.value.copy(checkingUpdate = true, updateMessage = null)
            val res = withContext(Dispatchers.IO) { runCatching { updater.check() } }
            res.onSuccess { r ->
                _syncUi.value = _syncUi.value.copy(
                    checkingUpdate = false,
                    updateCheck = r,
                    updateMessage = when (r) {
                        is UpdateCheck.Available -> "发现新版本 ${r.info.versionName}"
                        is UpdateCheck.UpToDate ->
                            if (r.remote == null) "云端还没有发布过版本" else "已经是最新版本"
                        UpdateCheck.NotConfigured -> "先配好坚果云才能检查更新"
                    },
                    updateOk = true,
                )
            }.onFailure {
                _syncUi.value = _syncUi.value.copy(
                    checkingUpdate = false, updateMessage = readable(it, "检查更新"), updateOk = false,
                )
            }
        }
    }

    /** 下载 + 三重校验 + 交给系统安装器。任何一道校验不过都会删包报错 */
    fun installUpdate(info: RemoteUpdate) {
        viewModelScope.launch {
            _syncUi.value = _syncUi.value.copy(updating = true, updateProgress = 0f, updateMessage = null)
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    updater.download(info) { p ->
                        _syncUi.value = _syncUi.value.copy(updateProgress = p)
                    }
                }
            }
            res.onSuccess { file ->
                _syncUi.value = _syncUi.value.copy(updating = false, updateProgress = 1f)
                if (!ApkInstaller.canInstall(ctx)) {
                    _syncUi.value = _syncUi.value.copy(
                        updateMessage = "需要「安装未知应用」授权，请在系统设置里开",
                        updateOk = false,
                        needInstallPermission = true,
                        canInstall = false,
                    )
                    return@onSuccess
                }
                runCatching { ApkInstaller.install(ctx, file) }
                    .onFailure { e ->
                        _syncUi.value = _syncUi.value.copy(updateMessage = readable(e, "安装"), updateOk = false)
                    }
            }.onFailure {
                _syncUi.value = _syncUi.value.copy(
                    updating = false, updateMessage = readable(it, "下载"), updateOk = false,
                )
            }
        }
    }

    /** 自用：把当前这一版传到云端，供别的设备更新 */
    fun publishUpdate(notes: String) {
        viewModelScope.launch {
            _syncUi.value = _syncUi.value.copy(updating = true, updateProgress = 0f, updateMessage = null)
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    updater.publishCurrent(notes) { p ->
                        _syncUi.value = _syncUi.value.copy(updateProgress = p)
                    }
                }
            }
            res.onSuccess { info ->
                _syncUi.value = _syncUi.value.copy(
                    updating = false,
                    updateProgress = 1f,
                    updateMessage = "已发布 v${info.versionName}（${info.size / 1024} KB）到云端",
                    updateOk = true,
                )
            }.onFailure {
                _syncUi.value = _syncUi.value.copy(
                    updating = false, updateMessage = readable(it, "发布"), updateOk = false,
                )
            }
        }
    }

    fun exportJson(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val json = Exporter.buildJson(
                        Exporter.snapshot(dao, store.current.height),
                        store.deviceId,
                    )
                    Exporter.writeToDownloads(ctx, json)
                }
            }
            onResult(res.getOrNull())
        }
    }

    fun clearSyncNotice() {
        if (_syncUi.value.notice != null) _syncUi.value = _syncUi.value.copy(notice = null)
    }
}
