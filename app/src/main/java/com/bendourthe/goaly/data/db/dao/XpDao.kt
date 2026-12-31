package com.bendourthe.goaly.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface XpDao {

    /** The single source of total XP: frozen log XP plus ritual completion XP. */
    @Query(
        "SELECT (SELECT IFNULL(SUM(xp_awarded), 0) FROM activity_logs) + " +
            "(SELECT IFNULL(SUM(xp_awarded), 0) FROM ritual_sessions)",
    )
    fun observeTotal(): Flow<Int>
}
