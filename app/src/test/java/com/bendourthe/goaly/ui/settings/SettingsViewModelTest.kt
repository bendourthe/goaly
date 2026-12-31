package com.bendourthe.goaly.ui.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.repository.WeekStartLocked
import com.bendourthe.goaly.fakes.FakeSettingsRepository
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.MainDispatcherRule
import com.bendourthe.goaly.fakes.TestGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val graph = TestGraph()
    private val settings = graph.settings as FakeSettingsRepository

    @After
    fun tearDown() = graph.db.close()

    @Test
    fun themeChangeWritesThroughTheRepository() = runTest {
        val viewModel = SettingsViewModel(settings, graph.logs, graph.weeks)

        viewModel.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, settings.settings.first().themeMode)
    }

    @Test
    fun stateReflectsSettingsAndUnlockedWeekStart() = runTest {
        val viewModel = SettingsViewModel(settings, graph.logs, graph.weeks)
        viewModel.state.test {
            var state = awaitItem()
            while (state.settings.hapticsEnabled) {
                viewModel.setHapticsEnabled(false)
                state = awaitItem()
            }
            assertEquals(false, state.settings.hapticsEnabled)
            assertEquals(false, state.weekStartLocked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun weekStartLocksOnceALogExists() = runTest {
        val categoryId = graph.goals.addCategory(Fixtures.category()).getOrThrow()
        val metricId = graph.goals.addMetric(Fixtures.counter(categoryId = categoryId)).getOrThrow()
        graph.logs.addActivity(Fixtures.log(metricId = metricId, day = Fixtures.TODAY)).getOrThrow()
        val locking = object : com.bendourthe.goaly.domain.repository.SettingsRepository by settings {
            override suspend fun setWeekStart(weekStart: WeekStart, fromRestore: Boolean): Result<Unit> = Result.failure(WeekStartLocked())
        }
        val viewModel = SettingsViewModel(locking, graph.logs, graph.weeks)

        viewModel.state.test {
            var state = awaitItem()
            while (!state.weekStartLocked) state = awaitItem()
            assertTrue(state.weekStartLocked)
            cancelAndIgnoreRemainingEvents()
        }
        viewModel.messages.test {
            viewModel.setWeekStart(WeekStart.SUNDAY)
            assertEquals(SettingsMessage.WEEK_START_LOCKED, awaitItem())
        }
    }

    @Test
    fun weekStartLocksOnceAWeekIsClosedEvenWithoutLogs() = runTest {
        graph.weeks.storeClosedStatus(Fixtures.WEEK_START.minusWeeks(1).toEpochDay(), com.bendourthe.goaly.domain.model.WeekStatus.MISSED, at = 1).getOrThrow()
        val viewModel = SettingsViewModel(settings, graph.logs, graph.weeks)

        viewModel.state.test {
            var state = awaitItem()
            while (!state.weekStartLocked) state = awaitItem()
            assertTrue(state.weekStartLocked)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
