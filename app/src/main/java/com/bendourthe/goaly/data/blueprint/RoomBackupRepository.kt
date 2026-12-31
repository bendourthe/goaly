package com.bendourthe.goaly.data.blueprint

import android.database.SQLException
import androidx.room.withTransaction
import com.bendourthe.goaly.BuildConfig
import com.bendourthe.goaly.data.db.GoalyDatabase
import com.bendourthe.goaly.data.db.entity.ActivityLogEntity
import com.bendourthe.goaly.data.db.entity.GoalCategoryEntity
import com.bendourthe.goaly.data.db.entity.MicroLogEntity
import com.bendourthe.goaly.data.db.entity.MilestoneTaskEntity
import com.bendourthe.goaly.data.db.entity.NumericReadingEntity
import com.bendourthe.goaly.data.db.entity.RitualSessionEntity
import com.bendourthe.goaly.data.db.entity.WeekEntity
import com.bendourthe.goaly.data.repository.toDomain
import com.bendourthe.goaly.data.repository.toEntity
import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.BackupPreview
import com.bendourthe.goaly.domain.model.BlueprintException
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.CategoryIconKeys
import com.bendourthe.goaly.domain.model.ImportReport
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.model.SkipReason
import com.bendourthe.goaly.domain.model.SkippedItem
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.repository.BackupRepository
import com.bendourthe.goaly.domain.repository.SettingsRepository
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/**
 * Blueprint import, backup restore, and export over Room. Every database change runs in one
 * transaction, so any failure leaves existing data untouched. Settings are written only after the
 * restore commits, because DataStore cannot join a Room transaction.
 */
