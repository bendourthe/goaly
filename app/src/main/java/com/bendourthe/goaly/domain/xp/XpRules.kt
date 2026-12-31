package com.bendourthe.goaly.domain.xp

import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricType

/** XP is earned only for leading inputs and ritual completions, never for outcomes. */
object XpRules {
    const val SCHEDULED_ACTIVITY_XP = 40
    const val COUNTER_REP_XP = 25
    const val FLOOR_VERSION_XP = 20
    const val DAILY_PULSE_XP = 15

    /** XP for one log of [count] units; frozen on the log row when it is written. */
    fun xpFor(metric: Metric, kind: LogKind, count: Int = 1): Int {
        if (!metric.isScorable || count <= 0) return 0
        val perUnit = when (kind) {
            LogKind.FLOOR_VERSION -> FLOOR_VERSION_XP
            LogKind.COMPLETED -> when (metric.type) {
                MetricType.SCHEDULED_ACTIVITY -> SCHEDULED_ACTIVITY_XP
                MetricType.COUNTER_HABIT -> COUNTER_REP_XP
                else -> 0
            }
        }
        return perUnit * count
    }
}
