package com.bendourthe.goaly.domain.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.scoring.PeriodScorer
import com.bendourthe.goaly.domain.scoring.StreakCalculator
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.Fixtures.log
import com.bendourthe.goaly.fakes.TestGraph
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloseWeeksTest {

    private val graph = TestGraph()

    // Category created Monday 2026-12-07; closed weeks: 12-07, 12-14, 12-21; open week: 12-28.
    private val created = LocalDate.of(2026, 12, 7)
    private val weekStarts = listOf(created, created.plusWeeks(1), created.plusWeeks(2))

    @After
    fun tearDown() = graph.db.close()

    private suspend fun seed(target: Int = 1, logDays: List<LocalDate> = emptyList()): Long {
        val categoryId = graph.goals.addCategory(category(createdOn = created)).getOrThrow()
        val metricId = graph.goals.addMetric(counter(categoryId = categoryId, target = target, floor = null, createdOn = created)).getOrThrow()
        logDays.forEach { graph.logs.addActivity(log(metricId = metricId, day = it)).getOrThrow() }
        return metricId
    }

    private suspend fun storedStatuses(): List<WeekStatus?> =
        weekStarts.map { graph.weeks.getWeek(it.toEpochDay())?.closedStatus }

    @Test
    fun storesEachClosedWeekOnce() = runTest {
        seed(logDays = listOf(created.plusDays(1), created.plusDays(8)))

        assertEquals(3, graph.closeWeeks(WeekStart.MONDAY))
        assertEquals(listOf(WeekStatus.TARGET, WeekStatus.TARGET, WeekStatus.MISSED), storedStatuses())
        assertEquals(null, graph.weeks.getWeek(Fixtures.WEEK_START.toEpochDay())?.closedStatus)
    }

    @Test
    fun runningTwiceStoresNothingNew() = runTest {
        seed(logDays = listOf(created.plusDays(1)))
        graph.closeWeeks(WeekStart.MONDAY)

        assertEquals(0, graph.closeWeeks(WeekStart.MONDAY))
    }

    @Test
    fun resumesAfterTheLastStoredWeek() = runTest {
        seed(logDays = listOf(created.plusDays(1), created.plusDays(8), created.plusDays(15)))
        graph.weeks.storeClosedStatus(created.toEpochDay(), WeekStatus.MISSED, at = 0)

        assertEquals(2, graph.closeWeeks(WeekStart.MONDAY))
        assertEquals(listOf(WeekStatus.MISSED, WeekStatus.TARGET, WeekStatus.TARGET), storedStatuses())
    }

    @Test
    fun archivingDoesNotRescoreClosedWeeks() = runTest {
        val metricId = seed(logDays = listOf(created.plusDays(1), created.plusDays(8), created.plusDays(15)))
        graph.closeWeeks(WeekStart.MONDAY)

        graph.goals.archiveMetric(metricId, at = Fixtures.millisAt(Fixtures.TODAY))

        assertEquals(0, graph.closeWeeks(WeekStart.MONDAY))
        assertEquals(List(3) { WeekStatus.TARGET }, storedStatuses())
    }

    @Test
    fun addingAMetricDoesNotBreakPastStreak() = runTest {
        seed(logDays = listOf(created.plusDays(1), created.plusDays(8), created.plusDays(15)))
        graph.closeWeeks(WeekStart.MONDAY)
        val categoryId = graph.goals.observeActiveCategories().first().single().id

        graph.goals.addMetric(counter(categoryId = categoryId, title = "New habit", createdOn = Fixtures.TODAY)).getOrThrow()
        graph.closeWeeks(WeekStart.MONDAY)

        val closed = graph.weeks.observeClosedWeeks().first()
        assertEquals(3, StreakCalculator.currentStreak(closed, Fixtures.WEEK_START, WeekStatus.IN_PROGRESS, graceWeekStart = created))
    }

    @Test
    fun targetEditAfterAWeekClosedChangesOnlyTheOpenWeek() = runTest {
        val metricId = seed(target = 1, logDays = listOf(created.plusDays(1), created.plusDays(8), created.plusDays(15)))
        graph.closeWeeks(WeekStart.MONDAY)

        val metric = graph.goals.getMetric(metricId)!!
        graph.goals.updateMetric(metric.copy(targetCount = 5)).getOrThrow()
        graph.closeWeeks(WeekStart.MONDAY)

        assertEquals(List(3) { WeekStatus.TARGET }, storedStatuses())
        val openWeek = graph.calendar.currentWeek(WeekStart.MONDAY)
        val openScore = PeriodScorer.scoreMetric(graph.goals.getMetric(metricId)!!, emptyList(), openWeek, true, WeekModeType.TARGET)
        assertEquals(5, openScore.target)
    }

    @Test
    fun noCategoriesStoresNothing() = runTest {
        assertEquals(0, graph.closeWeeks(WeekStart.MONDAY))
    }
}
