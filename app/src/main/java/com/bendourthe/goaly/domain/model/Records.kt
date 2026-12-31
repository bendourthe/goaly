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

/** Why one item of an imported file was skipped; the UI maps each to a message. */
enum class SkipReason { UNKNOWN_TYPE, UNKNOWN_ROLE, UNKNOWN_CADENCE, UNKNOWN_DIRECTION, INVALID_SETTINGS, MISSING_REFERENCE, INVALID_DATE, CATEGORY_LIMIT, METRIC_LIMIT }

data class SkippedItem(val title: String, val reason: SkipReason)

/** Why a blueprint or backup file was refused; the UI maps each to a message. */
enum class BlueprintProblem { NOT_GOALY, TOO_LARGE, NEWER_VERSION, NOT_A_BACKUP, CONFIRMATION_REQUIRED, WRITE_FAILED }

class BlueprintException(val problem: BlueprintProblem, cause: Throwable? = null) :
    Exception(problem.name, cause)

/** A bundled starter template, read from its file header. */
data class TemplateSummary(
    val id: String,
    val name: String,
    val description: String,
    val categories: List<Pair<String, AccentKey>>,
)

/** The category icon keys the app ships; unknown keys fall back to [Category.DEFAULT_ICON_KEY]. */
object CategoryIconKeys {
    val ALL: List<String> = listOf(
        "run", "strength", "walk", "bike", "swim", "yoga", "meditate", "sleep",
        "book", "write", "code", "music", "palette", "camera", "work", "school",
        "home", "family", "heart", "food", "water", "money", "leaf", "flag",
    )

    fun orDefault(key: String?): String = key?.takeIf { it in ALL } ?: Category.DEFAULT_ICON_KEY
}

/**
 * Counts shown in the restore confirmation dialog before anything is replaced. [metrics] and
 * [activityLogs] count what will actually be restored; [unrestorable] counts file entries that
 * would be left out, so the user sees the loss before confirming.
 */
data class BackupPreview(
    val categories: Int,
    val metrics: Int,
    val activityLogs: Int,
    val existingCategories: Int,
    val existingActivityLogs: Int,
    val unrestorable: Int = 0,
)
