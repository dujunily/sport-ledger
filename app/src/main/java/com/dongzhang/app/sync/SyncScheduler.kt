package com.dongzhang.app.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.dongzhang.app.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * 同步触发调度：
 * - 写操作后 debounce 8 秒（连续记三笔只发一次请求，不然坚果云会按频率回 503）
 * - App 启动 / 回前台立即尝试（带 60 秒去重：刚同步过且本地没改动就不发请求）
 * - 前台每 10 分钟静默轮询一次（不闪「同步中…」）
 * - 失败按 30s → 2min → 10min → 1h 指数退避，最多 5 次
 * - WorkManager 每 6 小时兜底（App 一直没打开也不会掉队）
 */
class SyncScheduler(
    private val context: Context,
    private val engine: SyncEngine,
    private val settings: SettingsStore,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var debounceJob: Job? = null
    private var retryJob: Job? = null
    /** 正在跑的那一轮；手动连点「同步」不叠请求，否则坚果云会限流 */
    private var activeJob: Job? = null
    private var retryAttempt = 0
    private var pollJob: Job? = null

    private val retryDelays = listOf(30_000L, 120_000L, 600_000L, 3_600_000L, 3_600_000L)

    /** 写操作后调用：攒够 8 秒没新改动才真正发请求 */
    fun requestSync(delayMs: Long = 8_000L, trigger: String = "auto") {
        if (!settings.current.syncOn) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(delayMs)
            runSync(trigger, quiet = false)
        }
    }

    fun syncNow(trigger: String = "manual", quiet: Boolean = false, minIntervalMs: Long = 0L) {
        debounceJob?.cancel()
        if (activeJob?.isActive == true) return
        activeJob = scope.launch {
            if (minIntervalMs > 0L && recentlySynced(minIntervalMs)) return@launch
            runSync(trigger, quiet)
        }
    }

    private suspend fun recentlySynced(minIntervalMs: Long): Boolean {
        val last = settings.current.lastSyncAt
        if (last <= 0L) return false
        if (System.currentTimeMillis() - last >= minIntervalMs) return false
        // 本地刚改过东西就一定得同步，不能因为「时间还早」把改动压在本机
        return runCatching { engine.dirtyCount(last) }.getOrDefault(1) == 0
    }

    private suspend fun runSync(trigger: String, quiet: Boolean) {
        when (val outcome = engine.sync(trigger, quiet)) {
            is SyncOutcome.Success, SyncOutcome.Fresh -> {
                retryAttempt = 0
            }
            is SyncOutcome.Failure -> if (outcome.retryable) scheduleRetry()
            SyncOutcome.NotConfigured -> Unit
        }
    }

    private fun scheduleRetry() {
        if (retryAttempt >= retryDelays.size) return
        val wait = retryDelays[retryAttempt]
        retryAttempt++
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(wait)
            runSync("retry-$retryAttempt", quiet = false)
        }
    }

    /** 前台静默轮询：不闪状态、不叠请求，只是为了把别的设备的改动拉过来 */
    fun startPolling(intervalMs: Long = 600_000L) {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (true) {
                delay(intervalMs)
                if (settings.current.syncOn) syncNow("poll", quiet = true)
            }
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    fun ensurePeriodicWork() {
        // 仅 Wi-Fi 同步：约束用 UNMETERED（Wi-Fi 及其他不计费网络），
        // UPDATE 策略让开关切换后重新注册时立刻拿到新约束
        val networkType =
            if (settings.current.syncWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(networkType).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancelAll() {
        debounceJob?.cancel()
        retryJob?.cancel()
        pollJob?.cancel()
        retryAttempt = 0
    }

    companion object {
        const val WORK_NAME = "dongzhang-periodic-sync"
    }
}
