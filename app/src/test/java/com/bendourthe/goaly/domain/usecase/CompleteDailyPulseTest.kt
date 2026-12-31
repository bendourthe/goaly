package com.bendourthe.goaly.domain.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.data.db.RoomTransactionRunner
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.MicroLog
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.WriteFailure
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.TestGraph
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Covers BuildDailyPulseTest and CompleteDailyPulseTest from the plan. */
@RunWith(AndroidJUnit4::class)
class CompleteDailyPulseTest {

    private val graph = TestGraph()
    private val build = BuildDailyPulse(graph.goals, graph.logs, graph.rituals, graph.calendar)
    private val transactions = RoomTransactionRunner(graph.db)
    private val complete = CompleteDailyPulse(graph.logs, graph.rituals, transactions, graph.calendar)
    private val today = Fixtures.TODAY.toEpochDay()

    @After
    fun tearDown() = graph.db.close()

    private data class Seed(val gym: Long, val run: Long, val focus: Long, val daily: Long)

    /** Gym on Wednesday (today), Run on Monday, a weekly and a daily habit, and a lagging metric. */
    private suspend fun seed(): Seed {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val gym = graph.goals.addMetric(counter(categoryId = categoryId, type = MetricType.SCHEDULED_ACTIVITY, title = "Gym")).getOrThrow()
        graph.goals.saveSlot(ScheduleSlot(metricId = gym, dayOfWeek = DayOfWeek.WEDNESDAY, startMinute = 420, durationMinutes = 60)).getOrThrow()
        val run = graph.goals.addMetric(counter(categoryId = categoryId, type = MetricType.SCHEDULED_ACTIVITY, title = "Run")).getOrThrow()
        graph.goals.saveSlot(ScheduleSlot(metricId = run, dayOfWeek = DayOfWeek.MONDAY, startMinute = 420, durationMinutes = 60)).getOrThrow()
        val focus = graph.goals.addMetric(counter(categoryId = categoryId, title = "Focus")).getOrThrow()
        val daily = graph.goals.addMetric(counter(categoryId = categoryId, target = 1, floor = null, cadence = Cadence.DAILY, title = "Water")).getOrThrow()
        graph.goals.addMetric(counter(categoryId = categoryId, role = MetricRole.LAGGING_TELEMETRY, title = "Weight")).getOrThrow()
        return Seed(gym, run, focus, daily)
    }

    // BuildDailyPulse

    @Test
    fun planHoldsTodaysSessionsAndLeadingHabitsOnly() = runTest {
        val s = seed()
        val plan = build()
        assertEquals(listOf(s.gym), plan.sessions.map { it.metric.id })
        assertEquals(listOf(s.focus, s.daily), plan.habits.map { it.metric.id })
        assertFalse(plan.alreadyCompleted)
    }

    @Test
    fun emptyGoalsGiveAnEmptyPlan() = runTest {
        val plan = build()
        assertTrue(plan.sessions.isEmpty())
        assertTrue(plan.habits.isEmpty())
    }

    @Test
    fun quickLoggedItemsAreMarkedAsLoggedElsewhere() = runTest {
        val s = seed()
        graph.quickLog(s.gym)
        graph.quickLog(s.focus)

        val plan = build()

        assertTrue(plan.sessions.single().loggedElsewhere)
        assertTrue(plan.habits.first { it.metric.id == s.focus }.loggedElsewhere)
    }

    // CompleteDailyPulse

    @Test
    fun completionWritesLogsReflectionAndFifteenXp() = runTest {
        val s = seed()
        val plan = build()
        val answers = DailyPulseAnswers(mapOf(s.gym to SessionAnswer.DONE), setOf(s.focus), PulseReflection("Late start", "20 min", "Lay out kit"))

        val summary = complete(plan, answers, startedAt = 0).getOrThrow()

        assertEquals(40 + 25 + 15, summary.xpEarned)
        assertTrue(summary.pulseXpAwarded)
        val logs = graph.logs.getActivityBetween(today, today)
        assertTrue(logs.all { it.source == LogSource.DAILY_PULSE })
        assertEquals(setOf(s.gym, s.focus), logs.map { it.metricId }.toSet())
        assertEquals(1, graph.db.logDao().getAllMicroLogs().size)
        assertEquals(80, graph.xp.observeTotal().first())
    }

