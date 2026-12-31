package com.bendourthe.goaly.ui.rituals

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.data.db.RoomTransactionRunner
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.usecase.BuildDailyPulse
import com.bendourthe.goaly.domain.usecase.CompleteDailyPulse
import com.bendourthe.goaly.domain.usecase.PulseReflection
import com.bendourthe.goaly.domain.usecase.SessionAnswer
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.MainDispatcherRule
import com.bendourthe.goaly.fakes.TestGraph
import com.bendourthe.goaly.ui.rituals.dailypulse.DailyPulseViewModel
import com.bendourthe.goaly.ui.rituals.dailypulse.PulseStep
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DailyPulseViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()) = DailyPulseViewModel(
        build = BuildDailyPulse(graph.goals, graph.logs, graph.rituals, graph.calendar),
        complete = CompleteDailyPulse(graph.logs, graph.rituals, RoomTransactionRunner(graph.db), graph.calendar),
        now = { Fixtures.millisAt(Fixtures.TODAY) },
        saved = saved,
    )

    private suspend fun seed(): Pair<Long, Long> {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val gym = graph.goals.addMetric(counter(categoryId = categoryId, type = MetricType.SCHEDULED_ACTIVITY, title = "Gym")).getOrThrow()
        graph.goals.saveSlot(ScheduleSlot(metricId = gym, dayOfWeek = DayOfWeek.WEDNESDAY, startMinute = 420, durationMinutes = 60)).getOrThrow()
        val focus = graph.goals.addMetric(counter(categoryId = categoryId, title = "Focus")).getOrThrow()
        return gym to focus
    }

    @Test
    fun emptySectionsAreLeftOut() = runTest {
        val vm = viewModel()
        assertEquals(listOf(PulseStep.REFLECTION), vm.state.first { !it.loading }.steps)
    }

    @Test
    fun walkingAllCardsSavesAndShowsTheSummary() = runTest {
        val (gym, focus) = seed()
        val vm = viewModel()
        assertEquals(listOf(PulseStep.SESSIONS, PulseStep.HABITS, PulseStep.REFLECTION), vm.state.first { !it.loading }.steps)

        vm.answer(gym, SessionAnswer.DONE)
        vm.next()
        vm.toggleHabit(focus)
        vm.next()
        vm.setReflection(PulseReflection("Busy", "", ""))
        vm.next()

        val done = vm.state.first { it.summary != null }
        assertEquals(80, done.summary!!.xpEarned)
        assertEquals(PulseStep.SUMMARY, done.currentStep)
    }

    @Test
    fun stepAndAnswersSurviveProcessDeath() = runTest {
        val (gym, focus) = seed()
        val saved = SavedStateHandle()
        val first = viewModel(saved)
        first.state.first { !it.loading }
        first.answer(gym, SessionAnswer.MINIMUM)
        first.next()
        first.toggleHabit(focus)

        val restored = viewModel(saved).state.first { !it.loading }

        assertEquals(1, restored.index)
        assertEquals(SessionAnswer.MINIMUM, restored.sessions[gym])
        assertEquals(setOf(focus), restored.habitWins)
    }

    @Test
    fun backOnTheFirstCardAsksTheScreenToLeave() = runTest {
        seed()
        val vm = viewModel()
        vm.state.first { !it.loading }

        assertFalse(vm.back())
        vm.next()
        assertTrue(vm.back())
        assertEquals(0, vm.state.value.index)
    }
}
