package com.bendourthe.goaly.ui.goals

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.bendourthe.goaly.fakes.Fixtures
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
class GoalsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private fun TestScope.viewModel(): GoalsViewModel {
        val vm = GoalsViewModel(graph.goals, graph.observeDialState, now = { Fixtures.millisAt(Fixtures.TODAY) })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun categoryReorderPersistsTheNewOrder() = runTest {
        val a = graph.goals.addCategory(category(name = "A")).getOrThrow()
        val b = graph.goals.addCategory(category(name = "B")).getOrThrow()
        val vm = viewModel()
        vm.state.first { it.categories.size == 2 }

        vm.moveCategory(1, 0)
        assertEquals(listOf(b, a), vm.state.value.categories.map { it.category.id })
        vm.commitCategoryOrder()

        assertEquals(listOf(b, a), graph.goals.observeActiveCategories().first { list -> list.first().id == b }.map { it.id })
    }

    @Test
    fun metricReorderPersistsWithinItsCategory() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val first = graph.goals.addMetric(counter(categoryId = categoryId, title = "First")).getOrThrow()
        val second = graph.goals.addMetric(counter(categoryId = categoryId, title = "Second")).getOrThrow()
        val vm = viewModel()
        vm.state.first { it.categories.singleOrNull()?.metrics?.size == 2 }

        vm.moveMetric(categoryId, 1, 0)
        vm.commitMetricOrder(categoryId)

        assertEquals(listOf(second, first), graph.goals.observeMetrics(categoryId).first { it.first().id == second }.map { it.id })
    }

    @Test
    fun archivingACategoryOffersUndoThatRestoresIt() = runTest {
        val id = graph.goals.addCategory(category(name = "Movement")).getOrThrow()
        val vm = viewModel()
        val row = vm.state.first { it.categories.isNotEmpty() }.categories.single()

        vm.messages.test {
            vm.archiveCategory(row.category)
            assertEquals(GoalsMessage.CategoryArchived(id, "Movement"), awaitItem())
        }
        assertTrue(graph.goals.observeActiveCategories().first { it.isEmpty() }.isEmpty())

        vm.restoreCategory(id)
        assertEquals(listOf(id), graph.goals.observeActiveCategories().first { it.isNotEmpty() }.map { it.id })
    }

    @Test
    fun archivedMetricLeavesTheListAndCanBeRestored() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        val metricId = graph.goals.addMetric(counter(categoryId = categoryId, title = "Focus")).getOrThrow()
        val vm = viewModel()
        val metric = vm.state.first { it.categories.singleOrNull()?.metrics?.isNotEmpty() == true }.categories.single().metrics.single().metric

        vm.archiveMetric(metric)
        assertTrue(vm.state.first { it.categories.single().metrics.isEmpty() }.categories.single().metrics.isEmpty())

        vm.restoreMetric(metricId)
        assertEquals(listOf(metricId), vm.state.first { it.categories.single().metrics.isNotEmpty() }.categories.single().metrics.map { it.metric.id })
    }

    @Test
    fun invalidMetricIsFlaggedForAttention() = runTest {
        val categoryId = graph.goals.addCategory(category()).getOrThrow()
        graph.goals.addMetric(counter(categoryId = categoryId, target = 2, floor = 9)).getOrThrow()
        val vm = viewModel()

        val row = vm.state.first { it.categories.singleOrNull()?.metrics?.isNotEmpty() == true }.categories.single()

        assertTrue(row.metrics.single().needsAttention)
    }
}
