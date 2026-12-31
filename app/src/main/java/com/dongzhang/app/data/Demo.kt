package com.dongzhang.app.data

import com.dongzhang.app.core.T
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 演示数据（示例账本）。
 *
 * 不建第二张表、也不加 demoMode 字段：整套示例记录的 id 都以 [PREFIX] 开头，
 * 「这条记录属于演示那一套」就等于「id 是不是这个前缀」。
 *
 * 这么做的好处是不用改表结构、不用迁移；用户把「篮球」改名成自己的项目、
 * 或者把示例体重改成真体重，都还认得出它是哪一套 —— 名字会变，id 不会。
 */
object DemoIds {
    const val PREFIX = "seed-"

    const val BASKET = "${PREFIX}basket"
    const val BADMINTON = "${PREFIX}badminton"
    const val RUN = "${PREFIX}run"
    const val SQUAT = "${PREFIX}squat"
    const val PLANK = "${PREFIX}plank"
    const val WATER = "${PREFIX}water"
    const val SWIM = "${PREFIX}swim"
    const val ROPE = "${PREFIX}rope"
    const val BIKE = "${PREFIX}bike"
    const val HIKE = "${PREFIX}hike"
    const val YOGA = "${PREFIX}yoga"
    const val SITUP = "${PREFIX}situp"
    const val PULLUP = "${PREFIX}pullup"
    const val PUSHUP = "${PREFIX}pushup"
    const val STRETCH = "${PREFIX}stretch"
    const val ELLIPTICAL = "${PREFIX}elliptical"
    const val SPIN = "${PREFIX}spin"
    const val FOOTBALL = "${PREFIX}football"
    const val PINGPONG = "${PREFIX}pingpong"
    const val TENNIS = "${PREFIX}tennis"
    const val SLEEP = "${PREFIX}sleep"
    const val MEDS = "${PREFIX}meds"

    fun isDemo(id: String?): Boolean = id != null && id.startsWith(PREFIX)
}

/**
 * 数据源：同一个库里并存的两套数据，同一时刻只把其中一套呈现给用户。
 *
 * 两套数据都留在库里，[DataSource] 只是一个「看哪一套」的开关：
 * 切过去不动任何数据，切回来自己的记录原样都在。
 */
enum class DataSource(val key: String, val label: String) {
    MINE("mine", "我的数据"),
    DEMO("demo", "演示数据");

    val isDemo: Boolean get() = this == DEMO

    /** 在这一套里新建记录时用的 id：演示套带 `seed-` 前缀，天然归到演示那一边 */
    fun newId(): String =
        if (isDemo) DemoIds.PREFIX + UUID.randomUUID().toString() else UUID.randomUUID().toString()

    /** 运动定义的 id：用户的自己建的可能本来就带 u 前缀，演示套统一加 seed- */
    fun newActivityId(): String =
        if (isDemo) DemoIds.PREFIX + "u" + UUID.randomUUID().toString().take(8)
        else "u" + UUID.randomUUID().toString().take(8)

    /** 喝水在演示套里是另一项运动，不能和真实账本的 water 混在一起 */
    val waterId: String get() = if (isDemo) DemoIds.WATER else "water"

    companion object {
        fun of(key: String?): DataSource = entries.firstOrNull { it.key == key } ?: MINE
        fun of(demo: Boolean): DataSource = if (demo) DEMO else MINE
    }
}

/**
 * 一套数据的规模。设置页拿它显示「我的数据 12 条记录 · 6 项运动」，
 * 清空确认框里也拿它列清单 —— 用户点「清空」之前得看清会删掉什么。
 */
data class DataStats(
    val activities: Int = 0,
    val logs: Int = 0,
    val days: Int = 0,
    val firstAt: Long = 0L,
    val lastAt: Long = 0L,
) {
    val present: Boolean get() = logs > 0 || activities > 0

    val brief: String
        get() = if (!present) {
            "还没有记录"
        } else {
            buildString {
                append("$logs 条记录 · $activities 项运动")
                if (days > 0) append(" · $days 天有动")
            }
        }

    val summary: String
        get() = if (!present) {
            "空"
        } else {
            "$logs 条记录 · $activities 项运动 · $days 天有动"
        }
}