    @Test
    fun minimumAnswerWritesAFloorVersionLog() = runTest {
        val s = seed()
        complete(build(), DailyPulseAnswers(mapOf(s.gym to SessionAnswer.MINIMUM), emptySet(), null), startedAt = 0).getOrThrow()
        assertEquals(LogKind.FLOOR_VERSION, graph.logs.getActivityBetween(today, today).single().kind)
    }

    @Test
    fun sameDayRerunReplacesOnlyDailyPulseLogsAndAwardsXpOnce() = runTest {
        val s = seed()
        graph.quickLog(s.daily)
        complete(build(), DailyPulseAnswers(mapOf(s.gym to SessionAnswer.DONE), setOf(s.focus), null), startedAt = 0).getOrThrow()

        val second = complete(build(), DailyPulseAnswers(mapOf(s.gym to SessionAnswer.NOT_TODAY), setOf(s.focus), null), startedAt = 0).getOrThrow()

        assertFalse(second.pulseXpAwarded)
        assertEquals(25, second.xpEarned)
        val logs = graph.logs.getActivityBetween(today, today)
        assertEquals(1, logs.count { it.source == LogSource.QUICK_LOG })
        assertEquals(listOf(s.focus), logs.filter { it.source == LogSource.DAILY_PULSE }.map { it.metricId })
        assertEquals(25 + 25 + 15, graph.xp.observeTotal().first())
    }

    @Test
    fun loggedElsewhereItemsAreNeverDuplicated() = runTest {
        val s = seed()
        graph.quickLog(s.gym)

        complete(build(), DailyPulseAnswers(mapOf(s.gym to SessionAnswer.DONE), emptySet(), null), startedAt = 0).getOrThrow()

        assertEquals(1, graph.logs.getActivityBetween(today, today).count { it.metricId == s.gym })
    }

    @Test
    fun rerunKeepsAnEarlierPulseLogOfAnItemLaterQuickLogged() = runTest {
        val s = seed()
        complete(build(), DailyPulseAnswers(emptyMap(), setOf(s.focus), null), startedAt = 0).getOrThrow()
        graph.quickLog(s.focus)

        complete(build(), DailyPulseAnswers(emptyMap(), emptySet(), null), startedAt = 0).getOrThrow()

        val focusLogs = graph.logs.getActivityBetween(today, today).filter { it.metricId == s.focus }
        assertEquals(setOf(LogSource.DAILY_PULSE, LogSource.QUICK_LOG), focusLogs.map { it.source }.toSet())
    }

    @Test
    fun rerunKeepsThePulseLogOfAMetricThatLeftTodaysPlan() = runTest {
        val s = seed()
        complete(build(), DailyPulseAnswers(emptyMap(), setOf(s.focus), null), startedAt = 0).getOrThrow()
        graph.goals.archiveMetric(s.focus, at = Fixtures.millisAt(Fixtures.TODAY))

        complete(build(), DailyPulseAnswers(emptyMap(), emptySet(), null), startedAt = 0).getOrThrow()

        val focusLogs = graph.logs.getActivityBetween(today, today).filter { it.metricId == s.focus }
        assertEquals(listOf(LogSource.DAILY_PULSE), focusLogs.map { it.source })
    }

    @Test
    fun failedWriteRollsBackEverything() = runTest {
        val s = seed()
        val failingLogs = object : LogRepository by graph.logs {
            override suspend fun addMicroLog(log: MicroLog): Result<Long> = Result.failure(WriteFailure("disk full"))
        }
        val failing = CompleteDailyPulse(failingLogs, graph.rituals, transactions, graph.calendar)

        val result = failing(build(), DailyPulseAnswers(mapOf(s.gym to SessionAnswer.DONE), setOf(s.focus), PulseReflection("x", "", "")), startedAt = 0)

        assertTrue(result.exceptionOrNull() is WriteFailure)
        assertTrue(graph.logs.getActivityBetween(today, today).isEmpty())
        assertNull(graph.rituals.getSession(com.bendourthe.goaly.domain.model.RitualType.DAILY_PULSE, today))
    }
}
