package com.bendourthe.goaly.ui.goals

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.bendourthe.goaly.data.db.RoomTransactionRunner
import com.bendourthe.goaly.domain.model.MetricIssue
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.TargetDirection
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.MainDispatcherRule
import com.bendourthe.goaly.fakes.TestGraph
import com.bendourthe.goaly.ui.theme.GoalyTheme
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Covers MetricEditorViewModelTest and MetricEditorFlowTest from the plan. */
@RunWith(AndroidJUnit4::class)
class MetricEditorViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @get:Rule
    val compose = createComposeRule()

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private fun editor(categoryId: Long, metricId: Long? = null) = MetricEditorViewModel(
        goals = graph.goals,
        logs = graph.logs,
        transactions = RoomTransactionRunner(graph.db),
        today = { Fixtures.TODAY.toEpochDay() },
        now = { Fixtures.millisAt(Fixtures.TODAY) },
        categoryId = categoryId,
        metricId = metricId,
    )

    @Test
    fun blankTitleShowsAFieldErrorAndWritesNothing() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val vm = editor(categoryId)

        vm.save()

        assertTrue(vm.state.value.showErrors)
        assertTrue(MetricIssue.BLANK_TITLE in vm.state.value.issues)
        assertTrue(graph.goals.observeAllMetrics().first().isEmpty())
    }

    @Test
    fun validCounterSavesWithTargetAndFloor() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val vm = editor(categoryId)
        vm.update { it.copy(title = "Focus block", targetCount = 5, floorCount = 2) }

        vm.events.test {
            vm.save()
            val saved = awaitItem() as EditorEvent.Saved
            val metric = graph.goals.getMetric(saved.id)!!
            assertEquals(5, metric.targetCount)
            assertEquals(2, metric.floorCount)
            assertEquals(Fixtures.TODAY.toEpochDay(), metric.cadenceAnchorDay)
        }
    }

    @Test
    fun scheduledSlotsAreUpdatedInPlace() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val metricId = graph.goals.addMetric(counter(categoryId = categoryId, type = MetricType.SCHEDULED_ACTIVITY, title = "Gym")).getOrThrow()
        val slotId = graph.goals.saveSlot(ScheduleSlot(metricId = metricId, dayOfWeek = DayOfWeek.MONDAY, startMinute = 420, durationMinutes = 60)).getOrThrow()
        val vm = editor(categoryId, metricId)
        vm.state.first { it.loaded }

        val key = vm.state.value.draft.slots.single().key
        vm.updateSlot(key) { it.copy(day = DayOfWeek.THURSDAY, startMinute = 1080) }
        vm.events.test {
            vm.save()
            awaitItem()
        }

        val slot = graph.goals.observeSlots(metricId).first().single()
        assertEquals(slotId, slot.id)
        assertEquals(DayOfWeek.THURSDAY, slot.dayOfWeek)
        assertEquals(1080, slot.startMinute)
    }

    @Test
    fun typeIsLockedOnceTheMetricHasLogs() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val metricId = graph.goals.addMetric(counter(categoryId = categoryId)).getOrThrow()
        graph.logs.addActivity(Fixtures.log(metricId = metricId, day = Fixtures.TODAY)).getOrThrow()
        val vm = editor(categoryId, metricId)

        vm.state.first { it.loaded }
        vm.update { it.copy(type = MetricType.NUMERIC_TRACKER) }

        assertTrue(vm.state.value.typeLocked)
        assertEquals(MetricType.COUNTER_HABIT, vm.state.value.draft.type)
    }

    @Test
    fun rangeNeedsBothBoundsBeforeSaving() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val vm = editor(categoryId)
        vm.update { it.copy(title = "Weight", type = MetricType.NUMERIC_TRACKER, direction = TargetDirection.RANGE, targetValue = "70") }

        assertTrue(MetricIssue.RANGE_BOUNDS_INVALID in vm.state.value.issues)
        vm.update { it.copy(targetUpper = "74") }
        assertFalse(MetricIssue.RANGE_BOUNDS_INVALID in vm.state.value.issues)
    }

    @Test
    fun milestoneTasksSaveWithoutBlankSteps() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val vm = editor(categoryId)
        vm.update { it.copy(title = "Ship", type = MetricType.MILESTONE_PROJECT) }
        vm.addTask()
        vm.addTask()
        val firstKey = vm.state.value.draft.tasks.first().key
        vm.updateTask(firstKey) { it.copy(title = "Draft") }
        vm.toggleTaskDone(firstKey)

        vm.events.test {
            vm.save()
            val id = (awaitItem() as EditorEvent.Saved).id
            val tasks = graph.goals.observeTasks(id).first()
            assertEquals(listOf("Draft"), tasks.map { it.title })
            assertTrue(tasks.single().isDone)
            assertNull(graph.goals.getMetric(id)!!.targetCount)
        }
    }

    @Test
    fun creatingACounterThroughTheScreenSavesIt() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val vm = editor(categoryId)
        var savedId: Long? = null
        compose.setContent {
            GoalyTheme(ThemeMode.DARK) { MetricEditorScreen(viewModel = vm, onDone = { savedId = it }) }
        }

        compose.onNodeWithText("Title").performTextInput("Push-ups")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { savedId != null }

        assertEquals("Push-ups", graph.goals.getMetric(savedId!!)!!.title)
    }
}
