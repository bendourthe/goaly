package com.bendourthe.goaly.domain.scoring

import com.bendourthe.goaly.domain.model.Week
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.Fixtures.log
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreakAndDialTest {

    private val current: LocalDate = Fixtures.WEEK_START

    private fun weeksAgo(n: Long): LocalDate = current.minusWeeks(n)

    private fun closed(vararg statuses: Pair<Long, WeekStatus>) =
        statuses.map { (ago, status) -> Week(weeksAgo(ago).toEpochDay(), closedStatus = status) }

    // Streak

    @Test
    fun noCategoriesMeansNoStreak() {
        assertEquals(0, StreakCalculator.currentStreak(emptyList(), current, WeekStatus.TARGET, graceWeekStart = null))
    }

    @Test
    fun countsConsecutiveKeptWeeks() {
        val weeks = closed(1L to WeekStatus.TARGET, 2L to WeekStatus.TARGET, 3L to WeekStatus.TARGET)
        assertEquals(3, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, weeksAgo(3)))
    }

    @Test
    fun streakSurvivesAFloorShieldWeek() {
        val weeks = closed(1L to WeekStatus.TARGET, 2L to WeekStatus.FLOOR_SHIELD, 3L to WeekStatus.TARGET)
        assertEquals(3, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, weeksAgo(3)))
    }

    @Test
    fun missedWeekEndsTheStreak() {
        val weeks = closed(1L to WeekStatus.TARGET, 2L to WeekStatus.MISSED, 3L to WeekStatus.TARGET)
        assertEquals(1, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, weeksAgo(3)))
    }

    @Test
    fun emptyWeekEndsTheStreakWithoutCounting() {
        val weeks = closed(1L to WeekStatus.EMPTY, 2L to WeekStatus.TARGET)
        assertEquals(0, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, weeksAgo(2)))
    }

    @Test
    fun graceWeekIsSkippedWhenMissed() {
        val weeks = closed(1L to WeekStatus.TARGET, 2L to WeekStatus.MISSED)
        assertEquals(1, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, graceWeekStart = weeksAgo(2)))
    }

    @Test
    fun graceWeekCountsWhenKept() {
        val weeks = closed(1L to WeekStatus.TARGET, 2L to WeekStatus.FLOOR_SHIELD)
        assertEquals(2, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, graceWeekStart = weeksAgo(2)))
    }

    @Test
    fun weeksBeforeTheGraceWeekAreNeverCounted() {
        val weeks = closed(1L to WeekStatus.TARGET, 2L to WeekStatus.TARGET, 3L to WeekStatus.TARGET)
        assertEquals(2, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, graceWeekStart = weeksAgo(2)))
    }

    @Test
    fun currentWeekAddsOneOnceItQualifies() {
        val weeks = closed(1L to WeekStatus.TARGET)
        assertEquals(2, StreakCalculator.currentStreak(weeks, current, WeekStatus.FLOOR_SHIELD, weeksAgo(1)))
        assertEquals(1, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, weeksAgo(1)))
    }

    @Test
    fun currentGraceWeekCountsOnceKept() {
        assertEquals(1, StreakCalculator.currentStreak(emptyList(), current, WeekStatus.TARGET, graceWeekStart = current))
    }

    @Test
    fun closedWeekWithoutAStoredStatusEndsTheStreak() {
        val weeks = closed(2L to WeekStatus.TARGET)
        assertEquals(0, StreakCalculator.currentStreak(weeks, current, WeekStatus.IN_PROGRESS, weeksAgo(2).minusWeeks(1)))
    }

    // Dial model

    private val week = WeekCalendar(Fixtures.clockAt()).currentWeek(WeekStart.MONDAY)
    private val mon = week.start

    private fun dial(
        categories: List<com.bendourthe.goaly.domain.model.Category>,
        metrics: List<com.bendourthe.goaly.domain.model.Metric>,
        logs: List<com.bendourthe.goaly.domain.model.ActivityLog>,
        mode: WeekModeType = WeekModeType.TARGET,
    ): List<DialSegment> {
        val score = PeriodScorer.scoreWeek(categories, metrics, logs, week, true, mode, Fixtures.PARIS)
        return DialModel.segments(categories, score, mode)
    }

    @Test
    fun fillIsTheMeanOfCappedRatios() {
        val metrics = listOf(counter(id = 10, target = 2, floor = 1), counter(id = 11, target = 4, floor = 4))
        val segment = dial(listOf(category()), metrics, listOf(log(10, mon), log(11, mon))).single()

        assertEquals((0.5f + 0.25f) / 2, segment.fill, 0.0001f)
        assertEquals(2, segment.progress)
        assertEquals(6, segment.goal)
    }

    @Test
    fun overProgressIsCappedAtOne() {
        val segment = dial(listOf(category()), listOf(counter(target = 1, floor = null)), List(5) { log(day = mon) }).single()
        assertEquals(1f, segment.fill, 0f)
    }

    @Test
    fun categoryWithoutScoredMetricsHasAnOutlineSegment() {
        val segment = dial(listOf(category()), emptyList(), emptyList()).single()
        assertEquals(ScoreStatus.NOT_SCORED, segment.status)
        assertEquals(0f, segment.fill, 0f)
        assertNull(segment.floorMark)
    }

    @Test
    fun floorMarkAppearsInTargetModeOnlyWhenTheFloorIsBelowTarget() {
        assertEquals(1f / 3, dial(listOf(category()), listOf(counter(target = 3, floor = 1)), emptyList()).single().floorMark!!, 0.0001f)
        assertNull(dial(listOf(category()), listOf(counter(target = 3, floor = 3)), emptyList()).single().floorMark)
        assertNull(dial(listOf(category()), listOf(counter(target = 3, floor = 1)), emptyList(), WeekModeType.FLOOR).single().floorMark)
    }

    @Test
    fun floorModeUsesTheFloorAsTheGoal() {
        val segment = dial(listOf(category()), listOf(counter(target = 4, floor = 2)), listOf(log(day = mon)), WeekModeType.FLOOR).single()
        assertEquals(0.5f, segment.fill, 0.0001f)
        assertEquals(2, segment.goal)
    }

    @Test
    fun overallIgnoresUnscoredSegments() {
        val categories = listOf(category(id = 1), category(id = 2, name = "Empty"))
        val segments = dial(categories, listOf(counter(categoryId = 1, target = 2, floor = null)), listOf(log(day = mon)))
        assertEquals(0.5f, DialModel.overall(segments), 0.0001f)
        assertEquals(0f, DialModel.overall(emptyList()), 0f)
    }

    @Test
    fun segmentsKeepCategoryOrderForTwelveCategories() {
        val categories = (1L..12L).map { category(id = it, name = "C$it") }
        assertEquals(categories.map { it.id }, dial(categories, emptyList(), emptyList()).map { it.categoryId })
    }
}
