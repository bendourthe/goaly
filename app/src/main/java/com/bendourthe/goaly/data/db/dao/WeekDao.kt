package com.bendourthe.goaly.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.bendourthe.goaly.data.db.entity.WeekEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class WeekDao {

    @Query("SELECT * FROM weeks WHERE week_start_day = :weekStartDay")
    abstract fun observe(weekStartDay: Long): Flow<WeekEntity?>

    @Query("SELECT * FROM weeks WHERE week_start_day = :weekStartDay")
    abstract suspend fun get(weekStartDay: Long): WeekEntity?

    @Query("SELECT * FROM weeks ORDER BY week_start_day")
    abstract suspend fun getAll(): List<WeekEntity>

    @Query("SELECT * FROM weeks WHERE closed_status IS NOT NULL ORDER BY week_start_day DESC")
    abstract fun observeClosed(): Flow<List<WeekEntity>>

    @Query("SELECT * FROM weeks WHERE closed_status IS NOT NULL ORDER BY week_start_day DESC LIMIT 1")
    abstract suspend fun latestClosed(): WeekEntity?

    @Upsert
    abstract suspend fun upsert(week: WeekEntity)

    @Query("DELETE FROM weeks")
    abstract suspend fun deleteAll()

    /** Sets the mode of an open week, creating its row if needed. A closed week is left unchanged. */
    @Transaction
    open suspend fun setMode(weekStartDay: Long, mode: String, at: Long): Boolean {
        val existing = get(weekStartDay)
        if (existing?.closedStatus != null) return false
        upsert(
            (existing ?: WeekEntity(weekStartDay, mode, null, null, null))
                .copy(mode = mode, modeChangedAt = at),
        )
        return true
    }

    /** Stores a closed week's status once; an already-stored status is never overwritten. */
    @Transaction
    open suspend fun storeClosedStatus(weekStartDay: Long, status: String, at: Long): Boolean {
        val existing = get(weekStartDay)
        if (existing?.closedStatus != null) return false
        upsert(
            (existing ?: WeekEntity(weekStartDay, "TARGET", null, null, null))
                .copy(closedStatus = status, closedAt = at),
        )
        return true
    }
}
