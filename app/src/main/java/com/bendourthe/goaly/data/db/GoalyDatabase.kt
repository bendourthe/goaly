package com.bendourthe.goaly.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.bendourthe.goaly.data.db.dao.CategoryDao
import com.bendourthe.goaly.data.db.dao.LogDao
import com.bendourthe.goaly.data.db.dao.MetricDao
import com.bendourthe.goaly.data.db.dao.RitualDao
import com.bendourthe.goaly.data.db.dao.WeekDao
import com.bendourthe.goaly.data.db.dao.XpDao
import com.bendourthe.goaly.data.db.entity.ActivityLogEntity
import com.bendourthe.goaly.data.db.entity.GoalCategoryEntity
import com.bendourthe.goaly.data.db.entity.GoalMetricEntity
import com.bendourthe.goaly.data.db.entity.MicroLogEntity
import com.bendourthe.goaly.data.db.entity.MilestoneTaskEntity
import com.bendourthe.goaly.data.db.entity.NumericReadingEntity
import com.bendourthe.goaly.data.db.entity.RitualSessionEntity
import com.bendourthe.goaly.data.db.entity.ScheduleSlotEntity
import com.bendourthe.goaly.data.db.entity.WeekEntity

@Database(
    entities = [
        GoalCategoryEntity::class,
        GoalMetricEntity::class,
        ScheduleSlotEntity::class,
        MilestoneTaskEntity::class,
        ActivityLogEntity::class,
        NumericReadingEntity::class,
        MicroLogEntity::class,
        RitualSessionEntity::class,
        WeekEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class GoalyDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun metricDao(): MetricDao
    abstract fun logDao(): LogDao
    abstract fun ritualDao(): RitualDao
    abstract fun weekDao(): WeekDao
    abstract fun xpDao(): XpDao

    companion object {
        const val NAME = "goaly.db"

        fun build(context: Context): GoalyDatabase =
            Room.databaseBuilder(context, GoalyDatabase::class.java, NAME).build()
    }
}
