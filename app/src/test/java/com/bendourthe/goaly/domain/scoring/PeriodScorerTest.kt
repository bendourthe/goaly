package com.bendourthe.goaly.domain.scoring

import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.Fixtures.log
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodScorerTest {

    private val calendar = WeekCalendar(Fixtures.clockAt())
    private val week = calendar.currentWeek(WeekStart.MONDAY)
    private val lastWeek = calendar.previousWeeks(1, WeekStart.MONDAY).single()
    private val mon = week.start
    private val tue = mon.plusDays(1)
    private val wed = mon.plusDays(2)

    private fun score(
        metric: com.bendourthe.goaly.domain.model.Metric,
        logs: List<com.bendourthe.goaly.domain.model.ActivityLog>,
        isOpen: Boolean = false,
        mode: WeekModeType = WeekModeType.TARGET,
    ) = PeriodScorer.scoreMetric(metric, logs, week, isOpen, mode)

    // Metric rules

    @Test
    fun weeklyTargetIsMetWhenCompletedCountReachesTarget() {
        val result = score(counter(target = 3), List(3) { log(day = mon.plusDays(it.toLong())) })
        assertEquals(ScoreStatus.TARGET_MET, result.status)
        assertEquals(3, result.targetProgress)
    }

    @Test
    fun floorVersionLogCountsTowardFloorOnly() {
        val logs = listOf(log(day = mon, kind = LogKind.FLOOR_VERSION), log(day = tue, kind = LogKind.FLOOR_VERSION))
        val result = score(counter(target = 3, floor = 2), logs)

        assertEquals(0, result.targetProgress)
        assertEquals(2, result.floorProgress)
        assertEquals(ScoreStatus.FLOOR_MET, result.status)
    }

    @Test
    fun absentFloorEqualsTarget() {
        val metric = counter(target = 2, floor = null)

        assertEquals(2, score(metric, emptyList()).floor)
        assertEquals(ScoreStatus.MISSED, score(metric, listOf(log(day = mon))).status)
        val viaMinimumVersions = listOf(log(day = mon, kind = LogKind.FLOOR_VERSION), log(day = tue, kind = LogKind.FLOOR_VERSION))
        assertEquals(ScoreStatus.FLOOR_MET, score(metric, viaMinimumVersions).status)
        assertEquals(2, score(metric, emptyList(), mode = WeekModeType.FLOOR).goal)
    }

    @Test
    fun dailyHabitCreditsAtMostTargetPerDay() {
        val daily = counter(target = 1, floor = null, cadence = Cadence.DAILY)
        val sevenOnMonday = List(7) { log(day = mon) }

        val result = score(daily, sevenOnMonday)

        assertEquals(1, result.targetProgress)
        assertEquals(ScoreStatus.MISSED, result.status)
    }

    @Test
    fun dailyGoalIsSevenTimesTheDailyTarget() {
        val daily = counter(target = 2, floor = 1, cadence = Cadence.DAILY)
        val result = score(daily, week.days.flatMap { day -> listOf(log(day = day), log(day = day)) })

        assertEquals(14, result.target)
        assertEquals(7, result.floor)
        assertEquals(ScoreStatus.TARGET_MET, result.status)
    }

    @Test
    fun biweeklyMonthlyAndQuarterlyMetricsAreNotScoredWeekly() {
        listOf(Cadence.BIWEEKLY, Cadence.MONTHLY, Cadence.QUARTERLY).forEach { cadence ->
            assertEquals(ScoreStatus.NOT_SCORED, score(counter(cadence = cadence), List(5) { log(day = mon) }).status)
        }
    }

    @Test
    fun laggingTelemetryAndOutcomeTypesAreNeverScored() {
        assertEquals(ScoreStatus.NOT_SCORED, score(counter(role = MetricRole.LAGGING_TELEMETRY), emptyList()).status)
        assertEquals(ScoreStatus.NOT_SCORED, score(counter(type = MetricType.NUMERIC_TRACKER, target = null), emptyList()).status)
        assertEquals(ScoreStatus.NOT_SCORED, score(counter(type = MetricType.MILESTONE_PROJECT, target = null), emptyList()).status)
    }

    @Test
    fun metricWithValidationIssuesIsNotScored() {
        assertEquals(ScoreStatus.NOT_SCORED, score(counter(target = null, floor = null), emptyList()).status)
        assertEquals(ScoreStatus.NOT_SCORED, score(counter(target = 2, floor = 5), emptyList()).status)
    }

    @Test
    fun openWeekBelowFloorIsInProgressAndClosedWeekIsMissed() {
        val metric = counter(target = 3, floor = 2)
        val logs = listOf(log(day = mon))

        assertEquals(ScoreStatus.IN_PROGRESS, score(metric, logs, isOpen = true).status)
        assertEquals(ScoreStatus.MISSED, score(metric, logs, isOpen = false).status)
    }

    @Test
    fun logsOutsideTheWeekAreIgnored() {
        val logs = listOf(log(day = mon.minusDays(1)), log(day = week.endInclusive.plusDays(1)), log(day = wed))
        assertEquals(1, score(counter(), logs).targetProgress)
    }

    @Test
    fun logWithCountOfThreeCountsThree() {
        assertEquals(ScoreStatus.TARGET_MET, score(counter(target = 3), listOf(log(day = mon, count = 3))).status)
    }

    @Test
    fun floorEqualToTargetMeansOnlyTargetOrMissed() {
        val metric = counter(target = 2, floor = 2)
        assertEquals(ScoreStatus.MISSED, score(metric, listOf(log(day = mon))).status)
        assertEquals(ScoreStatus.TARGET_MET, score(metric, listOf(log(day = mon), log(day = tue))).status)
    }

    @Test
    fun logsOfOtherMetricsAreIgnored() {
        assertEquals(0, score(counter(id = 10), listOf(log(metricId = 99, day = mon))).targetProgress)
    }

    // Floor mode

    @Test
    fun floorModeShowsTheFloorAsTheGoal() {
        val result = score(counter(target = 3, floor = 1), listOf(log(day = mon)), isOpen = true, mode = WeekModeType.FLOOR)
        assertEquals(1, result.goal)
        assertEquals(1, result.visibleProgress)
        assertEquals(ScoreStatus.FLOOR_MET, result.status)
    }

    @Test
    fun floorModeNeverDowngradesATargetWeek() {
        val categories = listOf(category())
        val metrics = listOf(counter(target = 2, floor = 1))
        val logs = listOf(log(day = mon), log(day = tue))

        val target = PeriodScorer.scoreWeek(categories, metrics, logs, week, false, WeekModeType.TARGET, Fixtures.PARIS)
        val floor = PeriodScorer.scoreWeek(categories, metrics, logs, week, false, WeekModeType.FLOOR, Fixtures.PARIS)

        assertEquals(WeekStatus.TARGET, target.status)
        assertEquals(WeekStatus.TARGET, floor.status)
    }

    // Category and week rules

    @Test
    fun categoryNeedsEveryMetricAtTargetForTarget() {
        val scores = listOf(score(counter(id = 10, target = 1), listOf(log(10, mon))), score(counter(id = 11, target = 2, floor = 1), listOf(log(11, mon))))
        assertEquals(ScoreStatus.FLOOR_MET, PeriodScorer.scoreCategory(1, scores, isOpen = false).status)
    }

    @Test
    fun categoryWithOneMissedMetricIsMissedOnceClosed() {
        val scores = listOf(score(counter(id = 10, target = 1), listOf(log(10, mon))), score(counter(id = 11, target = 2, floor = 1), emptyList()))
        assertEquals(ScoreStatus.MISSED, PeriodScorer.scoreCategory(1, scores, isOpen = false).status)
        assertEquals(ScoreStatus.IN_PROGRESS, PeriodScorer.scoreCategory(1, scores, isOpen = true).status)
    }

    @Test
    fun categoryWithOnlyUnscoredMetricsIsNotScored() {
        val scores = listOf(score(counter(role = MetricRole.LAGGING_TELEMETRY), emptyList()))
        assertEquals(ScoreStatus.NOT_SCORED, PeriodScorer.scoreCategory(1, scores, isOpen = false).status)
    }

    @Test
    fun weekWithNoCategoriesIsEmpty() {
        val result = PeriodScorer.scoreWeek(emptyList(), emptyList(), emptyList(), week, true, WeekModeType.TARGET, Fixtures.PARIS)
        assertEquals(WeekStatus.EMPTY, result.status)
    }

    @Test
    fun weekIgnoresUnscoredCategories() {
        val categories = listOf(category(id = 1), category(id = 2, name = "Health"))
        val metrics = listOf(counter(id = 10, categoryId = 1, target = 1), counter(id = 20, categoryId = 2, role = MetricRole.LAGGING_TELEMETRY))

        val result = PeriodScorer.scoreWeek(categories, metrics, listOf(log(10, mon)), week, false, WeekModeType.TARGET, Fixtures.PARIS)

        assertEquals(WeekStatus.TARGET, result.status)
    }

    @Test
    fun weekWithOneFloorCategoryIsAFloorShieldWeek() {
        val categories = listOf(category(id = 1), category(id = 2))
        val metrics = listOf(counter(id = 10, categoryId = 1, target = 1), counter(id = 20, categoryId = 2, target = 3, floor = 1))
        val logs = listOf(log(10, mon), log(20, tue))

        assertEquals(WeekStatus.FLOOR_SHIELD, PeriodScorer.scoreWeek(categories, metrics, logs, week, false, WeekModeType.TARGET, Fixtures.PARIS).status)
    }

    @Test
    fun twelveCategoriesAreAllScored() {
        val categories = (1L..12L).map { category(id = it, name = "C$it") }
        val metrics = categories.map { counter(id = it.id * 10, categoryId = it.id, target = 1) }
        val logs = metrics.map { log(it.id, mon) }

        val result = PeriodScorer.scoreWeek(categories, metrics, logs, week, false, WeekModeType.TARGET, Fixtures.PARIS)

        assertEquals(12, result.categories.size)
        assertEquals(WeekStatus.TARGET, result.status)
    }

    // Applicability

    @Test
    fun addingAMetricDoesNotAffectPastWeeks() {
        val newMetric = counter(id = 30, createdOn = Fixtures.TODAY)
        assertFalse(PeriodScorer.isApplicable(newMetric, category(), lastWeek, Fixtures.PARIS))
        assertTrue(PeriodScorer.isApplicable(newMetric, category(), week, Fixtures.PARIS))

        val result = PeriodScorer.scoreWeek(
            listOf(category()),
            listOf(counter(id = 10, target = 1), newMetric),
            listOf(log(10, lastWeek.start)),
            lastWeek,
            false,
            WeekModeType.TARGET,
            Fixtures.PARIS,
        )
        assertEquals(WeekStatus.TARGET, result.status)
    }

    @Test
    fun metricArchivedBeforeTheWeekIsNotApplicable() {
        val archived = counter(archivedOn = lastWeek.start.minusDays(1))
        assertFalse(PeriodScorer.isApplicable(archived, category(), lastWeek, Fixtures.PARIS))
    }

    @Test
    fun metricArchivedDuringTheWeekStillCountsForThatWeek() {
        val archived = counter(archivedOn = lastWeek.start.plusDays(3))
        assertTrue(PeriodScorer.isApplicable(archived, category(), lastWeek, Fixtures.PARIS))
    }

    @Test
    fun categoryArchivedBeforeTheWeekMakesItsMetricsNotApplicable() {
        assertFalse(PeriodScorer.isApplicable(counter(), category(archivedOn = lastWeek.start.minusDays(2)), lastWeek, Fixtures.PARIS))
    }

    // Time zones

    @Test
    fun logOnSundayNightStaysInItsWeekAfterZoneChange() {
        val sundayNight = ZonedDateTime.of(week.endInclusive, LocalTime.of(23, 30), Fixtures.PARIS).toInstant()
        val parisDay = calendar.localDayOf(sundayNight)
        val written = log(day = LocalDate.ofEpochDay(parisDay))

        // The user later travels to Los Angeles. The log keeps the Paris day it was written on,
        // so it still counts in the Monday-start week that ends on that Sunday.
        val la = ZoneId.of("America/Los_Angeles")
        val laCalendar = WeekCalendar(Fixtures.clockAt(week.endInclusive.plusDays(1), LocalTime.of(10, 0), la))
        val laWeek = laCalendar.weekOf(week.endInclusive, WeekStart.MONDAY)

        assertEquals(week.endInclusive, LocalDate.ofEpochDay(written.localDay))
        assertEquals(week.start, laWeek.start)
        assertEquals(1, PeriodScorer.scoreMetric(counter(), listOf(written), laWeek, false, WeekModeType.TARGET).targetProgress)
    }
}
