package com.bendourthe.goaly.domain.model

enum class MetricIssue {
    BLANK_TITLE,
    TITLE_TOO_LONG,
    MISSING_TARGET,
    FLOOR_OUT_OF_RANGE,
    MISSING_DIRECTION,
    RANGE_BOUNDS_INVALID,
    SCALE_INVALID,
}

enum class SlotIssue {
    START_OUT_OF_RANGE,
    DURATION_OUT_OF_RANGE,
}

/**
 * Per-type validation for metrics and slots. Never throws: editors and importers refuse to save
 * a metric with issues, the scorer treats such a metric as not scored, and stored rows still load.
 */
object MetricRules {

    const val MAX_TITLE_LENGTH = 80

    /** Upper bound for target and floor counts (and one log's count); keeps target x 7 far from overflow. */
    const val MAX_COUNT = 99
    const val MIN_SLOT_MINUTES = 5
    const val MAX_SLOT_MINUTES = 720
    private const val LAST_MINUTE_OF_DAY = 1439

    fun validate(metric: Metric): List<MetricIssue> = buildList {
        val title = metric.title.trim()
        if (title.isEmpty()) add(MetricIssue.BLANK_TITLE)
        if (title.length > MAX_TITLE_LENGTH) add(MetricIssue.TITLE_TOO_LONG)

        if (metric.type == MetricType.COUNTER_HABIT || metric.type == MetricType.SCHEDULED_ACTIVITY) {
            val target = metric.targetCount
            if (target == null || target !in 1..MAX_COUNT) {
                add(MetricIssue.MISSING_TARGET)
            } else {
                val floor = metric.floorCount
                if (floor != null && floor !in 1..target) add(MetricIssue.FLOOR_OUT_OF_RANGE)
            }
        }

        if (metric.type == MetricType.NUMERIC_TRACKER) {
            when (metric.direction) {
                null -> add(MetricIssue.MISSING_DIRECTION)
                TargetDirection.RANGE -> {
                    val low = metric.targetValue
                    val high = metric.targetUpperValue
                    if (low == null || high == null || low > high) add(MetricIssue.RANGE_BOUNDS_INVALID)
                }
                else -> Unit
            }
        }

        if (metric.scaleMin != null || metric.scaleMax != null) {
            val min = metric.scaleMin
            val max = metric.scaleMax
            if (min == null || max == null || min >= max) add(MetricIssue.SCALE_INVALID)
        }
    }

    fun validateSlot(slot: ScheduleSlot): List<SlotIssue> = buildList {
        if (slot.startMinute !in 0..LAST_MINUTE_OF_DAY) add(SlotIssue.START_OUT_OF_RANGE)
        if (slot.durationMinutes !in MIN_SLOT_MINUTES..MAX_SLOT_MINUTES) add(SlotIssue.DURATION_OUT_OF_RANGE)
    }

    fun isValid(metric: Metric): Boolean = validate(metric).isEmpty()
}
