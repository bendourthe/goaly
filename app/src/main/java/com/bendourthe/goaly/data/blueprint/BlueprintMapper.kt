package com.bendourthe.goaly.data.blueprint

import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.MilestoneStatus
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.SkipReason
import com.bendourthe.goaly.domain.model.StableId
import com.bendourthe.goaly.domain.model.TargetDirection
import com.bendourthe.goaly.domain.xp.XpRules
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Converts between file DTOs and domain values. Parsing is strict for enums that change scoring. */
internal object BlueprintMapper {

    sealed interface MetricMapping {
        data class Mapped(val metric: Metric) : MetricMapping
        data class Skipped(val reason: SkipReason) : MetricMapping
    }

    private inline fun <reified E> strict(id: String?): E? where E : Enum<E>, E : StableId =
        enumValues<E>().firstOrNull { it.id == id }

    /** ISO instant to epoch millis, or null when malformed or outside the epoch-millis range. */
    fun instant(value: String?): Long? = value?.let {
        try {
            Instant.parse(it).toEpochMilli()
        } catch (e: DateTimeException) {
            null
        } catch (e: ArithmeticException) {
            null // parses, but does not fit in epoch millis (for example year +300000000)
        }
    }

    fun date(value: String?): LocalDate? = value?.let {
        try {
            LocalDate.parse(it)
        } catch (e: DateTimeParseException) {
            null
        }
    }

    fun day(value: String?): DayOfWeek? = DayOfWeek.entries.firstOrNull { it.name == value?.uppercase() }

    /**
     * Why a backup activity log cannot be restored, or null when it can. An unknown kind is refused
     * rather than read as COMPLETED, so a future partial log never counts as a full rep.
     */
    fun logProblem(dto: ActivityLogDto, metricKnown: Boolean): SkipReason? = when {
        !metricKnown -> SkipReason.MISSING_REFERENCE
        instant(dto.occurredAt) == null || date(dto.localDate) == null -> SkipReason.INVALID_DATE
        strict<LogKind>(dto.kind) == null || dto.count !in 1..MetricRules.MAX_COUNT -> SkipReason.INVALID_SETTINGS
        else -> null
    }

    /** Restored XP stays within what one log of [count] units can earn under any rule. */
    fun clampLogXp(xp: Int, count: Int): Int = xp.coerceIn(0, XpRules.SCHEDULED_ACTIVITY_XP * count)

    /** "HH:mm" to minutes after midnight, or null when malformed. */
    fun minuteOfDay(value: String): Int? {
        val parts = value.split(':')
        if (parts.size != 2) return null
        val hours = parts[0].toIntOrNull() ?: return null
        val minutes = parts[1].toIntOrNull() ?: return null
        if (hours !in 0..23 || minutes !in 0..59) return null
        return hours * 60 + minutes
    }

    fun timeText(minuteOfDay: Int): String =
        "${(minuteOfDay / 60).toString().padStart(2, '0')}:${(minuteOfDay % 60).toString().padStart(2, '0')}"

    fun isoInstant(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()

    fun isoDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).toString()

