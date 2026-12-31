package com.bendourthe.goaly.domain.usecase

import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.schedule.ScheduleResolver
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.domain.xp.XpRules
import kotlinx.coroutines.flow.first

sealed interface QuickLogResult {
    /** The log was written; [logId] undoes it. */
    data class Logged(val logId: Long, val xp: Int) : QuickLogResult

    data class Rejected(val reason: Reason) : QuickLogResult

    data class Failed(val message: String) : QuickLogResult

    enum class Reason { NOT_FOUND, INACTIVE, NOT_LOGGABLE, NEEDS_ATTENTION }
}

/** One-tap log of a leading input. Writes one row; undo deletes that row and its XP. */
class QuickLog(
    private val goals: GoalRepository,
    private val logs: LogRepository,
    private val calendar: WeekCalendar,
) {
    suspend operator fun invoke(
        metricId: Long,
        kind: LogKind = LogKind.COMPLETED,
        source: LogSource = LogSource.QUICK_LOG,
    ): QuickLogResult {
        val metric = goals.getMetric(metricId) ?: return QuickLogResult.Rejected(QuickLogResult.Reason.NOT_FOUND)
        val category = goals.getCategory(metric.categoryId)
        if (!metric.isActive || category == null || category.isArchived) {
            return QuickLogResult.Rejected(QuickLogResult.Reason.INACTIVE)
        }
        if (!metric.isScorable) return QuickLogResult.Rejected(QuickLogResult.Reason.NOT_LOGGABLE)
        if (!MetricRules.isValid(metric)) return QuickLogResult.Rejected(QuickLogResult.Reason.NEEDS_ATTENTION)

        val today = calendar.today()
        val slotId = if (metric.type == MetricType.SCHEDULED_ACTIVITY) {
            ScheduleResolver.occurrencesOn(today, goals.observeSlots(metric.id).first()).firstOrNull()?.slotId
        } else {
            null
        }
        val xp = XpRules.xpFor(metric, kind)
        val log = ActivityLog(
            metricId = metric.id,
            slotId = slotId,
            occurredAt = calendar.now(),
            localDay = today.toEpochDay(),
            kind = kind,
            source = source,
            xpAwarded = xp,
        )
        return logs.addActivity(log).fold(
            onSuccess = { QuickLogResult.Logged(it, xp) },
            onFailure = { QuickLogResult.Failed(it.message ?: "Could not save the log") },
        )
    }

    suspend fun undo(logId: Long): Result<Unit> = logs.deleteActivity(logId)
}
