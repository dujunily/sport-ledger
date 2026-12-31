package com.dongzhang.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ActivityDef::class, LogEntry::class, Goal::class, BodyMetric::class, BodyGoal::class, SyncLogEntity::class],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun dao(): DongzhangDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 老库里已经有 21 项，这里只把新增的补进去，已存在的（含用户改过的）一律不动
                val now = System.currentTimeMillis()
                Presets.all.forEachIndexed { i, p ->
                    db.execSQL(
                        "INSERT OR IGNORE INTO activities " +
                            "(id,name,emoji,kind,defaultUnit,units,color,sortOrder,archived,createdAt,updatedAt) " +
                            "VALUES (?,?,?,?,?,?,?,?,0,?,?)",
                        arrayOf<Any?>(
                            p.id, p.name, p.emoji, p.kind, p.unit, p.units,
                            p.color, 500 + i, now, now
                        )
                    )
                }
            }
        }

        /**
         * 2→3：身体指标去重。
         * 老逻辑在同一天反复记录体重会插多条同刻数据，而界面取值按 at 排序时
         * 同刻的先后并不稳定，导致「重新记录了体重但没生效」。
         * 迁移时同一个 (kind, at, reference) 只保留 updatedAt 最新的一条。
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val keep = mutableMapOf<String, MutableList<String>>()
                db.query(
                    "SELECT id, kind, at, reference, deleted FROM body_metrics " +
                        "ORDER BY updatedAt ASC, rowid ASC"
                ).use { c ->
                    while (c.moveToNext()) {
                        val key = "${c.getString(1)}|${c.getLong(2)}|${c.getInt(3)}|${c.getInt(4)}"
                        keep.getOrPut(key) { mutableListOf() }.add(c.getString(0))
                    }
                }
                keep.values.forEach { ids ->
                    // 每组最后一个是 updatedAt 最大的，其余删掉
                    ids.dropLast(1).forEach { id ->
                        db.execSQL("DELETE FROM body_metrics WHERE id = ?", arrayOf<Any?>(id))
                    }
                }
            }
        }

        /**
         * 3→4：给 activities / goals / body_goal 补墓碑列。
         *
         * 云端同步拉回来的是全量快照，删除如果走 DELETE，下一次同步远端那份还在，
         * 记录会被原样拉回来 —— 用户删了又冒出来。所以这三张表改成打标记。
         * logs / body_metrics 本来就带 deleted，不用动。
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activities ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE goals ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE body_goal ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * 4 → 5：目标的主键从「运动」改成「运动 + 周期」，一项运动可以同时有
         * 每日 / 每周 / 每月三个目标。SQLite 改不了主键，只能重建表再把数据搬过去。
         */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `goals_new` (" +
                        "`activityId` TEXT NOT NULL, `metric` TEXT NOT NULL, `target` REAL NOT NULL, " +
                        "`unit` TEXT NOT NULL, `period` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "`deleted` INTEGER NOT NULL, PRIMARY KEY(`activityId`, `period`))"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO `goals_new` " +
                        "(`activityId`,`metric`,`target`,`unit`,`period`,`updatedAt`,`deleted`) " +
                        "SELECT `activityId`,`metric`,`target`,`unit`,`period`,`updatedAt`,`deleted` FROM `goals`"
                )
                db.execSQL("DROP TABLE `goals`")
                db.execSQL("ALTER TABLE `goals_new` RENAME TO `goals`")
            }
        }

        /**
         * 5 → 6：新增同步日志表 sync_logs（仅本机，不上传）。
         * 新表不搬数据，CREATE TABLE IF NOT EXISTS 就够了。
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`at` INTEGER NOT NULL, `level` TEXT NOT NULL, `message` TEXT NOT NULL)"
                )
            }
        }

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "dongzhang.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        seed(db, 0)
                    }
                })
                .build()

        /** 首次启动写入内置运动库。用户可以改、可以删、可以加。 */
        private fun seed(db: SupportSQLiteDatabase, orderBase: Int) {
            val now = System.currentTimeMillis()
            Presets.all.forEachIndexed { i, p ->
                db.execSQL(
                    "INSERT OR IGNORE INTO activities " +
                        "(id,name,emoji,kind,defaultUnit,units,color,sortOrder,archived,createdAt,updatedAt,deleted) " +
                        "VALUES (?,?,?,?,?,?,?,?,0,?,?,0)",
                    arrayOf<Any?>(
                        p.id, p.name, p.emoji, p.kind, p.unit, p.units,
                        p.color, orderBase + i, now, now
                    )
                )
            }
            // 只在预置运动项，不预置任何目标，也不预置体重目标。
            // 目标是用户对自己的承诺，不是安装包该替他决定的东西。
        }
    }
}
