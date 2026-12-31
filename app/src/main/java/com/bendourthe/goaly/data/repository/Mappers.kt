package com.bendourthe.goaly.data.repository

import android.database.SQLException
import com.bendourthe.goaly.data.db.entity.ActivityLogEntity
import com.bendourthe.goaly.data.db.entity.GoalCategoryEntity
import com.bendourthe.goaly.data.db.entity.GoalMetricEntity
import com.bendourthe.goaly.data.db.entity.MicroLogEntity
import com.bendourthe.goaly.data.db.entity.MilestoneTaskEntity
import com.bendourthe.goaly.data.db.entity.NumericReadingEntity
import com.bendourthe.goaly.data.db.entity.RitualSessionEntity
import com.bendourthe.goaly.data.db.entity.ScheduleSlotEntity
import com.bendourthe.goaly.data.db.entity.WeekEntity
import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.MicroLog
import com.bendourthe.goaly.domain.model.MilestoneStatus
import com.bendourthe.goaly.domain.model.MilestoneTask
import com.bendourthe.goaly.domain.model.NumericReading
import com.bendourthe.goaly.domain.model.RitualSession
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.TargetDirection
import com.bendourthe.goaly.domain.model.Week
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.repository.WriteFailure
import java.time.DayOfWeek

// Hand-written mapping (no TypeConverters). Reads never throw: unknown ids use fromId defaults,
// and malformed CSV entries are skipped.

/** Runs a database write and turns a SQLite refusal into a failed [Result]. */
internal suspend fun <T> writeCatching(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: SQLException) {
    Result.failure(WriteFailure(e.message ?: "Database write refused", e))
}

internal fun daysToCsv(days: Set<DayOfWeek>): String = days.map { it.value }.sorted().joinToString(",")

internal fun csvToDays(csv: String): Set<DayOfWeek> = csv.split(',')
    .mapNotNull { it.trim().toIntOrNull()?.takeIf { day -> day in 1..7 }?.let(DayOfWeek::of) }
    .toSet()

internal fun csvToList(csv: String): List<String> = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }

internal fun GoalCategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    description = description,
    iconKey = iconKey,
    accentKey = AccentKey.fromId(accentKey),
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

internal fun Category.toEntity() = GoalCategoryEntity(
    id = id,
    name = name,
    description = description,
    iconKey = iconKey,
    accentKey = accentKey.id,
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

internal fun GoalMetricEntity.toDomain() = Metric(
    id = id,
    categoryId = categoryId,
    title = title,
    role = MetricRole.fromId(role),
    type = MetricType.fromId(metricType),
    cadence = Cadence.fromId(cadence),
    cadenceAnchorDay = cadenceAnchorDay,
    targetCount = targetCount,
    floorCount = floorCount,
    unit = unit,
    baselineValue = baselineValue,
    targetValue = targetValue,
    targetUpperValue = targetUpperValue,
    direction = direction?.let(TargetDirection::fromId),
    scaleMin = scaleMin,
    scaleMax = scaleMax,
    dueDay = dueDay,
    milestoneStatus = milestoneStatus?.let(MilestoneStatus::fromId),
    healthConnectSync = healthConnectSync,
    allowedExerciseTypes = csvToList(allowedExerciseTypes),
    sortOrder = sortOrder,
    isActive = isActive,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

internal fun Metric.toEntity() = GoalMetricEntity(
    id = id,
    categoryId = categoryId,
    title = title,
    role = role.id,
    metricType = type.id,
    cadence = cadence.id,
    cadenceAnchorDay = cadenceAnchorDay,
    targetCount = targetCount,
    floorCount = floorCount,
    unit = unit,
    baselineValue = baselineValue,
    targetValue = targetValue,
    targetUpperValue = targetUpperValue,
    direction = direction?.id,
    scaleMin = scaleMin,
    scaleMax = scaleMax,
    dueDay = dueDay,
    milestoneStatus = milestoneStatus?.id,
    healthConnectSync = healthConnectSync,
    allowedExerciseTypes = allowedExerciseTypes.joinToString(","),
    sortOrder = sortOrder,
    isActive = isActive,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

/** An out-of-range stored day maps to Monday so the row still loads; validation flags the slot. */
internal fun ScheduleSlotEntity.toDomain() = ScheduleSlot(
    id = id,
    metricId = metricId,
    dayOfWeek = DayOfWeek.of(dayOfWeek.takeIf { it in 1..7 } ?: 1),
    startMinute = startMinute,
    durationMinutes = durationMinutes,
    locationLabel = locationLabel,
    flexSwapDays = csvToDays(flexSwapDays),
)

internal fun ScheduleSlot.toEntity() = ScheduleSlotEntity(
    id = id,
    metricId = metricId,
    dayOfWeek = dayOfWeek.value,
    startMinute = startMinute,
    durationMinutes = durationMinutes,
    locationLabel = locationLabel,
    flexSwapDays = daysToCsv(flexSwapDays),
)

internal fun MilestoneTaskEntity.toDomain() = MilestoneTask(id, metricId, title, isDone, sortOrder, doneAt)

internal fun MilestoneTask.toEntity() = MilestoneTaskEntity(id, metricId, title, isDone, sortOrder, doneAt)

internal fun ActivityLogEntity.toDomain() = ActivityLog(
    id = id,
    metricId = metricId,
    slotId = slotId,
    occurredAt = occurredAt,
    localDay = localDay,
    count = count,
    kind = LogKind.fromId(kind),
    source = LogSource.fromId(source),
    externalId = externalId,
    durationMinutes = durationMinutes,
    xpAwarded = xpAwarded,
    note = note,
)

internal fun ActivityLog.toEntity() = ActivityLogEntity(
    id = id,
    metricId = metricId,
    slotId = slotId,
    occurredAt = occurredAt,
    localDay = localDay,
    count = count,
    kind = kind.id,
    source = source.id,
    externalId = externalId,
    durationMinutes = durationMinutes,
    xpAwarded = xpAwarded,
    note = note,
)

internal fun NumericReadingEntity.toDomain() =
    NumericReading(id, metricId, value, recordedAt, localDay, LogSource.fromId(source), note)

internal fun NumericReading.toEntity() =
    NumericReadingEntity(id, metricId, value, recordedAt, localDay, source.id, note)

internal fun MicroLogEntity.toDomain() =
    MicroLog(id, metricId, categoryId, context, measure, adjustment, createdAt, localDay)

internal fun MicroLog.toEntity() =
    MicroLogEntity(id, metricId, categoryId, context, measure, adjustment, createdAt, localDay)

internal fun RitualSessionEntity.toDomain() =
    RitualSession(id, RitualType.fromId(type), periodKey, startedAt, completedAt, xpAwarded)

internal fun RitualSession.toEntity() =
    RitualSessionEntity(id, type.id, periodKey, startedAt, completedAt, xpAwarded)

internal fun WeekEntity.toDomain() = Week(
    weekStartDay = weekStartDay,
    mode = WeekModeType.fromId(mode),
    modeChangedAt = modeChangedAt,
    closedStatus = closedStatus?.let(WeekStatus::fromId),
    closedAt = closedAt,
)

internal fun Week.toEntity() = WeekEntity(weekStartDay, mode.id, modeChangedAt, closedStatus?.id, closedAt)
