package com.bendourthe.goaly.domain.model

import java.time.DayOfWeek

/** A persisted enum value with a stable id that never changes when the Kotlin name does. */
interface StableId {
    val id: String
}

/** Maps a stored id back to its enum value, falling back to [default] for unknown or missing ids. */
inline fun <reified E> stableFromId(id: String?, default: E): E where E : Enum<E>, E : StableId =
    enumValues<E>().firstOrNull { it.id == id } ?: default

enum class MetricRole(override val id: String) : StableId {
    LEADING_INPUT("LEADING_INPUT"),
    LAGGING_TELEMETRY("LAGGING_TELEMETRY");

    companion object {
        fun fromId(id: String?): MetricRole = stableFromId(id, LEADING_INPUT)
    }
}

enum class MetricType(override val id: String) : StableId {
    COUNTER_HABIT("COUNTER_HABIT"),
    SCHEDULED_ACTIVITY("SCHEDULED_ACTIVITY"),
    NUMERIC_TRACKER("NUMERIC_TRACKER"),
    MILESTONE_PROJECT("MILESTONE_PROJECT"),
    EVENT_MICRO_LOG("EVENT_MICRO_LOG");

    companion object {
        /** Unknown types fall back to a type that is never scored, so bad data cannot earn XP. */
        fun fromId(id: String?): MetricType = stableFromId(id, EVENT_MICRO_LOG)
    }
}

enum class Cadence(override val id: String) : StableId {
    DAILY("DAILY"),
    WEEKLY("WEEKLY"),
    BIWEEKLY("BIWEEKLY"),
    MONTHLY("MONTHLY"),
    QUARTERLY("QUARTERLY");

    companion object {
        fun fromId(id: String?): Cadence = stableFromId(id, WEEKLY)
    }
}

enum class TargetDirection(override val id: String) : StableId {
    LOWER_IS_BETTER("LOWER_IS_BETTER"),
    HIGHER_IS_BETTER("HIGHER_IS_BETTER"),
    RANGE("RANGE");

    companion object {
        fun fromId(id: String?): TargetDirection = stableFromId(id, HIGHER_IS_BETTER)
    }
}

enum class MilestoneStatus(override val id: String) : StableId {
    ON_TRACK("ON_TRACK"),
    BLOCKED("BLOCKED"),
    DONE("DONE");

    companion object {
        fun fromId(id: String?): MilestoneStatus = stableFromId(id, ON_TRACK)
    }
}

enum class LogKind(override val id: String) : StableId {
    /** The full activity or rep; counts toward both target and floor. */
    COMPLETED("COMPLETED"),

    /** The minimum version of an activity; counts toward the floor only. */
    FLOOR_VERSION("FLOOR_VERSION");

    companion object {
        fun fromId(id: String?): LogKind = stableFromId(id, COMPLETED)
    }
}

enum class LogSource(override val id: String) : StableId {
    QUICK_LOG("QUICK_LOG"),
    DAILY_PULSE("DAILY_PULSE"),
    MANUAL("MANUAL"),
    HEALTH_CONNECT("HEALTH_CONNECT"),
    NOTIFICATION("NOTIFICATION");

    companion object {
        fun fromId(id: String?): LogSource = stableFromId(id, MANUAL)
    }
}

enum class RitualType(override val id: String) : StableId {
    DAILY_PULSE("DAILY_PULSE"),
    WEEKLY("WEEKLY"),
    MONTHLY("MONTHLY"),
    QUARTERLY("QUARTERLY");

    companion object {
        fun fromId(id: String?): RitualType = stableFromId(id, DAILY_PULSE)
    }
}

enum class WeekModeType(override val id: String) : StableId {
    TARGET("TARGET"),
    FLOOR("FLOOR");

    companion object {
        fun fromId(id: String?): WeekModeType = stableFromId(id, TARGET)
    }
}

enum class WeekStatus(override val id: String) : StableId {
    TARGET("TARGET"),
    FLOOR_SHIELD("FLOOR_SHIELD"),
    IN_PROGRESS("IN_PROGRESS"),
    MISSED("MISSED"),
    EMPTY("EMPTY");

    companion object {
        /** An unknown stored status ends a streak rather than extending it. */
        fun fromId(id: String?): WeekStatus = stableFromId(id, EMPTY)
    }
}

enum class AccentKey(override val id: String) : StableId {
    BURNT_AMBER("BURNT_AMBER"),
    SAGE_EMERALD("SAGE_EMERALD"),
    SLATE_BLUE("SLATE_BLUE"),
    BRUSHED_TITANIUM("BRUSHED_TITANIUM"),
    TERRACOTTA_CORAL("TERRACOTTA_CORAL"),
    OCHRE_GOLD("OCHRE_GOLD"),
    DEEP_TEAL("DEEP_TEAL"),
    MUTED_PLUM("MUTED_PLUM");

    companion object {
        fun fromId(id: String?): AccentKey = stableFromId(id, SLATE_BLUE)
    }
}

enum class ThemeMode(override val id: String) : StableId {
    SYSTEM("SYSTEM"),
    LIGHT("LIGHT"),
    DARK("DARK");

    companion object {
        fun fromId(id: String?): ThemeMode = stableFromId(id, SYSTEM)
    }
}

enum class WeekStart(override val id: String, val dayOfWeek: DayOfWeek) : StableId {
    MONDAY("MONDAY", DayOfWeek.MONDAY),
    SUNDAY("SUNDAY", DayOfWeek.SUNDAY);

    companion object {
        fun fromId(id: String?): WeekStart = stableFromId(id, MONDAY)
    }
}
