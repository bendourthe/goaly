package com.bendourthe.goaly.domain.model

/**
 * One measurable thing inside a category. A single wide model covers every [MetricType];
 * per-type rules live in [MetricRules] so that constructing a model never throws.
 */
data class Metric(
    val id: Long = 0,
    val categoryId: Long,
    val title: String,
    val role: MetricRole = MetricRole.LEADING_INPUT,
    val type: MetricType,
    val cadence: Cadence = Cadence.WEEKLY,
    /** Epoch day that BIWEEKLY blocks align to; defaults to the creation day. */
    val cadenceAnchorDay: Long,
    val targetCount: Int? = null,
    val floorCount: Int? = null,
    val unit: String? = null,
    val baselineValue: Double? = null,
    val targetValue: Double? = null,
    val targetUpperValue: Double? = null,
    val direction: TargetDirection? = null,
    val scaleMin: Int? = null,
    val scaleMax: Int? = null,
    val dueDay: Long? = null,
    val milestoneStatus: MilestoneStatus? = null,
    val healthConnectSync: Boolean = false,
    val allowedExerciseTypes: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
    val createdAt: Long,
    val archivedAt: Long? = null,
) {
    /** Leading-input counter and scheduled metrics are the only ones scored and rewarded in v0.1.0. */
    val isScorable: Boolean
        get() = role == MetricRole.LEADING_INPUT &&
            (type == MetricType.COUNTER_HABIT || type == MetricType.SCHEDULED_ACTIVITY)
}
