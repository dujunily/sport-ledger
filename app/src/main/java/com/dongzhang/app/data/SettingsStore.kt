package com.dongzhang.app.data

import android.content.Context
import com.dongzhang.app.core.DavDirs
import com.dongzhang.app.core.T
import com.dongzhang.app.ui.theme.AccentTheme
import com.dongzhang.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** 提醒设置。时间都用「当天第几分钟」表示，跨天比较更方便。 */
data class ReminderSettings(
    val sedOn: Boolean = false,
    val sedInterval: Int = 45,
    val sedFrom: Int = 9 * 60,
    val sedTo: Int = 19 * 60,
    val sedWeekdayOnly: Boolean = true,
    val sedCap: Int = 6,
    val sedSilent: Boolean = false,
    val sedLunchBreak: Boolean = true,
    val sedDetectSteps: Boolean = false,
    val waterOn: Boolean = true,
    val waterGoal: Int = 0,   // 0 = 还没设目标。没目标就不排提醒，也不显示进度。
    val waterCup: Int = 200,
    val waterSmart: Boolean = true,
    val waterFrom: Int = 8 * 60,
    val waterTo: Int = 21 * 60,
    val waterCap: Int = 8,
    val waterStopWhenDone: Boolean = true,
    val waterSilent: Boolean = false,
    val waterLunchBreak: Boolean = true,
    val ckinOn: Boolean = true,
    val ckinAt: Int = 21 * 60 + 30
)

data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentTheme = AccentTheme.default
)

data class AppSettings(
    val height: Double = 0.0,
    /**
     * 演示数据总开关。默认关：装上 App 第一眼看到的必须是自己（空的）账本，
     * 不能是编出来的记录。开了才把示例账本那套呈现出来，关掉自己的记录原样都在。
     */
    val demoEnabled: Boolean = false,
    val appearance: Appearance = Appearance(),
    val reminder: ReminderSettings = ReminderSettings(),
    val fired: Int = 0,
    val acted: Int = 0,
    val syncUrl: String = "https://dav.jianguoyun.com/dav/",
    val syncUser: String = "",
    /** 坚果云「应用密码」，不是登录密码 */
    val syncPass: String = "",
    /**
     * 手机名称 —— 账号之外唯一要用户填的东西。
     * 它同时是两件事：云端子目录名（决定这台机器的数据落在哪），
     * 以及「这份数据是谁写的」的显示名。同一个人换手机就填同一个名字。
     */
    val syncPhone: String = "",
    /** 由 [syncPhone] 派生的实际云端路径，界面上不直接编辑 */
    val syncDir: String = "",
    val syncOn: Boolean = false,
    /** 打开时：写完东西自动同步，进 App 也拉一次 */
    val syncAuto: Boolean = false,
    val lastSyncAt: Long = 0L,
    val syncLastSize: Long = 0L,
    /**
     * 上次成功同步后云端数据文件的 ETag，下一轮 PUT 带它做乐观锁。
     * 坚果云给的是弱校验器（W/"..."），必须原样存、原样发。
     */
    val syncEtag: String = "",
    /** 上次同步发现的冲突条数，界面上一直显示到下一次同步为止 */
    val syncConflict: Int = 0,
    /** 云端那份是谁写的（另一台设备同步过才有），用来提示「这份不是你写的」 */
    val remoteName: String = "",
    val remoteAt: Long = 0L,
    /** 开启后后台兜底同步只在 Wi-Fi（不计费网络）下进行；手动「立即同步」不受限 */
    val syncWifiOnly: Boolean = false,
    /** 备份加密：开启后云端 data.enc 用口令加密（AES-GCM），口令不上传 */
    val backupEncrypted: Boolean = false,
    val backupPassphrase: String = ""
) {
    /** 当前在看哪一套数据。全 App 只认这一个口径 */
    val source: DataSource get() = DataSource.of(demoEnabled)
}

/**
 * 轻量设置存储。没有后端，也没有账号体系，所有偏好都在 SharedPreferences 里。
 * 只暴露一个 StateFlow，UI 直接订阅，改完立刻重绘。
 */
class SettingsStore private constructor(context: Context) {

    companion object {
        @Volatile
        private var inst: SettingsStore? = null

        /** 单例：闹钟接收器和 UI 必须读到同一个 StateFlow，否则后台写入不会实时反映到界面 */
        fun get(context: Context): SettingsStore =
            inst ?: synchronized(this) {
                inst ?: SettingsStore(context.applicationContext).also { inst = it }
            }
    }

