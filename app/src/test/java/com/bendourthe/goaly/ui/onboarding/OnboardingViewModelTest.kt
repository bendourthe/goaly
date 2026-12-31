package com.bendourthe.goaly.ui.onboarding

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.fakes.FakeSettingsRepository
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.MainDispatcherRule
import com.bendourthe.goaly.fakes.TestAppGraph
import com.bendourthe.goaly.fakes.TestGraph
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val app = TestAppGraph()
    private val settings = app.settingsRepository as FakeSettingsRepository

    @After
    fun tearDown() = app.graph.db.close()

    private fun viewModel() = OnboardingViewModel(settings, app.templateSource, app.importFile, Dispatchers.Unconfined)

    @Test
    fun templatesAreListed() = runTest {
        val vm = viewModel()
        assertEquals(3, vm.templateList.first { it.isNotEmpty() }.size)
    }

    @Test
    fun templatePathCompletesOnboardingOnlyAfterSuccess() = runTest {
        val vm = viewModel()
        assertFalse(settings.state.value.onboardingComplete)

        vm.useTemplate("balanced-week")
        val report = vm.data.first { it.report != null }.report!!

        assertEquals(3, report.categoriesAdded)
        assertTrue(settings.state.value.onboardingComplete)
        vm.finished.test {
            vm.dismiss()
            awaitItem()
        }
    }

    @Test
    fun failedImportKeepsOnboarding() = runTest {
        val vm = viewModel()

        vm.openFile("{ not a goaly file".toByteArray())

        assertEquals(BlueprintProblem.NOT_GOALY, vm.data.first { it.problem != null }.problem)
        assertFalse(settings.state.value.onboardingComplete)
        assertTrue(app.goalRepository.observeAllCategories().first().isEmpty())
    }

    @Test
    fun backupFileAsksForConfirmationThenCompletesOnboarding() = runTest {
        // Build a backup in a separate graph.
        val source = TestGraph()
        val bytes = try {
            source.goals.addCategory(Fixtures.category(name = "Movement")).getOrThrow()
            ByteArrayOutputStream().also { source.backup.export(it, includeHistory = true).getOrThrow() }.toByteArray()
        } finally {
            source.db.close()
        }
        val vm = viewModel()

        vm.openFile(bytes)
        assertNotNull(vm.data.first { it.pendingRestore != null }.pendingRestore)
        assertFalse(settings.state.value.onboardingComplete)

        vm.confirmRestore()
        vm.data.first { it.report != null }
        assertTrue(settings.state.value.onboardingComplete)
        assertEquals(listOf("Movement"), app.goalRepository.observeAllCategories().first().map { it.name })
    }

    @Test
    fun weekStartChoiceIsSaved() = runTest {
        val vm = viewModel()
        vm.setWeekStart(WeekStart.SUNDAY)
        assertEquals(WeekStart.SUNDAY, settings.state.first { it.weekStart == WeekStart.SUNDAY }.weekStart)
    }
}
