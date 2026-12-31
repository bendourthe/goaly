package com.bendourthe.goaly.domain.usecase

import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.WeekRepository
import com.bendourthe.goaly.domain.scoring.PeriodScorer
import com.bendourthe.goaly.domain.time.WeekCalendar
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Freezes every closed week that has no stored status yet. Walks forward from the week after the
 * last stored one (or from the first category's week), scores each week with the applicability
 * rule, and stores the result once. Stored statuses are never recomputed, so later edits change
 * only the open week. Idempotent; a crash mid-walk resumes from the last stored week.
 */
class CloseWeeks(
    private val goals: GoalRepository,
    private val logs: LogRepository,
    private val weeks: WeekRepository,
    private val calendar: WeekCalendar,
) {
    private val mutex = Mutex()

    /** @return the number of weeks newly stored. */
    suspend operator fun invoke(weekStart: WeekStart): Int = mutex.withLock {
        val categories = goals.observeAllCategories().first()
        if (categories.isEmpty()) return@withLock 0

        val firstCreated = categories.minOf { it.createdAt }
        val firstWeek = calendar.weekOf(Instant.ofEpochMilli(firstCreated).atZone(calendar.zone).toLocalDate(), weekStart)
        val lastStored = weeks.latestClosedWeek()?.weekStartDay
        var weekStartDay = lastStored?.plus(DAYS_PER_WEEK) ?: firstWeek.startDay
        val lastClosedStart = calendar.currentWeek(weekStart).startDay - DAYS_PER_WEEK
        if (weekStartDay > lastClosedStart) return@withLock 0

        val metrics = goals.observeAllMetrics().first()
        val weekLogs = logs.getActivityBetween(weekStartDay, lastClosedStart + DAYS_PER_WEEK - 1)
        var stored = 0
        var walked = 0
        while (weekStartDay <= lastClosedStart && walked < MAX_WEEKS_PER_RUN) {
            val window = calendar.weekOfDay(weekStartDay, weekStart)
            val mode = weeks.getWeek(weekStartDay)?.mode ?: WeekModeType.TARGET
            val score = PeriodScorer.scoreWeek(categories, metrics, weekLogs, window, isOpen = false, mode, calendar.zone)
            if (weeks.storeClosedStatus(weekStartDay, score.status, calendar.now()).getOrDefault(false)) stored++
            weekStartDay += DAYS_PER_WEEK
            walked++
        }
        stored
    }

    private companion object {
        const val DAYS_PER_WEEK = 7L

        /** Ten years of weeks; a longer gap is finished on the next run. */
        const val MAX_WEEKS_PER_RUN = 520
    }
}
