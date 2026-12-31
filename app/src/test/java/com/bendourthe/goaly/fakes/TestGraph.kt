package com.bendourthe.goaly.fakes

import com.bendourthe.goaly.data.DbTestSupport
import com.bendourthe.goaly.data.blueprint.RoomBackupRepository
import com.bendourthe.goaly.data.db.GoalyDatabase
import com.bendourthe.goaly.data.repository.RoomGoalRepository
import com.bendourthe.goaly.data.repository.RoomLogRepository
import com.bendourthe.goaly.data.repository.RoomRitualRepository
import com.bendourthe.goaly.data.repository.RoomWeekRepository
import com.bendourthe.goaly.data.repository.RoomXpRepository
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.repository.SettingsRepository
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.domain.usecase.CloseWeeks
import com.bendourthe.goaly.domain.usecase.ObserveDialState
import com.bendourthe.goaly.domain.usecase.QuickLog
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory settings for use-case tests. */
class FakeSettingsRepository(initial: Settings = Settings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override val settings: Flow<Settings> = state
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setHapticsEnabled(enabled: Boolean) = state.update { it.copy(hapticsEnabled = enabled) }
    override suspend fun setOnboardingComplete(complete: Boolean) = state.update { it.copy(onboardingComplete = complete) }
    override suspend fun setWeekStart(weekStart: WeekStart, fromRestore: Boolean): Result<Unit> {
        state.update { it.copy(weekStart = weekStart) }
        return Result.success(Unit)
    }
}

/**
 * Real Room repositories over an in-memory database plus the domain use cases, for Robolectric
 * use-case tests. Close [db] after each test.
 */
class TestGraph(clock: Clock = Fixtures.clockAt(), settingsRepository: SettingsRepository? = null) {
    val db: GoalyDatabase = DbTestSupport.inMemoryDatabase()
    val calendar = WeekCalendar(clock)
    val goals = RoomGoalRepository(db.categoryDao(), db.metricDao())
    val logs = RoomLogRepository(db.logDao())
    val rituals = RoomRitualRepository(db.ritualDao())
    val weeks = RoomWeekRepository(db.weekDao())
    val xp = RoomXpRepository(db.xpDao())
    val settings: SettingsRepository = settingsRepository ?: FakeSettingsRepository()
    val backup = RoomBackupRepository(db, settings, clock)
    val closeWeeks = CloseWeeks(goals, logs, weeks, calendar)
    val quickLog = QuickLog(goals, logs, calendar)
    val observeDialState = ObserveDialState(goals, logs, weeks, xp, settings, closeWeeks, calendar)
}
