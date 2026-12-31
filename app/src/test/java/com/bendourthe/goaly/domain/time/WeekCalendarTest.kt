package com.bendourthe.goaly.domain.time

import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.fakes.Fixtures
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekCalendarTest {

    private val calendar = WeekCalendar(Fixtures.clockAt())

    @Test
    fun mondayStartWeekContainsToday() {
        val week = calendar.currentWeek(WeekStart.MONDAY)
        assertEquals(LocalDate.of(2026, 12, 28), week.start)
        assertEquals(LocalDate.of(2027, 1, 3), week.endInclusive)
        assertEquals(7, week.days.size)
    }

    @Test
    fun sundayStartWeekBeginsOnTheSundayBefore() {
        val week = calendar.currentWeek(WeekStart.SUNDAY)
        assertEquals(LocalDate.of(2026, 12, 27), week.start)
        assertEquals(LocalDate.of(2027, 1, 2), week.endInclusive)
    }

    @Test
    fun weekStartDayItselfStartsItsOwnWeek() {
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals(monday, calendar.weekOf(monday, WeekStart.MONDAY).start)
    }

    @Test
    fun weekSpansTheYearBoundary() {
        val week = calendar.weekOf(LocalDate.of(2027, 1, 2), WeekStart.MONDAY)
        assertEquals(2026, week.start.year)
        assertEquals(2027, week.endInclusive.year)
    }

    @Test
    fun previousWeeksAreMostRecentFirst() {
        val previous = calendar.previousWeeks(2, WeekStart.MONDAY)
        assertEquals(listOf(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 14)), previous.map { it.start })
    }

    @Test
    fun weekIsClosedOnlyAfterItsLastDay() {
        assertFalse(calendar.isClosed(calendar.currentWeek(WeekStart.MONDAY)))
        assertTrue(calendar.isClosed(calendar.previousWeeks(1, WeekStart.MONDAY).single()))
    }

    @Test
    fun springForwardWeekStillHasSevenDaysInParis() {
        // DST starts in Europe on Sunday 2027-03-28.
        val week = calendar.weekOf(LocalDate.of(2027, 3, 28), WeekStart.MONDAY)
        assertEquals(LocalDate.of(2027, 3, 22), week.start)
        assertEquals(7, week.days.size)
    }

    @Test
    fun fallBackNightMapsToItsCalendarDayInLosAngeles() {
        // DST ends in the US on Sunday 2026-11-01; 01:30 happens twice that night.
        val la = ZoneId.of("America/Los_Angeles")
        val laCalendar = WeekCalendar(Fixtures.clockAt(LocalDate.of(2026, 11, 3), zone = la))
        val secondOneThirty = ZonedDateTime.of(LocalDate.of(2026, 11, 1), LocalTime.of(1, 30), la).withLaterOffsetAtOverlap()

        val day = laCalendar.localDayOf(secondOneThirty.toInstant())

        assertEquals(LocalDate.of(2026, 11, 1).toEpochDay(), day)
        assertTrue(day in laCalendar.weekOf(LocalDate.of(2026, 11, 1), WeekStart.SUNDAY))
    }

    @Test
    fun localDayUsesTheClockZone() {
        val lateSunday = ZonedDateTime.of(LocalDate.of(2027, 1, 3), LocalTime.of(23, 30), Fixtures.PARIS).toInstant()
        assertEquals(LocalDate.of(2027, 1, 3).toEpochDay(), calendar.localDayOf(lateSunday))
    }
}
