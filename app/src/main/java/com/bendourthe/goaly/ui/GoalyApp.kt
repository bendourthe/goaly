package com.bendourthe.goaly.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.AppGraph
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.ui.navigation.GoalyNavHost
import com.bendourthe.goaly.ui.theme.GoalyTheme

/** App root: reads theme and haptics preferences and hosts navigation inside [GoalyTheme]. */
@Composable
fun GoalyApp(graph: AppGraph) {
    val settings by graph.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val factory = remember(graph) { graph.viewModelFactory() }
    GoalyTheme(themeMode = settings.themeMode, hapticsEnabled = settings.hapticsEnabled) {
        GoalyNavHost(factory = factory)
    }
}
