package com.bendourthe.goaly.ui.dial

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.domain.scoring.DialSegment
import com.bendourthe.goaly.domain.scoring.ScoreStatus
import com.bendourthe.goaly.domain.usecase.DialState
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.components.SegmentedControl
import com.bendourthe.goaly.ui.components.StatusPill
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.accentColor
import java.time.format.DateTimeFormatter

@Composable
fun DialScreen(viewModel: DialViewModel, onStartDailyPulse: () -> Unit, onAddCategory: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val haptics = LocalGoalyHaptics.current
    var sheetCategory by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                is DialMessage.Logged -> {
                    val result = snackbar.showSnackbar(resources.getString(R.string.dial_logged, message.title, message.xp), resources.getString(R.string.action_undo))
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.reject()
                        viewModel.undo(message.logId)
                    }
                }
                DialMessage.Rejected -> { haptics.reject(); snackbar.showSnackbar(resources.getString(R.string.dial_rejected)) }
                DialMessage.FloorFailed -> { haptics.reject(); snackbar.showSnackbar(resources.getString(R.string.dial_floor_failed)) }
            }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val dial = state.dial
            when {
                state.failed -> LoadFailed(viewModel::retryLoad)
                dial == null -> DialCard(emptyList(), 0f, "", false) {}
                else -> DialContent(dial, state.dailyPulseDone, viewModel, onStartDailyPulse, onAddCategory) { sheetCategory = it }
            }
        }
    }

    val dial = state.dial
    val category = sheetCategory
    if (dial != null && category != null) {
        CategorySheet(dial, category, viewModel, onDismiss = { sheetCategory = null })
    }
}

@Composable
private fun DialContent(
    dial: DialState,
    dailyPulseDone: Boolean,
    viewModel: DialViewModel,
    onStartDailyPulse: () -> Unit,
    onAddCategory: () -> Unit,
    onOpenCategory: (Long) -> Unit,
) {
    val haptics = LocalGoalyHaptics.current
    val format = remember { DateTimeFormatter.ofPattern("MMM d") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${dial.window.start.format(format)} - ${dial.window.endInclusive.format(format)}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        MonoText(stringResource(R.string.dial_xp, dial.totalXp), style = GoalyType.metric, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    val floorMode = dial.weekMode == WeekModeType.FLOOR
    DialCard(dial.segments, dial.overall, stringResource(weekStatusLabel(dial.weekStatus)), floorMode, onOpenCategory)

    if (!dial.hasCategories) {
        Text(stringResource(R.string.dial_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onAddCategory, shape = GoalyShapes.pill, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface)) {
            Text(stringResource(R.string.dial_add_category))
        }
        return
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (dial.lastClosedWasShield) {
                Icon(painterResource(R.drawable.ic_shield), contentDescription = stringResource(R.string.dial_shield_last_week), tint = LocalGoalyColors.current.shieldRing, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(pluralStringResource(R.plurals.dial_streak, dial.streak, dial.streak), style = MaterialTheme.typography.titleMedium)
        }
        SegmentedControl(
            options = listOf(stringResource(R.string.dial_mode_target), stringResource(R.string.dial_mode_floor)),
            selectedIndex = if (floorMode) 1 else 0,
            onSelect = { index ->
                val on = index == 1
                if (on) haptics.shieldOn() else haptics.shieldOff()
                viewModel.setFloorMode(on)
            },
            modifier = Modifier.width(180.dp),
        )
    }

    RitualCard(dailyPulseDone, onStartDailyPulse)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.dial_due_today))
        QuickLogRow(dial.dueItems, onLog = viewModel::quickLog)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.dial_this_week))
        GoalyCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp)) {
            dial.segments.forEachIndexed { index, segment ->
                if (index > 0) HorizontalDivider(color = LocalGoalyColors.current.hairline)
                CategoryLine(segment) { onOpenCategory(segment.categoryId) }
            }
        }
    }
}

@Composable
private fun DialCard(segments: List<DialSegment>, overall: Float, statusLabel: String, floorMode: Boolean, onSegmentTap: (Long) -> Unit) {
    GoalyCard(Modifier.fillMaxWidth(), shape = GoalyShapes.xl, contentPadding = PaddingValues(24.dp)) {
        RadialDial(segments, overall, statusLabel, floorMode, onSegmentTap)
    }
}

@Composable
private fun RitualCard(done: Boolean, onStart: () -> Unit) {
    GoalyCard(Modifier.fillMaxWidth(), onClick = onStart) {
        Text(stringResource(R.string.dial_daily_pulse_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (done) R.string.dial_daily_pulse_done else R.string.dial_daily_pulse_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (done) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.dial_weekly_later), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CategoryLine(segment: DialSegment, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(GoalyShapes.pill).background(accentColor(segment.accentKey)))
        Spacer(Modifier.width(12.dp))
        Text(segment.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (segment.isScored) {
            MonoText(stringResource(R.string.goals_week_progress, segment.progress, segment.goal), style = GoalyType.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
        }
        StatusPill(stringResource(statusLabel(segment.status)), statusTint(segment.status))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LoadFailed(onRetry: () -> Unit) {
    GoalyCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.dial_load_failed), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.dial_retry)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySheet(dial: DialState, categoryId: Long, viewModel: DialViewModel, onDismiss: () -> Unit) {
    val segment = dial.segments.firstOrNull { it.categoryId == categoryId } ?: return
    val metrics by produceState(initialValue = emptyList<Metric>(), categoryId, dial) { value = viewModel.metricsOf(categoryId) }
    val scores = dial.score.categories.firstOrNull { it.categoryId == categoryId }?.metrics.orEmpty().associateBy { it.metricId }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(segment.name, style = MaterialTheme.typography.titleLarge)
            metrics.forEach { metric ->
                val score = scores[metric.id]?.takeIf { it.isScored }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(metric.title, style = MaterialTheme.typography.bodyLarge)
                        score?.let { MonoText(stringResource(R.string.sheet_progress, it.visibleProgress, it.goal), style = GoalyType.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (score != null) {
                        if (score.floorProgress > 0) TextButton(onClick = { viewModel.removeLatest(metric) }) { Text(stringResource(R.string.sheet_remove_last)) }
                        TextButton(onClick = { viewModel.quickLog(metric.id, LogKind.COMPLETED) }) { Text(stringResource(R.string.sheet_log)) }
                    }
                }
            }
        }
    }
}

private fun weekStatusLabel(status: WeekStatus): Int = when (status) {
    WeekStatus.TARGET -> R.string.status_target
    WeekStatus.FLOOR_SHIELD -> R.string.status_floor_shield
    WeekStatus.IN_PROGRESS -> R.string.status_in_progress
    WeekStatus.MISSED -> R.string.status_missed
    WeekStatus.EMPTY -> R.string.dial_status_empty
}

@Composable
private fun statusTint(status: ScoreStatus): Color {
    val colors = LocalGoalyColors.current
    return when (status) {
        ScoreStatus.TARGET_MET -> colors.success
        ScoreStatus.FLOOR_MET -> colors.shieldRing
        ScoreStatus.IN_PROGRESS -> MaterialTheme.colorScheme.onSurfaceVariant
        ScoreStatus.MISSED -> MaterialTheme.colorScheme.error
        ScoreStatus.NOT_SCORED -> colors.mutedGrid
    }
}
