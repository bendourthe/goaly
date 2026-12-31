package com.bendourthe.goaly.ui.rituals.dailypulse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.usecase.BuildDailyPulse
import com.bendourthe.goaly.domain.usecase.CompleteDailyPulse
import com.bendourthe.goaly.domain.usecase.DailyPulseAnswers
import com.bendourthe.goaly.domain.usecase.DailyPulsePlan
import com.bendourthe.goaly.domain.usecase.PulseReflection
import com.bendourthe.goaly.domain.usecase.PulseSummary
import com.bendourthe.goaly.domain.usecase.SessionAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Card keys; empty sections are left out when the plan is built. */
object PulseStep {
    const val SESSIONS = "sessions"
    const val HABITS = "habits"
    const val REFLECTION = "reflection"
    const val SUMMARY = "summary"
}

data class DailyPulseUiState(
    val loading: Boolean = true,
    val plan: DailyPulsePlan? = null,
    val steps: List<String> = emptyList(),
    val index: Int = 0,
    val sessions: Map<Long, SessionAnswer> = emptyMap(),
    val habitWins: Set<Long> = emptySet(),
    val reflection: PulseReflection = PulseReflection("", "", ""),
    val saving: Boolean = false,
    val failed: Boolean = false,
    val summary: PulseSummary? = null,
) {
    val currentStep: String? get() = steps.getOrNull(index)
    val hasAnswers: Boolean get() = sessions.isNotEmpty() || habitWins.isNotEmpty() || !reflection.isBlank
}

/**
 * Runs today's Daily Pulse. The current step and answers live in [SavedStateHandle], so process
 * death resumes on the same card. Finishing saves everything in one transaction.
 */
class DailyPulseViewModel(
    private val build: BuildDailyPulse,
    private val complete: CompleteDailyPulse,
    private val now: () -> Long,
    private val saved: SavedStateHandle,
) : ViewModel() {

    private val _state = MutableStateFlow(DailyPulseUiState())
    val state: StateFlow<DailyPulseUiState> = _state.asStateFlow()

    private val startedAt: Long = saved[KEY_STARTED] ?: now().also { saved[KEY_STARTED] = it }

    init {
        viewModelScope.launch {
            val plan = build()
            val steps = buildList {
                if (plan.sessions.isNotEmpty()) add(PulseStep.SESSIONS)
                if (plan.habits.isNotEmpty()) add(PulseStep.HABITS)
                add(PulseStep.REFLECTION)
            }
            val preloadedSessions = plan.sessions.mapNotNull { s -> s.answer?.let { s.metric.id to it } }.toMap()
            val preloadedWins = plan.habits.filter { it.won }.map { it.metric.id }.toSet()
            _state.value = DailyPulseUiState(
                loading = false,
                plan = plan,
                steps = steps,
                index = (saved.get<Int>(KEY_INDEX) ?: 0).coerceIn(0, steps.lastIndex),
                sessions = restoredSessions() ?: preloadedSessions,
                habitWins = saved.get<LongArray>(KEY_WINS)?.toSet() ?: preloadedWins,
                reflection = PulseReflection(saved[KEY_CONTEXT] ?: "", saved[KEY_MEASURE] ?: "", saved[KEY_ADJUST] ?: ""),
            )
        }
    }

    fun answer(metricId: Long, answer: SessionAnswer) = updateAndSave { it.copy(sessions = it.sessions + (metricId to answer)) }

    fun toggleHabit(metricId: Long) = updateAndSave { s ->
        s.copy(habitWins = if (metricId in s.habitWins) s.habitWins - metricId else s.habitWins + metricId)
    }

    fun setReflection(reflection: PulseReflection) = updateAndSave { it.copy(reflection = reflection) }

    /** Moves to the next card, or saves and shows the summary on the last one. */
    fun next() {
        val current = _state.value
        if (current.index < current.steps.lastIndex) {
            updateAndSave { it.copy(index = it.index + 1) }
        } else {
            finish()
        }
    }

    /** Goes back one card; returns false on the first card so the screen can ask to leave. */
    fun back(): Boolean {
        val current = _state.value
        if (current.summary != null || current.index == 0) return false
        updateAndSave { it.copy(index = it.index - 1) }
        return true
    }

    fun finish() {
        val current = _state.value
        val plan = current.plan ?: return
        _state.update { it.copy(saving = true, failed = false) }
        viewModelScope.launch {
            val answers = DailyPulseAnswers(current.sessions, current.habitWins, current.reflection)
            complete(plan, answers, startedAt)
                .onSuccess { summary ->
                    _state.update { it.copy(saving = false, summary = summary, steps = it.steps + PulseStep.SUMMARY, index = it.steps.size) }
                }
                .onFailure { _state.update { it.copy(saving = false, failed = true) } }
        }
    }

    private fun updateAndSave(transform: (DailyPulseUiState) -> DailyPulseUiState) {
        _state.update(transform)
        val s = _state.value
        saved[KEY_INDEX] = s.index
        saved[KEY_SESSION_IDS] = s.sessions.keys.toLongArray()
        saved[KEY_SESSION_ANSWERS] = s.sessions.values.map { it.name }.toTypedArray()
        saved[KEY_WINS] = s.habitWins.toLongArray()
        saved[KEY_CONTEXT] = s.reflection.context
        saved[KEY_MEASURE] = s.reflection.measure
        saved[KEY_ADJUST] = s.reflection.adjustment
    }

    private fun restoredSessions(): Map<Long, SessionAnswer>? {
        val ids = saved.get<LongArray>(KEY_SESSION_IDS) ?: return null
        val answers = saved.get<Array<String>>(KEY_SESSION_ANSWERS) ?: return null
        return ids.zip(answers.mapNotNull { name -> SessionAnswer.entries.firstOrNull { it.name == name } }).toMap()
    }

    private companion object {
        const val KEY_INDEX = "pulse.index"
        const val KEY_STARTED = "pulse.started"
        const val KEY_SESSION_IDS = "pulse.sessionIds"
        const val KEY_SESSION_ANSWERS = "pulse.sessionAnswers"
        const val KEY_WINS = "pulse.wins"
        const val KEY_CONTEXT = "pulse.context"
        const val KEY_MEASURE = "pulse.measure"
        const val KEY_ADJUST = "pulse.adjust"
    }
}
