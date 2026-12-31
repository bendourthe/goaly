package com.bendourthe.goaly.domain.model

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricRulesTest {

    private fun counter(target: Int? = 3, floor: Int? = 1, title: String = "Strength") = Metric(
        categoryId = 1,
        title = title,
        type = MetricType.COUNTER_HABIT,
        cadenceAnchorDay = 0,
        targetCount = target,
        floorCount = floor,
        createdAt = 0,
    )

    private fun numeric(direction: TargetDirection?, low: Double? = null, high: Double? = null) = Metric(
        categoryId = 1,
        title = "Resting heart rate",
        role = MetricRole.LAGGING_TELEMETRY,
        type = MetricType.NUMERIC_TRACKER,
        cadenceAnchorDay = 0,
        direction = direction,
        targetValue = low,
        targetUpperValue = high,
        createdAt = 0,
    )

    @Test
    fun validCounterHasNoIssues() {
        assertTrue(MetricRules.validate(counter()).isEmpty())
    }

    @Test
    fun blankTitleIsReported() {
        assertEquals(listOf(MetricIssue.BLANK_TITLE), MetricRules.validate(counter(title = "   ")))
    }

    @Test
    fun titleLongerThanEightyCharactersIsReported() {
        assertEquals(listOf(MetricIssue.TITLE_TOO_LONG), MetricRules.validate(counter(title = "x".repeat(81))))
    }

    @Test
    fun counterWithoutTargetIsReported() {
        assertEquals(listOf(MetricIssue.MISSING_TARGET), MetricRules.validate(counter(target = null, floor = null)))
    }

    @Test
    fun targetAboveTheCountLimitIsReported() {
        assertEquals(listOf(MetricIssue.MISSING_TARGET), MetricRules.validate(counter(target = MetricRules.MAX_COUNT + 1, floor = null)))
        assertTrue(MetricRules.validate(counter(target = MetricRules.MAX_COUNT, floor = null)).isEmpty())
    }

    @Test
    fun counterWithZeroTargetIsReported() {
        assertEquals(listOf(MetricIssue.MISSING_TARGET), MetricRules.validate(counter(target = 0, floor = null)))
    }

    @Test
    fun floorAboveTargetIsReported() {
        assertEquals(listOf(MetricIssue.FLOOR_OUT_OF_RANGE), MetricRules.validate(counter(target = 2, floor = 3)))
    }

    @Test
    fun floorEqualToTargetIsAllowed() {
        assertTrue(MetricRules.validate(counter(target = 2, floor = 2)).isEmpty())
    }

    @Test
    fun absentFloorIsAllowed() {
        assertTrue(MetricRules.validate(counter(target = 2, floor = null)).isEmpty())
    }

    @Test
    fun scheduledActivityNeedsTargetToo() {
        val metric = counter(target = null, floor = null).copy(type = MetricType.SCHEDULED_ACTIVITY)
        assertEquals(listOf(MetricIssue.MISSING_TARGET), MetricRules.validate(metric))
    }

    @Test
    fun numericTrackerWithoutDirectionIsReported() {
        assertEquals(listOf(MetricIssue.MISSING_DIRECTION), MetricRules.validate(numeric(direction = null)))
    }

    @Test
    fun rangeNeedsBothBoundsInOrder() {
        assertEquals(
            listOf(MetricIssue.RANGE_BOUNDS_INVALID),
            MetricRules.validate(numeric(TargetDirection.RANGE, low = 60.0, high = 50.0)),
        )
        assertEquals(
            listOf(MetricIssue.RANGE_BOUNDS_INVALID),
            MetricRules.validate(numeric(TargetDirection.RANGE, low = 60.0, high = null)),
        )
        assertTrue(MetricRules.validate(numeric(TargetDirection.RANGE, low = 50.0, high = 60.0)).isEmpty())
    }

    @Test
    fun scaleNeedsMinBelowMax() {
        val metric = numeric(TargetDirection.HIGHER_IS_BETTER).copy(scaleMin = 5, scaleMax = 1)
        assertEquals(listOf(MetricIssue.SCALE_INVALID), MetricRules.validate(metric))
        assertTrue(MetricRules.validate(metric.copy(scaleMin = 1, scaleMax = 5)).isEmpty())
    }

    @Test
    fun milestoneAndMicroLogNeedOnlyATitle() {
        val milestone = counter(target = null, floor = null).copy(type = MetricType.MILESTONE_PROJECT)
        val micro = counter(target = null, floor = null).copy(type = MetricType.EVENT_MICRO_LOG)
        assertTrue(MetricRules.validate(milestone).isEmpty())
        assertTrue(MetricRules.validate(micro).isEmpty())
    }

    @Test
    fun slotStartAndDurationAreBounded() {
        val slot = ScheduleSlot(metricId = 1, dayOfWeek = DayOfWeek.MONDAY, startMinute = 420, durationMinutes = 60)
        assertTrue(MetricRules.validateSlot(slot).isEmpty())
        assertEquals(listOf(SlotIssue.START_OUT_OF_RANGE), MetricRules.validateSlot(slot.copy(startMinute = 1440)))
        assertEquals(listOf(SlotIssue.DURATION_OUT_OF_RANGE), MetricRules.validateSlot(slot.copy(durationMinutes = 4)))
        assertEquals(listOf(SlotIssue.DURATION_OUT_OF_RANGE), MetricRules.validateSlot(slot.copy(durationMinutes = 721)))
    }

    @Test
    fun unknownStoredIdsFallBackToSafeDefaults() {
        assertEquals(MetricType.EVENT_MICRO_LOG, MetricType.fromId("TELEPORT"))
        assertEquals(WeekStatus.EMPTY, WeekStatus.fromId(null))
        assertEquals(AccentKey.SLATE_BLUE, AccentKey.fromId("NEON_PINK"))
        assertEquals(Cadence.MONTHLY, Cadence.fromId("MONTHLY"))
    }

    @Test
    fun onlyLeadingCounterAndScheduledMetricsAreScorable() {
        assertTrue(counter().isScorable)
        assertTrue(!counter().copy(role = MetricRole.LAGGING_TELEMETRY).isScorable)
        assertTrue(!numeric(TargetDirection.HIGHER_IS_BETTER).copy(role = MetricRole.LEADING_INPUT).isScorable)
    }
}
