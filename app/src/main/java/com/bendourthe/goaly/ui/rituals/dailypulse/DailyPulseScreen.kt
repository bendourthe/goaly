package com.bendourthe.goaly.ui.rituals.dailypulse

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.usecase.PulseHabit
import com.bendourthe.goaly.domain.usecase.PulseReflection
import com.bendourthe.goaly.domain.usecase.PulseSession
import com.bendourthe.goaly.domain.usecase.SessionAnswer
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.components.SegmentedControl
import com.bendourthe.goaly.ui.rituals.wizard.RitualStep
import com.bendourthe.goaly.ui.rituals.wizard.RitualWizardScaffold
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.LocalReduceMotion
import com.bendourthe.goaly.ui.theme.accentColor

@Composable
fun DailyPulseScreen(viewModel: DailyPulseViewModel, onExit: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalGoalyHaptics.current
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val requestLeave = { if (state.summary == null && state.hasAnswers) confirmLeave = true else onExit() }
    LaunchedEffect(state.summary) { if (state.summary != null) haptics.confirm() }

    val titles = mapOf(
        PulseStep.SESSIONS to stringResource(R.string.pulse_sessions_title),
        PulseStep.HABITS to stringResource(R.string.pulse_habits_title),
        PulseStep.REFLECTION to stringResource(R.string.pulse_reflection_title),
        PulseStep.SUMMARY to stringResource(R.string.pulse_summary_title),
    )
    val isLast = state.index == state.steps.lastIndex
    RitualWizardScaffold(
        title = stringResource(R.string.pulse_title),
        steps = state.steps.map { RitualStep(it, titles.getValue(it)) },
        currentIndex = state.index,
        primaryLabel = stringResource(
            when {
                state.summary != null -> R.string.pulse_done
                state.failed -> R.string.pulse_retry
                isLast -> R.string.pulse_finish
                else -> R.string.pulse_next
            },
        ),
        primaryEnabled = !state.loading && !state.saving,
        onPrimary = { if (state.summary != null) onExit() else viewModel.next() },
        onBack = { if (!viewModel.back()) requestLeave() },
        onClose = requestLeave,
    ) { step ->
        val plan = state.plan ?: return@RitualWizardScaffold
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titles.getValue(step.key), style = MaterialTheme.typography.headlineSmall)
            when (step.key) {
                PulseStep.SESSIONS -> {
                    Hint(stringResource(R.string.pulse_sessions_body))
                    plan.sessions.forEach { session -> SessionCard(session, state.sessions[session.metric.id]) { viewModel.answer(session.metric.id, it) } }
                    Hint(stringResource(R.string.pulse_swap_later))
                }
                PulseStep.HABITS -> {
                    Hint(stringResource(R.string.pulse_habits_body))
                    HabitChips(plan.habits, state.habitWins, viewModel::toggleHabit)
                }
                PulseStep.REFLECTION -> {
                    Hint(stringResource(R.string.pulse_reflection_body))
                    ReflectionFields(state.reflection, viewModel::setReflection)
                    if (state.failed) Text(stringResource(R.string.pulse_save_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                PulseStep.SUMMARY -> state.summary?.let { Summary(it.xpEarned, it.pulseXpAwarded) }
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.pulse_discard_title)) },
            text = { Text(stringResource(R.string.pulse_discard_body)) },
            confirmButton = { TextButton(onClick = { confirmLeave = false; onExit() }) { Text(stringResource(R.string.pulse_leave)) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SessionCard(session: PulseSession, answer: SessionAnswer?, onAnswer: (SessionAnswer) -> Unit) {
    GoalyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(session.metric.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            MonoText("%02d:%02d".format(session.startMinute / 60, session.startMinute % 60), style = GoalyType.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        if (session.loggedElsewhere) {
            Hint(stringResource(R.string.pulse_logged_elsewhere))
        } else {
            val answers = SessionAnswer.entries
            SegmentedControl(
                options = listOf(stringResource(R.string.pulse_answer_done), stringResource(R.string.pulse_answer_minimum), stringResource(R.string.pulse_answer_not_today)),
                selectedIndex = answer?.let(answers::indexOf) ?: -1,
                onSelect = { onAnswer(answers[it]) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitChips(habits: List<PulseHabit>, wins: Set<Long>, onToggle: (Long) -> Unit) {
    val haptics = LocalGoalyHaptics.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        habits.forEach { habit ->
            val selected = habit.loggedElsewhere || habit.metric.id in wins
            Row(
                modifier = Modifier
                    .clip(GoalyShapes.pill)
                    .background(if (selected) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, LocalGoalyColors.current.hairline, GoalyShapes.pill)
                    .toggleable(value = selected, enabled = !habit.loggedElsewhere, role = Role.Checkbox) { haptics.tick(); onToggle(habit.metric.id) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    habit.metric.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ReflectionFields(reflection: PulseReflection, onChange: (PulseReflection) -> Unit) {
    OutlinedTextField(reflection.context, { onChange(reflection.copy(context = it)) }, label = { Text(stringResource(R.string.pulse_reflection_context)) }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(reflection.measure, { onChange(reflection.copy(measure = it)) }, label = { Text(stringResource(R.string.pulse_reflection_measure)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(reflection.adjustment, { onChange(reflection.copy(adjustment = it)) }, label = { Text(stringResource(R.string.pulse_reflection_adjustment)) }, modifier = Modifier.fillMaxWidth())
}

/** XP counts up and a ring pulses once (skipped when animations are off). */
@Composable
private fun Summary(xp: Int, pulseXpAwarded: Boolean) {
    val reduceMotion = LocalReduceMotion.current
    var target by remember { mutableIntStateOf(if (reduceMotion) xp else 0) }
    val shown by animateIntAsState(target, tween(if (reduceMotion) 0 else 900), label = "xp")
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(xp) {
        target = xp
        if (!reduceMotion) {
            pulse.animateTo(1.04f, tween(180))
            pulse.animateTo(1f, tween(260))
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .scale(pulse.value)
                .border(14.dp, accentColor(com.bendourthe.goaly.domain.model.AccentKey.SAGE_EMERALD), GoalyShapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            MonoText(stringResource(R.string.pulse_summary_xp, shown), style = GoalyType.metric)
        }
        if (!pulseXpAwarded) Hint(stringResource(R.string.pulse_summary_repeat))
        Spacer(Modifier.width(1.dp))
    }
}
