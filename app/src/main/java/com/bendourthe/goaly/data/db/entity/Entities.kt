package com.bendourthe.goaly.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Enums are stored as their stable String ids; instants are epoch milliseconds (`*_at`);
// calendar days are epoch days (`*_day`); times of day are minutes after midnight.
// Ownership foreign keys cascade; reference foreign keys are set to null.

@Entity(tableName = "goal_categories")
data class GoalCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    @ColumnInfo(name = "icon_key") val iconKey: String,
    @ColumnInfo(name = "accent_key") val accentKey: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
)

@Entity(
    tableName = "goal_metrics",
    foreignKeys = [
        ForeignKey(
            entity = GoalCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("category_id")],
)
data class GoalMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    val title: String,
    val role: String,
    @ColumnInfo(name = "metric_type") val metricType: String,
    val cadence: String,
    @ColumnInfo(name = "cadence_anchor_day") val cadenceAnchorDay: Long,
    @ColumnInfo(name = "target_count") val targetCount: Int?,
    @ColumnInfo(name = "floor_count") val floorCount: Int?,
    val unit: String?,
    @ColumnInfo(name = "baseline_value") val baselineValue: Double?,
    @ColumnInfo(name = "target_value") val targetValue: Double?,
    @ColumnInfo(name = "target_upper_value") val targetUpperValue: Double?,
    val direction: String?,
    @ColumnInfo(name = "scale_min") val scaleMin: Int?,
    @ColumnInfo(name = "scale_max") val scaleMax: Int?,
    @ColumnInfo(name = "due_day") val dueDay: Long?,
    @ColumnInfo(name = "milestone_status") val milestoneStatus: String?,
    @ColumnInfo(name = "health_connect_sync") val healthConnectSync: Boolean,
    /** Comma-separated exercise type ids. */
    @ColumnInfo(name = "allowed_exercise_types") val allowedExerciseTypes: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "is_active") val isActive: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
)

@Entity(
    tableName = "schedule_slots",
    foreignKeys = [
        ForeignKey(
            entity = GoalMetricEntity::class,
            parentColumns = ["id"],
            childColumns = ["metric_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("metric_id")],
)
data class ScheduleSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "metric_id") val metricId: Long,
    /** ISO day of week, 1 (Monday) to 7 (Sunday). */
    @ColumnInfo(name = "day_of_week") val dayOfWeek: Int,
    @ColumnInfo(name = "start_minute") val startMinute: Int,
    @ColumnInfo(name = "duration_minutes") val durationMinutes: Int,
    @ColumnInfo(name = "location_label") val locationLabel: String,
    /** Comma-separated ISO days of week. */
    @ColumnInfo(name = "flex_swap_days") val flexSwapDays: String,
)

@Entity(
    tableName = "milestone_tasks",
    foreignKeys = [
        ForeignKey(
            entity = GoalMetricEntity::class,
            parentColumns = ["id"],
            childColumns = ["metric_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("metric_id")],
)
data class MilestoneTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "metric_id") val metricId: Long,
    val title: String,
    @ColumnInfo(name = "is_done") val isDone: Boolean,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "done_at") val doneAt: Long?,
)

@Entity(
    tableName = "activity_logs",
    foreignKeys = [
        ForeignKey(
            entity = GoalMetricEntity::class,
            parentColumns = ["id"],
            childColumns = ["metric_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ScheduleSlotEntity::class,
            parentColumns = ["id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("metric_id", "local_day"),
        Index("slot_id"),
        // NULL external ids stay distinct in SQLite, so manual logs are unaffected.
        Index("source", "external_id", unique = true),
    ],
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "metric_id") val metricId: Long,
    @ColumnInfo(name = "slot_id") val slotId: Long?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "local_day") val localDay: Long,
    val count: Int,
    val kind: String,
    val source: String,
    @ColumnInfo(name = "external_id") val externalId: String?,
    @ColumnInfo(name = "duration_minutes") val durationMinutes: Int?,
    @ColumnInfo(name = "xp_awarded") val xpAwarded: Int,
    val note: String?,
)

@Entity(
    tableName = "numeric_readings",
    foreignKeys = [
        ForeignKey(
            entity = GoalMetricEntity::class,
            parentColumns = ["id"],
            childColumns = ["metric_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("metric_id", "local_day")],
)
data class NumericReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "metric_id") val metricId: Long,
    val value: Double,
    @ColumnInfo(name = "recorded_at") val recordedAt: Long,
    @ColumnInfo(name = "local_day") val localDay: Long,
    val source: String,
    val note: String?,
)

@Entity(
    tableName = "micro_logs",
    foreignKeys = [
        ForeignKey(
            entity = GoalMetricEntity::class,
            parentColumns = ["id"],
            childColumns = ["metric_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = GoalCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("metric_id"), Index("category_id"), Index("local_day")],
)
data class MicroLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "metric_id") val metricId: Long?,
    @ColumnInfo(name = "category_id") val categoryId: Long?,
    val context: String,
    val measure: String,
    val adjustment: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "local_day") val localDay: Long,
)

@Entity(
    tableName = "ritual_sessions",
    indices = [Index("type", "period_key", unique = true)],
)
data class RitualSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    @ColumnInfo(name = "period_key") val periodKey: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "xp_awarded") val xpAwarded: Int,
)

@Entity(tableName = "weeks")
data class WeekEntity(
    @PrimaryKey @ColumnInfo(name = "week_start_day") val weekStartDay: Long,
    val mode: String,
    @ColumnInfo(name = "mode_changed_at") val modeChangedAt: Long?,
    @ColumnInfo(name = "closed_status") val closedStatus: String?,
    @ColumnInfo(name = "closed_at") val closedAt: Long?,
)
