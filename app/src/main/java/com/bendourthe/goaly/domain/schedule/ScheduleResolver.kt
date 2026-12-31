package com.bendourthe.goaly.domain.schedule

import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.time.PeriodWindow
import java.time.LocalDate

/** One dated instance of a schedule slot in a given week. */
data class SlotOccurrence(
    val slotId: Long,
    val metricId: Long,
    val date: LocalDate,
    val startMinute: Int,
    val durationMinutes: Int,
)

/**
 * The single source of "which slot occurrences fall on which day". Quick log and Daily Pulse both
 * read due items from here; v0.3.0 adds shifted and swapped occurrences without changing callers.
 */
object ScheduleResolver {

    /** One occurrence per valid slot in [week], ordered by date then start time. */
    fun occurrences(week: PeriodWindow, slots: List<ScheduleSlot>): List<SlotOccurrence> {
        val days = week.days
        return slots
            .filter { MetricRules.validateSlot(it).isEmpty() }
            .mapNotNull { slot ->
                days.firstOrNull { it.dayOfWeek == slot.dayOfWeek }?.let { date ->
                    SlotOccurrence(slot.id, slot.metricId, date, slot.startMinute, slot.durationMinutes)
                }
            }
            .sortedWith(compareBy({ it.date }, { it.startMinute }, { it.slotId }))
    }

    fun dueOn(date: LocalDate, occurrences: List<SlotOccurrence>): List<SlotOccurrence> =
        occurrences.filter { it.date == date }

    /** Occurrences on one date, independent of the week-start setting. */
    fun occurrencesOn(date: LocalDate, slots: List<ScheduleSlot>): List<SlotOccurrence> = slots
        .filter { it.dayOfWeek == date.dayOfWeek && MetricRules.validateSlot(it).isEmpty() }
        .map { SlotOccurrence(it.id, it.metricId, date, it.startMinute, it.durationMinutes) }
        .sortedWith(compareBy({ it.startMinute }, { it.slotId }))
}
