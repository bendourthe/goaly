package com.bendourthe.goaly.data.repository

import com.bendourthe.goaly.data.db.dao.LogDao
import com.bendourthe.goaly.data.db.dao.RitualDao
import com.bendourthe.goaly.data.db.dao.WeekDao
import com.bendourthe.goaly.data.db.dao.XpDao
import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.MicroLog
import com.bendourthe.goaly.domain.model.NumericReading
import com.bendourthe.goaly.domain.model.RitualSession
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.model.Week
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.RitualRepository
import com.bendourthe.goaly.domain.repository.WeekRepository
import com.bendourthe.goaly.domain.repository.XpRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomLogRepository(private val logDao: LogDao) : LogRepository {

    override fun observeActivityBetween(fromDay: Long, toDay: Long): Flow<List<ActivityLog>> =
        logDao.observeActivityBetween(fromDay, toDay).map { rows -> rows.map { it.toDomain() } }

    override fun observeHasAnyActivity(): Flow<Boolean> = logDao.observeHasAnyActivity()

    override fun observeMicroLogs(): Flow<List<MicroLog>> =
        logDao.observeMicroLogs().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getActivityBetween(fromDay: Long, toDay: Long): List<ActivityLog> =
        logDao.getActivityBetween(fromDay, toDay).map { it.toDomain() }

    override suspend fun getActivityForSourceOnDay(source: LogSource, day: Long): List<ActivityLog> =
        logDao.getActivityForSourceOnDay(source.id, day).map { it.toDomain() }

    override suspend fun hasAnyActivity(): Boolean = logDao.hasAnyActivity()

    override suspend fun countActivityForMetric(metricId: Long): Int = logDao.countActivityForMetric(metricId)

    override suspend fun latestActivityFor(metricId: Long): ActivityLog? = logDao.latestActivityFor(metricId)?.toDomain()

    override suspend fun addActivity(log: ActivityLog): Result<Long> =
        writeCatching { logDao.insertActivity(log.copy(id = 0).toEntity()) }

    override suspend fun deleteActivity(id: Long): Result<Unit> = writeCatching { logDao.deleteActivity(id) }

    override suspend fun deleteActivityForSourceOnDay(source: LogSource, day: Long): Result<Unit> =
        writeCatching { logDao.deleteActivityForSourceOnDay(source.id, day) }

    override suspend fun addReading(reading: NumericReading): Result<Long> =
        writeCatching { logDao.insertReading(reading.copy(id = 0).toEntity()) }

    override suspend fun addMicroLog(log: MicroLog): Result<Long> =
        writeCatching { logDao.insertMicroLog(log.copy(id = 0).toEntity()) }
}

class RoomRitualRepository(private val ritualDao: RitualDao) : RitualRepository {

    override fun observeSessions(type: RitualType): Flow<List<RitualSession>> =
        ritualDao.observeByType(type.id).map { rows -> rows.map { it.toDomain() } }

    override suspend fun getSession(type: RitualType, periodKey: Long): RitualSession? =
        ritualDao.get(type.id, periodKey)?.toDomain()

    override suspend fun completeRitual(session: RitualSession): Result<Boolean> =
        writeCatching { ritualDao.completeRitual(session.copy(id = 0).toEntity()) }
}

class RoomWeekRepository(private val weekDao: WeekDao) : WeekRepository {

    override fun observeWeek(weekStartDay: Long): Flow<Week?> = weekDao.observe(weekStartDay).map { it?.toDomain() }

    override fun observeClosedWeeks(): Flow<List<Week>> =
        weekDao.observeClosed().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getWeek(weekStartDay: Long): Week? = weekDao.get(weekStartDay)?.toDomain()

    override suspend fun latestClosedWeek(): Week? = weekDao.latestClosed()?.toDomain()

    override suspend fun setMode(weekStartDay: Long, mode: WeekModeType, at: Long): Result<Boolean> =
        writeCatching { weekDao.setMode(weekStartDay, mode.id, at) }

    override suspend fun storeClosedStatus(weekStartDay: Long, status: WeekStatus, at: Long): Result<Boolean> =
        writeCatching { weekDao.storeClosedStatus(weekStartDay, status.id, at) }
}

class RoomXpRepository(private val xpDao: XpDao) : XpRepository {
    override fun observeTotal(): Flow<Int> = xpDao.observeTotal()
}
