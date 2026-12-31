package com.bendourthe.goaly.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.bendourthe.goaly.R
import kotlinx.serialization.Serializable

// Type-safe destinations (MileStone pattern).

@Serializable data object DialRoute

@Serializable data object RitualsRoute

@Serializable data object ProgressRoute

@Serializable data object GoalsRoute

@Serializable data object SettingsRoute

@Serializable data object OnboardingRoute

@Serializable data object TemplatePickerRoute

@Serializable data object ArchivedRoute

@Serializable data object DailyPulseRoute

@Serializable data class CategoryEditorRoute(val categoryId: Long? = null, val onboarding: Boolean = false)

@Serializable data class MetricEditorRoute(val categoryId: Long, val metricId: Long? = null, val onboarding: Boolean = false)

/** The four bottom tabs, in order. */
enum class TopTab(
    val route: Any,
    @StringRes val label: Int,
    @DrawableRes val iconFilled: Int,
    @DrawableRes val iconOutlined: Int,
) {
    DIAL(DialRoute, R.string.tab_dial, R.drawable.ic_nav_dial_filled, R.drawable.ic_nav_dial_outlined),
    RITUALS(RitualsRoute, R.string.tab_rituals, R.drawable.ic_nav_rituals_filled, R.drawable.ic_nav_rituals_outlined),
    PROGRESS(ProgressRoute, R.string.tab_progress, R.drawable.ic_nav_progress_filled, R.drawable.ic_nav_progress_outlined),
    GOALS(GoalsRoute, R.string.tab_goals, R.drawable.ic_nav_goals_filled, R.drawable.ic_nav_goals_outlined),
}
