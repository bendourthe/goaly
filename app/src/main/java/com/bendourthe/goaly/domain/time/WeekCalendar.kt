package com.bendourthe.goaly.domain.time

import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.WeekStart
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Maps dates to week windows. Weeks are computed on [LocalDate], never on instants, so a DST
 * change can never move a day between weeks. [WeekStart] is passed per call because it is a
 * user setting.
 */
class WeekCalendar(private val clock: Clock) {

    val zone: ZoneId get() = clock.zone

    fun today(): LocalDate = LocalDate.now(clock)

    fun now(): Long = clock.millis()

    fun weekOf(date: LocalDate, weekStart: WeekStart): PeriodWindow {
        val start = date.with(TemporalAdjusters.previousOrSame(weekStart.dayOfWeek))
        return PeriodWindow(start, start.plusDays(6), Cadence.WEEKLY)
    }

    fun weekOfDay(epochDay: Long, weekStart: WeekStart): PeriodWindow = weekOf(LocalDate.ofEpochDay(epochDay), weekStart)

    fun currentWeek(weekStart: WeekStart): PeriodWindow = weekOf(today(), weekStart)

    /** The [count] weeks before the current one, most recent first. */
    fun previousWeeks(count: Int, weekStart: WeekStart): List<PeriodWindow> {
        val current = currentWeek(weekStart)
        return (1..count).map { weekOf(current.start.minusWeeks(it.toLong()), weekStart) }
    }

    /** A week is closed once its last day has passed. */
    fun isClosed(window: PeriodWindow): Boolean = today().isAfter(window.endInclusive)

    /** Epoch day of [instant] in this calendar's zone; fixed on a log when it is written. */
    fun localDayOf(instant: Instant): Long = instant.atZone(zone).toLocalDate().toEpochDay()

    fun localDayOfMillis(epochMillis: Long): Long = localDayOf(Instant.ofEpochMilli(epochMillis))
}
