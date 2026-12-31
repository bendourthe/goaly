package com.bendourthe.goaly.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.usecase.ObserveDialState
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.GoalyTopBar
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.components.PlaceholderPanel
import com.bendourthe.goaly.ui.theme.GoalyType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ProgressUiState(val totalXp: Int = 0, val streak: Int = 0)

class ProgressViewModel(observeDialState: ObserveDialState) : ViewModel() {
    val state: StateFlow<ProgressUiState> = observeDialState()
        .map { ProgressUiState(it.totalXp, it.streak) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())
}

/** Total XP and streak today; the 52-week matrix, charts, and badges arrive in v0.4. */
@Composable
fun ProgressScreen(viewModel: ProgressViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { GoalyTopBar(stringResource(R.string.tab_progress)) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(stringResource(R.string.progress_total_xp), stringResource(R.string.dial_xp, state.totalXp), Modifier.weight(1f))
                Stat(stringResource(R.string.progress_streak), pluralStringResource(R.plurals.progress_weeks, state.streak, state.streak), Modifier.weight(1f))
            }
            PlaceholderPanel(R.drawable.ic_nav_progress_outlined, stringResource(R.string.placeholder_progress_title), stringResource(R.string.placeholder_progress_body), "v0.4")
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    GoalyCard(modifier.fillMaxWidth()) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        MonoText(value, style = GoalyType.metric)
    }
}
