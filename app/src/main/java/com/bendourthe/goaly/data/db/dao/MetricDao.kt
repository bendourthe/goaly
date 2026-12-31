package com.bendourthe.goaly.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.bendourthe.goaly.data.db.entity.GoalMetricEntity
import com.bendourthe.goaly.data.db.entity.MilestoneTaskEntity
import com.bendourthe.goaly.data.db.entity.ScheduleSlotEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MetricDao {

    // Metrics

    @Query("SELECT * FROM goal_metrics WHERE category_id = :categoryId ORDER BY sort_order, id")
    abstract fun observeByCategory(categoryId: Long): Flow<List<GoalMetricEntity>>

    @Query("SELECT * FROM goal_metrics ORDER BY category_id, sort_order, id")
    abstract fun observeAll(): Flow<List<GoalMetricEntity>>

    @Query("SELECT * FROM goal_metrics ORDER BY category_id, sort_order, id")
    abstract suspend fun getAll(): List<GoalMetricEntity>

    @Query("SELECT * FROM goal_metrics WHERE is_active = 0 ORDER BY archived_at DESC, id")
    abstract fun observeInactive(): Flow<List<GoalMetricEntity>>

    @Query("SELECT * FROM goal_metrics WHERE id = :id")
    abstract suspend fun getById(id: Long): GoalMetricEntity?

    @Query("SELECT MAX(sort_order) FROM goal_metrics WHERE category_id = :categoryId")
    abstract suspend fun maxSortOrder(categoryId: Long): Int?

    @Insert
    abstract suspend fun insert(metric: GoalMetricEntity): Long

    @Update
    abstract suspend fun update(metric: GoalMetricEntity)

    @Query("UPDATE goal_metrics SET sort_order = :sortOrder WHERE id = :id AND category_id = :categoryId")
    abstract suspend fun setSortOrder(categoryId: Long, id: Long, sortOrder: Int)

    @Query("UPDATE goal_metrics SET is_active = 0, archived_at = :at WHERE id = :id")
    abstract suspend fun archive(id: Long, at: Long)

    @Query("UPDATE goal_metrics SET is_active = 1, archived_at = NULL WHERE id = :id")
    abstract suspend fun restore(id: Long)

    @Query("DELETE FROM goal_metrics WHERE id = :id")
    abstract suspend fun delete(id: Long)

    /** Writes the given order within one category (first id gets sort order 0) in one transaction. */
    @Transaction
    open suspend fun reorder(categoryId: Long, ids: List<Long>) {
        ids.forEachIndexed { index, id -> setSortOrder(categoryId, id, index) }
    }

    // Schedule slots (updated in place, never delete-and-reinsert, so logs keep their slot link)

    @Query("SELECT * FROM schedule_slots WHERE metric_id = :metricId ORDER BY day_of_week, start_minute, id")
    abstract fun observeSlots(metricId: Long): Flow<List<ScheduleSlotEntity>>

    @Query("SELECT * FROM schedule_slots ORDER BY metric_id, day_of_week, start_minute, id")
    abstract fun observeAllSlots(): Flow<List<ScheduleSlotEntity>>

    @Query("SELECT * FROM schedule_slots ORDER BY metric_id, day_of_week, start_minute, id")
    abstract suspend fun getAllSlots(): List<ScheduleSlotEntity>

    @Insert
    abstract suspend fun insertSlot(slot: ScheduleSlotEntity): Long

    @Update
    abstract suspend fun updateSlot(slot: ScheduleSlotEntity)

    @Query("DELETE FROM schedule_slots WHERE id = :id")
    abstract suspend fun deleteSlot(id: Long)

    // Milestone tasks

    @Query("SELECT * FROM milestone_tasks WHERE metric_id = :metricId ORDER BY sort_order, id")
    abstract fun observeTasks(metricId: Long): Flow<List<MilestoneTaskEntity>>

    @Query("SELECT * FROM milestone_tasks ORDER BY metric_id, sort_order, id")
    abstract suspend fun getAllTasks(): List<MilestoneTaskEntity>

    @Insert
    abstract suspend fun insertTask(task: MilestoneTaskEntity): Long

    @Update
    abstract suspend fun updateTask(task: MilestoneTaskEntity)

    @Query("DELETE FROM milestone_tasks WHERE id = :id")
    abstract suspend fun deleteTask(id: Long)
}
