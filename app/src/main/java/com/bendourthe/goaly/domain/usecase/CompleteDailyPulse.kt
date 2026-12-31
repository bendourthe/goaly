package com.bendourthe.goaly.domain.usecase

import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.MicroLog
import com.bendourthe.goaly.domain.model.RitualSession
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.RitualRepository
import com.bendourthe.goaly.domain.repository.TransactionRunner
import com.bendourthe.goaly.domain.repository.WriteFailure
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.domain.xp.XpRules

data class PulseReflection(val context: String, val measure: String, val adjustment: String) {
    val isBlank: Boolean get() = context.isBlank() && measure.isBlank() && adjustment.isBlank()
}

data class DailyPulseAnswers(
    val sessions: Map<Long, SessionAnswer>,
    val habitWins: Set<Long>,
    val reflection: PulseReflection?,
)

data class PulseSummary(val xpEarned: Int, val pulseXpAwarded: Boolean)

/**
 * Saves today's Daily Pulse in one transaction: replaces only the Daily Pulse logs of the items it
 * asks about (quick logs and other Pulse logs are kept, never duplicated), adds the optional
 * reflection, and records the session. The
 * +15 XP is awarded once per day through the idempotent ritual completion.
 */
class CompleteDailyPulse(
    private val logs: LogRepository,
    private val rituals: RitualRepository,
    private val transactions: TransactionRunner,
    private val calendar: WeekCalendar,
) {
    suspend operator fun invoke(plan: DailyPulsePlan, answers: DailyPulseAnswers, startedAt: Long): Result<PulseSummary> = try {
        val now = calendar.now()
        val summary = transactions.inTransaction {
            // Replace only the Pulse logs this run rewrites: items it asks about again. Items logged
            // elsewhere, and metrics that left today's plan (archived, cadence or slot changed),
            // keep any earlier Pulse log, so a rerun never drops a rep the user already recorded.
            val rewritten = (plan.sessions.filter { !it.loggedElsewhere }.map { it.metric.id } +
                plan.habits.filter { !it.loggedElsewhere }.map { it.metric.id }).toSet()
            logs.getActivityForSourceOnDay(LogSource.DAILY_PULSE, plan.day)
                .filter { it.metricId in rewritten }
                .forEach { logs.deleteActivity(it.id).getOrThrow() }
            var xp = 0
            plan.sessions.filter { !it.loggedElsewhere }.forEach { session ->
                val kind = when (answers.sessions[session.metric.id]) {
                    SessionAnswer.DONE -> LogKind.COMPLETED
                    SessionAnswer.MINIMUM -> LogKind.FLOOR_VERSION
                    SessionAnswer.NOT_TODAY, null -> null
                } ?: return@forEach
                xp += write(session.metric, kind, session.slotId, plan.day, now)
            }
            plan.habits.filter { !it.loggedElsewhere && it.metric.id in answers.habitWins }.forEach { habit ->
                xp += write(habit.metric, LogKind.COMPLETED, null, plan.day, now)
            }
            answers.reflection?.takeIf { !it.isBlank }?.let { r ->
                logs.addMicroLog(MicroLog(context = r.context.trim(), measure = r.measure.trim(), adjustment = r.adjustment.trim(), createdAt = now, localDay = plan.day)).getOrThrow()
            }
            val awarded = rituals.completeRitual(
                RitualSession(type = RitualType.DAILY_PULSE, periodKey = plan.day, startedAt = startedAt, completedAt = now, xpAwarded = XpRules.DAILY_PULSE_XP),
            ).getOrThrow()
            PulseSummary(xp + if (awarded) XpRules.DAILY_PULSE_XP else 0, awarded)
        }
        Result.success(summary)
    } catch (e: WriteFailure) {
        Result.failure(e)
    }

    private suspend fun write(metric: com.bendourthe.goaly.domain.model.Metric, kind: LogKind, slotId: Long?, day: Long, now: Long): Int {
        val xp = XpRules.xpFor(metric, kind)
        logs.addActivity(ActivityLog(metricId = metric.id, slotId = slotId, occurredAt = now, localDay = day, kind = kind, source = LogSource.DAILY_PULSE, xpAwarded = xp)).getOrThrow()
        return xp
    }
}
