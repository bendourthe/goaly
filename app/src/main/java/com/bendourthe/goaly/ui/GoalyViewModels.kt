package com.bendourthe.goaly.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bendourthe.goaly.AppGraph
import androidx.lifecycle.createSavedStateHandle
import androidx.navigation.toRoute
import com.bendourthe.goaly.ui.data.DataViewModel
import com.bendourthe.goaly.ui.dial.DialViewModel
import com.bendourthe.goaly.ui.goals.ArchivedViewModel
import com.bendourthe.goaly.ui.goals.CategoryEditorViewModel
import com.bendourthe.goaly.ui.goals.GoalsViewModel
import com.bendourthe.goaly.ui.goals.MetricEditorViewModel
import com.bendourthe.goaly.ui.navigation.CategoryEditorRoute
import com.bendourthe.goaly.ui.navigation.MetricEditorRoute
import com.bendourthe.goaly.ui.onboarding.OnboardingViewModel
import com.bendourthe.goaly.ui.progress.ProgressViewModel
import com.bendourthe.goaly.ui.rituals.RitualsViewModel
import com.bendourthe.goaly.ui.rituals.dailypulse.DailyPulseViewModel
import com.bendourthe.goaly.ui.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers

/** Creates every screen's view model from the app graph (manual DI, MileStone pattern). */
fun AppGraph.viewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
    initializer { SettingsViewModel(settingsRepository, logRepository, weekRepository) }
    initializer { GoalsViewModel(goalRepository, observeDialState, now = { weekCalendar.now() }) }
    initializer { ArchivedViewModel(goalRepository, logRepository) }
    initializer { DialViewModel(observeDialState, quickLog, goalRepository, logRepository, ritualRepository, weekRepository, weekCalendar) }
    initializer { DataViewModel(backupRepository, importFile, Dispatchers.IO) }
    initializer { DailyPulseViewModel(buildDailyPulse, completeDailyPulse, now = { weekCalendar.now() }, saved = createSavedStateHandle()) }
    initializer { RitualsViewModel(ritualRepository, logRepository, weekCalendar) }
    initializer { ProgressViewModel(observeDialState) }
    initializer { OnboardingViewModel(settingsRepository, templateSource, importFile, Dispatchers.IO) }
    initializer {
        val route = createSavedStateHandle().toRoute<CategoryEditorRoute>()
        CategoryEditorViewModel(
            goalRepository,
            now = { weekCalendar.now() },
            categoryId = route.categoryId,
            afterSave = { if (route.onboarding) settingsRepository.setOnboardingComplete(true) },
        )
    }
    initializer {
        val route = createSavedStateHandle().toRoute<MetricEditorRoute>()
        MetricEditorViewModel(
            goals = goalRepository,
            logs = logRepository,
            transactions = transactionRunner,
            today = { weekCalendar.today().toEpochDay() },
            now = { weekCalendar.now() },
            categoryId = route.categoryId,
            metricId = route.metricId,
        )
    }
}
