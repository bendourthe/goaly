package com.bendourthe.goaly.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bendourthe.goaly.AppGraph
import com.bendourthe.goaly.ui.settings.SettingsViewModel

/** Creates every screen's view model from the app graph (manual DI, MileStone pattern). */
fun AppGraph.viewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
    initializer { SettingsViewModel(settingsRepository, logRepository) }
}
