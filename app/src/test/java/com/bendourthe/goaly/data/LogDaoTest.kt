package com.bendourthe.goaly.data

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.data.DbTestSupport.category
import com.bendourthe.goaly.data.DbTestSupport.log
import com.bendourthe.goaly.data.DbTestSupport.metric
import com.bendourthe.goaly.data.db.GoalyDatabase
import com.bendourthe.goaly.data.repository.RoomLogRepository
import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.repository.WriteFailure
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LogDaoTest {

    private lateinit var db: GoalyDatabase
    private var metricId = 0L

    @Before
    fun setUp() = runTest {
        db = DbTestSupport.inMemoryDatabase()
        metricId = db.metricDao().insert(metric(db.categoryDao().insert(category())))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun weekRangeQueryIncludesBothEndsOnly() = runTest {
        val dao = db.logDao()
        listOf(99L, 100L, 103L, 106L, 107L).forEach { dao.insertActivity(log(metricId, day = it)) }

        val days = dao.observeActivityBetween(100, 106).first().map { it.localDay }

        assertEquals(listOf(100L, 103L, 106L), days)
    }

    @Test
    fun hasAnyActivityTurnsTrueAfterTheFirstLog() = runTest {
        val dao = db.logDao()
        assertFalse(dao.hasAnyActivity())
        dao.insertActivity(log(metricId, day = 1))
        assertTrue(dao.observeHasAnyActivity().first())
    }

    @Test(expected = SQLiteConstraintException::class)
    fun sameSourceAndExternalIdIsRejected() = runTest {
        val dao = db.logDao()
        dao.insertActivity(log(metricId, day = 1, source = "HEALTH_CONNECT", externalId = "hc-1"))
        dao.insertActivity(log(metricId, day = 1, source = "HEALTH_CONNECT", externalId = "hc-1"))
    }

    @Test
    fun manualLogsWithoutExternalIdAreNeverDuplicates() = runTest {
        val dao = db.logDao()
        repeat(3) { dao.insertActivity(log(metricId, day = 1, externalId = null)) }
        assertEquals(3, dao.getAllActivity().size)
    }

    @Test
    fun repositoryTurnsAForeignKeyViolationIntoAFailedResult() = runTest {
        val repository = RoomLogRepository(db.logDao())
        val orphan = ActivityLog(metricId = 999, occurredAt = 0, localDay = 0, source = LogSource.QUICK_LOG, xpAwarded = 40)

        val result = repository.addActivity(orphan)

        assertTrue(result.exceptionOrNull() is WriteFailure)
    }

    @Test
    fun deletingDailyPulseLogsForADayLeavesQuickLogs() = runTest {
        val dao = db.logDao()
        dao.insertActivity(log(metricId, day = 5, source = "DAILY_PULSE"))
        dao.insertActivity(log(metricId, day = 5, source = "QUICK_LOG"))

        dao.deleteActivityForSourceOnDay("DAILY_PULSE", 5)

        assertEquals(listOf("QUICK_LOG"), dao.getAllActivity().map { it.source })
    }
}
