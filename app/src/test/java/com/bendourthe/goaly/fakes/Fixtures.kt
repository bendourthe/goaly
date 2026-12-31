package com.bendourthe.goaly.fakes

import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Shared domain fixtures. The reference "today" is Wednesday 2026-12-30 in Europe/Paris. */
object Fixtures {
    val PARIS: ZoneId = ZoneId.of("Europe/Paris")
    val TODAY: LocalDate = LocalDate.of(2026, 12, 30)

    /** Monday-start week containing TODAY: 2026-12-28 to 2027-01-03. */
    val WEEK_START: LocalDate = LocalDate.of(2026, 12, 28)

    fun clockAt(date: LocalDate = TODAY, time: LocalTime = LocalTime.NOON, zone: ZoneId = PARIS): Clock =
        Clock.fixed(ZonedDateTime.of(date, time, zone).toInstant(), zone)

    fun millisAt(date: LocalDate, time: LocalTime = LocalTime.NOON, zone: ZoneId = PARIS): Long =
        ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()

    fun category(
        id: Long = 1,
        name: String = "Movement",
        createdOn: LocalDate = LocalDate.of(2026, 11, 2),
        archivedOn: LocalDate? = null,
        accent: AccentKey = AccentKey.SAGE_EMERALD,
    ) = Category(
        id = id,
        name = name,
        accentKey = accent,
        createdAt = millisAt(createdOn),
        isArchived = archivedOn != null,
        archivedAt = archivedOn?.let { millisAt(it) },
    )

    fun counter(
        id: Long = 10,
        categoryId: Long = 1,
        target: Int? = 3,
        floor: Int? = 1,
        cadence: Cadence = Cadence.WEEKLY,
        type: MetricType = MetricType.COUNTER_HABIT,
        role: MetricRole = MetricRole.LEADING_INPUT,
        createdOn: LocalDate = LocalDate.of(2026, 11, 2),
        archivedOn: LocalDate? = null,
        title: String = "Focus block",
    ) = Metric(
        id = id,
        categoryId = categoryId,
        title = title,
        role = role,
        type = type,
        cadence = cadence,
        cadenceAnchorDay = createdOn.toEpochDay(),
        targetCount = target,
        floorCount = floor,
        createdAt = millisAt(createdOn),
        isActive = archivedOn == null,
        archivedAt = archivedOn?.let { millisAt(it) },
    )

    fun log(
        metricId: Long = 10,
        day: LocalDate,
        count: Int = 1,
        kind: LogKind = LogKind.COMPLETED,
        source: LogSource = LogSource.QUICK_LOG,
    ) = ActivityLog(
        metricId = metricId,
        occurredAt = millisAt(day),
        localDay = day.toEpochDay(),
        count = count,
        kind = kind,
        source = source,
        xpAwarded = 25 * count,
    )
}
