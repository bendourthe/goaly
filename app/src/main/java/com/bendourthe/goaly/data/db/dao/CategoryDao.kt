package com.bendourthe.goaly.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.bendourthe.goaly.data.db.entity.GoalCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CategoryDao {

    @Query("SELECT * FROM goal_categories WHERE is_archived = 0 ORDER BY sort_order, id")
    abstract fun observeActive(): Flow<List<GoalCategoryEntity>>

    @Query("SELECT * FROM goal_categories WHERE is_archived = 1 ORDER BY archived_at DESC, id")
    abstract fun observeArchived(): Flow<List<GoalCategoryEntity>>

    @Query("SELECT * FROM goal_categories ORDER BY sort_order, id")
    abstract fun observeAll(): Flow<List<GoalCategoryEntity>>

    @Query("SELECT * FROM goal_categories ORDER BY sort_order, id")
    abstract suspend fun getAll(): List<GoalCategoryEntity>

    @Query("SELECT * FROM goal_categories WHERE id = :id")
    abstract suspend fun getById(id: Long): GoalCategoryEntity?

    @Query("SELECT MAX(sort_order) FROM goal_categories")
    abstract suspend fun maxSortOrder(): Int?

    @Insert
    abstract suspend fun insert(category: GoalCategoryEntity): Long

    @Update
    abstract suspend fun update(category: GoalCategoryEntity)

    @Query("UPDATE goal_categories SET sort_order = :sortOrder WHERE id = :id")
    abstract suspend fun setSortOrder(id: Long, sortOrder: Int)

    @Query("UPDATE goal_categories SET is_archived = 1, archived_at = :at WHERE id = :id")
    abstract suspend fun archive(id: Long, at: Long)

    @Query("UPDATE goal_categories SET is_archived = 0, archived_at = NULL WHERE id = :id")
    abstract suspend fun restore(id: Long)

    @Query("DELETE FROM goal_categories WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("DELETE FROM goal_categories")
    abstract suspend fun deleteAll()

    /** Writes the given order (first id gets sort order 0) in one transaction. */
    @Transaction
    open suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setSortOrder(id, index) }
    }
}
