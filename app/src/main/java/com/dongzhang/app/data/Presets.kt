package com.dongzhang.app.data

/**
 * 内置运动库。这张表就是「图标怎么来」的答案：
 * 每一项的 emoji 都是挑过的；实在没有合适 emoji 的（比如壶铃、泡沫轴），
 * emoji 留空，界面会自动用运动名的首字画一个方块图标。
 *
 * 新建数据库时全量写入；已存在的库只补缺的（见 AppDatabase 的迁移）。
 */
data class PresetSpec(
    val id: String,
    val name: String,
    val emoji: String,
    val kind: String,
    val unit: String,
    val units: String,
    val color: Int
)

object Presets {

    val GREEN = 0xFFC6F24E.toInt()
    val BLUE = 0xFF6FB2FF.toInt()
    val ORANGE = 0xFFFF7A66.toInt()
    val PURPLE = 0xFFB79BFF.toInt()
    val TEAL = 0xFF4FE0C2.toInt()

    /** 顺序即分组内的展示顺序，也是 sortOrder 的来源 */
    val all: List<PresetSpec> = buildList {
        // ---------------- 球类 ----------------
        add(PresetSpec("basket", "投篮", "\uD83C\uDFC0", ActivityKind.BALL, "次", "次,分钟", GREEN))
        add(PresetSpec("badminton", "羽毛球", "\uD83C\uDFC8", ActivityKind.BALL, "分钟", "分钟,局", GREEN))
        add(PresetSpec("pingpong", "乒乓球", "\uD83C\uDFD3", ActivityKind.BALL, "分钟", "分钟,局", GREEN))
        add(PresetSpec("tennis", "网球", "\uD83C\uDFBE", ActivityKind.BALL, "分钟", "分钟,局", GREEN))
        add(PresetSpec("soccer", "足球", "⚽", ActivityKind.BALL, "分钟", "分钟,场", GREEN))
        add(PresetSpec("volleyball", "排球", "\uD83C\uDFD0", ActivityKind.BALL, "分钟", "分钟,场", GREEN))
        add(PresetSpec("golf", "高尔夫", "⛳", ActivityKind.BALL, "洞", "洞,分钟", GREEN))
        add(PresetSpec("billiards", "台球", "\uD83C\uDFB1", ActivityKind.BALL, "局", "局,分钟", GREEN))

        // ---------------- 力量 ----------------
        add(PresetSpec("gym", "力量训练", "\uD83C\uDFCB", ActivityKind.STRENGTH, "组", "组,分钟", BLUE))
        add(PresetSpec("squat", "深蹲", "\uD83E\uDDB5", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("pullup", "引体向上", "\uD83E\uDDD7", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("pushup", "俯卧撑", "\uD83D\uDCAA", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("bench", "卧推", "\uD83D\uDECF", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("deadlift", "硬拉", "\uD83E\uDEA8", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("abwheel", "健腹轮", "\uD83D\uDEDE", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("glute", "臀桥", "\uD83C\uDF09", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("situp", "仰卧起坐", "", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("kettlebell", "壶铃", "", ActivityKind.STRENGTH, "个", "个,组", BLUE))
        add(PresetSpec("band", "弹力带", "➰", ActivityKind.STRENGTH, "组", "组,分钟", BLUE))
        add(PresetSpec("plank", "平板支撑", "⏱", ActivityKind.STRENGTH, "秒", "秒,分钟", BLUE))

        // ---------------- 有氧 ----------------
        add(PresetSpec("run", "跑步", "\uD83C\uDFC3", ActivityKind.CARDIO, "公里", "公里,分钟", ORANGE))
        add(PresetSpec("walk", "快走", "\uD83D\uDEB6", ActivityKind.CARDIO, "步", "步,分钟", ORANGE))
        add(PresetSpec("bike", "骑行", "\uD83D\uDEB4", ActivityKind.CARDIO, "公里", "公里,分钟", ORANGE))
        add(PresetSpec("rope", "跳绳", "\uD83E\uDEA2", ActivityKind.CARDIO, "个", "个,分钟", ORANGE))
        add(PresetSpec("swim", "游泳", "\uD83C\uDFCA", ActivityKind.CARDIO, "米", "米,分钟", ORANGE))
        add(PresetSpec("stairs", "爬楼梯", "\uD83E\uDEDC", ActivityKind.CARDIO, "层", "层,分钟", ORANGE))
        add(PresetSpec("rowing", "划船机", "\uD83D\uDEA3", ActivityKind.CARDIO, "分钟", "分钟,米", ORANGE))
        add(PresetSpec("elliptical", "椭圆机", "\uD83C\uDF00", ActivityKind.CARDIO, "分钟", "分钟,公里", ORANGE))
        add(PresetSpec("jumpingjack", "开合跳", "\uD83E\uDD98", ActivityKind.CARDIO, "个", "个,分钟", ORANGE))
        add(PresetSpec("burpee", "波比跳", "\uD83D\uDD25", ActivityKind.CARDIO, "个", "个,分钟", ORANGE))
        add(PresetSpec("highknees", "高抬腿", "⚡", ActivityKind.CARDIO, "分钟", "分钟,个", ORANGE))
        add(PresetSpec("aerobics", "健身操", "\uD83D\uDD7A", ActivityKind.CARDIO, "分钟", "分钟", ORANGE))
        add(PresetSpec("boxing", "搏击操", "\uD83E\uDD4A", ActivityKind.CARDIO, "分钟", "分钟,回合", ORANGE))
        add(PresetSpec("hiking", "徒步", "\uD83E\uDD7E", ActivityKind.CARDIO, "公里", "公里,分钟", ORANGE))

        // ---------------- 柔韧 ----------------
        add(PresetSpec("yoga", "瑜伽", "\uD83E\uDDD8", ActivityKind.FLEX, "分钟", "分钟", PURPLE))
        add(PresetSpec("stretch", "拉伸", "\uD83E\uDD38", ActivityKind.FLEX, "分钟", "分钟", PURPLE))
        add(PresetSpec("pilates", "普拉提", "\uD83E\uDE70", ActivityKind.FLEX, "分钟", "分钟", PURPLE))
        add(PresetSpec("foamroll", "泡沫轴", "", ActivityKind.FLEX, "分钟", "分钟", PURPLE))
        add(PresetSpec("baduanjin", "八段锦", "\uD83C\uDF43", ActivityKind.FLEX, "分钟", "分钟", PURPLE))
        add(PresetSpec("taichi", "太极", "☯", ActivityKind.FLEX, "分钟", "分钟", PURPLE))

        // ---------------- 习惯 ----------------
        add(PresetSpec("water", "喝水", "\uD83D\uDCA7", ActivityKind.HABIT, "ml", "ml,杯", TEAL))
        add(PresetSpec("sleep", "睡眠", "\uD83D\uDE34", ActivityKind.HABIT, "小时", "小时", TEAL))
        add(PresetSpec("meditation", "冥想", "\uD83D\uDD6F", ActivityKind.HABIT, "分钟", "分钟", TEAL))
        add(PresetSpec("standing", "站立办公", "\uD83E\uDDCD", ActivityKind.HABIT, "分钟", "分钟", TEAL))
    }

    /**
     * 新建/编辑运动时的图标候选，按分类分组。
     * 拿不准就留空，界面会用运动名首字兜底。
     */
    val emojiGroups: List<Pair<String, List<String>>> = listOf(
        "球类" to listOf(
            "\uD83C\uDFC0", "\uD83C\uDFC8", "\uD83C\uDFD3", "\uD83C\uDFBE", "⚽",
            "\uD83C\uDFD0", "⛳", "\uD83C\uDFB1", "⚾", "\uD83E\uDD4F"
        ),
        "力量" to listOf(
            "\uD83C\uDFCB", "\uD83E\uDDB5", "\uD83E\uDDD7", "\uD83D\uDCAA", "\uD83D\uDECF",
            "\uD83E\uDEA8", "\uD83D\uDEDE", "\uD83C\uDF09", "➰", "⏱", "\uD83D\uDDD1"
        ),
        "有氧" to listOf(
            "\uD83C\uDFC3", "\uD83D\uDEB6", "\uD83D\uDEB4", "\uD83E\uDEA2", "\uD83C\uDFCA",
            "\uD83E\uDEDC", "\uD83D\uDEA3", "\uD83C\uDF00", "\uD83E\uDD98", "\uD83D\uDD25",
            "\uD83D\uDD7A", "\uD83E\uDD4A", "\uD83E\uDD7E", "\uD83E\uDDEF", "\uD83D\uDE82"
        ),
        "柔韧" to listOf(
            "\uD83E\uDDD8", "\uD83E\uDD38", "\uD83E\uDE70", "\uD83C\uDF43", "☯",
            "\uD83C\uDF0A", "\uD83E\uDDD9", "\uD83C\uDF31"
        ),
        "习惯" to listOf(
            "\uD83D\uDCA7", "\uD83D\uDE34", "\uD83D\uDD6F", "\uD83E\uDDCD", "☕",
            "\uD83C\uDF7D", "\uD83D\uDCDA", "\uD83C\uDF1E", "\uD83D\uDCF1", "\uD83D\uDEB7"
        )
    )
}