    private val sp = context.applicationContext.getSharedPreferences("dongzhang_prefs", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    val current: AppSettings get() = _state.value

    private fun read(): AppSettings {
        val def = AppSettings()
        val r = ReminderSettings(
            sedOn = sp.getBoolean("sed_on", def.reminder.sedOn),
            sedInterval = sp.getInt("sed_interval", def.reminder.sedInterval),
            sedFrom = sp.getInt("sed_from", def.reminder.sedFrom),
            sedTo = sp.getInt("sed_to", def.reminder.sedTo),
            sedWeekdayOnly = sp.getBoolean("sed_weekday", def.reminder.sedWeekdayOnly),
            sedCap = sp.getInt("sed_cap", def.reminder.sedCap),
            sedSilent = sp.getBoolean("sed_silent", def.reminder.sedSilent),
            sedLunchBreak = sp.getBoolean("sed_lunch", def.reminder.sedLunchBreak),
            sedDetectSteps = sp.getBoolean("sed_steps", def.reminder.sedDetectSteps),
            waterOn = sp.getBoolean("water_on", def.reminder.waterOn),
            waterGoal = sp.getInt("water_goal", def.reminder.waterGoal),
            waterCup = sp.getInt("water_cup", def.reminder.waterCup),
            waterSmart = sp.getBoolean("water_smart", def.reminder.waterSmart),
            waterFrom = sp.getInt("water_from", def.reminder.waterFrom),
            waterTo = sp.getInt("water_to", def.reminder.waterTo),
            waterCap = sp.getInt("water_cap", def.reminder.waterCap),
            waterStopWhenDone = sp.getBoolean("water_stop", def.reminder.waterStopWhenDone),
            waterSilent = sp.getBoolean("water_silent", def.reminder.waterSilent),
            waterLunchBreak = sp.getBoolean("water_lunch", def.reminder.waterLunchBreak),
            ckinOn = sp.getBoolean("ckin_on", def.reminder.ckinOn),
            ckinAt = sp.getInt("ckin_at", def.reminder.ckinAt)
        )
        val modeName = sp.getString("theme_mode", def.appearance.mode.name) ?: def.appearance.mode.name
        val accentName = sp.getString("theme_accent", def.appearance.accent.name) ?: def.appearance.accent.name
        return AppSettings(
            height = sp.getFloat("height", def.height.toFloat()).toDouble(),
            demoEnabled = sp.getBoolean("demo_enabled", def.demoEnabled),
            appearance = Appearance(
                mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM),
                accent = AccentTheme.of(accentName)
            ),
            reminder = r,
            fired = sp.getInt("stat_fired", 0),
            acted = sp.getInt("stat_acted", 0),
            syncUrl = sp.getString("sync_url", def.syncUrl) ?: def.syncUrl,
            syncUser = sp.getString("sync_user", "") ?: "",
            syncPass = sp.getString("sync_pass", "") ?: "",
            syncPhone = sp.getString("sync_phone", "") ?: "",
            syncDir = sp.getString("sync_dir", "") ?: "",
            syncOn = sp.getBoolean("sync_on", false),
            syncAuto = sp.getBoolean("sync_auto", false),
            lastSyncAt = sp.getLong("last_sync", 0L),
            syncLastSize = sp.getLong("sync_size", 0L),
            syncEtag = sp.getString("sync_etag", "") ?: "",
            syncConflict = sp.getInt("sync_conflict", 0),
            remoteName = sp.getString("remote_name", "") ?: "",
            remoteAt = sp.getLong("remote_at", 0L),
            syncWifiOnly = sp.getBoolean("sync_wifi_only", false),
            backupEncrypted = sp.getBoolean("backup_encrypted", false),
            backupPassphrase = sp.getString("backup_passphrase", "") ?: ""
        )
    }

    private fun commit(block: (android.content.SharedPreferences.Editor) -> Unit) {
        val e = sp.edit()
        block(e)
        e.apply()
        _state.value = read()
    }

    fun setHeight(cm: Double) = commit { it.putFloat("height", cm.toFloat()) }

    fun setThemeMode(mode: ThemeMode) = commit { it.putString("theme_mode", mode.name) }

    fun setAccent(accent: AccentTheme) = commit { it.putString("theme_accent", accent.key) }

