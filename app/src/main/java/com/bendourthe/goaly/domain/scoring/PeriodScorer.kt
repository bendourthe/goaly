package com.bendourthe.goaly.domain.scoring

import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.time.PeriodWindow
import java.time.Instant
import java.time.ZoneId

/** Status of one metric or one category for one period. */
enum class ScoreStatus { TARGET_MET, FLOOR_MET, IN_PROGRESS, MISSED, NOT_SCORED }

data class MetricScore(
    val metricId: Long,
    val status: ScoreStatus,
    /** Sum of COMPLETED counts (per-day capped for DAILY). */
    val targetProgress: Int,
    /** Sum of all counts, COMPLETED and FLOOR_VERSION (per-day capped for DAILY). */
    val floorProgress: Int,
    val target: Int,
    val floor: Int,
    /** What the dial shows: target progress and target in TARGET mode, floor progress and floor in FLOOR mode. */
    val visibleProgress: Int,
    val goal: Int,
) {
    val isScored: Boolean get() = status != ScoreStatus.NOT_SCORED

    companion object {
        fun notScored(metricId: Long) = MetricScore(metricId, ScoreStatus.NOT_SCORED, 0, 0, 0, 0, 0, 0)
    }
}

data class CategoryScore(
    val categoryId: Long,
    val status: ScoreStatus,
    val metrics: List<MetricScore>,
)

data class WeekScore(
    val status: WeekStatus,
    val categories: List<CategoryScore>,
)

/**
 * Pure Target/Floor scoring for one week. Only leading-input counter and scheduled metrics are
 * scored. Floor Mode changes only the visible goal; statuses are computed identically in both
 * modes, so Floor Mode can never downgrade a week that met its targets.
 */
object PeriodScorer {

    private const val DAYS_PER_WEEK = 7

    /**
     * A metric counts toward [window] only when it was created on or before the window's last day,
     * and neither it nor its category was archived before the window's first day.
     */
    fun isApplicable(metric: Metric, category: Category?, window: PeriodWindow, zone: ZoneId): Boolean {
        val createdDay = dayOf(metric.createdAt, zone)
        if (createdDay > window.endDay) return false
        val metricArchived = metric.archivedAt?.let { dayOf(it, zone) }
        if (metricArchived != null && metricArchived < window.startDay) return false
        val categoryArchived = category?.archivedAt?.let { dayOf(it, zone) }
        if (categoryArchived != null && categoryArchived < window.startDay) return false
        return true
    }

    fun scoreMetric(
        metric: Metric,
        logs: List<ActivityLog>,
        window: PeriodWindow,
        isOpen: Boolean,
        weekMode: WeekModeType,
        applicable: Boolean = true,
    ): MetricScore {
        val baseTarget = metric.targetCount
        val scorable = applicable &&
            metric.isScorable &&
            MetricRules.isValid(metric) &&
            baseTarget != null &&
            (metric.cadence == Cadence.WEEKLY || metric.cadence == Cadence.DAILY)
        if (!scorable || baseTarget == null) return MetricScore.notScored(metric.id)

        val baseFloor = metric.floorCount ?: baseTarget
        val ownLogs = logs.filter { it.metricId == metric.id && it.localDay in window }

        val (target, floor, targetProgress, floorProgress) = if (metric.cadence == Cadence.DAILY) {
            val perDay = ownLogs.groupBy { it.localDay }.values
            Quad(
                baseTarget * DAYS_PER_WEEK,
                baseFloor * DAYS_PER_WEEK,
                perDay.sumOf { day -> minOf(day.completedCount(), baseTarget) },
                perDay.sumOf { day -> minOf(day.totalCount(), baseTarget) },
            )
        } else {
            Quad(baseTarget, baseFloor, ownLogs.completedCount(), ownLogs.totalCount())
        }

        val status = when {
            targetProgress >= target -> ScoreStatus.TARGET_MET
            floorProgress >= floor -> ScoreStatus.FLOOR_MET
            isOpen -> ScoreStatus.IN_PROGRESS
            else -> ScoreStatus.MISSED
        }
        val floorMode = weekMode == WeekModeType.FLOOR
        return MetricScore(
            metricId = metric.id,
            status = status,
            targetProgress = targetProgress,
            floorProgress = floorProgress,
            target = target,
            floor = floor,
            visibleProgress = if (floorMode) floorProgress else targetProgress,
            goal = if (floorMode) floor else target,
        )
    }

    fun scoreCategory(categoryId: Long, metricScores: List<MetricScore>, isOpen: Boolean): CategoryScore =
        CategoryScore(categoryId, combine(metricScores.map { it.status }, isOpen), metricScores)

    /**
     * Scores one week across [categories] and their [metrics]. Metrics whose category is not in
     * [categories] are ignored.
     */
    fun scoreWeek(
        categories: List<Category>,
        metrics: List<Metric>,
        logs: List<ActivityLog>,
        window: PeriodWindow,
        isOpen: Boolean,
        weekMode: WeekModeType,
        zone: ZoneId,
    ): WeekScore {
        val categoryScores = categories.map { category ->
            val scores = metrics
                .filter { it.categoryId == category.id }
                .map { metric ->
                    scoreMetric(metric, logs, window, isOpen, weekMode, isApplicable(metric, category, window, zone))
                }
            scoreCategory(category.id, scores, isOpen)
        }
        val status = when (combine(categoryScores.map { it.status }, isOpen)) {
            ScoreStatus.NOT_SCORED -> WeekStatus.EMPTY
            ScoreStatus.TARGET_MET -> WeekStatus.TARGET
            ScoreStatus.FLOOR_MET -> WeekStatus.FLOOR_SHIELD
            ScoreStatus.IN_PROGRESS -> WeekStatus.IN_PROGRESS
            ScoreStatus.MISSED -> WeekStatus.MISSED
        }
        return WeekScore(status, categoryScores)
    }

    /** Shared rule for categories (over metrics) and weeks (over categories). */
    private fun combine(statuses: List<ScoreStatus>, isOpen: Boolean): ScoreStatus {
        val scored = statuses.filter { it != ScoreStatus.NOT_SCORED }
        return when {
            scored.isEmpty() -> ScoreStatus.NOT_SCORED
            scored.all { it == ScoreStatus.TARGET_MET } -> ScoreStatus.TARGET_MET
            scored.all { it == ScoreStatus.TARGET_MET || it == ScoreStatus.FLOOR_MET } -> ScoreStatus.FLOOR_MET
            isOpen -> ScoreStatus.IN_PROGRESS
            else -> ScoreStatus.MISSED
        }
    }

    private fun List<ActivityLog>.completedCount(): Int = filter { it.kind == LogKind.COMPLETED }.sumOf { it.count }

    private fun List<ActivityLog>.totalCount(): Int = sumOf { it.count }

    private fun dayOf(epochMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toEpochDay()

    private data class Quad(val target: Int, val floor: Int, val targetProgress: Int, val floorProgress: Int)
}
