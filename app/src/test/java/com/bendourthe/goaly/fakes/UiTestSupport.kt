package com.bendourthe.goaly.fakes

import androidx.test.core.app.ApplicationProvider
import com.bendourthe.goaly.AppGraph
import com.bendourthe.goaly.IncomingFiles
import com.bendourthe.goaly.data.blueprint.AssetTemplateSource
import com.bendourthe.goaly.data.db.RoomTransactionRunner
import com.bendourthe.goaly.domain.repository.BackupRepository
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.RitualRepository
import com.bendourthe.goaly.domain.repository.SettingsRepository
import com.bendourthe.goaly.domain.repository.TemplateSource
import com.bendourthe.goaly.domain.repository.TransactionRunner
import com.bendourthe.goaly.domain.repository.WeekRepository
import com.bendourthe.goaly.domain.repository.XpRepository
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.domain.usecase.BuildDailyPulse
import com.bendourthe.goaly.domain.usecase.CloseWeeks
import com.bendourthe.goaly.domain.usecase.CompleteDailyPulse
import com.bendourthe.goaly.domain.usecase.ImportFile
import com.bendourthe.goaly.domain.usecase.ObserveDialState
import com.bendourthe.goaly.domain.usecase.QuickLog
import com.bendourthe.goaly.ui.theme.GoalyHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Exposes a [TestGraph] as the app graph screens and view-model factories expect. */
class TestAppGraph(val graph: TestGraph = TestGraph()) : AppGraph {
    override val goalRepository: GoalRepository get() = graph.goals
    override val logRepository: LogRepository get() = graph.logs
    override val ritualRepository: RitualRepository get() = graph.rituals
    override val weekRepository: WeekRepository get() = graph.weeks
    override val xpRepository: XpRepository get() = graph.xp
    override val settingsRepository: SettingsRepository get() = graph.settings
    override val backupRepository: BackupRepository get() = graph.backup
    override val templateSource: TemplateSource = AssetTemplateSource(ApplicationProvider.getApplicationContext())
    override val transactionRunner: TransactionRunner = RoomTransactionRunner(graph.db)
    override val weekCalendar: WeekCalendar get() = graph.calendar
    override val closeWeeks: CloseWeeks get() = graph.closeWeeks
    override val quickLog: QuickLog get() = graph.quickLog
    override val observeDialState: ObserveDialState get() = graph.observeDialState
    override val importFile: ImportFile = ImportFile(graph.backup, graph.settings, Dispatchers.Unconfined)
    override val incomingFiles: IncomingFiles = IncomingFiles()
    override val buildDailyPulse: BuildDailyPulse = BuildDailyPulse(graph.goals, graph.logs, graph.rituals, graph.calendar)
    override val completeDailyPulse: CompleteDailyPulse = CompleteDailyPulse(graph.logs, graph.rituals, transactionRunner, graph.calendar)
}

/** Records haptic calls so tests can assert the feedback a gesture produced. */
class RecordingHaptics : GoalyHaptics {
    val calls = mutableListOf<String>()
    override fun tick() { calls += "tick" }
    override fun stepTick() { calls += "stepTick" }
    override fun confirm() { calls += "confirm" }
    override fun reject() { calls += "reject" }
    override fun shieldOn() { calls += "shieldOn" }
    override fun shieldOff() { calls += "shieldOff" }
    override fun dragStart() { calls += "dragStart" }
}

/** Replaces Dispatchers.Main for view-model tests. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