/**
 * 示例账本：一个每周动四五次的人，最近六周的记录。
 *
 * 全部按「今天」往前推着生成，任何时候打开演示都是新鲜的；
 * 随机数固定种子，同一天打开看到的是同一份账，不会每次都变。
 */
object DemoSeed {

    fun activities(): List<ActivityDef> = listOf(
        ActivityDef(
            id = DemoIds.BASKET, name = "投篮", emoji = "\uD83C\uDFC0",
            kind = ActivityKind.BALL, defaultUnit = "次", units = "次,分钟",
            color = 0xFFFF8A4C.toInt(), sortOrder = 0
        ),
        ActivityDef(
            id = DemoIds.BADMINTON, name = "羽毛球", emoji = "\uD83C\uDFC8",
            kind = ActivityKind.BALL, defaultUnit = "分钟", units = "分钟,局",
            color = 0xFF7C6BD6.toInt(), sortOrder = 1
        ),
        ActivityDef(
            id = DemoIds.RUN, name = "跑步", emoji = "\uD83C\uDFC3",
            kind = ActivityKind.CARDIO, defaultUnit = "公里", units = "公里,分钟",
            color = 0xFF2FA6B8.toInt(), sortOrder = 2
        ),
        ActivityDef(
            id = DemoIds.SQUAT, name = "深蹲", emoji = "\uD83E\uDDB5",
            kind = ActivityKind.STRENGTH, defaultUnit = "个", units = "个,组",
            color = 0xFF3E7BD6.toInt(), sortOrder = 3
        ),
        ActivityDef(
            id = DemoIds.PLANK, name = "平板支撑", emoji = "⏱",
            kind = ActivityKind.STRENGTH, defaultUnit = "秒", units = "秒,分钟",
            color = 0xFFD96B4A.toInt(), sortOrder = 4
        ),
        ActivityDef(
            id = DemoIds.WATER, name = "喝水", emoji = "\uD83D\uDCA7",
            kind = ActivityKind.HABIT, defaultUnit = "ml", units = "ml,杯",
            color = 0xFF2FA6B8.toInt(), sortOrder = 5
        ),
        ActivityDef(
            id = DemoIds.SWIM, name = "游泳", emoji = "\uD83C\uDFCA",
            kind = ActivityKind.CARDIO, defaultUnit = "米", units = "米,分钟",
            color = 0xFF4A90D9.toInt(), sortOrder = 6
        ),
        ActivityDef(
            id = DemoIds.ROPE, name = "跳绳", emoji = "\uD83E\uDD38",
            kind = ActivityKind.CARDIO, defaultUnit = "个", units = "个,分钟",
            color = 0xFFE0A030.toInt(), sortOrder = 7
        ),
        ActivityDef(
            id = DemoIds.BIKE, name = "骑行", emoji = "\uD83D\uDEB4",
            kind = ActivityKind.CARDIO, defaultUnit = "公里", units = "公里,分钟",
            color = 0xFF2E8B57.toInt(), sortOrder = 8
        ),
        ActivityDef(
            id = DemoIds.HIKE, name = "爬山", emoji = "\uD83E\uDDD7",
            kind = ActivityKind.CARDIO, defaultUnit = "公里", units = "公里,小时",
            color = 0xFF6B8E23.toInt(), sortOrder = 9
        ),
        ActivityDef(
            id = DemoIds.ELLIPTICAL, name = "椭圆机", emoji = "\uD83C\uDFC3",
            kind = ActivityKind.CARDIO, defaultUnit = "分钟", units = "分钟,次",
            color = 0xFF5F9EA0.toInt(), sortOrder = 10
        ),
        ActivityDef(
            id = DemoIds.SPIN, name = "动感单车", emoji = "\uD83D\uDEB2",
            kind = ActivityKind.CARDIO, defaultUnit = "分钟", units = "分钟,公里",
            color = 0xFF8B4513.toInt(), sortOrder = 11
        ),
        ActivityDef(
            id = DemoIds.FOOTBALL, name = "足球", emoji = "\u26BD",
            kind = ActivityKind.BALL, defaultUnit = "分钟", units = "分钟,场",
            color = 0xFF3CB371.toInt(), sortOrder = 12
        ),
        ActivityDef(
            id = DemoIds.PINGPONG, name = "乒乓球", emoji = "\uD83C\uDFD3",
            kind = ActivityKind.BALL, defaultUnit = "局", units = "局,分钟",
            color = 0xFFFF6B6B.toInt(), sortOrder = 13
        ),
        ActivityDef(
            id = DemoIds.TENNIS, name = "网球", emoji = "\uD83C\uDFBE",
            kind = ActivityKind.BALL, defaultUnit = "局", units = "局,分钟",
            color = 0xFFBDB76B.toInt(), sortOrder = 14
        ),
        ActivityDef(
            id = DemoIds.YOGA, name = "瑜伽", emoji = "\uD83E\uDDD8",
            kind = ActivityKind.FLEX, defaultUnit = "分钟", units = "分钟,次",
            color = 0xFF9370DB.toInt(), sortOrder = 15
        ),
        ActivityDef(
            id = DemoIds.STRETCH, name = "拉伸", emoji = "\uD83E\uDDCD",
            kind = ActivityKind.FLEX, defaultUnit = "分钟", units = "分钟,次",
            color = 0xFF20B2AA.toInt(), sortOrder = 16
        ),
        ActivityDef(
            id = DemoIds.SITUP, name = "仰卧起坐", emoji = "\uD83D\uDCAA",
            kind = ActivityKind.STRENGTH, defaultUnit = "个", units = "个,组",
            color = 0xFF4169E1.toInt(), sortOrder = 17
        ),
        ActivityDef(
            id = DemoIds.PUSHUP, name = "俯卧撑", emoji = "\uD83D\uDCAA",
            kind = ActivityKind.STRENGTH, defaultUnit = "个", units = "个,组",
            color = 0xFFDC143C.toInt(), sortOrder = 18
        ),
        ActivityDef(
            id = DemoIds.PULLUP, name = "引体向上", emoji = "\uD83D\uDCAA",
            kind = ActivityKind.STRENGTH, defaultUnit = "个", units = "个,组",
            color = 0xFF708090.toInt(), sortOrder = 19
        ),
        ActivityDef(
            id = DemoIds.SLEEP, name = "早睡", emoji = "\uD83C\uDF19",
            kind = ActivityKind.HABIT, defaultUnit = "次", units = "次",
            color = 0xFF4B0082.toInt(), sortOrder = 20
        ),
        ActivityDef(
            id = DemoIds.MEDS, name = "吃药", emoji = "\uD83D\uDC8A",
            kind = ActivityKind.HABIT, defaultUnit = "次", units = "次",
            color = 0xFF008B8B.toInt(), sortOrder = 21
        ),
    )

