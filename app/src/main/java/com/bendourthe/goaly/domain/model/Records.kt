package com.bendourthe.goaly.domain.model

/** A checklist item of a milestone-project metric. */
data class MilestoneTask(
    val id: Long = 0,
    val metricId: Long,
    val title: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0,
    val doneAt: Long? = null,
)

/** One logged occurrence of a leading input. [xpAwarded] is frozen when the log is written. */
data class ActivityLog(
    val id: Long = 0,
    val metricId: Long,
    val slotId: Long? = null,
    val occurredAt: Long,
    /** Epoch day in the device zone at write time; never recomputed. */
    val localDay: Long,
    val count: Int = 1,
    val kind: LogKind = LogKind.COMPLETED,
    val source: LogSource,
    /** Identity in an external system (for example a Health Connect record id), for de-duplication. */
    val externalId: String? = null,
    val durationMinutes: Int? = null,
    val xpAwarded: Int,
    val note: String? = null,
)

/** A numeric reading or rating for a numeric-tracker metric. */
data class NumericReading(
    val id: Long = 0,
    val metricId: Long,
    val value: Double,
    val recordedAt: Long,
    val localDay: Long,
    val source: LogSource = LogSource.MANUAL,
    val note: String? = null,
)

/** A three-field reflection: what happened, how much, and what to adjust next time. */
data class MicroLog(
    val id: Long = 0,
    val metricId: Long? = null,
    val categoryId: Long? = null,
    val context: String,
    val measure: String,
    val adjustment: String,
    val createdAt: Long,
    val localDay: Long,
)

/** One completed (or started) ritual for one period, keyed by the period's first epoch day. */
data class RitualSession(
    val id: Long = 0,
    val type: RitualType,
    val periodKey: Long,
    val startedAt: Long,
    val completedAt: Long? = null,
    val xpAwarded: Int,
)

/**
 * Per-week state. A missing row means an open TARGET week. [closedStatus] is written once,
 * when a closed week is first scored, and is authoritative afterwards.
 */
data class Week(
    val weekStartDay: Long,
    val mode: WeekModeType = WeekModeType.TARGET,
    val modeChangedAt: Long? = null,
    val closedStatus: WeekStatus? = null,
    val closedAt: Long? = null,
)

/** User preferences stored in DataStore. */
data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingComplete: Boolean = false,
    val weekStart: WeekStart = WeekStart.MONDAY,
    val hapticsEnabled: Boolean = true,
)

/** Result of a blueprint import or backup restore. */
data class ImportReport(
    val categoriesAdded: Int,
    val metricsAdded: Int,
    val skipped: List<SkippedItem> = emptyList(),
    /** Set when the data was restored but writing settings afterwards failed. */
    val settingsError: String? = null,
)

data class SkippedItem(val title: String, val reason: String)

/** Counts shown in the restore confirmation dialog before anything is replaced. */
data class BackupPreview(
    val categories: Int,
    val metrics: Int,
    val activityLogs: Int,
    val existingCategories: Int,
    val existingActivityLogs: Int,
)
