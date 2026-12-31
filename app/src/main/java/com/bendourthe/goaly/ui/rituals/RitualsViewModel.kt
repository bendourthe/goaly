package com.bendourthe.goaly.ui.rituals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.MicroLog
import com.bendourthe.goaly.domain.model.RitualSession
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.RitualRepository
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.domain.usecase.PulseReflection
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row of the Rituals history, newest first. */
sealed interface HistoryItem {
    val day: Long

    data class Pulse(val session: RitualSession) : HistoryItem {
        override val day: Long get() = session.periodKey
    }

    data class Reflection(val log: MicroLog) : HistoryItem {
        override val day: Long get() = log.localDay
    }
}

data class RitualsUiState(val pulseDoneToday: Boolean = false, val history: List<HistoryItem> = emptyList())

class RitualsViewModel(
    rituals: RitualRepository,
    private val logs: LogRepository,
    private val calendar: WeekCalendar,
) : ViewModel() {

    val state: StateFlow<RitualsUiState> = combine(rituals.observeSessions(RitualType.DAILY_PULSE), logs.observeMicroLogs()) { sessions, micro ->
        val today = calendar.today().toEpochDay()
        val history = (sessions.filter { it.completedAt != null }.map { HistoryItem.Pulse(it) } + micro.map { HistoryItem.Reflection(it) })
            .sortedWith(compareByDescending<HistoryItem> { it.day }.thenByDescending { if (it is HistoryItem.Pulse) 1 else 0 })
        RitualsUiState(pulseDoneToday = sessions.any { it.periodKey == today && it.completedAt != null }, history = history)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RitualsUiState())

    private val savedChannel = Channel<Boolean>(Channel.BUFFERED)
    val reflectionSaved: Flow<Boolean> = savedChannel.receiveAsFlow()

    fun logReflection(reflection: PulseReflection) {
        if (reflection.isBlank) return
        viewModelScope.launch {
            val now = calendar.now()
            val result = logs.addMicroLog(
                MicroLog(context = reflection.context.trim(), measure = reflection.measure.trim(), adjustment = reflection.adjustment.trim(), createdAt = now, localDay = calendar.today().toEpochDay()),
            )
            savedChannel.send(result.isSuccess)
        }
    }
}