    fun goals(): List<Goal> = listOf(
        // 同一项运动可以同时有每日 / 每周 / 每月三个目标，各自按自己的周期算
        Goal(activityId = DemoIds.BASKET, metric = "amount", target = 300.0, unit = "次", period = "week"),
        Goal(activityId = DemoIds.BASKET, metric = "amount", target = 1200.0, unit = "次", period = "month"),
        Goal(activityId = DemoIds.RUN, metric = "days", target = 3.0, unit = "天", period = "week"),
        Goal(activityId = DemoIds.RUN, metric = "amount", target = 5.0, unit = "公里", period = "day"),
        Goal(activityId = DemoIds.WATER, metric = "amount", target = 1800.0, unit = "ml", period = "day"),
        Goal(activityId = DemoIds.SQUAT, metric = "amount", target = 600.0, unit = "个", period = "month"),
    )

    /**
     * 六周的记录。节奏按「周一跑步、周二周四打球、周三练腿、周末羽毛球」排，
     * 留出休息日，看起来才像真人记的，而不是每天填满的假数据。
     */
    fun logs(now: Long = T.now()): List<LogEntry> {
        val rnd = Random(seed = 7)
        val today = T.startOfDay(now)
        val out = ArrayList<LogEntry>()
        var seq = 0

        fun push(activityId: String, value: Double, unit: String, at: Long, note: String = "") {
            seq += 1
            out.add(
                LogEntry(
                    id = "${DemoIds.PREFIX}log-${seq.toString().padStart(3, '0')}",
                    activityId = activityId,
                    value = value,
                    unit = unit,
                    at = at,
                    note = note,
                    source = "manual",
                    updatedAt = at
                )
            )
        }

        for (back in 44 downTo 0) {
            val dayStart = today - back * 86_400_000L
            val weekday = T.toDate(dayStart).dayOfWeek.value // 1=周一
            val evening = dayStart + 19 * 3_600_000L

            when (weekday) {
                1 -> { // 周一：跑步
                    val km = listOf(5.0, 6.0, 4.5, 6.2).let { it[rnd.nextInt(it.size)] }
                    push(DemoIds.RUN, km, "公里", evening, "")
                }
                2 -> { // 周二：投篮
                    val shots = listOf(120.0, 150.0, 90.0, 180.0).let { it[rnd.nextInt(it.size)] }
                    push(DemoIds.BASKET, shots, "次", evening, if (rnd.nextBoolean()) "三分线外多练了会儿" else "")
                }
                3 -> { // 周三：练腿
                    val squat = listOf(60.0, 75.0, 50.0).let { it[rnd.nextInt(it.size)] }
                    push(DemoIds.SQUAT, squat, "个", evening, "4 组")
                }
                4 -> { // 周四：投篮
                    val shots = listOf(100.0, 140.0, 160.0).let { it[rnd.nextInt(it.size)] }
                    push(DemoIds.BASKET, shots, "次", evening, "")
                    if (rnd.nextInt(100) < 55) {
                        push(DemoIds.PLANK, listOf(60.0, 90.0, 75.0).let { it[rnd.nextInt(it.size)] }, "秒", evening + 1_800_000L, "")
                    }
                }
                5 -> { // 周五：跑步或休息
                    if (rnd.nextInt(100) < 65) {
                        push(DemoIds.RUN, listOf(4.0, 5.0, 3.5).let { it[rnd.nextInt(it.size)] }, "公里", evening, "")
                    }
                }
                6 -> { // 周六：羽毛球
                    val minutes = listOf(90.0, 120.0, 60.0).let { it[rnd.nextInt(it.size)] }
                    push(DemoIds.BADMINTON, minutes, "分钟", dayStart + 15 * 3_600_000L, "和同事约的场")
                }
                else -> Unit // 周日休息
            }

            // 喝水：每天 5~7 次 × 200 ml，集中在白天
            val cups = 5 + rnd.nextInt(3)
            repeat(cups) { i ->
                val hour = 8 + i * 2
                push(DemoIds.WATER, 200.0, "ml", dayStart + hour * 3_600_000L + (rnd.nextInt(40) * 60_000L), "")
            }
        }
        // 今天还没到点的时段不能写进去：否则上午打开演示数据，「今天已记」里会躺着
        // 下午四点喝的水，看着就像 App 算错了时间。
        val cutoff = now - 60_000L
        return out.filter { it.at <= cutoff }
    }

