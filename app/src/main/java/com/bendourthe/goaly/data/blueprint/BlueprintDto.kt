package com.bendourthe.goaly.data.blueprint

import kotlinx.serialization.Serializable

// The Goaly JSON file format (schemaVersion 1). Rows reference each other by string `key`, never
// by database id. Times of day are "HH:mm", days of week are DayOfWeek names, dates are ISO
// local dates, and instants are ISO-8601 strings. Enum fields stay strings so an unknown value
// can be reported per item instead of failing the whole file.

@Serializable
data class BlueprintDto(
    val format: String,
    val schemaVersion: Int = 1,
    /** Raised only on breaking changes; older readers accept files whose value they support. */
    val minReaderVersion: Int = 1,
    val exportedAt: String? = null,
    val appVersion: String? = null,
    val name: String = "",
    val description: String = "",
    val settings: SettingsDto? = null,
    val categories: List<CategoryDto> = emptyList(),
    val history: HistoryDto? = null,
)

@Serializable
data class SettingsDto(
    val themeMode: String? = null,
    val hapticsEnabled: Boolean? = null,
    val weekStart: String? = null,
)

@Serializable
data class CategoryDto(
    val key: String,
    val name: String,
    val description: String = "",
    val iconKey: String? = null,
    val accentKey: String? = null,
    val isArchived: Boolean = false,
    val createdAt: String? = null,
    val archivedAt: String? = null,
    val metrics: List<MetricDto> = emptyList(),
)

@Serializable
data class MetricDto(
    val key: String,
    val title: String,
    val role: String = "LEADING_INPUT",
    val type: String,
    val cadence: String = "WEEKLY",
    val cadenceAnchorDate: String? = null,
    val targetCount: Int? = null,
    val floorCount: Int? = null,
    val unit: String? = null,
    val baseline: Double? = null,
    val target: Double? = null,
    val targetUpper: Double? = null,
    val direction: String? = null,
    val scaleMin: Int? = null,
    val scaleMax: Int? = null,
    val dueDate: String? = null,
    val milestoneStatus: String? = null,
    val healthConnectSync: Boolean = false,
    val allowedExerciseTypes: List<String> = emptyList(),
    val isActive: Boolean = true,
    val createdAt: String? = null,
    val archivedAt: String? = null,
    val slots: List<SlotDto> = emptyList(),
    val tasks: List<TaskDto> = emptyList(),
)

@Serializable
data class SlotDto(
    val key: String,
    val dayOfWeek: String,
    val start: String,
    val durationMinutes: Int,
    val location: String = "",
    val flexSwapDays: List<String> = emptyList(),
)

@Serializable
data class TaskDto(
    val key: String,
    val title: String,
    val isDone: Boolean = false,
    val doneAt: String? = null,
)

@Serializable
data class HistoryDto(
    val activityLogs: List<ActivityLogDto> = emptyList(),
    val numericReadings: List<NumericReadingDto> = emptyList(),
    val microLogs: List<MicroLogDto> = emptyList(),
    val ritualSessions: List<RitualSessionDto> = emptyList(),
    val weeks: List<WeekDto> = emptyList(),
)

@Serializable
data class ActivityLogDto(
    val metricKey: String,
    val slotKey: String? = null,
    val occurredAt: String,
    val localDate: String,
    val count: Int = 1,
    val kind: String = "COMPLETED",
    val source: String = "MANUAL",
    val externalId: String? = null,
    val durationMinutes: Int? = null,
    val xpAwarded: Int = 0,
    val note: String? = null,
)

@Serializable
data class NumericReadingDto(
    val metricKey: String,
    val value: Double,
    val recordedAt: String,
    val localDate: String,
    val source: String = "MANUAL",
    val note: String? = null,
)

@Serializable
data class MicroLogDto(
    val metricKey: String? = null,
    val categoryKey: String? = null,
    val context: String,
    val measure: String,
    val adjustment: String,
    val createdAt: String,
    val localDate: String,
)

@Serializable
data class RitualSessionDto(
    val type: String,
    val periodStart: String,
    val startedAt: String,
    val completedAt: String? = null,
    val xpAwarded: Int = 0,
)

@Serializable
data class WeekDto(
    val weekStart: String,
    val mode: String = "TARGET",
    val modeChangedAt: String? = null,
    val closedStatus: String? = null,
    val closedAt: String? = null,
)
