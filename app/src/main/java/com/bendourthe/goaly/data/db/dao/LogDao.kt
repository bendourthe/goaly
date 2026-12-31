package com.bendourthe.goaly.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.bendourthe.goaly.data.db.entity.ActivityLogEntity
import com.bendourthe.goaly.data.db.entity.MicroLogEntity
import com.bendourthe.goaly.data.db.entity.NumericReadingEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LogDao {

    // Activity logs

    @Query("SELECT * FROM activity_logs WHERE local_day BETWEEN :fromDay AND :toDay ORDER BY occurred_at, id")
    abstract fun observeActivityBetween(fromDay: Long, toDay: Long): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE local_day BETWEEN :fromDay AND :toDay ORDER BY occurred_at, id")
    abstract suspend fun getActivityBetween(fromDay: Long, toDay: Long): List<ActivityLogEntity>

    @Query("SELECT * FROM activity_logs ORDER BY occurred_at, id")
    abstract suspend fun getAllActivity(): List<ActivityLogEntity>

    @Query("SELECT * FROM activity_logs WHERE source = :source AND local_day = :day ORDER BY occurred_at, id")
    abstract suspend fun getActivityForSourceOnDay(source: String, day: Long): List<ActivityLogEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM activity_logs)")
    abstract suspend fun hasAnyActivity(): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM activity_logs)")
    abstract fun observeHasAnyActivity(): Flow<Boolean>

    @Query("SELECT COUNT(*) FROM activity_logs WHERE metric_id = :metricId")
    abstract suspend fun countActivityForMetric(metricId: Long): Int

    @Query("SELECT * FROM activity_logs WHERE metric_id = :metricId ORDER BY occurred_at DESC, id DESC LIMIT 1")
    abstract suspend fun latestActivityFor(metricId: Long): ActivityLogEntity?

    @Insert
    abstract suspend fun insertActivity(log: ActivityLogEntity): Long

    @Query("DELETE FROM activity_logs WHERE id = :id")
    abstract suspend fun deleteActivity(id: Long)

    @Query("SELECT COUNT(*) FROM activity_logs")
    abstract suspend fun countActivity(): Int

    @Query("DELETE FROM activity_logs")
    abstract suspend fun deleteAllActivity()

    @Query("DELETE FROM numeric_readings")
    abstract suspend fun deleteAllReadings()

    @Query("DELETE FROM micro_logs")
    abstract suspend fun deleteAllMicroLogs()

    @Query("DELETE FROM activity_logs WHERE source = :source AND local_day = :day")
    abstract suspend fun deleteActivityForSourceOnDay(source: String, day: Long)

    // Numeric readings

    @Query("SELECT * FROM numeric_readings WHERE metric_id = :metricId ORDER BY recorded_at, id")
    abstract fun observeReadings(metricId: Long): Flow<List<NumericReadingEntity>>

    @Query("SELECT * FROM numeric_readings ORDER BY recorded_at, id")
    abstract suspend fun getAllReadings(): List<NumericReadingEntity>

    @Insert
    abstract suspend fun insertReading(reading: NumericReadingEntity): Long

    // Micro logs

    @Query("SELECT * FROM micro_logs ORDER BY created_at DESC, id DESC")
    abstract fun observeMicroLogs(): Flow<List<MicroLogEntity>>

    @Query("SELECT * FROM micro_logs ORDER BY created_at, id")
    abstract suspend fun getAllMicroLogs(): List<MicroLogEntity>

    @Insert
    abstract suspend fun insertMicroLog(log: MicroLogEntity): Long
}
