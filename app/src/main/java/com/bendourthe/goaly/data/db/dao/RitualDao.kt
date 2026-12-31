package com.bendourthe.goaly.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.bendourthe.goaly.data.db.entity.RitualSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RitualDao {

    @Query("SELECT * FROM ritual_sessions WHERE type = :type ORDER BY period_key DESC")
    abstract fun observeByType(type: String): Flow<List<RitualSessionEntity>>

    @Query("SELECT * FROM ritual_sessions WHERE type = :type AND period_key = :periodKey")
    abstract suspend fun get(type: String, periodKey: Long): RitualSessionEntity?

    @Query("SELECT * FROM ritual_sessions ORDER BY period_key, id")
    abstract suspend fun getAll(): List<RitualSessionEntity>

    @Query("DELETE FROM ritual_sessions")
    abstract suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIgnore(session: RitualSessionEntity): Long

    @Insert
    abstract suspend fun insert(session: RitualSessionEntity): Long

    @Query("UPDATE ritual_sessions SET completed_at = :completedAt WHERE type = :type AND period_key = :periodKey")
    abstract suspend fun markCompleted(type: String, periodKey: Long, completedAt: Long)

    /**
     * Records a completed ritual idempotently. The first completion for a period inserts the row
     * (and its XP); later completions only refresh `completed_at` and never touch `xp_awarded`.
     * Insert-ignore plus update works on SQLite 3.22 (minSdk 28), which lacks ON CONFLICT DO UPDATE.
     *
     * @return true when this call created the session (XP newly awarded).
     */
    @Transaction
    open suspend fun completeRitual(session: RitualSessionEntity): Boolean {
        val completedAt = requireNotNull(session.completedAt) { "completeRitual needs completedAt" }
        if (insertIgnore(session) != -1L) return true
        markCompleted(session.type, session.periodKey, completedAt)
        return false
    }
}
