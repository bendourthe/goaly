package com.bendourthe.goaly.domain.usecase

import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.Week
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.SettingsRepository
import com.bendourthe.goaly.domain.repository.WeekRepository
import com.bendourthe.goaly.domain.repository.XpRepository
import com.bendourthe.goaly.domain.schedule.ScheduleResolver
import com.bendourthe.goaly.domain.scoring.DialModel
import com.bendourthe.goaly.domain.scoring.DialSegment
import com.bendourthe.goaly.domain.scoring.MetricScore
import com.bendourthe.goaly.domain.scoring.PeriodScorer
import com.bendourthe.goaly.domain.scoring.ScoreStatus
import com.bendourthe.goaly.domain.scoring.StreakCalculator
import com.bendourthe.goaly.domain.scoring.WeekScore
import com.bendourthe.goaly.domain.time.PeriodWindow
import com.bendourthe.goaly.domain.time.WeekCalendar
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** A leading input that can be logged today with one tap. */
data class DueItem(
    val metricId: Long,
    val categoryId: Long,
    val title: String,
    val accentKey: AccentKey,
    val type: MetricType,
    val slotId: Long?,
    val progress: Int,
    val goal: Int,
)

data class DialState(
    val window: PeriodWindow,
    val weekStart: WeekStart,
    val weekMode: WeekModeType,
    val score: WeekScore,
    val segments: List<DialSegment>,
    val overall: Float,
    val streak: Int,
    val lastClosedWasShield: Boolean,
    val totalXp: Int,
    val dueItems: List<DueItem>,
    val hasCategories: Boolean,
) {
    val weekStatus: WeekStatus get() = score.status
}

/**
 * Everything the Dial shows for the open week, as one flow. Closes any finished weeks first,
 * then combines categories, metrics, slots, this week's logs, the week mode, stored closed weeks,
 * and total XP. Scoring uses the applicability rule; the dial and due items show active items only.
 */
class ObserveDialState(
    private val goals: GoalRepository,
    private val logs: LogRepository,
    private val weeks: WeekRepository,
    private val xp: XpRepository,
    private val settings: SettingsRepository,
    private val closeWeeks: CloseWeeks,
    private val calendar: WeekCalendar,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<DialState> = settings.settings
        .map { it.weekStart }
        .distinctUntilChanged()
        .flatMapLatest { weekStart ->
            flow {
                closeWeeks(weekStart)
                emitAll(stateFor(weekStart))
            }
        }

    private data class Structure(
        val categories: List<Category>,
        val metrics: List<Metric>,
        val slots: List<ScheduleSlot>,
        val logs: List<ActivityLog>,
        val week: Week?,
    )

    private fun stateFor(weekStart: WeekStart): Flow<DialState> {
        val window = calendar.currentWeek(weekStart)
        val structure = combine(
            goals.observeAllCategories(),
            goals.observeAllMetrics(),
            goals.observeAllSlots(),
            logs.observeActivityBetween(window.startDay, window.endDay),
            weeks.observeWeek(window.startDay),
        ) { categories, metrics, slots, weekLogs, week -> Structure(categories, metrics, slots, weekLogs, week) }

        return combine(structure, weeks.observeClosedWeeks(), xp.observeTotal()) { s, closed, totalXp ->
            build(weekStart, window, s, closed, totalXp)
        }
    }

    private fun build(weekStart: WeekStart, window: PeriodWindow, s: Structure, closed: List<Week>, totalXp: Int): DialState {
        val activeCategories = s.categories.filter { !it.isArchived }
        val activeIds = activeCategories.map { it.id }.toSet()
        val activeMetrics = s.metrics.filter { it.isActive && it.categoryId in activeIds }
        val mode = s.week?.mode ?: WeekModeType.TARGET

        // Same applicability rule as CloseWeeks, so an item archived mid-week counts the same way
        // now as when the week closes; segments still show active categories only.
        val score = PeriodScorer.scoreWeek(s.categories, s.metrics, s.logs, window, isOpen = true, mode, calendar.zone)
        val segments = DialModel.segments(activeCategories, score, mode)
        val graceWeekStart = s.categories.minOfOrNull { it.createdAt }?.let { weekStartOf(it, weekStart) }
        val streak = StreakCalculator.currentStreak(closed, window.start, score.status, graceWeekStart)

        return DialState(
            window = window,
            weekStart = weekStart,
            weekMode = mode,
            score = score,
            segments = segments,
            overall = DialModel.overall(segments),
            streak = streak,
            lastClosedWasShield = closed.firstOrNull()?.closedStatus == WeekStatus.FLOOR_SHIELD,
            totalXp = totalXp,
            dueItems = dueItems(activeCategories, activeMetrics, s.slots, s.logs, score),
            hasCategories = activeCategories.isNotEmpty(),
        )
    }

    /**
     * Due today: a scheduled activity with an occurrence today and no completed log today (one
     * without slots behaves like a weekly counter); a weekly counter below its target this week;
     * a daily counter below its daily target today. Ordered by category order, then metric order.
     */
    private fun dueItems(
        categories: List<Category>,
        metrics: List<Metric>,
        slots: List<ScheduleSlot>,
        weekLogs: List<ActivityLog>,
        score: WeekScore,
    ): List<DueItem> {
        val today = calendar.today()
        val todayDay = today.toEpochDay()
        val categoryOrder = categories.mapIndexed { index, category -> category.id to index }.toMap()
        val scores: Map<Long, MetricScore> = score.categories.flatMap { it.metrics }.associateBy { it.metricId }
        val categoryById = categories.associateBy { it.id }

        return metrics
            .filter { it.isScorable && MetricRules.isValid(it) }
            .sortedWith(compareBy({ categoryOrder[it.categoryId] ?: Int.MAX_VALUE }, { it.sortOrder }, { it.id }))
            .mapNotNull { metric ->
                val metricScore = scores[metric.id]?.takeIf { it.isScored } ?: return@mapNotNull null
                val completedToday = weekLogs
                    .filter { it.metricId == metric.id && it.localDay == todayDay && it.kind == LogKind.COMPLETED }
                    .sumOf { it.count }
                val metricSlots = slots.filter { it.metricId == metric.id }
                val occurrence = ScheduleResolver.occurrencesOn(today, metricSlots).firstOrNull()
                val due = when {
                    metric.type == MetricType.SCHEDULED_ACTIVITY && metricSlots.isNotEmpty() ->
                        occurrence != null && completedToday == 0
                    metric.cadence == Cadence.DAILY -> completedToday < (metric.targetCount ?: 0)
                    else -> metricScore.status != ScoreStatus.TARGET_MET
                }
                if (!due) return@mapNotNull null
                DueItem(
                    metricId = metric.id,
                    categoryId = metric.categoryId,
                    title = metric.title,
                    accentKey = categoryById[metric.categoryId]?.accentKey ?: AccentKey.SLATE_BLUE,
                    type = metric.type,
                    slotId = occurrence?.slotId,
                    progress = metricScore.visibleProgress,
                    goal = metricScore.goal,
                )
            }
    }

    private fun weekStartOf(epochMillis: Long, weekStart: WeekStart): LocalDate =
        calendar.weekOf(Instant.ofEpochMilli(epochMillis).atZone(calendar.zone).toLocalDate(), weekStart).start
}
