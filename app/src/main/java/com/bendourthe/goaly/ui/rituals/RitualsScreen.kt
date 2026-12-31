package com.bendourthe.goaly.ui.rituals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.usecase.PulseReflection
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.GoalyTopBar
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.components.StatusPill
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun RitualsScreen(viewModel: RitualsViewModel, onStartDailyPulse: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val savedMessage = stringResource(R.string.rituals_reflection_saved)
    val failedMessage = stringResource(R.string.goals_save_failed)
    var writing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.reflectionSaved.collect { ok -> snackbar.showSnackbar(if (ok) savedMessage else failedMessage) } }
    val dateFormat = remember { DateTimeFormatter.ofPattern("EEE d MMM") }

    Scaffold(
        topBar = { GoalyTopBar(stringResource(R.string.tab_rituals)) },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GoalyCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pulse_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(if (state.pulseDoneToday) R.string.rituals_daily_today_done else R.string.rituals_daily_today_open),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onStartDailyPulse,
                        shape = GoalyShapes.pill,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface),
                    ) { Text(stringResource(if (state.pulseDoneToday) R.string.rituals_review else R.string.rituals_start)) }
                }
            }
            item { LaterRitual(R.string.rituals_weekly_title, R.string.rituals_weekly_body) }
            item { LaterRitual(R.string.rituals_monthly_title, R.string.rituals_monthly_body) }
            item { LaterRitual(R.string.rituals_quarterly_title, R.string.rituals_quarterly_body) }
            item {
                OutlinedButton(onClick = { writing = true }, shape = GoalyShapes.pill, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.rituals_log_reflection)) }
            }
            item {
                Text(stringResource(R.string.rituals_history).uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
            }
            if (state.history.isEmpty()) {
                item { Text(stringResource(R.string.rituals_history_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(state.history, key = { item -> when (item) { is HistoryItem.Pulse -> "p${item.session.id}"; is HistoryItem.Reflection -> "r${item.log.id}" } }) { item ->
                GoalyCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MonoText(LocalDate.ofEpochDay(item.day).format(dateFormat), style = GoalyType.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        when (item) {
                            is HistoryItem.Pulse -> {
                                Text(stringResource(R.string.rituals_history_pulse), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                MonoText(stringResource(R.string.pulse_summary_xp, item.session.xpAwarded), style = GoalyType.metricSmall)
                            }
                            is HistoryItem.Reflection -> Text(item.log.context.ifBlank { item.log.adjustment }.lineSequence().first(), style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (writing) ReflectionDialog(onDismiss = { writing = false }) { reflection -> writing = false; viewModel.logReflection(reflection) }
}

@Composable
private fun LaterRitual(title: Int, body: Int) {
    GoalyCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        StatusPill(stringResource(R.string.placeholder_arrives_in, "v0.2"), LocalGoalyColors.current.shieldRing)
    }
}

@Composable
private fun ReflectionDialog(onDismiss: () -> Unit, onSave: (PulseReflection) -> Unit) {
    var context by rememberSaveable { mutableStateOf("") }
    var measure by rememberSaveable { mutableStateOf("") }
    var adjustment by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pulse_reflection_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(context, { context = it }, label = { Text(stringResource(R.string.pulse_reflection_context)) })
                OutlinedTextField(measure, { measure = it }, label = { Text(stringResource(R.string.pulse_reflection_measure)) }, singleLine = true)
                OutlinedTextField(adjustment, { adjustment = it }, label = { Text(stringResource(R.string.pulse_reflection_adjustment)) })
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(PulseReflection(context, measure, adjustment)) }, enabled = context.isNotBlank() || measure.isNotBlank() || adjustment.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
