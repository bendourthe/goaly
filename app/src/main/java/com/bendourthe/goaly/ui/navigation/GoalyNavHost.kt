package com.bendourthe.goaly.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.bendourthe.goaly.ui.data.DataSection
import com.bendourthe.goaly.ui.dial.DialScreen
import com.bendourthe.goaly.ui.dial.DialViewModel
import com.bendourthe.goaly.ui.data.DataViewModel
import com.bendourthe.goaly.ui.goals.ArchivedScreen
import com.bendourthe.goaly.ui.goals.ArchivedViewModel
import com.bendourthe.goaly.ui.goals.CategoryEditorScreen
import com.bendourthe.goaly.ui.goals.CategoryEditorViewModel
import com.bendourthe.goaly.ui.goals.GoalsActions
import com.bendourthe.goaly.ui.goals.GoalsScreen
import com.bendourthe.goaly.ui.goals.GoalsViewModel
import com.bendourthe.goaly.ui.goals.MetricEditorScreen
import com.bendourthe.goaly.ui.goals.MetricEditorViewModel
import com.bendourthe.goaly.ui.onboarding.OnboardingScreen
import com.bendourthe.goaly.ui.onboarding.OnboardingViewModel
import com.bendourthe.goaly.ui.onboarding.TemplatePickerScreen
import com.bendourthe.goaly.ui.progress.ProgressScreen
import com.bendourthe.goaly.ui.progress.ProgressViewModel
import com.bendourthe.goaly.ui.rituals.RitualsScreen
import com.bendourthe.goaly.ui.rituals.RitualsViewModel
import com.bendourthe.goaly.ui.rituals.dailypulse.DailyPulseScreen
import com.bendourthe.goaly.ui.rituals.dailypulse.DailyPulseViewModel
import com.bendourthe.goaly.ui.settings.SettingsScreen
import com.bendourthe.goaly.ui.settings.SettingsViewModel
import com.bendourthe.goaly.ui.theme.GoalyMotion
import com.bendourthe.goaly.ui.theme.LocalReduceMotion

private fun androidx.navigation.NavDestination.isTab(): Boolean = TopTab.entries.any { hasRoute(it.route::class) }

/** Leaves onboarding for the Dial and clears the back stack so Back does not return to it. */
private fun NavHostController.finishOnboarding() {
    navigate(DialRoute) { popUpTo(graph.id) { inclusive = true } }
}

private fun NavHostController.selectTab(tab: TopTab) {
    navigate(tab.route) {
        // The Dial is the root after onboarding finishes, even though the graph started on Onboarding.
        popUpTo<DialRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The app shell: four tabs with a bottom bar, plus full-screen destinations (editors, settings,
 * onboarding, rituals) that hide the bar. Tab switches fade; pushes use the MileStone page motion.
 */
@Composable
fun GoalyNavHost(
    factory: ViewModelProvider.Factory,
    modifier: Modifier = Modifier,
    startDestination: Any = DialRoute,
    navController: NavHostController = rememberNavController(),
) {
    val reduceMotion = LocalReduceMotion.current
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    val currentTab = TopTab.entries.firstOrNull { tab -> destination?.hasRoute(tab.route::class) == true }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        // Each destination's top bar and the bottom bar handle their own system insets.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { if (currentTab != null) GoalyBottomBar(currentTab, onSelect = navController::selectTab) },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding),
            enterTransition = { if (targetState.destination.isTab()) GoalyMotion.tabEnter(reduceMotion) else GoalyMotion.pageEnter(reduceMotion) },
            exitTransition = { if (targetState.destination.isTab()) GoalyMotion.tabExit(reduceMotion) else GoalyMotion.pageExit(reduceMotion) },
            popEnterTransition = { GoalyMotion.tabEnter(reduceMotion) },
            popExitTransition = { GoalyMotion.tabExit(reduceMotion) },
        ) {
            composable<DialRoute> {
                DialScreen(
                    viewModel = viewModel<DialViewModel>(factory = factory),
                    onStartDailyPulse = { navController.navigate(DailyPulseRoute) },
                    onAddCategory = { navController.selectTab(TopTab.GOALS) },
                )
            }
            composable<RitualsRoute> {
                RitualsScreen(viewModel = viewModel<RitualsViewModel>(factory = factory), onStartDailyPulse = { navController.navigate(DailyPulseRoute) })
            }
            composable<ProgressRoute> {
                ProgressScreen(viewModel = viewModel<ProgressViewModel>(factory = factory))
            }
            composable<GoalsRoute> {
                GoalsScreen(
                    viewModel = viewModel<GoalsViewModel>(factory = factory),
                    actions = GoalsActions(
                        onAddCategory = { navController.navigate(CategoryEditorRoute()) },
                        onEditCategory = { navController.navigate(CategoryEditorRoute(it)) },
                        onAddMetric = { navController.navigate(MetricEditorRoute(it)) },
                        onEditMetric = { categoryId, metricId -> navController.navigate(MetricEditorRoute(categoryId, metricId)) },
                        onOpenArchived = { navController.navigate(ArchivedRoute) },
                        onOpenSettings = { navController.navigate(SettingsRoute) },
                    ),
                )
            }
            composable<ArchivedRoute> {
                ArchivedScreen(viewModel = viewModel<ArchivedViewModel>(factory = factory), onBack = navController::popBackStack)
            }
            composable<CategoryEditorRoute> { entry ->
                val route = entry.toRoute<CategoryEditorRoute>()
                CategoryEditorScreen(
                    viewModel = viewModel<CategoryEditorViewModel>(viewModelStoreOwner = entry, factory = factory),
                    onDone = { savedId ->
                        if (route.onboarding && savedId != null) {
                            // The first category completes onboarding; continue straight to its first metric.
                            navController.navigate(MetricEditorRoute(savedId, onboarding = true)) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    },
                )
            }
            composable<MetricEditorRoute> { entry ->
                val route = entry.toRoute<MetricEditorRoute>()
                MetricEditorScreen(
                    viewModel = viewModel<MetricEditorViewModel>(viewModelStoreOwner = entry, factory = factory),
                    onDone = { if (route.onboarding) navController.finishOnboarding() else navController.popBackStack() },
                )
            }
            composable<SettingsRoute> {
                val data = viewModel<DataViewModel>(factory = factory)
                SettingsScreen(
                    viewModel = viewModel<SettingsViewModel>(factory = factory),
                    onBack = navController::popBackStack,
                    extraSections = { snackbar -> DataSection(data, snackbar) },
                )
            }
            composable<OnboardingRoute> {
                OnboardingScreen(
                    viewModel = viewModel<OnboardingViewModel>(factory = factory),
                    onBuild = { navController.navigate(CategoryEditorRoute(onboarding = true)) },
                    onTemplates = { navController.navigate(TemplatePickerRoute) },
                    onFinished = navController::finishOnboarding,
                )
            }
            composable<TemplatePickerRoute> {
                val onboardingEntry = remember(it) { navController.getBackStackEntry(OnboardingRoute) }
                TemplatePickerScreen(
                    viewModel = viewModel<OnboardingViewModel>(viewModelStoreOwner = onboardingEntry, factory = factory),
                    onBack = navController::popBackStack,
                    onFinished = navController::finishOnboarding,
                )
            }
            composable<DailyPulseRoute> { entry ->
                DailyPulseScreen(viewModel = viewModel<DailyPulseViewModel>(viewModelStoreOwner = entry, factory = factory), onExit = { navController.popBackStack() })
            }
        }
    }
}