    /**
     * Maps a metric DTO. With [keepHistory], creation, archive, and active state come from the file
     * (backup restore); otherwise the metric is new as of [now] (blueprint import).
     */
    fun metric(dto: MetricDto, categoryId: Long, now: Long, today: Long, keepHistory: Boolean): MetricMapping {
        val role = strict<MetricRole>(dto.role) ?: return MetricMapping.Skipped(SkipReason.UNKNOWN_ROLE)
        val type = strict<MetricType>(dto.type) ?: return MetricMapping.Skipped(SkipReason.UNKNOWN_TYPE)
        val cadence = strict<Cadence>(dto.cadence) ?: return MetricMapping.Skipped(SkipReason.UNKNOWN_CADENCE)
        val direction = dto.direction?.let { strict<TargetDirection>(it) ?: return MetricMapping.Skipped(SkipReason.UNKNOWN_DIRECTION) }

        val createdAt = if (keepHistory) instant(dto.createdAt) ?: now else now
        val metric = Metric(
            categoryId = categoryId,
            title = dto.title.trim(),
            role = role,
            type = type,
            cadence = cadence,
            cadenceAnchorDay = (if (keepHistory) date(dto.cadenceAnchorDate)?.toEpochDay() else null) ?: today,
            targetCount = dto.targetCount,
            floorCount = dto.floorCount,
            unit = dto.unit,
            baselineValue = dto.baseline,
            targetValue = dto.target,
            targetUpperValue = dto.targetUpper,
            direction = direction,
            scaleMin = dto.scaleMin,
            scaleMax = dto.scaleMax,
            dueDay = date(dto.dueDate)?.toEpochDay(),
            milestoneStatus = dto.milestoneStatus?.let(MilestoneStatus::fromId),
            healthConnectSync = dto.healthConnectSync,
            allowedExerciseTypes = dto.allowedExerciseTypes,
            isActive = if (keepHistory) dto.isActive else true,
            createdAt = createdAt,
            archivedAt = if (keepHistory) instant(dto.archivedAt) else null,
        )
        if (MetricRules.validate(metric).isNotEmpty()) return MetricMapping.Skipped(SkipReason.INVALID_SETTINGS)
        return MetricMapping.Mapped(metric)
    }

    /** Maps a slot DTO, or null when its day, time, or duration is invalid. */
    fun slot(dto: SlotDto, metricId: Long): ScheduleSlot? {
        val day = day(dto.dayOfWeek) ?: return null
        val start = minuteOfDay(dto.start) ?: return null
        val slot = ScheduleSlot(
            metricId = metricId,
            dayOfWeek = day,
            startMinute = start,
            durationMinutes = dto.durationMinutes,
            locationLabel = dto.location,
            flexSwapDays = dto.flexSwapDays.mapNotNull(::day).toSet(),
        )
        return slot.takeIf { MetricRules.validateSlot(it).isEmpty() }
    }

    fun metricToDto(metric: Metric, slots: List<ScheduleSlot>, tasks: List<com.bendourthe.goaly.domain.model.MilestoneTask>, withHistory: Boolean) = MetricDto(
        key = "m${metric.id}",
        title = metric.title,
        role = metric.role.id,
        type = metric.type.id,
        cadence = metric.cadence.id,
        cadenceAnchorDate = if (withHistory) isoDate(metric.cadenceAnchorDay) else null,
        targetCount = metric.targetCount,
        floorCount = metric.floorCount,
        unit = metric.unit,
        baseline = metric.baselineValue,
        target = metric.targetValue,
        targetUpper = metric.targetUpperValue,
        direction = metric.direction?.id,
        scaleMin = metric.scaleMin,
        scaleMax = metric.scaleMax,
        dueDate = metric.dueDay?.let(::isoDate),
        milestoneStatus = metric.milestoneStatus?.id,
        healthConnectSync = metric.healthConnectSync,
        allowedExerciseTypes = metric.allowedExerciseTypes,
        isActive = metric.isActive,
        createdAt = if (withHistory) isoInstant(metric.createdAt) else null,
        archivedAt = if (withHistory) metric.archivedAt?.let(::isoInstant) else null,
        slots = slots.map { slot ->
            SlotDto(
                key = "s${slot.id}",
                dayOfWeek = slot.dayOfWeek.name,
                start = timeText(slot.startMinute),
                durationMinutes = slot.durationMinutes,
                location = slot.locationLabel,
                flexSwapDays = slot.flexSwapDays.sorted().map { it.name },
            )
        },
        tasks = tasks.map { task ->
            TaskDto(
                key = "t${task.id}",
                title = task.title,
                isDone = withHistory && task.isDone,
                doneAt = if (withHistory) task.doneAt?.let(::isoInstant) else null,
            )
        },
    )
}
