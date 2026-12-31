package com.bendourthe.goaly.domain.scoring

import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.WeekModeType

/** One dial segment per active category. */
data class DialSegment(
    val categoryId: Long,
    val name: String,
    val accentKey: AccentKey,
    /** 0 to 1: mean over scored metrics of progress / goal, each capped at 1. */
    val fill: Float,
    /** 0 to 1 position of the floor tick in TARGET mode when the floor is below the target; else null. */
    val floorMark: Float?,
    val status: ScoreStatus,
    val progress: Int,
    val goal: Int,
) {
    val isScored: Boolean get() = status != ScoreStatus.NOT_SCORED
}

object DialModel {

    /** Builds segments in [categories] order from a week score. */
    fun segments(categories: List<Category>, score: WeekScore, mode: WeekModeType): List<DialSegment> {
        val byCategory = score.categories.associateBy { it.categoryId }
        return categories.map { category ->
            val scored = byCategory[category.id]?.metrics.orEmpty().filter { it.isScored }
            if (scored.isEmpty()) {
                DialSegment(category.id, category.name, category.accentKey, 0f, null, ScoreStatus.NOT_SCORED, 0, 0)
            } else {
                val fill = scored.map { ratio(it.visibleProgress, it.goal) }.average().toFloat()
                val floorMark = if (mode == WeekModeType.TARGET && scored.any { it.floor < it.target }) {
                    scored.map { ratio(it.floor, it.target) }.average().toFloat()
                } else {
                    null
                }
                DialSegment(
                    categoryId = category.id,
                    name = category.name,
                    accentKey = category.accentKey,
                    fill = fill.coerceIn(0f, 1f),
                    floorMark = floorMark?.coerceIn(0f, 1f),
                    status = byCategory.getValue(category.id).status,
                    progress = scored.sumOf { it.visibleProgress },
                    goal = scored.sumOf { it.goal },
                )
            }
        }
    }

    /** Mean fill over scored segments, 0 when nothing is scored. */
    fun overall(segments: List<DialSegment>): Float =
        segments.filter { it.isScored }.map { it.fill }.takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f

    private fun ratio(value: Int, of: Int): Float = if (of <= 0) 0f else (value.toFloat() / of).coerceIn(0f, 1f)
}
