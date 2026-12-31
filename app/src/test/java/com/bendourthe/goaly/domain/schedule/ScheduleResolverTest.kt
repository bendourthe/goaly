package com.bendourthe.goaly.domain.schedule

import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.fakes.Fixtures
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleResolverTest {

    private val calendar = WeekCalendar(Fixtures.clockAt())

    private fun slot(id: Long, day: DayOfWeek, start: Int = 420, duration: Int = 60) =
        ScheduleSlot(id = id, metricId = 10, dayOfWeek = day, startMinute = start, durationMinutes = duration)

    @Test
    fun oneOccurrencePerSlotPerWeek() {
        val week = calendar.currentWeek(WeekStart.MONDAY)
        val slots = listOf(slot(1, DayOfWeek.MONDAY), slot(2, DayOfWeek.WEDNESDAY), slot(3, DayOfWeek.FRIDAY))

        val occurrences = ScheduleResolver.occurrences(week, slots)

        assertEquals(
            listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 1)),
            occurrences.map { it.date },
        )
    }

    @Test
    fun sundayStartWeekPlacesSundayFirst() {
        val week = calendar.currentWeek(WeekStart.SUNDAY)
        val occurrences = ScheduleResolver.occurrences(week, listOf(slot(1, DayOfWeek.MONDAY), slot(2, DayOfWeek.SUNDAY)))

        assertEquals(listOf(2L, 1L), occurrences.map { it.slotId })
        assertEquals(LocalDate.of(2026, 12, 27), occurrences.first().date)
    }

    @Test
    fun sameDaySlotsAreOrderedByStartTime() {
        val week = calendar.currentWeek(WeekStart.MONDAY)
        val occurrences = ScheduleResolver.occurrences(
            week,
            listOf(slot(1, DayOfWeek.WEDNESDAY, start = 1080), slot(2, DayOfWeek.WEDNESDAY, start = 420)),
        )
        assertEquals(listOf(2L, 1L), occurrences.map { it.slotId })
    }

    @Test
    fun invalidSlotProducesNoOccurrence() {
        val week = calendar.currentWeek(WeekStart.MONDAY)
        val occurrences = ScheduleResolver.occurrences(week, listOf(slot(1, DayOfWeek.MONDAY, duration = 1)))
        assertTrue(occurrences.isEmpty())
    }

    @Test
    fun dueOnFiltersToOneDate() {
        val week = calendar.currentWeek(WeekStart.MONDAY)
        val occurrences = ScheduleResolver.occurrences(week, listOf(slot(1, DayOfWeek.MONDAY), slot(2, DayOfWeek.WEDNESDAY)))

        assertEquals(listOf(2L), ScheduleResolver.dueOn(Fixtures.TODAY, occurrences).map { it.slotId })
        assertEquals(listOf(2L), ScheduleResolver.occurrencesOn(Fixtures.TODAY, listOf(slot(1, DayOfWeek.MONDAY), slot(2, DayOfWeek.WEDNESDAY))).map { it.slotId })
    }
}