    fun setDemoEnabled(on: Boolean) = commit { it.putBoolean("demo_enabled", on) }

    fun updateReminder(transform: (ReminderSettings) -> ReminderSettings) {
        val n = transform(current.reminder)
        commit {
            it.putBoolean("sed_on", n.sedOn)
            it.putInt("sed_interval", n.sedInterval)
            it.putInt("sed_from", n.sedFrom)
            it.putInt("sed_to", n.sedTo)
            it.putBoolean("sed_weekday", n.sedWeekdayOnly)
            it.putInt("sed_cap", n.sedCap)
            it.putBoolean("sed_silent", n.sedSilent)
            it.putBoolean("sed_lunch", n.sedLunchBreak)
            it.putBoolean("sed_steps", n.sedDetectSteps)
            it.putBoolean("water_on", n.waterOn)
            it.putInt("water_goal", n.waterGoal)
            it.putInt("water_cup", n.waterCup)
            it.putBoolean("water_smart", n.waterSmart)
            it.putInt("water_from", n.waterFrom)
            it.putInt("water_to", n.waterTo)
            it.putInt("water_cap", n.waterCap)
            it.putBoolean("water_stop", n.waterStopWhenDone)
            it.putBoolean("water_silent", n.waterSilent)
            it.putBoolean("water_lunch", n.waterLunchBreak)
            it.putBoolean("ckin_on", n.ckinOn)
            it.putInt("ckin_at", n.ckinAt)
        }
    }

    // ---------- 久坐状态机 ----------
    var sedLastResetAt: Long
        get() = sp.getLong("sed_last_reset", 0L)
        set(v) = sp.edit().putLong("sed_last_reset", v).apply()

    // ---------- 提醒排障：闹钟到底响没响 ----------
    // 「提醒从来不响」有两种完全不同的原因：闹钟没到点（排期/系统杀后台），
    // 或者到点了但通知没发出去（权限/渠道）。没有这条记录时两者长得一模一样。
    var lastFireAt: Long
        get() = sp.getLong("fire_at", 0L)
        set(v) = sp.edit().putLong("fire_at", v).apply()

    var lastFireType: String
        get() = sp.getString("fire_type", "") ?: ""
        set(v) = sp.edit().putString("fire_type", v).apply()

    var lastFireOk: Boolean
        get() = sp.getBoolean("fire_ok", false)
        set(v) = sp.edit().putBoolean("fire_ok", v).apply()

    var lastFireMiss: String
        get() = sp.getString("fire_miss", "") ?: ""
        set(v) = sp.edit().putString("fire_miss", v).apply()

    fun noteFire(type: String, at: Long, ok: Boolean, miss: String = "") {
        sp.edit()
            .putLong("fire_at", at)
            .putString("fire_type", type)
            .putBoolean("fire_ok", ok)
            .putString("fire_miss", if (ok) "" else miss)
            .apply()
    }

    /**
     * 真正排进系统的闹钟时刻（0 = 没排）。
     *
     * 排期算出来的「下一次」和真正交给 AlarmManager 的那一个不一定一致
     * （比如没拿到精确闹钟权限、或者时刻已过被跳过），界面要显示后者才不会骗人。
     */
    fun scheduledAt(type: String): Long = sp.getLong("sched_$type", 0L)

    fun setScheduledAt(type: String, at: Long) {
        sp.edit().putLong("sched_$type", at).apply()
    }

    /** 今天某个类型的提醒是否已被用户「今天别再提」静音 */
    fun isMutedToday(type: String): Boolean {
        val v = sp.getString("muted_$type", "") ?: ""
        return v == LocalDate.now().toString()
    }

    fun muteToday(type: String) {
        sp.edit().putString("muted_$type", LocalDate.now().toString()).apply()
    }

    fun unmuteAll() {
        val e = sp.edit()
        listOf("sed", "water", "ckin").forEach { e.remove("muted_$it") }
        e.apply()
    }

    // 今日已提醒次数
    fun firedToday(type: String): Int {
        val day = sp.getString("fired_${type}_day", "") ?: ""
        if (day != LocalDate.now().toString()) return 0
        return sp.getInt("fired_${type}_n", 0)
    }

