package com.bendourthe.goaly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bendourthe.goaly.AppGraph
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.ui.data.DataDialogs
import com.bendourthe.goaly.ui.data.DataViewModel
import com.bendourthe.goaly.ui.navigation.DialRoute
import com.bendourthe.goaly.ui.navigation.GoalyNavHost
import com.bendourthe.goaly.ui.navigation.OnboardingRoute
import com.bendourthe.goaly.ui.theme.GoalyTheme
import kotlinx.coroutines.flow.map

/**
 * App root. Waits for stored settings before choosing the first screen, so a returning user never
 * sees onboarding flash; then hosts navigation and offers files received from other apps.
 */
@Composable
fun GoalyApp(graph: AppGraph) {
    val settingsFlow = remember(graph) { graph.settingsRepository.settings.map<Settings, Settings?> { it } }
    val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
    val factory = remember(graph) { graph.viewModelFactory() }
    GoalyTheme(themeMode = settings?.themeMode ?: ThemeMode.SYSTEM, hapticsEnabled = settings?.hapticsEnabled ?: true) {
        val current = settings
        if (current == null) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        } else {
            val start = remember { if (current.onboardingComplete) DialRoute else OnboardingRoute }
            GoalyNavHost(factory = factory, startDestination = start)
            IncomingFilePrompt(graph, factory)
        }
    }
}

@Composable
private fun IncomingFilePrompt(graph: AppGraph, factory: androidx.lifecycle.ViewModelProvider.Factory) {
    val pending by graph.incomingFiles.pending.collectAsStateWithLifecycle()
    val data = viewModel<DataViewModel>(key = "incoming", factory = factory)
    val dataState by data.state.collectAsStateWithLifecycle()
    pending?.let { bytes ->
        AlertDialog(
            onDismissRequest = graph.incomingFiles::clear,
            title = { Text(stringResource(R.string.data_incoming_title)) },
            text = { Text(stringResource(R.string.data_incoming_body)) },
            confirmButton = { TextButton(onClick = { graph.incomingFiles.clear(); data.open(bytes) }) { Text(stringResource(R.string.data_incoming_open)) } },
            dismissButton = { TextButton(onClick = graph.incomingFiles::clear) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    DataDialogs(state = dataState, onConfirmRestore = data::confirmRestore, onDismiss = data::dismiss)
}
