package com.bendourthe.goaly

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

/**
 * What screens need from the app. [AppContainer] implements it for the running app; tests
 * implement it over in-memory repositories, so screens and view models never build their own
 * dependencies (MileStone pattern).
 */
interface AppGraph {
    val goalRepository: GoalRepository
    val logRepository: LogRepository
    val ritualRepository: RitualRepository
    val weekRepository: WeekRepository
    val xpRepository: XpRepository
    val settingsRepository: SettingsRepository
    val backupRepository: BackupRepository
    val templateSource: TemplateSource
    val transactionRunner: TransactionRunner
    val weekCalendar: WeekCalendar
    val closeWeeks: CloseWeeks
    val quickLog: QuickLog
    val observeDialState: ObserveDialState
    val importFile: ImportFile
    val buildDailyPulse: BuildDailyPulse
    val completeDailyPulse: CompleteDailyPulse
    val incomingFiles: IncomingFiles
}
