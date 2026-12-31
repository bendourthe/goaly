package com.bendourthe.goaly.ui.dial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.RitualRepository
import com.bendourthe.goaly.domain.repository.WeekRepository
import com.bendourthe.goaly.domain.time.WeekCalendar
import com.bendourthe.goaly.domain.usecase.DialState
import com.bendourthe.goaly.domain.usecase.ObserveDialState
import com.bendourthe.goaly.domain.usecase.QuickLog
import com.bendourthe.goaly.domain.usecase.QuickLogResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DialUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val dial: DialState? = null,
    val dailyPulseDone: Boolean = false,
)

sealed interface DialMessage {
    data class Logged(val logId: Long, val title: String, val xp: Int) : DialMessage
    data object Rejected : DialMessage
    data object FloorFailed : DialMessage
}

/** The Dial home screen: week state, quick logs with undo, and the Floor Mode toggle. */
class DialViewModel(
    observeDialState: ObserveDialState,
    private val quickLog: QuickLog,
    private val goals: GoalRepository,
    private val logs: LogRepository,
    rituals: RitualRepository,
    private val weeks: WeekRepository,
    private val calendar: WeekCalendar,
) : ViewModel() {

    private val retry = MutableStateFlow(0)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state: StateFlow<DialUiState> = retry
        .flatMapLatest {
            combine(
                observeDialState(),
                rituals.observeSessions(RitualType.DAILY_PULSE).map { sessions ->
                    val today = calendar.today().toEpochDay()
                    sessions.any { it.periodKey == today && it.completedAt != null }
                },
            ) { dial, pulseDone -> DialUiState(loading = false, dial = dial, dailyPulseDone = pulseDone) }
                .catch { emit(DialUiState(loading = false, failed = true)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DialUiState())

    private val messageChannel = Channel<DialMessage>(Channel.BUFFERED)
    val messages: Flow<DialMessage> = messageChannel.receiveAsFlow()

    private val lastTap = mutableMapOf<Long, Long>()

    fun retryLoad() {
        retry.value++
    }

    /** Logs one rep or session; a second tap on the same metric within 600 ms is ignored. */
    fun quickLog(metricId: Long, kind: LogKind = LogKind.COMPLETED) {
        val now = calendar.now()
        if (now - (lastTap[metricId] ?: Long.MIN_VALUE / 2) < DOUBLE_TAP_MS) return
        lastTap[metricId] = now
        viewModelScope.launch {
            when (val result = quickLog.invoke(metricId, kind)) {
                is QuickLogResult.Logged -> {
                    val title = goals.getMetric(metricId)?.title.orEmpty()
                    messageChannel.send(DialMessage.Logged(result.logId, title, result.xp))
                }
                else -> messageChannel.send(DialMessage.Rejected)
            }
        }
    }

    fun undo(logId: Long) {
        viewModelScope.launch { quickLog.undo(logId) }
    }

    /** Removes the newest log of [metric] in the open week (undo after the snackbar is gone). */
    fun removeLatest(metric: Metric) {
        viewModelScope.launch {
            val window = state.value.dial?.window ?: return@launch
            val latest = logs.latestActivityFor(metric.id) ?: return@launch
            if (latest.localDay in window) logs.deleteActivity(latest.id)
        }
    }

    fun setFloorMode(on: Boolean) {
        viewModelScope.launch {
            val window = state.value.dial?.window ?: return@launch
            val applied = weeks.setMode(window.startDay, if (on) WeekModeType.FLOOR else WeekModeType.TARGET, calendar.now()).getOrDefault(false)
            if (!applied) messageChannel.send(DialMessage.FloorFailed)
        }
    }

    /** Active metrics of one category, for the category sheet. */
    suspend fun metricsOf(categoryId: Long): List<Metric> = goals.observeMetrics(categoryId).first().filter { it.isActive }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val DOUBLE_TAP_MS = 600L
    }
}
