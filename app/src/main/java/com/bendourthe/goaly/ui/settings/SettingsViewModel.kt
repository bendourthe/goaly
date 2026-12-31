package com.bendourthe.goaly.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.SettingsRepository
import com.bendourthe.goaly.domain.repository.WeekRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: Settings = Settings(),
    val weekStartLocked: Boolean = false,
)

/** One-off messages the screen shows as snackbars. */
enum class SettingsMessage { WEEK_START_LOCKED }

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    logRepository: LogRepository,
    weekRepository: WeekRepository,
) : ViewModel() {

    /** Week start locks once history exists: an activity log or a closed week (same rule as the repository). */
    val state: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        logRepository.observeHasAnyActivity(),
        weekRepository.observeClosedWeeks(),
    ) { settings, hasActivity, closedWeeks ->
        SettingsUiState(settings, weekStartLocked = hasActivity || closedWeeks.isNotEmpty())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

    private val messageChannel = Channel<SettingsMessage>(Channel.BUFFERED)
    val messages: Flow<SettingsMessage> = messageChannel.receiveAsFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setWeekStart(weekStart: WeekStart) {
        viewModelScope.launch {
            settingsRepository.setWeekStart(weekStart).onFailure { messageChannel.send(SettingsMessage.WEEK_START_LOCKED) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
