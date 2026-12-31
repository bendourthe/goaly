package com.bendourthe.goaly.ui.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.SkipReason
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.MainDispatcherRule
import com.bendourthe.goaly.fakes.TestAppGraph
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsDataViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val app = TestAppGraph()

    @After
    fun tearDown() = app.graph.db.close()

    private fun viewModel() = DataViewModel(app.backupRepository, app.importFile, Dispatchers.Unconfined)

    private suspend fun backupBytes(): ByteArray {
        app.goalRepository.addCategory(Fixtures.category(name = "Keep")).getOrThrow()
        return ByteArrayOutputStream().also { app.backupRepository.export(it, includeHistory = true).getOrThrow() }.toByteArray()
    }

    @Test
    fun restoreWaitsForConfirmation() = runTest {
        val bytes = backupBytes()
        app.goalRepository.addCategory(Fixtures.category(name = "Added later")).getOrThrow()
        val vm = viewModel()

        vm.requestRestore(bytes)
        val pending = vm.state.first { it.pendingRestore != null }.pendingRestore!!
        assertEquals(1, pending.preview.categories)
        assertEquals(2, app.goalRepository.observeAllCategories().first().size)

        vm.confirmRestore()
        vm.state.first { it.report != null }
        assertEquals(listOf("Keep"), app.goalRepository.observeAllCategories().first().map { it.name })
    }

    @Test
    fun dismissingTheConfirmationChangesNothing() = runTest {
        val bytes = backupBytes()
        app.goalRepository.addCategory(Fixtures.category(name = "Added later")).getOrThrow()
        val vm = viewModel()

        vm.requestRestore(bytes)
        vm.state.first { it.pendingRestore != null }
        vm.dismiss()

        assertEquals(2, app.goalRepository.observeAllCategories().first().size)
    }

    @Test
    fun reportListsSkippedItems() = runTest {
        val blueprint = """{"format":"goaly.blueprint","categories":[{"key":"c","name":"Move","metrics":[
            {"key":"a","title":"Run","type":"COUNTER_HABIT","targetCount":2},
            {"key":"b","title":"Fly","type":"TELEPORT"}]}]}""".toByteArray()
        val vm = viewModel()

        vm.importBlueprint(blueprint)
        val report = vm.state.first { it.report != null }.report!!

        assertEquals(1, report.metricsAdded)
        assertEquals(SkipReason.UNKNOWN_TYPE, report.skipped.single().reason)
    }

    @Test
    fun blueprintGivenToRestoreIsExplained() = runTest {
        val vm = viewModel()
        vm.requestRestore("""{"format":"goaly.blueprint","categories":[]}""".toByteArray())
        assertEquals(BlueprintProblem.NOT_A_BACKUP, vm.state.first { it.problem != null }.problem)
    }

    @Test
    fun exportWritesAFile() = runTest {
        app.goalRepository.addCategory(Fixtures.category(name = "Move")).getOrThrow()
        val out = ByteArrayOutputStream()
        val vm = viewModel()

        vm.export(includeHistory = false) { out }

        assertTrue(vm.state.first { it.exported || it.problem != null }.exported)
        assertNotNull(out.toString(Charsets.UTF_8.name()).takeIf { "goaly.blueprint" in it })
    }
}
