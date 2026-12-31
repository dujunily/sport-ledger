package com.dongzhang.app.core

import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.BodyGoal
import com.dongzhang.app.data.BodyMetric
import com.dongzhang.app.data.DongzhangDao
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.LogEntry
import org.json.JSONObject

/** 恢复结果，用来给用户一句人话：「恢复 12 条记录、3 个体重」 */
data class ImportResult(
    val activities: Int = 0,
    val logs: Int = 0,
    val goals: Int = 0,
    val metrics: Int = 0,
    val bodyGoal: Boolean = false,
    val height: Double = 0.0,
    /** 备份的来源设备。老备份没有这两个字段，就是空串 */
    val deviceId: String = "",
    val deviceName: String = ""
) {
    val touched: Int get() = activities + logs + goals + metrics + if (bodyGoal) 1 else 0

    fun summary(): String {
        if (touched == 0) return "云端已是最新，没有需要合并的内容"
        val parts = ArrayList<String>(4)
        if (logs > 0) parts += "记录 $logs 条"
        if (metrics > 0) parts += "体重 $metrics 条"
        if (goals > 0) parts += "目标 $goals 个"
        if (activities > 0) parts += "运动 $activities 项"
        if (bodyGoal) parts += "体重目标"
        return "已合并 " + parts.joinToString("、")
    }
}

/**
 * 把备份 JSON 合并回本地数据库。
 *
 * 合并规则是「按条取新」：同一个 id 谁的 updatedAt 更新就用谁。
 * 这样恢复不会变成「用三天前的备份覆盖今天的记录」，多设备也不会互相打架。
 * 老版本导出的文件没有 updated_at，就用 exported_at 兜底。
 */
object Importer {

    suspend fun apply(dao: DongzhangDao, json: String): ImportResult {
        val root = JSONObject(json)
        if (root.optString("app") != "dongzhang") {
            throw IllegalArgumentException("这不是动账的备份文件")
        }
        val fallbackTs = root.optLong("exported_at", 0L)

        var nActs = 0
        var nLogs = 0
        var nGoals = 0
        var nMetrics = 0
        var bodyGoalMerged = false

        // ---------- 运动定义 ----------
        val localActs = dao.activitiesOnce().associateBy { it.id }
        val actArr = root.optJSONArray("activities")
        if (actArr != null) {
            for (i in 0 until actArr.length()) {
                val o = actArr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val ts = o.optLong("updated_at", fallbackTs)
                val cur = localActs[id]
                if (cur != null && ts <= cur.updatedAt) continue
                dao.upsertActivity(
                    ActivityDef(
                        id = id,
                        name = o.optString("name", cur?.name ?: id),
                        emoji = o.optString("emoji", cur?.emoji ?: ""),
                        kind = o.optString("kind", cur?.kind ?: "cardio"),
                        defaultUnit = o.optString("default_unit", cur?.defaultUnit ?: "次"),
                        units = o.optString("units", cur?.units ?: "次"),
                        color = o.optInt("color", cur?.color ?: 0xFFC6F24E.toInt()),
                        sortOrder = o.optInt("sort_order", cur?.sortOrder ?: 0),
                        archived = o.optBoolean("archived", cur?.archived ?: false),
                        createdAt = o.optLong("created_at", cur?.createdAt ?: ts),
                        updatedAt = ts
                    )
                )
                nActs++
            }
        }

        // ---------- 记录 ----------
        val localLogs = dao.logsAllOnce().associateBy { it.id }
        val logArr = root.optJSONArray("logs")
        if (logArr != null) {
            for (i in 0 until logArr.length()) {
                val o = logArr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val ts = o.optLong("updated_at", fallbackTs)
                val cur = localLogs[id]
                if (cur != null && ts <= cur.updatedAt) continue
                dao.upsertLog(
                    LogEntry(
                        id = id,
                        activityId = o.optString("activity_id", cur?.activityId ?: continue),
                        value = o.optDouble("value", cur?.value ?: 0.0),
                        unit = o.optString("unit", cur?.unit ?: "次"),
                        at = o.optLong("at", cur?.at ?: ts),
                        note = o.optString("note", cur?.note ?: ""),
                        source = o.optString("source", cur?.source ?: "manual"),
                        deleted = o.optBoolean("deleted", cur?.deleted ?: false),
                        updatedAt = ts
                    )
                )
                nLogs++
            }
        }

        // ---------- 目标 ----------
        val localGoals = dao.goalsOnce().associateBy { it.activityId }
        val goalArr = root.optJSONArray("goals")
        if (goalArr != null) {
            for (i in 0 until goalArr.length()) {
                val o = goalArr.optJSONObject(i) ?: continue
                val aid = o.optString("activity_id")
                if (aid.isBlank()) continue
                val ts = o.optLong("updated_at", fallbackTs)
                val cur = localGoals[aid]
                if (cur != null && ts <= cur.updatedAt) continue
                dao.upsertGoal(
                    Goal(
                        activityId = aid,
                        metric = o.optString("metric", cur?.metric ?: "amount"),
                        target = o.optDouble("target", cur?.target ?: 0.0),
                        unit = o.optString("unit", cur?.unit ?: "次"),
                        period = o.optString("period", cur?.period ?: "week"),
                        updatedAt = ts
                    )
                )
                nGoals++
            }
        }

        // ---------- 身体数据 ----------
        val localMetrics = dao.metricsAllOnce().associateBy { it.id }
        val metricArr = root.optJSONArray("body_metrics")
        if (metricArr != null) {
            for (i in 0 until metricArr.length()) {
                val o = metricArr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val ts = o.optLong("updated_at", fallbackTs)
                val cur = localMetrics[id]
                if (cur != null && ts <= cur.updatedAt) continue
                dao.upsertMetric(
                    BodyMetric(
                        id = id,
                        kind = o.optString("kind", cur?.kind ?: "weight"),
                        value = o.optDouble("value", cur?.value ?: 0.0),
                        at = o.optLong("at", cur?.at ?: ts),
                        reference = o.optBoolean("reference", cur?.reference ?: false),
                        deleted = o.optBoolean("deleted", cur?.deleted ?: false),
                        updatedAt = ts
                    )
                )
                nMetrics++
            }
        }

        root.optJSONObject("body_goal")?.let { o ->
            val ts = o.optLong("updated_at", fallbackTs)
            val cur = dao.bodyGoalOnce()
            if (cur == null || ts > cur.updatedAt) {
                dao.upsertBodyGoal(
                    BodyGoal(
                        id = 1,
                        startWeight = o.optDouble("start_weight", cur?.startWeight ?: 0.0),
                        targetWeight = o.optDouble("target_weight", cur?.targetWeight ?: 0.0),
                        updatedAt = ts
                    )
                )
                bodyGoalMerged = true
            }
        }

        return ImportResult(
            activities = nActs,
            logs = nLogs,
            goals = nGoals,
            metrics = nMetrics,
            bodyGoal = bodyGoalMerged,
            height = root.optDouble("height_cm", 0.0),
            deviceId = root.optString("device"),
            deviceName = root.optString("device_name")
        )
    }
}
