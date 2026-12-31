package com.bendourthe.goaly.ui.rituals.wizard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bendourthe.goaly.R
import com.bendourthe.goaly.ui.components.GoalyTopBar
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.components.StepProgressBar
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.LocalReduceMotion

/** One card of a ritual. */
data class RitualStep(val key: String, val title: String)

/**
 * The shared ritual frame (Daily Pulse now; weekly, monthly, and quarterly rituals in v0.2): a
 * step count in mono, an animated step bar, one card per step in a pager the user cannot swipe
 * past, and a primary button. Each step change fires a step tick.
 */
@Composable
fun RitualWizardScaffold(
    title: String,
    steps: List<RitualStep>,
    currentIndex: Int,
    primaryLabel: String,
    primaryEnabled: Boolean,
    onPrimary: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    content: @Composable (RitualStep) -> Unit,
) {
    val haptics = LocalGoalyHaptics.current
    val reduceMotion = LocalReduceMotion.current
    val pager = rememberPagerState { steps.size }
    LaunchedEffect(currentIndex, steps.size) {
        if (steps.isEmpty()) return@LaunchedEffect
        val target = currentIndex.coerceIn(0, steps.lastIndex)
        if (pager.currentPage != target) {
            haptics.stepTick()
            if (reduceMotion) pager.scrollToPage(target) else pager.animateScrollToPage(target)
        }
    }
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            GoalyTopBar(title) {
                if (steps.isNotEmpty()) MonoText(stringResource(R.string.pulse_step_count, currentIndex + 1, steps.size), style = GoalyType.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_close)) }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            StepProgressBar(current = currentIndex + 1, total = steps.size, modifier = Modifier.padding(horizontal = 16.dp))
            HorizontalPager(state = pager, userScrollEnabled = false, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                Box(Modifier.fillMaxSize().padding(16.dp)) { steps.getOrNull(page)?.let { content(it) } }
            }
            Button(
                onClick = onPrimary,
                enabled = primaryEnabled,
                shape = GoalyShapes.pill,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            ) { Text(primaryLabel) }
        }
    }
}
