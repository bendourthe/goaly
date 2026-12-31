package com.bendourthe.goaly.domain.scoring

import com.bendourthe.goaly.domain.model.Week
import com.bendourthe.goaly.domain.model.WeekStatus
import java.time.LocalDate

/** Counts consecutive kept weeks from stored closed-week statuses. */
object StreakCalculator {

    private fun WeekStatus?.keepsStreak() = this == WeekStatus.TARGET || this == WeekStatus.FLOOR_SHIELD

    /**
     * @param closedWeeks stored weeks (only their `closedStatus` is read).
     * @param currentWeekStart first day of the open week.
     * @param currentWeekStatus live status of the open week; adds 1 once it qualifies.
     * @param graceWeekStart first day of the week the first category was created; null when the
     *   user has no categories. The grace week counts if it qualifies and is skipped if not;
     *   earlier weeks end the walk.
     */
    fun currentStreak(
        closedWeeks: List<Week>,
        currentWeekStart: LocalDate,
        currentWeekStatus: WeekStatus,
        graceWeekStart: LocalDate?,
    ): Int {
        if (graceWeekStart == null) return 0
        val statusByStart = closedWeeks.associate { it.weekStartDay to it.closedStatus }
        var streak = 0
        var week = currentWeekStart.minusWeeks(1)
        while (!week.isBefore(graceWeekStart)) {
            val status = statusByStart[week.toEpochDay()]
            when {
                status.keepsStreak() -> streak++
                week == graceWeekStart -> Unit // a missed grace week is skipped
                else -> break // MISSED, EMPTY, or a week not yet stored ends the streak
            }
            week = week.minusWeeks(1)
        }
        if (currentWeekStatus.keepsStreak()) streak++
        return streak
    }
}
