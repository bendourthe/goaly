package com.bendourthe.goaly

import android.content.Context
import com.bendourthe.goaly.data.blueprint.AssetTemplateSource
import com.bendourthe.goaly.data.blueprint.RoomBackupRepository
import com.bendourthe.goaly.data.db.GoalyDatabase
import com.bendourthe.goaly.data.db.RoomTransactionRunner
import com.bendourthe.goaly.data.repository.RoomGoalRepository
import com.bendourthe.goaly.data.repository.RoomLogRepository
import com.bendourthe.goaly.data.repository.RoomRitualRepository
import com.bendourthe.goaly.data.repository.RoomWeekRepository
import com.bendourthe.goaly.data.repository.RoomXpRepository
import com.bendourthe.goaly.data.settings.DataStoreSettingsRepository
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
import com.bendourthe.goaly.domain.usecase.CloseWeeks
import com.bendourthe.goaly.domain.usecase.ObserveDialState
import com.bendourthe.goaly.domain.usecase.QuickLog
import java.time.Clock

/**
 * Builds every app-wide object once (manual dependency injection, MileStone pattern).
 * Members are created lazily on first use. Every class that reads time receives [clock].
 */
class AppContainer(
    private val context: Context,
    val clock: Clock = Clock.systemDefaultZone(),
) {
    val database: GoalyDatabase by lazy { GoalyDatabase.build(context) }

    val transactionRunner: TransactionRunner by lazy { RoomTransactionRunner(database) }

    val goalRepository: GoalRepository by lazy {
        RoomGoalRepository(database.categoryDao(), database.metricDao())
    }

    val logRepository: LogRepository by lazy { RoomLogRepository(database.logDao()) }

    val ritualRepository: RitualRepository by lazy { RoomRitualRepository(database.ritualDao()) }

    val weekRepository: WeekRepository by lazy { RoomWeekRepository(database.weekDao()) }

    val xpRepository: XpRepository by lazy { RoomXpRepository(database.xpDao()) }

    val settingsRepository: SettingsRepository by lazy {
        DataStoreSettingsRepository(
            dataStore = DataStoreSettingsRepository.createDataStore(context),
            hasAnyActivity = { logRepository.hasAnyActivity() },
        )
    }

    val backupRepository: BackupRepository by lazy { RoomBackupRepository(database, settingsRepository, clock) }

    val templateSource: TemplateSource by lazy { AssetTemplateSource(context) }

    val weekCalendar: WeekCalendar by lazy { WeekCalendar(clock) }

    val closeWeeks: CloseWeeks by lazy { CloseWeeks(goalRepository, logRepository, weekRepository, weekCalendar) }

    val quickLog: QuickLog by lazy { QuickLog(goalRepository, logRepository, weekCalendar) }

    val observeDialState: ObserveDialState by lazy {
        ObserveDialState(goalRepository, logRepository, weekRepository, xpRepository, settingsRepository, closeWeeks, weekCalendar)
    }
}
