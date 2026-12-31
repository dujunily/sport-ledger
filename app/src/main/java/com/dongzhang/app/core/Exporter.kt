package com.dongzhang.app.core

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.BodyGoal
import com.dongzhang.app.data.BodyMetric
import com.dongzhang.app.data.DemoIds
import com.dongzhang.app.data.DongzhangDao
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.LogEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * 一份可以直接落盘/上传的快照。
 * 故意不传 AppUiState：UI 层的列表过滤掉了 deleted=0，墓碑就丢了，
 * 恢复时「本地删过的东西」会被云端老数据复活。
 */
data class ExportData(
    val activities: List<ActivityDef>,
    val logs: List<LogEntry>,
    val goals: List<Goal>,
    val metrics: List<BodyMetric>,
    val bodyGoal: BodyGoal?,
    val height: Double
)

/**
 * 导出完整可恢复的 JSON。
 * schema 2 起带上 updatedAt / deleted / archived：恢复时按时间戳合并，删除作为墓碑同步。
 */
object Exporter {

    const val SCHEMA = 2

    /**
     * 直接从数据库取全量（含墓碑与归档），备份与导出共用。
     *
     * **演示数据一律不进快照**：那是给用户看的示例，不是他的账。
     * 混进去的话，换台手机恢复一次就会凭空多出几十条假记录，
     * 而且演示套的 id 有固定前缀，恢复后再清也清不干净。
     */
    suspend fun snapshot(dao: DongzhangDao, height: Double): ExportData = ExportData(
        activities = dao.activitiesOnce().filter { !DemoIds.isDemo(it.id) },
        logs = dao.logsAllOnce().filter { !DemoIds.isDemo(it.id) },
        goals = dao.goalsOnce().filter { !DemoIds.isDemo(it.activityId) },
        metrics = dao.metricsAllOnce().filter { !DemoIds.isDemo(it.id) },
        bodyGoal = dao.bodyGoalOnce(),
        height = height
    )

    fun buildJson(d: ExportData, deviceId: String = ""): String {
        val root = JSONObject()
        root.put("app", "dongzhang")
        root.put("schema", SCHEMA)
        root.put("exported_at", System.currentTimeMillis())
        root.put("height_cm", d.height)
        // 归属标记：共用坚果云账号时，靠它认出「这份备份是另一台设备写的」
        root.put("device", deviceId)
        root.put("device_name", deviceName())

        val acts = JSONArray()
        d.activities.forEach { a ->
            acts.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("emoji", a.emoji)
                    put("kind", a.kind)
                    put("default_unit", a.defaultUnit)
                    put("units", a.units)
                    put("color", a.color)
                    put("sort_order", a.sortOrder)
                    put("archived", a.archived)
                    put("created_at", a.createdAt)
                    put("updated_at", a.updatedAt)
                }
            )
        }
        root.put("activities", acts)

        val logs = JSONArray()
        d.logs.forEach { l ->
            logs.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("activity_id", l.activityId)
                    put("value", l.value)
                    put("unit", l.unit)
                    put("at", l.at)
                    put("note", l.note)
                    put("source", l.source)
                    put("deleted", l.deleted)
                    put("updated_at", l.updatedAt)
                }
            )
        }
        root.put("logs", logs)

        val goals = JSONArray()
        d.goals.forEach { g ->
            goals.put(
                JSONObject().apply {
                    put("activity_id", g.activityId)
                    put("metric", g.metric)
                    put("target", g.target)
                    put("unit", g.unit)
                    put("period", g.period)
                    put("updated_at", g.updatedAt)
                }
            )
        }
        root.put("goals", goals)

        val metrics = JSONArray()
        d.metrics.forEach { m ->
            metrics.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("kind", m.kind)
                    put("value", m.value)
                    put("at", m.at)
                    put("reference", m.reference)
                    put("deleted", m.deleted)
                    put("updated_at", m.updatedAt)
                }
            )
        }
        root.put("body_metrics", metrics)

        d.bodyGoal?.let { bg ->
            root.put(
                "body_goal",
                JSONObject().apply {
                    put("start_weight", bg.startWeight)
                    put("target_weight", bg.targetWeight)
                    put("updated_at", bg.updatedAt)
                }
            )
        }

        return root.toString(2)
    }

    /** 机型名，只用来在同步页告诉用户「云端这份备份是哪台手机写的」 */
    private fun deviceName(): String {
        val brand = Build.BRAND.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return when {
            model.isBlank() -> brand.ifBlank { "未知设备" }
            brand.isBlank() || model.startsWith(brand, ignoreCase = true) -> model
            else -> "$brand $model"
        }
    }

    /** 写到系统「下载」目录，返回可读位置 */
    fun writeToDownloads(ctx: Context, json: String): String {
        val name = "dongzhang-${LocalDate.now()}.json"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                return "下载/$name"
            }
        }
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val f = File(dir, name)
        f.writeText(json)
        return f.absolutePath
    }
}
