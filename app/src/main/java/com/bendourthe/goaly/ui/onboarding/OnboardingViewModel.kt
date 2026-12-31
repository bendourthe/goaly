package com.bendourthe.goaly.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.TemplateSummary
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.repository.SettingsRepository
import com.bendourthe.goaly.domain.repository.TemplateSource
import com.bendourthe.goaly.domain.usecase.ImportFile
import com.bendourthe.goaly.domain.usecase.ImportOutcome
import com.bendourthe.goaly.ui.data.DataUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * First-run flow. Onboarding completes only after a successful template or file import (or, on
 * the build path, after the first category is saved), so a failure keeps the user here.
 */
class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val templates: TemplateSource,
    private val importFile: ImportFile,
    private val io: CoroutineDispatcher,
) : ViewModel() {

    val weekStart: StateFlow<WeekStart> = settings.settings.map { it.weekStart }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeekStart.MONDAY)

    private val _templates = MutableStateFlow<List<TemplateSummary>>(emptyList())
    val templateList: StateFlow<List<TemplateSummary>> = _templates.asStateFlow()

    private val _data = MutableStateFlow(DataUiState())
    val data: StateFlow<DataUiState> = _data.asStateFlow()

    private val finishedChannel = Channel<Unit>(Channel.BUFFERED)
    val finished: Flow<Unit> = finishedChannel.receiveAsFlow()

    init {
        viewModelScope.launch { _templates.value = templates.list() }
    }

    fun setWeekStart(weekStart: WeekStart) {
        viewModelScope.launch { settings.setWeekStart(weekStart) }
    }

    fun useTemplate(id: String) = run {
        val bytes = withContext(io) { templates.open(id).use { it.readBytes() } }
        importFile.importBlueprint(bytes)
    }

    fun openFile(bytes: ByteArray) = run { importFile.open(bytes) }

    fun confirmRestore() {
        val pending = _data.value.pendingRestore ?: return
        _data.update { it.copy(pendingRestore = null) }
        run { importFile.restore(pending.bytes) }
    }

    fun unreadable() = _data.update { it.copy(problem = BlueprintProblem.WRITE_FAILED) }

    /** Closes a dialog; after a successful import the report's OK finishes onboarding. */
    fun dismiss() {
        val succeeded = (_data.value.report?.categoriesAdded ?: 0) > 0
        _data.value = DataUiState()
        if (succeeded) finishedChannel.trySend(Unit)
    }

    private fun run(block: suspend () -> ImportOutcome) {
        _data.update { it.copy(busy = true) }
        viewModelScope.launch {
            val outcome = block()
            _data.update { state ->
                when (outcome) {
                    is ImportOutcome.Imported -> state.copy(busy = false, report = outcome.report)
                    is ImportOutcome.NeedsConfirmation -> state.copy(busy = false, pendingRestore = outcome)
                    is ImportOutcome.Problem -> state.copy(busy = false, problem = outcome.problem)
                }
            }
        }
    }
}
