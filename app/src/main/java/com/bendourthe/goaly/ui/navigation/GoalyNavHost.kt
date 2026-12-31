package com.bendourthe.goaly.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.bendourthe.goaly.R
import com.bendourthe.goaly.ui.components.GoalyTopBar
import com.bendourthe.goaly.ui.components.PlaceholderPanel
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
import com.bendourthe.goaly.ui.settings.SettingsScreen
import com.bendourthe.goaly.ui.settings.SettingsViewModel
import com.bendourthe.goaly.ui.theme.GoalyMotion
import com.bendourthe.goaly.ui.theme.LocalReduceMotion

/** Leaves onboarding for the Dial and clears the back stack so Back does not return to it. */
private fun NavHostController.finishOnboarding() {
    navigate(DialRoute) { popUpTo(graph.id) { inclusive = true } }
}

private fun NavHostController.selectTab(tab: TopTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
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
            enterTransition = { GoalyMotion.pageEnter(reduceMotion) },
            exitTransition = { GoalyMotion.pageExit(reduceMotion) },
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
                TabPlaceholder(R.drawable.ic_nav_rituals_outlined, R.string.tab_rituals, R.string.placeholder_rituals_title, R.string.placeholder_rituals_body, "v0.2")
            }
            composable<ProgressRoute> {
                TabPlaceholder(R.drawable.ic_nav_progress_outlined, R.string.tab_progress, R.string.placeholder_progress_title, R.string.placeholder_progress_body, "v0.4")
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
            composable<DailyPulseRoute> {
                Column(Modifier.fillMaxSize()) {
                    GoalyTopBar(stringResource(R.string.placeholder_daily_pulse_title), onBack = navController::popBackStack)
                    PlaceholderPanel(R.drawable.ic_nav_rituals_outlined, stringResource(R.string.placeholder_daily_pulse_title), stringResource(R.string.placeholder_daily_pulse_body), "v0.1", Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TabPlaceholder(
    @DrawableRes icon: Int,
    titleRes: Int,
    panelTitle: Int,
    panelBody: Int,
    release: String,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        GoalyTopBar(stringResource(titleRes), actions = actions)
        Box(Modifier.padding(16.dp)) {
            PlaceholderPanel(icon, stringResource(panelTitle), stringResource(panelBody), release)
        }
    }
}