    /** 体重：六周里从 72.4 缓慢降到 71.2，隔几天称一次 */
    fun weights(now: Long = T.now()): List<BodyMetric> {
        val rnd = Random(seed = 11)
        val today = T.startOfDay(now)
        val points = listOf(0, 6, 12, 19, 26, 33, 40)
        return points.mapIndexed { i, back ->
            val t = today - back * 86_400_000L + 7 * 3_600_000L
            val base = 72.4 - i * 0.17
            BodyMetric(
                id = "${DemoIds.PREFIX}w-$i",
                kind = "weight",
                value = ((base + (rnd.nextDouble() - 0.5) * 0.4) * 10).roundToInt() / 10.0,
                at = t,
                updatedAt = t
            )
        }
    }

    /** 演示套的规模，给「清空演示数据」确认框用 */
    fun stats(logs: List<LogEntry>, activities: List<ActivityDef>): DataStats {
        val mine = logs.filter { DemoIds.isDemo(it.id) && !it.deleted }
        return DataStats(
            activities = activities.count { DemoIds.isDemo(it.id) && !it.archived },
            logs = mine.size,
            days = mine.map { T.startOfDay(it.at) }.distinct().size,
            firstAt = mine.minOfOrNull { it.at } ?: 0L,
            lastAt = mine.maxOfOrNull { it.at } ?: 0L,
        )
    }
}
