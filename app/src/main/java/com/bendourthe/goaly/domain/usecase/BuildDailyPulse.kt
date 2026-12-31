package com.bendourthe.goaly.domain.usecase

import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.RitualRepository
import com.bendourthe.goaly.domain.schedule.ScheduleResolver
import com.bendourthe.goaly.domain.time.WeekCalendar
import kotlinx.coroutines.flow.first

/** How a scheduled session went today. */
enum class SessionAnswer { DONE, MINIMUM, NOT_TODAY }

data class PulseSession(
    val metric: Metric,
    val slotId: Long?,
    val startMinute: Int,
    /** Already logged today outside the Daily Pulse (for example a quick log): shown, never rewritten. */
    val loggedElsewhere: Boolean,
    val answer: SessionAnswer?,
)

data class PulseHabit(val metric: Metric, val loggedElsewhere: Boolean, val won: Boolean)

/** Today's Daily Pulse, built from active goals. Empty sections are left out by the wizard. */
data class DailyPulsePlan(
    val day: Long,
    val sessions: List<PulseSession>,
    val habits: List<PulseHabit>,
    /** True when today's Daily Pulse was already completed; answers are preloaded for review. */
    val alreadyCompleted: Boolean,
)

class BuildDailyPulse(
    private val goals: GoalRepository,
    private val logs: LogRepository,
    private val rituals: RitualRepository,
    private val calendar: WeekCalendar,
) {
    suspend operator fun invoke(): DailyPulsePlan {
        val today = calendar.today()
        val day = today.toEpochDay()
        val activeCategoryIds = goals.observeActiveCategories().first().map { it.id }.toSet()
        val categoryOrder = goals.observeActiveCategories().first().mapIndexed { i, c -> c.id to i }.toMap()
        val metrics = goals.observeAllMetrics().first()
            .filter { it.isActive && it.categoryId in activeCategoryIds && it.isScorable && MetricRules.isValid(it) }
            .sortedWith(compareBy({ categoryOrder[it.categoryId] ?: Int.MAX_VALUE }, { it.sortOrder }, { it.id }))
        val slots = goals.observeAllSlots().first()
        val todayLogs = logs.getActivityBetween(day, day)
        val pulseLogs = todayLogs.filter { it.source == LogSource.DAILY_PULSE }
        val otherLogs = todayLogs.filter { it.source != LogSource.DAILY_PULSE }

        val sessions = metrics.filter { it.type == MetricType.SCHEDULED_ACTIVITY }.mapNotNull { metric ->
            val occurrence = ScheduleResolver.occurrencesOn(today, slots.filter { it.metricId == metric.id }).firstOrNull() ?: return@mapNotNull null
            val pulse = pulseLogs.firstOrNull { it.metricId == metric.id }
            PulseSession(
                metric = metric,
                slotId = occurrence.slotId,
                startMinute = occurrence.startMinute,
                loggedElsewhere = otherLogs.any { it.metricId == metric.id },
                answer = when (pulse?.kind) {
                    LogKind.COMPLETED -> SessionAnswer.DONE
                    LogKind.FLOOR_VERSION -> SessionAnswer.MINIMUM
                    null -> null
                },
            )
        }
        val habits = metrics
            .filter { it.type == MetricType.COUNTER_HABIT && (it.cadence == Cadence.WEEKLY || it.cadence == Cadence.DAILY) }
            .map { metric ->
                PulseHabit(
                    metric = metric,
                    loggedElsewhere = otherLogs.any { it.metricId == metric.id && it.kind == LogKind.COMPLETED },
                    won = pulseLogs.any { it.metricId == metric.id },
                )
            }
        val completed = rituals.getSession(RitualType.DAILY_PULSE, day)?.completedAt != null
        return DailyPulsePlan(day, sessions, habits, completed)
    }
}
