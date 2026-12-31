package com.bendourthe.goaly.domain.model

import java.time.DayOfWeek

/** A weekly calendar slot for a scheduled-activity metric. */
data class ScheduleSlot(
    val id: Long = 0,
    val metricId: Long,
    val dayOfWeek: DayOfWeek,
    /** Minutes after midnight, 0 to 1439. */
    val startMinute: Int,
    val durationMinutes: Int,
    val locationLabel: String = "",
    /** Days in the same week an occurrence may move to (used from v0.3.0). */
    val flexSwapDays: Set<DayOfWeek> = emptySet(),
)
