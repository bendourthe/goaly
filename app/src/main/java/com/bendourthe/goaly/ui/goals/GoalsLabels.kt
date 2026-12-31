package com.bendourthe.goaly.ui.goals

import androidx.annotation.StringRes
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.MetricIssue
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.MilestoneStatus
import com.bendourthe.goaly.domain.model.TargetDirection
import java.time.DayOfWeek

// Maps domain enums to their user-facing strings.

@StringRes
fun roleLabel(role: MetricRole): Int = when (role) {
    MetricRole.LEADING_INPUT -> R.string.role_leading
    MetricRole.LAGGING_TELEMETRY -> R.string.role_lagging
}

@StringRes
fun typeLabel(type: MetricType): Int = when (type) {
    MetricType.COUNTER_HABIT -> R.string.type_counter
    MetricType.SCHEDULED_ACTIVITY -> R.string.type_scheduled
    MetricType.NUMERIC_TRACKER -> R.string.type_numeric
    MetricType.MILESTONE_PROJECT -> R.string.type_milestone
    MetricType.EVENT_MICRO_LOG -> R.string.type_micro_log
}

@StringRes
fun typeHelp(type: MetricType): Int = when (type) {
    MetricType.COUNTER_HABIT -> R.string.type_counter_help
    MetricType.SCHEDULED_ACTIVITY -> R.string.type_scheduled_help
    MetricType.NUMERIC_TRACKER -> R.string.type_numeric_help
    MetricType.MILESTONE_PROJECT -> R.string.type_milestone_help
    MetricType.EVENT_MICRO_LOG -> R.string.type_micro_log_help
}

@StringRes
fun cadenceLabel(cadence: Cadence): Int = when (cadence) {
    Cadence.DAILY -> R.string.cadence_daily
    Cadence.WEEKLY -> R.string.cadence_weekly
    Cadence.BIWEEKLY -> R.string.cadence_biweekly
    Cadence.MONTHLY -> R.string.cadence_monthly
    Cadence.QUARTERLY -> R.string.cadence_quarterly
}

@StringRes
fun directionLabel(direction: TargetDirection): Int = when (direction) {
    TargetDirection.LOWER_IS_BETTER -> R.string.direction_lower
    TargetDirection.HIGHER_IS_BETTER -> R.string.direction_higher
    TargetDirection.RANGE -> R.string.direction_range
}

@StringRes
fun milestoneLabel(status: MilestoneStatus): Int = when (status) {
    MilestoneStatus.ON_TRACK -> R.string.milestone_on_track
    MilestoneStatus.BLOCKED -> R.string.milestone_blocked
    MilestoneStatus.DONE -> R.string.milestone_done
}

@StringRes
fun dayLabel(day: DayOfWeek): Int = when (day) {
    DayOfWeek.MONDAY -> R.string.day_mon
    DayOfWeek.TUESDAY -> R.string.day_tue
    DayOfWeek.WEDNESDAY -> R.string.day_wed
    DayOfWeek.THURSDAY -> R.string.day_thu
    DayOfWeek.FRIDAY -> R.string.day_fri
    DayOfWeek.SATURDAY -> R.string.day_sat
    DayOfWeek.SUNDAY -> R.string.day_sun
}

@StringRes
fun issueLabel(issue: MetricIssue): Int = when (issue) {
    MetricIssue.BLANK_TITLE -> R.string.error_title_required
    MetricIssue.TITLE_TOO_LONG -> R.string.error_title_too_long
    MetricIssue.MISSING_TARGET -> R.string.error_target_required
    MetricIssue.FLOOR_OUT_OF_RANGE -> R.string.error_floor_range
    MetricIssue.MISSING_DIRECTION -> R.string.error_direction_required
    MetricIssue.RANGE_BOUNDS_INVALID -> R.string.error_range_bounds
    MetricIssue.SCALE_INVALID -> R.string.error_scale
}
