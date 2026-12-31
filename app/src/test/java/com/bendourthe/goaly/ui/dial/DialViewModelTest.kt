package com.bendourthe.goaly.ui.dial

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.repository.WeekRepository
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.MainDispatcherRule
import com.bendourthe.goaly.fakes.TestGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DialViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private fun viewModel(weeks: WeekRepository = graph.weeks) =
        DialViewModel(graph.observeDialState, graph.quickLog, graph.goals, graph.logs, graph.rituals, weeks, graph.calendar)

    private fun TestScope.collecting(vm: DialViewModel): DialViewModel {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private suspend fun seedCounter(target: Int = 3, floor: Int = 1): Long {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        return graph.goals.addMetric(counter(categoryId = categoryId, target = target, floor = floor, title = "Focus")).getOrThrow()
    }

    @Test
    fun quickLogUpdatesTheDialAndUndoRevertsIt() = runTest {
        val metricId = seedCounter()
        val vm = collecting(viewModel())
        vm.state.first { it.dial?.hasCategories == true }

        vm.messages.test {
            vm.quickLog(metricId)
            val logged = awaitItem() as DialMessage.Logged
            assertEquals(25, logged.xp)
            assertEquals("Focus", logged.title)
            assertEquals(25, vm.state.first { it.dial?.totalXp == 25 }.dial!!.totalXp)

            vm.undo(logged.logId)
            assertEquals(0, vm.state.first { it.dial?.totalXp == 0 }.dial!!.totalXp)
        }
    }

    @Test
    fun aSecondTapWithin600msIsIgnored() = runTest {
        val metricId = seedCounter()
        val vm = collecting(viewModel())
        vm.state.first { it.dial != null }

        vm.quickLog(metricId)
        vm.quickLog(metricId)

        graph.logs.observeActivityBetween(0, Long.MAX_VALUE).first { it.isNotEmpty() }
        assertEquals(1, graph.logs.getActivityBetween(0, Long.MAX_VALUE).size)
    }

    @Test
    fun floorTogglePersistsTheWeekMode() = runTest {
        seedCounter(target = 4, floor = 2)
        val vm = collecting(viewModel())
        vm.state.first { it.dial != null }

        vm.setFloorMode(true)

        val dial = vm.state.first { it.dial?.weekMode == WeekModeType.FLOOR }.dial!!
        assertEquals(2, dial.segments.single().goal)
        assertEquals(WeekModeType.FLOOR, graph.weeks.getWeek(dial.window.startDay)?.mode)
    }

    @Test
    fun failedFloorToggleReportsAndKeepsTheMode() = runTest {
        seedCounter()
        val failing = object : WeekRepository by graph.weeks {
            override suspend fun setMode(weekStartDay: Long, mode: WeekModeType, at: Long): Result<Boolean> = Result.success(false)
        }
        val vm = collecting(viewModel(failing))
        vm.state.first { it.dial != null }

        vm.messages.test {
            vm.setFloorMode(true)
            assertEquals(DialMessage.FloorFailed, awaitItem())
        }
        assertEquals(WeekModeType.TARGET, vm.state.value.dial!!.weekMode)
    }

    @Test
    fun emptyAppShowsNoCategories() = runTest {
        val vm = collecting(viewModel())
        val dial = vm.state.first { it.dial != null }.dial!!
        assertTrue(!dial.hasCategories)
        assertEquals(WeekStatus.EMPTY, dial.weekStatus)
    }
}
