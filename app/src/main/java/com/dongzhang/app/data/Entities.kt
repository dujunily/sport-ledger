package com.dongzhang.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * 参与云端合并的记录都要能回答这三个问题：我是谁、我什么时候改的、我是不是被删了。
 *
 * 「被删了」必须是墓碑（deleted=1）而不是真的 DELETE：
 * 云端拉回来的是全量快照，本机硬删一条之后，下一次同步远端那份还在，
 * 记录会被原样拉回来 —— 删了又冒出来。所以删除一律打标记，行永远留着。
 */
interface SyncRecord {
    /** 合并用的主键。Goal 没有 id 字段，用 activityId 顶上 */
    val syncId: String
    val syncUpdatedAt: Long
    val syncDeleted: Boolean
}

/**
 * 运动库的分类。存在 activities.kind 里，只影响分组和展示，不参与统计。
 * habit 类是习惯（喝水、睡眠），其余都是运动。
 */
object ActivityKind {
    const val BALL = "ball"
    const val STRENGTH = "strength"
    const val CARDIO = "cardio"
    const val FLEX = "flex"
    const val HABIT = "habit"

    /** 最早版本的库只有 sport/habit 两类，老数据还在用，读的时候要认得 */
    const val SPORT = "sport"

    /** 抽屉里的分组顺序。sport 是历史遗留，放最前，老用户的老项聚在一起 */
    val order = listOf(SPORT, BALL, STRENGTH, CARDIO, FLEX, HABIT)

    /** 新建运动时能选的分类，历史遗留的 sport 不该再被选出来 */
    val selectable = listOf(BALL, STRENGTH, CARDIO, FLEX, HABIT)

    fun label(kind: String): String = when (kind) {
        BALL -> "球类"
        STRENGTH -> "力量"
        CARDIO -> "有氧"
        FLEX -> "柔韧"
        HABIT -> "习惯"
        SPORT -> "运动"
        else -> "其他"
    }

    fun isHabit(kind: String): Boolean = kind == HABIT
}

/**
 * 运动/习惯定义。kind 见 [ActivityKind]：分组和展示用，不参与统计。
 * 喝水不单独建模：它就是一条 habit 记录，单位 ml。
 */
@Serializable
@Entity(tableName = "activities")
data class ActivityDef(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val kind: String = ActivityKind.CARDIO,
    val defaultUnit: String,
    val units: String,
    val color: Int = 0xFFC6F24E.toInt(),
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** 墓碑。删运动只打标记，硬删会被云端拉回来 */
    val deleted: Boolean = false
) : SyncRecord {
    override val syncId: String get() = id
    override val syncUpdatedAt: Long get() = updatedAt
    override val syncDeleted: Boolean get() = deleted
    /** 单位列表，逗号分隔存在一个字段里，避免再建一张表 */
    val unitList: List<String>
        get() = units.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    /**
     * 界面上真正显示的图标。
     * 有些运动根本找不到贴切的 emoji（壶铃、泡沫轴），与其硬塞一个牛头不对马嘴的，
     * 不如留空，界面自动取运动名首字画一个方块图标。
     */
    val icon: String
        get() = emoji.trim().ifEmpty { name.trim().take(1).ifEmpty { "·" } }

    /** true 表示这条没有 emoji，走的是「首字方块」 */
    val iconIsLetter: Boolean
        get() = emoji.trim().isEmpty()
}

/**
 * 一条记录 = 数量 + 单位 + 时间点。
 * 故意不存开始/结束时间：想记时长就是「分钟」这个单位的事。
 */
@Serializable
@Entity(tableName = "logs")
data class LogEntry(
    @PrimaryKey val id: String,
    val activityId: String,
    val value: Double,
    val unit: String,
    val at: Long,
    val note: String = "",
    val source: String = "manual",
    val deleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) : SyncRecord {
    override val syncId: String get() = id
    override val syncUpdatedAt: Long get() = updatedAt
    override val syncDeleted: Boolean get() = deleted
}

/**
 * 一个目标 = 某项运动 + 某个周期里要达成的量。
 *
 * 主键是**运动 + 周期**：同一项运动可以同时有每日、每周、每月三个目标，
 * 各自独立算进度。以前主键只有 activityId，改周期等于把原来的目标覆写掉，
 * 三个维度只能留一个——这是不对的，日目标和月目标本来就是两件事。
 *
 * metric: amount = 累计量 / days = 打卡天数
 * period: day / week / month
 */
@Serializable
@Entity(tableName = "goals", primaryKeys = ["activityId", "period"])
data class Goal(
    val activityId: String,
    val metric: String = "amount",
    val target: Double,
    val unit: String,
    val period: String = "week",
    val updatedAt: Long = System.currentTimeMillis(),
    /** 墓碑。删目标只打标记，硬删会被云端拉回来 */
    val deleted: Boolean = false
) : SyncRecord {
    override val syncId: String get() = "$activityId:$period"
    override val syncUpdatedAt: Long get() = updatedAt
    override val syncDeleted: Boolean get() = deleted
}

/** 周期的固定顺序：界面上按日→周→月排，别让顺序每次都不一样 */
val GOAL_PERIODS = listOf("day", "week", "month")

/** 周期的中文说法，界面上到处要用，别在四个地方各写一遍 */
fun Goal.periodLabel(): String = when (period) {
    "day" -> "每日"
    "month" -> "每月"
    else -> "每周"
}

/** 一句话描述，例如「每周 800 次」「每月打卡 20 天」 */
fun Goal.describe(): String =
    if (metric == "days") "${periodLabel()}打卡 ${com.dongzhang.app.core.Fmt.v(target)} 天"
    else "${periodLabel()} ${com.dongzhang.app.core.Fmt.v(target)} $unit"

@Serializable
@Entity(tableName = "body_metrics")
data class BodyMetric(
    @PrimaryKey val id: String,
    val kind: String,                // weight / fat / waist / height
    val value: Double,
    val at: Long,
    val reference: Boolean = false,  // 晚上称的参考值，不进均线
    val deleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) : SyncRecord {
    override val syncId: String get() = id
    override val syncUpdatedAt: Long get() = updatedAt
    override val syncDeleted: Boolean get() = deleted
}

@Serializable
@Entity(tableName = "body_goal")
data class BodyGoal(
    @PrimaryKey val id: Int = 1,
    val startWeight: Double,
    val targetWeight: Double,
    val updatedAt: Long = System.currentTimeMillis(),
    /** 墓碑。体重目标只有一行，删掉也要留标记，否则会被云端拉回来 */
    val deleted: Boolean = false
) : SyncRecord {
    override val syncId: String get() = id.toString()
    override val syncUpdatedAt: Long get() = updatedAt
    override val syncDeleted: Boolean get() = deleted
}

/** 同步日志，仅本机保存（最多 200 条），不上传、不参与合并 */
@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long = 0,
    val level: String = "INFO",
    val message: String = "",
)
