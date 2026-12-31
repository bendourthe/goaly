package com.bendourthe.goaly.domain.repository

import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.BackupPreview
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.ImportReport
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MicroLog
import com.bendourthe.goaly.domain.model.MilestoneTask
import com.bendourthe.goaly.domain.model.NumericReading
import com.bendourthe.goaly.domain.model.RitualSession
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.Week
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.model.WeekStatus
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow

/**
 * A write that the database refused (for example a foreign-key violation). Writes return
 * [Result] so view models can show a message instead of crashing.
 */
class WriteFailure(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Runs writes that must succeed or fail together. Implemented by the data layer. */
interface TransactionRunner {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}

interface GoalRepository {
    fun observeActiveCategories(): Flow<List<Category>>
    fun observeArchivedCategories(): Flow<List<Category>>
    fun observeAllCategories(): Flow<List<Category>>
    fun observeMetrics(categoryId: Long): Flow<List<Metric>>
    fun observeAllMetrics(): Flow<List<Metric>>
    fun observeInactiveMetrics(): Flow<List<Metric>>
    fun observeAllSlots(): Flow<List<ScheduleSlot>>
    fun observeSlots(metricId: Long): Flow<List<ScheduleSlot>>
    fun observeTasks(metricId: Long): Flow<List<MilestoneTask>>

    suspend fun getCategory(id: Long): Category?
    suspend fun getMetric(id: Long): Metric?

    /** Appends the category after the current last one and returns its id. */
    suspend fun addCategory(category: Category): Result<Long>
    suspend fun updateCategory(category: Category): Result<Unit>
    suspend fun archiveCategory(id: Long, at: Long): Result<Unit>
    suspend fun restoreCategory(id: Long): Result<Unit>
    suspend fun deleteCategory(id: Long): Result<Unit>
    suspend fun reorderCategories(ids: List<Long>): Result<Unit>

    /** Appends the metric after the category's last metric and returns its id. */
    suspend fun addMetric(metric: Metric): Result<Long>
    suspend fun updateMetric(metric: Metric): Result<Unit>
    suspend fun archiveMetric(id: Long, at: Long): Result<Unit>
    suspend fun restoreMetric(id: Long): Result<Unit>
    suspend fun deleteMetric(id: Long): Result<Unit>
    suspend fun reorderMetrics(categoryId: Long, ids: List<Long>): Result<Unit>

    /** Inserts a new slot (id 0) or updates an existing one in place; returns its id. */
    suspend fun saveSlot(slot: ScheduleSlot): Result<Long>
    suspend fun deleteSlot(id: Long): Result<Unit>

    /** Inserts a new task (id 0) or updates an existing one in place; returns its id. */
    suspend fun saveTask(task: MilestoneTask): Result<Long>
    suspend fun deleteTask(id: Long): Result<Unit>
}

interface LogRepository {
    fun observeActivityBetween(fromDay: Long, toDay: Long): Flow<List<ActivityLog>>
    fun observeHasAnyActivity(): Flow<Boolean>
    fun observeMicroLogs(): Flow<List<MicroLog>>

    suspend fun getActivityBetween(fromDay: Long, toDay: Long): List<ActivityLog>
    suspend fun getActivityForSourceOnDay(source: LogSource, day: Long): List<ActivityLog>
    suspend fun hasAnyActivity(): Boolean
    suspend fun countActivityForMetric(metricId: Long): Int
    suspend fun latestActivityFor(metricId: Long): ActivityLog?

    suspend fun addActivity(log: ActivityLog): Result<Long>
    suspend fun deleteActivity(id: Long): Result<Unit>
    suspend fun deleteActivityForSourceOnDay(source: LogSource, day: Long): Result<Unit>
    suspend fun addReading(reading: NumericReading): Result<Long>
    suspend fun addMicroLog(log: MicroLog): Result<Long>
}

interface RitualRepository {
    fun observeSessions(type: RitualType): Flow<List<RitualSession>>
    suspend fun getSession(type: RitualType, periodKey: Long): RitualSession?

    /** Records a completed ritual idempotently; returns true when this call awarded its XP. */
    suspend fun completeRitual(session: RitualSession): Result<Boolean>
}

interface WeekRepository {
    fun observeWeek(weekStartDay: Long): Flow<Week?>
    fun observeClosedWeeks(): Flow<List<Week>>
    suspend fun getWeek(weekStartDay: Long): Week?
    suspend fun latestClosedWeek(): Week?

    /** Changes an open week's mode; returns false when the week is already closed. */
    suspend fun setMode(weekStartDay: Long, mode: WeekModeType, at: Long): Result<Boolean>

    /** Stores a closed week's status once; returns false when one was already stored. */
    suspend fun storeClosedStatus(weekStartDay: Long, status: WeekStatus, at: Long): Result<Boolean>
}

interface XpRepository {
    fun observeTotal(): Flow<Int>
}

/** Thrown inside a failed [Result] when week start is changed after history exists. */
class WeekStartLocked : Exception("Week start is fixed once activity history exists")

interface SettingsRepository {
    val settings: Flow<Settings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setOnboardingComplete(complete: Boolean)

    /**
     * Changes week start. Refused with [WeekStartLocked] once any activity log exists, because it
     * would move logs between weeks; a backup restore passes [fromRestore] to bypass the lock.
     */
    suspend fun setWeekStart(weekStart: WeekStart, fromRestore: Boolean = false): Result<Unit>
}

/**
 * JSON blueprint import, backup restore, and export. Failures carry a
 * [com.bendourthe.goaly.domain.model.BlueprintException] naming the problem.
 */
interface BackupRepository {
    /** Adds the file's active categories and metrics after the existing ones; never overwrites. */
    suspend fun importBlueprint(input: InputStream): Result<ImportReport>

    /** Counts in a backup file and in the current data, for the restore confirmation. */
    suspend fun previewBackup(input: InputStream): Result<BackupPreview>

    /** Replaces all data with the backup in one transaction; refused unless [confirmReplace]. */
    suspend fun restoreBackup(input: InputStream, confirmReplace: Boolean): Result<ImportReport>

    /** Writes a backup (with history) or a shareable blueprint (active structure only). */
    suspend fun export(output: OutputStream, includeHistory: Boolean): Result<Unit>
}

/** Bundled starter templates (blueprint files shipped with the app). */
interface TemplateSource {
    suspend fun list(): List<com.bendourthe.goaly.domain.model.TemplateSummary>
    fun open(id: String): InputStream
}
