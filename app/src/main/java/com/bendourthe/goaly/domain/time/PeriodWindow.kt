package com.bendourthe.goaly.domain.time

import com.bendourthe.goaly.domain.model.Cadence
import java.time.LocalDate

/** An inclusive range of calendar days for one scoring period. */
data class PeriodWindow(
    val start: LocalDate,
    val endInclusive: LocalDate,
    val cadence: Cadence,
) {
    val startDay: Long get() = start.toEpochDay()
    val endDay: Long get() = endInclusive.toEpochDay()

    val days: List<LocalDate>
        get() = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(endInclusive) }.toList()

    operator fun contains(epochDay: Long): Boolean = epochDay in startDay..endDay
}