    fun bumpFired(type: String) {
        val today = LocalDate.now().toString()
        val day = sp.getString("fired_${type}_day", "") ?: ""
        val n = if (day == today) sp.getInt("fired_${type}_n", 0) else 0
        sp.edit()
            .putString("fired_${type}_day", today)
            .putInt("fired_${type}_n", n + 1)
            .putInt("stat_fired", current.fired + 1)
            .apply()
        _state.value = read()
    }

    fun bumpActed() {
        sp.edit().putInt("stat_acted", current.acted + 1).apply()
        _state.value = read()
    }

    fun markSynced(at: Long = System.currentTimeMillis(), size: Long = current.syncLastSize) = commit {
        it.putLong("last_sync", at)
        it.putLong("sync_size", size)
    }

    /**
     * 一轮同步成功后的收尾：同步基准时间、云端 ETag、冲突数一起记。
     * 基准时间很重要——下一轮靠它判断「远端动没动」「本地有多少改动待传」。
     */
    fun updateSyncResult(at: Long, etag: String?, conflicts: Int) = commit {
        it.putLong("last_sync", at)
        it.putString("sync_etag", etag ?: current.syncEtag)
        it.putInt("sync_conflict", conflicts)
    }

    /** 云端那份是别的设备写的：记下设备名和时间，界面上提示用 */
    fun updateRemotePeer(name: String, at: Long) = commit {
        it.putString("remote_name", name)
        it.putLong("remote_at", at)
    }

    /**
     * 保存坚果云账号与手机名称。密码只存在本机 SharedPreferences。
     * 云端目录由手机名称派生，不让用户填——软件总目录写死，填错只会把数据放丢。
     */
    fun setSyncAccount(
        url: String,
        user: String,
        pass: String,
        phone: String,
        verified: Boolean
    ) = commit {
        it.putString("sync_url", url.trim())
        it.putString("sync_user", user.trim())
        it.putString("sync_pass", pass.trim())
        it.putString("sync_phone", phone.trim())
        it.putString("sync_dir", DavDirs.pathFor(phone))
        it.putBoolean("sync_on", verified)
    }

    /** 改手机名称 = 换云端目录。换完会重新开始同步，旧目录里的数据还在云上 */
    fun setSyncPhone(phone: String) = commit {
        it.putString("sync_phone", phone.trim())
        it.putString("sync_dir", DavDirs.pathFor(phone))
        it.putString("sync_etag", "")
        it.putLong("last_sync", 0L)
    }

    /**
     * 本机标识，写进备份 JSON。
     * 用途只有一个：恢复/备份时能告诉用户「这份备份是另一台设备写的」，
     * 减少两人共用一个账号时误用同一目录、把数据混在一起的情况。
     */
    val deviceId: String
        get() {
            val cur = sp.getString("device_id", "") ?: ""
            if (cur.length >= 6) return cur
            val gen = java.util.UUID.randomUUID().toString().replace("-", "").take(10)
            sp.edit().putString("device_id", gen).apply()
            return gen
        }

    /**
     * 写进 manifest 的设备名，让别的设备一眼看出「这份是谁写的」。
     * 用户填过手机名称就用它，没填退回机型名。
     */
    val deviceName: String
        get() = current.syncPhone.ifBlank { android.os.Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android" }

    fun setSyncAuto(on: Boolean) = commit { it.putBoolean("sync_auto", on) }

    /** 仅 Wi-Fi 同步：改完由调用方重新注册后台任务，让新约束立刻生效 */
    fun setSyncWifiOnly(on: Boolean) = commit { it.putBoolean("sync_wifi_only", on) }

    /**
     * 备份加密开关 + 口令。口令只存本机，坚果云服务端永远看不到。
     * 开关打开后由调用方立刻同步一轮，把加密版传上去、顺手清掉明文那份。
     */
    fun setBackupEncryption(enabled: Boolean, passphrase: String) = commit {
        it.putBoolean("backup_encrypted", enabled)
        it.putString("backup_passphrase", passphrase.trim())
    }

    fun signOutSync() = commit {
        it.putBoolean("sync_on", false)
        it.putBoolean("sync_auto", false)
        it.remove("sync_pass")
        it.remove("sync_user")
        it.remove("sync_phone")
        it.remove("last_sync")
        it.remove("sync_size")
        it.remove("sync_etag")
        it.remove("sync_conflict")
        it.remove("remote_name")
        it.remove("remote_at")
    }

    /** 调试用：清空所有本地数据标记 */
    fun resetAll() {
        sp.edit().clear().apply()
        _state.value = read()
    }

}