class RoomBackupRepository(
    private val database: GoalyDatabase,
    private val settings: SettingsRepository,
    private val clock: Clock,
) : BackupRepository {

    private val categoryDao = database.categoryDao()
    private val metricDao = database.metricDao()
    private val logDao = database.logDao()
    private val ritualDao = database.ritualDao()
    private val weekDao = database.weekDao()

    override suspend fun importBlueprint(input: InputStream): Result<ImportReport> = blueprintResult {
        val dto = decodeOrThrow(input)
        val now = clock.millis()
        val today = LocalDate.now(clock).toEpochDay()
        val skipped = mutableListOf<SkippedItem>()
        var categoriesAdded = 0
        var metricsAdded = 0
        val active = dto.categories.filter { !it.isArchived }
        if (active.size > MAX_IMPORT_CATEGORIES) skipped += SkippedItem("${active.size - MAX_IMPORT_CATEGORIES}", SkipReason.CATEGORY_LIMIT)
        database.withTransaction {
            var sortOrder = (categoryDao.maxSortOrder() ?: -1) + 1
            for (category in active.take(MAX_IMPORT_CATEGORIES)) {
                val name = category.name.trim().take(MAX_CATEGORY_NAME)
                if (name.isEmpty()) {
                    skipped += SkippedItem(category.key, SkipReason.INVALID_SETTINGS)
                    continue
                }
                val categoryId = categoryDao.insert(categoryEntity(category, name, sortOrder++, now, keepHistory = false))
                categoriesAdded++
                var metricOrder = 0
                val metrics = category.metrics.filter { it.isActive }
                if (metrics.size > MAX_IMPORT_METRICS) skipped += SkippedItem(name, SkipReason.METRIC_LIMIT)
                for (metric in metrics.take(MAX_IMPORT_METRICS)) {
                    when (val mapped = BlueprintMapper.metric(metric, categoryId, now, today, keepHistory = false)) {
                        is BlueprintMapper.MetricMapping.Skipped -> skipped += SkippedItem(metric.title, mapped.reason)
                        is BlueprintMapper.MetricMapping.Mapped -> {
                            val metricId = metricDao.insert(mapped.metric.copy(sortOrder = metricOrder++).toEntity())
                            metricsAdded++
                            insertSlotsAndTasks(metric, metricId, keepHistory = false)
                        }
                    }
                }
            }
        }
        ImportReport(categoriesAdded, metricsAdded, skipped)
    }

    override suspend fun previewBackup(input: InputStream): Result<BackupPreview> = blueprintResult {
        val dto = decodeOrThrow(input)
        if (dto.format != BlueprintCodec.FORMAT_BACKUP) throw BlueprintException(BlueprintProblem.NOT_A_BACKUP)
        // Dry run of the restore mapping, so the counts are what will actually be restored.
        val now = clock.millis()
        val today = LocalDate.now(clock).toEpochDay()
        val allMetrics = dto.categories.flatMap { it.metrics }
        val mapped = allMetrics.filter { BlueprintMapper.metric(it, 0, now, today, keepHistory = true) is BlueprintMapper.MetricMapping.Mapped }
        val mappedKeys = mapped.map { it.key }.toSet()
        val logs = dto.history?.activityLogs.orEmpty()
        val restorableLogs = logs.count { BlueprintMapper.logProblem(it, it.metricKey in mappedKeys) == null }
        BackupPreview(
            categories = dto.categories.size,
            metrics = mapped.size,
            activityLogs = restorableLogs,
            existingCategories = categoryDao.getAll().size,
            existingActivityLogs = logDao.countActivity(),
            unrestorable = (allMetrics.size - mapped.size) + (logs.size - restorableLogs),
        )
    }

    override suspend fun restoreBackup(input: InputStream, confirmReplace: Boolean): Result<ImportReport> = blueprintResult {
        if (!confirmReplace) throw BlueprintException(BlueprintProblem.CONFIRMATION_REQUIRED)
        val dto = decodeOrThrow(input)
        if (dto.format != BlueprintCodec.FORMAT_BACKUP) throw BlueprintException(BlueprintProblem.NOT_A_BACKUP)
        val now = clock.millis()
        val today = LocalDate.now(clock).toEpochDay()
        val skipped = mutableListOf<SkippedItem>()
        var categoriesAdded = 0
        var metricsAdded = 0

        database.withTransaction {
            clearAll()
            val categoryIds = mutableMapOf<String, Long>()
            val metricIds = mutableMapOf<String, Long>()
            val slotIds = mutableMapOf<Pair<String, String>, Long>() // (metric key, slot key): a log may only use its own metric's slot
            dto.categories.forEachIndexed { index, category ->
                val name = category.name.trim().ifEmpty { category.key }.take(MAX_CATEGORY_NAME)
                val categoryId = categoryDao.insert(categoryEntity(category, name, index, now, keepHistory = true))
                categoryIds[category.key] = categoryId
                categoriesAdded++
                category.metrics.forEachIndexed { metricIndex, metric ->
                    when (val mapped = BlueprintMapper.metric(metric, categoryId, now, today, keepHistory = true)) {
                        is BlueprintMapper.MetricMapping.Skipped -> skipped += SkippedItem(metric.title, mapped.reason)
                        is BlueprintMapper.MetricMapping.Mapped -> {
                            val metricId = metricDao.insert(mapped.metric.copy(sortOrder = metricIndex).toEntity())
                            metricIds[metric.key] = metricId
                            metricsAdded++
                            insertSlotsAndTasks(metric, metricId, keepHistory = true).forEach { (slotKey, slotId) -> slotIds[metric.key to slotKey] = slotId }
                        }
                    }
                }
            }
            dto.history?.let { restoreHistory(it, categoryIds, metricIds, slotIds, skipped) }
        }

        val settingsError = dto.settings?.let { restoreSettings(it) }
        ImportReport(categoriesAdded, metricsAdded, skipped, settingsError)
    }

    override suspend fun export(output: OutputStream, includeHistory: Boolean): Result<Unit> = blueprintResult {
        val categories = categoryDao.getAll().map { it.toDomain() }.filter { includeHistory || !it.isArchived }
        val metrics = metricDao.getAll().map { it.toDomain() }.filter { includeHistory || it.isActive }
        val slots = metricDao.getAllSlots().map { it.toDomain() }.groupBy { it.metricId }
        val tasks = metricDao.getAllTasks().map { it.toDomain() }.groupBy { it.metricId }
        val dto = BlueprintDto(
            format = if (includeHistory) BlueprintCodec.FORMAT_BACKUP else BlueprintCodec.FORMAT_BLUEPRINT,
            schemaVersion = BlueprintCodec.SCHEMA_VERSION,
            minReaderVersion = BlueprintCodec.READER_VERSION,
            exportedAt = BlueprintMapper.isoInstant(clock.millis()),
            appVersion = BuildConfig.VERSION_NAME,
            settings = if (includeHistory) exportSettings() else null,
            categories = categories.map { category ->
                CategoryDto(
                    key = "c${category.id}",
                    name = category.name,
                    description = category.description,
                    iconKey = category.iconKey,
                    accentKey = category.accentKey.id,
                    isArchived = category.isArchived,
                    createdAt = if (includeHistory) BlueprintMapper.isoInstant(category.createdAt) else null,
                    archivedAt = if (includeHistory) category.archivedAt?.let(BlueprintMapper::isoInstant) else null,
                    metrics = metrics.filter { it.categoryId == category.id }.map { metric ->
                        BlueprintMapper.metricToDto(metric, slots[metric.id].orEmpty(), tasks[metric.id].orEmpty(), includeHistory)
                    },
                )
            },
            history = if (includeHistory) exportHistory() else null,
        )
        output.write(BlueprintCodec.encode(dto).toByteArray(Charsets.UTF_8))
        output.flush()
    }

    // Helpers

    private fun decodeOrThrow(input: InputStream): BlueprintDto = when (val result = BlueprintCodec.decode(input)) {
        is ParseResult.Valid -> result.dto
        is ParseResult.Invalid -> throw BlueprintException(result.problem)
    }

    private suspend fun <T> blueprintResult(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: BlueprintException) {
        Result.failure(e)
    } catch (e: SQLException) {
        Result.failure(BlueprintException(BlueprintProblem.WRITE_FAILED, e))
    } catch (e: IOException) {
        Result.failure(BlueprintException(BlueprintProblem.WRITE_FAILED, e))
    }

    private fun categoryEntity(dto: CategoryDto, name: String, sortOrder: Int, now: Long, keepHistory: Boolean) = GoalCategoryEntity(
        name = name,
        description = dto.description,
        iconKey = CategoryIconKeys.orDefault(dto.iconKey),
        accentKey = AccentKey.fromId(dto.accentKey).id,
        sortOrder = sortOrder,
        isArchived = keepHistory && dto.isArchived,
        createdAt = if (keepHistory) BlueprintMapper.instant(dto.createdAt) ?: now else now,
        archivedAt = if (keepHistory && dto.isArchived) BlueprintMapper.instant(dto.archivedAt) ?: now else null,
    )

    /** Inserts valid slots and all tasks; returns slot key to new id. Invalid slots are dropped. */
    private suspend fun insertSlotsAndTasks(metric: MetricDto, metricId: Long, keepHistory: Boolean): Map<String, Long> {
        val slotIds = mutableMapOf<String, Long>()
        metric.slots.forEach { slotDto ->
            BlueprintMapper.slot(slotDto, metricId)?.let { slotIds[slotDto.key] = metricDao.insertSlot(it.toEntity()) }
        }
        metric.tasks.filter { it.title.isNotBlank() }.forEachIndexed { index, task ->
            metricDao.insertTask(
                MilestoneTaskEntity(
                    metricId = metricId,
                    title = task.title.trim().take(MetricRules.MAX_TITLE_LENGTH),
                    isDone = keepHistory && task.isDone,
                    sortOrder = index,
                    doneAt = if (keepHistory) BlueprintMapper.instant(task.doneAt) else null,
                ),
            )
        }
        return slotIds
    }

    private suspend fun clearAll() {
        logDao.deleteAllMicroLogs()
        logDao.deleteAllActivity()
        logDao.deleteAllReadings()
        ritualDao.deleteAll()
        weekDao.deleteAll()
        categoryDao.deleteAll() // cascades to metrics, slots, and tasks
    }

    private suspend fun restoreHistory(
        history: HistoryDto,
        categoryIds: Map<String, Long>,
        metricIds: Map<String, Long>,
        slotIds: Map<Pair<String, String>, Long>,
        skipped: MutableList<SkippedItem>,
    ) {
        history.activityLogs.forEach { log ->
            val metricId = metricIds[log.metricKey]
            val problem = BlueprintMapper.logProblem(log, metricId != null)
            if (metricId == null || problem != null) {
                skipped += SkippedItem(log.metricKey, problem ?: SkipReason.MISSING_REFERENCE)
                return@forEach
            }
            logDao.insertActivity(
                ActivityLogEntity(
                    metricId = metricId,
                    slotId = log.slotKey?.let { slotIds[log.metricKey to it] },
                    occurredAt = BlueprintMapper.instant(log.occurredAt) ?: return@forEach,
                    localDay = BlueprintMapper.date(log.localDate)?.toEpochDay() ?: return@forEach,
                    count = log.count,
                    kind = LogKind.fromId(log.kind).id,
                    source = LogSource.fromId(log.source).id,
                    externalId = log.externalId,
                    durationMinutes = log.durationMinutes,
                    xpAwarded = BlueprintMapper.clampLogXp(log.xpAwarded, log.count),
                    note = log.note,
                ),
            )
        }
        history.numericReadings.forEach { reading ->
            val metricId = metricIds[reading.metricKey]
            val recordedAt = BlueprintMapper.instant(reading.recordedAt)
            val localDay = BlueprintMapper.date(reading.localDate)?.toEpochDay()
            if (metricId != null && recordedAt != null && localDay != null) {
                logDao.insertReading(NumericReadingEntity(0, metricId, reading.value, recordedAt, localDay, LogSource.fromId(reading.source).id, reading.note))
            } else {
                skipped += SkippedItem(reading.metricKey, SkipReason.MISSING_REFERENCE)
            }
        }
        history.microLogs.forEach { micro ->
            val createdAt = BlueprintMapper.instant(micro.createdAt)
            val localDay = BlueprintMapper.date(micro.localDate)?.toEpochDay()
            if (createdAt != null && localDay != null) {
                logDao.insertMicroLog(
                    MicroLogEntity(0, micro.metricKey?.let { metricIds[it] }, micro.categoryKey?.let { categoryIds[it] }, micro.context, micro.measure, micro.adjustment, createdAt, localDay),
                )
            } else {
                skipped += SkippedItem(micro.context.take(TITLE_PREVIEW), SkipReason.INVALID_DATE)
            }
        }
        history.ritualSessions.forEach { session ->
            val periodKey = BlueprintMapper.date(session.periodStart)?.toEpochDay()
            val startedAt = BlueprintMapper.instant(session.startedAt)
            if (periodKey != null && startedAt != null) {
                ritualDao.insertIgnore(
                    RitualSessionEntity(0, RitualType.fromId(session.type).id, periodKey, startedAt, BlueprintMapper.instant(session.completedAt), session.xpAwarded),
                )
            } else {
                skipped += SkippedItem(session.type, SkipReason.INVALID_DATE)
            }
        }
        history.weeks.forEach { week ->
            val start = BlueprintMapper.date(week.weekStart)?.toEpochDay() ?: return@forEach
            weekDao.upsert(
                WeekEntity(
                    weekStartDay = start,
                    mode = WeekModeType.fromId(week.mode).id,
                    modeChangedAt = BlueprintMapper.instant(week.modeChangedAt),
                    closedStatus = week.closedStatus?.let { WeekStatus.fromId(it).id },
                    closedAt = BlueprintMapper.instant(week.closedAt),
                ),
            )
        }
    }

    /** Writes restored settings; returns a message when DataStore refused the write. */
    private suspend fun restoreSettings(dto: SettingsDto): String? = try {
        dto.themeMode?.let { settings.setThemeMode(ThemeMode.fromId(it)) }
        dto.hapticsEnabled?.let { settings.setHapticsEnabled(it) }
        dto.weekStart?.let { settings.setWeekStart(WeekStart.fromId(it), fromRestore = true) }
        null
    } catch (e: IOException) {
        e.message ?: "Settings could not be written"
    }

    private suspend fun exportSettings(): SettingsDto {
        val current = settings.settings.first()
        return SettingsDto(current.themeMode.id, current.hapticsEnabled, current.weekStart.id)
    }

    private suspend fun exportHistory(): HistoryDto = HistoryDto(
        activityLogs = logDao.getAllActivity().map { log ->
            ActivityLogDto(
                metricKey = "m${log.metricId}",
                slotKey = log.slotId?.let { "s$it" },
                occurredAt = BlueprintMapper.isoInstant(log.occurredAt),
                localDate = BlueprintMapper.isoDate(log.localDay),
                count = log.count,
                kind = log.kind,
                source = log.source,
                externalId = log.externalId,
                durationMinutes = log.durationMinutes,
                xpAwarded = log.xpAwarded,
                note = log.note,
            )
        },
        numericReadings = logDao.getAllReadings().map {
            NumericReadingDto("m${it.metricId}", it.value, BlueprintMapper.isoInstant(it.recordedAt), BlueprintMapper.isoDate(it.localDay), it.source, it.note)
        },
        microLogs = logDao.getAllMicroLogs().map {
            MicroLogDto(it.metricId?.let { id -> "m$id" }, it.categoryId?.let { id -> "c$id" }, it.context, it.measure, it.adjustment, BlueprintMapper.isoInstant(it.createdAt), BlueprintMapper.isoDate(it.localDay))
        },
        ritualSessions = ritualDao.getAll().map {
            RitualSessionDto(it.type, BlueprintMapper.isoDate(it.periodKey), BlueprintMapper.isoInstant(it.startedAt), it.completedAt?.let(BlueprintMapper::isoInstant), it.xpAwarded)
        },
        weeks = weekDao.getAll().map {
            WeekDto(BlueprintMapper.isoDate(it.weekStartDay), it.mode, it.modeChangedAt?.let(BlueprintMapper::isoInstant), it.closedStatus, it.closedAt?.let(BlueprintMapper::isoInstant))
        },
    )

    private companion object {
        const val TITLE_PREVIEW = 40

        /** Same limit as the category editor. */
        const val MAX_CATEGORY_NAME = 40

        /** One blueprint import adds at most this many categories, each with at most this many metrics. */
        const val MAX_IMPORT_CATEGORIES = 50
        const val MAX_IMPORT_METRICS = 50
    }
}
