package com.bendourthe.goaly.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.data.DbTestSupport.category
import com.bendourthe.goaly.data.DbTestSupport.log
import com.bendourthe.goaly.data.DbTestSupport.metric
import com.bendourthe.goaly.data.db.GoalyDatabase
import com.bendourthe.goaly.data.db.entity.RitualSessionEntity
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
/** Ritual, week, and XP DAO behavior (one file, matching the plan's T010 proof path). */
class RitualDaoTest {

    private lateinit var db: GoalyDatabase

    @Before
    fun setUp() {
        db = DbTestSupport.inMemoryDatabase()
    }

    @After
    fun tearDown() = db.close()

    private fun pulse(day: Long, completedAt: Long) =
        RitualSessionEntity(type = "DAILY_PULSE", periodKey = day, startedAt = completedAt - 60_000, completedAt = completedAt, xpAwarded = 15)

    @Test
    fun completingTheSameDayTwiceKeepsXpAtFifteen() = runTest {
        val dao = db.ritualDao()

        assertTrue(dao.completeRitual(pulse(day = 10, completedAt = 1_000_000)))
        assertFalse(dao.completeRitual(pulse(day = 10, completedAt = 2_000_000)))

        val session = dao.getAll().single()
        assertEquals(15, session.xpAwarded)
        assertEquals(2_000_000L, session.completedAt)
        assertEquals(15, db.xpDao().observeTotal().first())
    }

    @Test
    fun xpTotalSumsLogsAndRituals() = runTest {
        val metricId = db.metricDao().insert(metric(db.categoryDao().insert(category())))
        db.logDao().insertActivity(log(metricId, day = 1, xp = 40))
        db.logDao().insertActivity(log(metricId, day = 2, xp = 25))
        db.ritualDao().completeRitual(pulse(day = 2, completedAt = 5_000))

        assertEquals(80, db.xpDao().observeTotal().first())
    }

    @Test
    fun xpTotalIsZeroOnAnEmptyDatabase() = runTest {
        assertEquals(0, db.xpDao().observeTotal().first())
    }

    @Test
    fun weekModeCanChangeUntilTheWeekIsClosed() = runTest {
        val dao = db.weekDao()

        assertTrue(dao.setMode(weekStartDay = 700, mode = "FLOOR", at = 1))
        assertEquals("FLOOR", dao.get(700)?.mode)

        assertTrue(dao.storeClosedStatus(700, "FLOOR_SHIELD", at = 2))
        assertFalse(dao.setMode(700, "TARGET", at = 3))
        assertEquals("FLOOR", dao.get(700)?.mode)
    }

    @Test
    fun closedStatusIsStoredOnceAndNeverOverwritten() = runTest {
        val dao = db.weekDao()

        assertTrue(dao.storeClosedStatus(700, "TARGET", at = 1))
        assertFalse(dao.storeClosedStatus(700, "MISSED", at = 2))

        assertEquals("TARGET", dao.latestClosed()?.closedStatus)
    }

    @Test
    fun latestClosedWeekIsTheMostRecentOne() = runTest {
        val dao = db.weekDao()
        dao.storeClosedStatus(693, "TARGET", at = 1)
        dao.storeClosedStatus(700, "MISSED", at = 2)
        dao.setMode(707, "FLOOR", at = 3)

        assertEquals(700L, dao.latestClosed()?.weekStartDay)
        assertEquals(listOf(700L, 693L), dao.observeClosed().first().map { it.weekStartDay })
    }
}
