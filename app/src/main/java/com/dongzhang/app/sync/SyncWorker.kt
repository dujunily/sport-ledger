package com.dongzhang.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dongzhang.app.data.AppDatabase
import com.dongzhang.app.data.SettingsStore

/**
 * WorkManager 兜底：App 好几天没打开，靠它把别的设备的改动拉回来。
 * 没有 Hilt，这里自己装配一份最小的依赖。
 */
class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val dao = AppDatabase.get(applicationContext).dao()
        val settings = SettingsStore.get(applicationContext)
        if (!settings.current.syncOn) return Result.success()
        val engine = SyncEngine(dao, settings)
        return when (val outcome = engine.sync("periodic", quiet = true)) {
            is SyncOutcome.Success, SyncOutcome.Fresh, SyncOutcome.NotConfigured -> Result.success()
            is SyncOutcome.Failure -> if (outcome.retryable) Result.retry() else Result.success()
        }
    }
}
