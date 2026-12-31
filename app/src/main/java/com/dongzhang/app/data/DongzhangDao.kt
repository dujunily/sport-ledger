package com.dongzhang.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DongzhangDao {

    @Query("SELECT * FROM activities WHERE archived = 0 AND deleted = 0 ORDER BY sortOrder ASC")
    fun activities(): Flow<List<ActivityDef>>

    /** 不含墓碑：导出、组件、界面都只认活着的项 */
    @Query("SELECT * FROM activities WHERE deleted = 0 ORDER BY sortOrder ASC")
    suspend fun activitiesOnce(): List<ActivityDef>

    /** 同步专用：含墓碑。漏掉墓碑的话，「这台机器删了」这件事传不到云端，下次同步又被拉回来 */
    @Query("SELECT * FROM activities ORDER BY sortOrder ASC")
    suspend fun activitiesForSync(): List<ActivityDef>

    @Upsert
    suspend fun upsertActivity(a: ActivityDef)

    @Upsert
    suspend fun upsertActivities(items: List<ActivityDef>)

    @Query("UPDATE activities SET archived = 1, updatedAt = :ts WHERE id = :id")
    suspend fun archiveActivity(id: String, ts: Long)

    /** 墓碑。真删会让云端那份在下一次同步原样回来 */
    @Query("UPDATE activities SET deleted = 1, updatedAt = :ts WHERE id = :id")
    suspend fun deleteActivity(id: String, ts: Long)

    @Query("DELETE FROM activities WHERE id = :id")
    suspend fun deleteActivityHard(id: String)

    @Query("SELECT * FROM logs WHERE deleted = 0 ORDER BY at DESC")
    fun logs(): Flow<List<LogEntry>>

    @Query("SELECT * FROM logs ORDER BY at DESC")
    suspend fun logsAllOnce(): List<LogEntry>

    /**
     * 桌面组件与提醒用：只取最近一段时间的记录，避免把几年的数据全读进内存。
     * 演示数据不参与：组件和通知要反映真实的账，不能把示例记录当成用户今天动过。
     */
    @Query(
        "SELECT * FROM logs WHERE deleted = 0 AND at >= :from " +
            "AND id NOT LIKE 'seed-%' ORDER BY at DESC"
    )
    suspend fun logsSince(from: Long): List<LogEntry>

    @Upsert
    suspend fun upsertLog(l: LogEntry)

    @Upsert
    suspend fun upsertLogs(items: List<LogEntry>)

    @Query("UPDATE logs SET deleted = 1, updatedAt = :ts WHERE id = :id")
    suspend fun deleteLog(id: String, ts: Long)

    /**
     * 清空「我的数据」里全部记录（运动 + 喝水都在 logs 一张表里）。
     *
     * 走墓碑而不是硬删：硬删的话云端那份在下一次同步会原样回来，
     * 用户以为清干净了，刷新一下记录又出现了。演示套（seed-）不碰。
     */
    @Query("UPDATE logs SET deleted = 1, updatedAt = :ts WHERE deleted = 0 AND id NOT LIKE 'seed-%'")
    suspend fun tombstoneAllMyLogs(ts: Long)

    /** 清空后还剩多少条活着，给界面的提示文案用 */
    @Query("SELECT COUNT(*) FROM logs WHERE deleted = 0 AND id NOT LIKE 'seed-%'")
    suspend fun countMyAliveLogs(): Int

    @Query("SELECT * FROM goals WHERE deleted = 0")
    fun goals(): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE deleted = 0")
    suspend fun goalsOnce(): List<Goal>

    /** 同步专用：含墓碑 */
    @Query("SELECT * FROM goals")
    suspend fun goalsForSync(): List<Goal>

    @Upsert
    suspend fun upsertGoal(g: Goal)

    @Upsert
    suspend fun upsertGoals(items: List<Goal>)

    /** 只删指定周期的那一个目标，另外两个周期的目标留着 */
    @Query("UPDATE goals SET deleted = 1, updatedAt = :ts WHERE activityId = :id AND period = :period")
    suspend fun deleteGoalOfPeriod(id: String, period: String, ts: Long)

    /** 删除运动时把它三个周期的目标一起墓碑掉，不然会留下一堆孤儿目标 */
    @Query("UPDATE goals SET deleted = 1, updatedAt = :ts WHERE activityId = :id")
    suspend fun deleteGoalsOf(id: String, ts: Long)

    @Query("SELECT * FROM body_metrics WHERE deleted = 0 ORDER BY at ASC")
    fun metrics(): Flow<List<BodyMetric>>

    @Query("SELECT * FROM body_metrics WHERE deleted = 0 ORDER BY at ASC")
    suspend fun metricsOnce(): List<BodyMetric>

    /** 备份用：含已删除的墓碑，否则恢复时删掉的数据会被老备份复活 */
    @Query("SELECT * FROM body_metrics")
    suspend fun metricsAllOnce(): List<BodyMetric>

    /** 某类指标在时间段内的记录（写体重前先看当天有没有，有就覆盖而不是再插一条） */
    @Query(
        "SELECT * FROM body_metrics WHERE deleted = 0 AND kind = :kind " +
            "AND at >= :from AND at < :to ORDER BY at ASC"
    )
    suspend fun metricsBetween(kind: String, from: Long, to: Long): List<BodyMetric>

    @Upsert
    suspend fun upsertMetric(m: BodyMetric)

    @Query("UPDATE body_metrics SET deleted = 1, updatedAt = :ts WHERE id = :id")
    suspend fun deleteMetric(id: String, ts: Long)

    @Query("SELECT * FROM body_goal WHERE id = 1 AND deleted = 0")
    fun bodyGoal(): Flow<BodyGoal?>

    @Query("SELECT * FROM body_goal WHERE id = 1 AND deleted = 0")
    suspend fun bodyGoalOnce(): BodyGoal?

    /** 同步专用：含墓碑 */
    @Query("SELECT * FROM body_goal")
    suspend fun bodyGoalForSync(): List<BodyGoal>

    @Upsert
    suspend fun upsertBodyGoal(g: BodyGoal)

    @Upsert
    suspend fun upsertBodyGoals(items: List<BodyGoal>)

    @Upsert
    suspend fun upsertMetrics(items: List<BodyMetric>)

    @Query("UPDATE body_goal SET deleted = 1, updatedAt = :ts WHERE id = 1")
    suspend fun deleteBodyGoal(ts: Long)

    @Query("SELECT COUNT(*) FROM logs WHERE activityId = :id AND deleted = 0")
    suspend fun countLogs(id: String): Int

    // ---------------- 同步：待上传计数 ----------------
    // 「自上次成功同步以来改动过多少条」，界面上显示「还有 N 条待上传」。
    // 只数 updatedAt > since：墓碑也算改动，删除同样要传上去。

    @Query("SELECT COUNT(*) FROM activities WHERE updatedAt > :since")
    suspend fun countDirtyActivities(since: Long): Int

    @Query("SELECT COUNT(*) FROM logs WHERE updatedAt > :since")
    suspend fun countDirtyLogs(since: Long): Int

    @Query("SELECT COUNT(*) FROM goals WHERE updatedAt > :since")
    suspend fun countDirtyGoals(since: Long): Int

    @Query("SELECT COUNT(*) FROM body_metrics WHERE updatedAt > :since")
    suspend fun countDirtyMetrics(since: Long): Int

    @Query("SELECT COUNT(*) FROM body_goal WHERE updatedAt > :since")
    suspend fun countDirtyBodyGoal(since: Long): Int

    // ---------------- 演示数据 ----------------
    // 演示套不进备份、不进同步、也不进组件，所以清掉时直接硬删，不需要墓碑。

    @Query("DELETE FROM logs WHERE id LIKE 'seed-%'")
    suspend fun purgeDemoLogs()

    @Query("DELETE FROM activities WHERE id LIKE 'seed-%'")
    suspend fun purgeDemoActivities()

    @Query("DELETE FROM goals WHERE activityId LIKE 'seed-%'")
    suspend fun purgeDemoGoals()

    @Query("DELETE FROM body_metrics WHERE id LIKE 'seed-%'")
    suspend fun purgeDemoMetrics()

    @androidx.room.Transaction
    suspend fun purgeDemo() {
        purgeDemoLogs()
        purgeDemoGoals()
        purgeDemoMetrics()
        purgeDemoActivities()
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivities(items: List<ActivityDef>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(items: List<Goal>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(items: List<LogEntry>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetrics(items: List<BodyMetric>)

    // ---------- 同步日志（仅本机） ----------

    @Insert
    suspend fun insertSyncLog(log: SyncLogEntity)

    @Query("SELECT * FROM sync_logs ORDER BY at DESC, id DESC LIMIT :limit")
    fun observeSyncLogs(limit: Int = 20): Flow<List<SyncLogEntity>>

    /** 只留最近 200 条：日志是排障用的，不是账本，不能无限涨 */
    @Query("DELETE FROM sync_logs WHERE id NOT IN (SELECT id FROM sync_logs ORDER BY at DESC, id DESC LIMIT 200)")
    suspend fun trimSyncLogs()

    /**
     * 一次事务铺完整套演示数据。
     *
     * 早先是逐条 upsert：三百多条记录 = 三百多个事务，模拟器上要跑半分多钟，
     * 用户点完开关会看到「今天已记」一条条往上跳，像卡了。
     */
    @androidx.room.Transaction
    suspend fun seedDemo(
        activities: List<ActivityDef>,
        goals: List<Goal>,
        logs: List<LogEntry>,
        metrics: List<BodyMetric>,
    ) {
        insertActivities(activities)
        insertGoals(goals)
        insertLogs(logs)
        insertMetrics(metrics)
    }
}
