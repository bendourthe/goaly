package com.bendourthe.goaly.domain.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.scoring.ScoreStatus
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.Fixtures.log
import com.bendourthe.goaly.fakes.TestGraph
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ObserveDialStateTest {

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private suspend fun state() = graph.observeDialState().first()

    @Test
    fun emptyAppHasNoCategoriesAndNoStreak() = runTest {
        val state = state()
        assertFalse(state.hasCategories)
        assertTrue(state.segments.isEmpty())
        assertEquals(0, state.streak)
        assertEquals(WeekStatus.EMPTY, state.weekStatus)
    }

    @Test
    fun emitsOneSegmentPerActiveCategoryInOrder() = runTest {
        val first = graph.goals.addCategory(category(name = "Movement")).getOrThrow()
        val second = graph.goals.addCategory(category(name = "Deep work")).getOrThrow()
        val archived = graph.goals.addCategory(category(name = "Old")).getOrThrow()
        graph.goals.archiveCategory(archived, at = 1)

        assertEquals(listOf(first, second), state().segments.map { it.categoryId })
    }

    @Test
    fun quickLogAdvancesTheSegmentAndXp() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val metricId = graph.goals.addMetric(counter(categoryId = categoryId, target = 3, floor = 1)).getOrThrow()
        assertEquals(0f, state().segments.single().fill, 0f)

        graph.quickLog(metricId)

        val after = state()
        assertEquals(1f / 3, after.segments.single().fill, 0.0001f)
        assertEquals(25, after.totalXp)
        // One log meets the floor of 1, so the open week already counts as a Floor Shield week.
        assertEquals(WeekStatus.FLOOR_SHIELD, after.weekStatus)
    }

    @Test
    fun floorModeSwitchesGoalsWithoutChangingStatus() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val metricId = graph.goals.addMetric(counter(categoryId = categoryId, target = 4, floor = 2)).getOrThrow()
        graph.quickLog(metricId)
        val before = state()

        graph.weeks.setMode(before.window.startDay, WeekModeType.FLOOR, at = 1)

        val after = state()
        assertEquals(WeekModeType.FLOOR, after.weekMode)
        assertEquals(2, after.segments.single().goal)
        assertEquals(0.5f, after.segments.single().fill, 0.0001f)
        assertEquals(before.weekStatus, after.weekStatus)
    }

    @Test
    fun dueItemsFollowTodaysScheduleAndTargets() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val wednesdayGym = graph.goals.addMetric(counter(categoryId = categoryId, type = MetricType.SCHEDULED_ACTIVITY, title = "Gym")).getOrThrow()
        graph.goals.saveSlot(ScheduleSlot(metricId = wednesdayGym, dayOfWeek = DayOfWeek.WEDNESDAY, startMinute = 420, durationMinutes = 60))
        val mondayRun = graph.goals.addMetric(counter(categoryId = categoryId, type = MetricType.SCHEDULED_ACTIVITY, title = "Run")).getOrThrow()
        graph.goals.saveSlot(ScheduleSlot(metricId = mondayRun, dayOfWeek = DayOfWeek.MONDAY, startMinute = 420, durationMinutes = 60))
        val weekly = graph.goals.addMetric(counter(categoryId = categoryId, target = 2, title = "Focus")).getOrThrow()
        val daily = graph.goals.addMetric(counter(categoryId = categoryId, target = 1, floor = null, cadence = Cadence.DAILY, title = "Lights out")).getOrThrow()

        assertEquals(listOf(wednesdayGym, weekly, daily), state().dueItems.map { it.metricId })

        graph.quickLog(wednesdayGym)
        graph.quickLog(daily)
        graph.quickLog(weekly)
        assertEquals(listOf(weekly), state().dueItems.map { it.metricId })

        graph.quickLog(weekly)
        assertTrue(state().dueItems.isEmpty())
    }

    @Test
    fun metricArchivedMidWeekCountsInTheOpenWeekAsItWillWhenClosed() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        graph.goals.addMetric(counter(categoryId = categoryId, target = 1, floor = null, title = "Kept")).let { kept ->
            graph.quickLog(kept.getOrThrow())
        }
        val dropped = graph.goals.addMetric(counter(categoryId = categoryId, target = 2, floor = null, title = "Dropped")).getOrThrow()

        graph.goals.archiveMetric(dropped, at = Fixtures.millisAt(Fixtures.TODAY))

        // Archived today (inside the open week): still applicable, so the week is not yet at target.
        assertEquals(WeekStatus.IN_PROGRESS, state().weekStatus)
        assertTrue(state().dueItems.none { it.metricId == dropped })
    }

    @Test
    fun streakComesFromStoredClosedWeeks() = runTest {
        val created = LocalDate.of(2026, 12, 7)
        val categoryId = graph.goals.addCategory(category(createdOn = created)).getOrThrow()
        val metricId = graph.goals.addMetric(counter(categoryId = categoryId, target = 2, floor = 1, createdOn = created)).getOrThrow()
        // Weeks of 12-07 and 12-14 meet target; week of 12-21 meets only the floor.
        listOf(1L, 2L, 8L, 9L).forEach { graph.logs.addActivity(log(metricId = metricId, day = created.plusDays(it))) }
        graph.logs.addActivity(log(metricId = metricId, day = created.plusDays(15), kind = LogKind.FLOOR_VERSION))

        val state = state()

        assertEquals(3, state.streak)
        assertTrue(state.lastClosedWasShield)
        assertEquals(ScoreStatus.IN_PROGRESS, state.segments.single().status)
        assertEquals(Fixtures.WEEK_START, state.window.start)
    }
}
