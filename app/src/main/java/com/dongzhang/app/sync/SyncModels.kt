package com.dongzhang.app.sync

import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.BodyGoal
import com.dongzhang.app.data.BodyMetric
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.LogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

/**
 * 云端快照格式版本。
 * 本机读到比它大的，说明云端是更新版 App 写的，只能提示升级——
 * 猜格式去解析，解出来的多半是半截数据，比直接报错更糟。
 */
const val SCHEMA_VERSION = 1

/**
 * 一次同步推上云端的全量快照。
 *
 * 为什么是全量而不是「只传改动」：动账的数据量是几千条记录、几百 KB 的量级，
 * 全量上传一次就完事；增量要维护操作日志、要解决乱序、要处理重放，
 * 复杂度换来的是省下几十 KB，不划算。
 */
@Serializable
data class DongzhangSnapshot(
    val schemaVersion: Int = SCHEMA_VERSION,
    val exportedAt: Long = 0L,
    val deviceId: String = "",
    val activities: List<ActivityDef> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val bodyMetrics: List<BodyMetric> = emptyList(),
    val bodyGoal: List<BodyGoal> = emptyList(),
) {
    val recordCount: Int
        get() = activities.size + logs.size + goals.size + bodyMetrics.size + bodyGoal.size
}

/**
 * 云端目录的「说明书」：谁最后写的、写了多少条、数据文件的 ETag。
 *
 * 单独一个小文件，是为了让「这次要不要拉全量」这个问题不用下载几百 KB 的数据文件
 * 就能回答——lastWriteAt 没动过、本地也没有改动，这一轮直接跳过。
 */
@Serializable
data class Manifest(
    val schemaVersion: Int = SCHEMA_VERSION,
    val lastDeviceId: String = "",
    /** 写入方的设备名。共用账号时能显示「这份是另一台设备写的」 */
    val lastDeviceName: String = "",
    val lastWriteAt: Long = 0L,
    val dataEtag: String? = null,
    val recordCount: Int = 0,
)

enum class SyncPhase {
    NOT_CONFIGURED,
    SYNCED,
    SYNCING,
    OFFLINE,
    CONFLICT,
    AUTH_FAILED,
    SERVER_ERROR,
    UPGRADE_REQUIRED,
    SPACE_FULL,
}

data class SyncStatus(
    val phase: SyncPhase = SyncPhase.NOT_CONFIGURED,
    val pendingCount: Int = 0,
    val lastSuccessAt: Long = 0L,
    val message: String = "",
    val conflictCount: Int = 0,
    /** 远端那份是谁写的（另一台设备同步过才有） */
    val remoteDeviceName: String = "",
    val remoteWriteAt: Long = 0L,
)

sealed interface SyncOutcome {
    data object Success : SyncOutcome
    data object Fresh : SyncOutcome
    data object NotConfigured : SyncOutcome
    data class Failure(
        val phase: SyncPhase,
        val message: String,
        val retryable: Boolean,
    ) : SyncOutcome
}

/** 同步状态总线。UI 订阅它，引擎写它。全进程一份。 */
object SyncStatusHolder {
    private val _state = MutableStateFlow(SyncStatus())
    val state: StateFlow<SyncStatus> = _state.asStateFlow()

    fun update(block: (SyncStatus) -> SyncStatus) = _state.update(block)

    fun reset() = _state.update { SyncStatus() }
}
