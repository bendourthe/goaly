package com.bendourthe.goaly.ui.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.BlueprintException
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.ImportReport
import com.bendourthe.goaly.domain.repository.BackupRepository
import com.bendourthe.goaly.domain.usecase.ImportFile
import com.bendourthe.goaly.domain.usecase.ImportOutcome
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DataUiState(
    val busy: Boolean = false,
    val pendingRestore: ImportOutcome.NeedsConfirmation? = null,
    val report: ImportReport? = null,
    val problem: BlueprintProblem? = null,
    val exported: Boolean = false,
)

/** Export, blueprint import, and backup restore from Settings and the share sheet. */
class DataViewModel(
    private val backup: BackupRepository,
    private val importFile: ImportFile,
    private val io: CoroutineDispatcher,
) : ViewModel() {

    private val _state = MutableStateFlow(DataUiState())
    val state: StateFlow<DataUiState> = _state.asStateFlow()

    /** Writes a backup or blueprint to the stream that [open] returns (null when the picker failed). */
    fun export(includeHistory: Boolean, open: () -> OutputStream?) {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = withContext(io) {
                try {
                    open()?.use { backup.export(it, includeHistory) } ?: Result.failure(BlueprintException(BlueprintProblem.WRITE_FAILED))
                } catch (e: IOException) {
                    Result.failure(BlueprintException(BlueprintProblem.WRITE_FAILED, e))
                }
            }
            _state.update { state ->
                result.fold(
                    onSuccess = { state.copy(busy = false, exported = true) },
                    onFailure = { state.copy(busy = false, problem = (it as? BlueprintException)?.problem ?: BlueprintProblem.WRITE_FAILED) },
                )
            }
        }
    }

    fun importBlueprint(bytes: ByteArray) = run { importFile.importBlueprint(bytes) }

    fun requestRestore(bytes: ByteArray) = run { importFile.preview(bytes) }

    /** For files from the share sheet: a backup asks for confirmation, a blueprint imports. */
    fun open(bytes: ByteArray) = run { importFile.open(bytes) }

    fun confirmRestore() {
        val pending = _state.value.pendingRestore ?: return
        _state.update { it.copy(pendingRestore = null) }
        run { importFile.restore(pending.bytes) }
    }

    fun unreadable() = _state.update { it.copy(problem = BlueprintProblem.WRITE_FAILED) }

    fun dismiss() = _state.update { DataUiState() }

    private fun run(block: suspend () -> ImportOutcome) {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val outcome = block()
            _state.update { state ->
                when (outcome) {
                    is ImportOutcome.Imported -> state.copy(busy = false, report = outcome.report)
                    is ImportOutcome.NeedsConfirmation -> state.copy(busy = false, pendingRestore = outcome)
                    is ImportOutcome.Problem -> state.copy(busy = false, problem = outcome.problem)
                }
            }
        }
    }
}
