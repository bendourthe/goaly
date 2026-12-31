package com.bendourthe.goaly.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.MetricIssue
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.MilestoneStatus
import com.bendourthe.goaly.domain.model.TargetDirection
import com.bendourthe.goaly.ui.components.Counter
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.components.SegmentedControl
import com.bendourthe.goaly.ui.settings.SwitchRow
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val MAX_TARGET = 99
private const val MILLIS_PER_DAY = 86_400_000L

@Composable
fun MetricEditorScreen(viewModel: MetricEditorViewModel, onDone: (Long?) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalGoalyHaptics.current
    val failed = stringResource(R.string.goals_save_failed)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.Saved -> { haptics.confirm(); onDone(event.id) }
                EditorEvent.Failed -> snackbar.showSnackbar(failed)
            }
        }
    }
    val draft = state.draft
    val errors = if (state.showErrors) state.issues.toSet() else emptySet()

    EditorScaffold(
        title = stringResource(if (state.isNew) R.string.metric_new else R.string.metric_edit),
        isDirty = state.isDirty,
        canSave = state.loaded && !state.saving,
        onSave = viewModel::save,
        onExit = { onDone(null) },
        snackbar = snackbar,
    ) {
        val titleError = errors.firstOrNull { it == MetricIssue.BLANK_TITLE || it == MetricIssue.TITLE_TOO_LONG }
        OutlinedTextField(
            value = draft.title,
            onValueChange = { v -> viewModel.update { it.copy(title = v) } },
            label = { Text(stringResource(R.string.field_title)) },
            singleLine = true,
            isError = titleError != null,
            supportingText = { titleError?.let { Text(stringResource(issueLabel(it))) } },
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldLabel(stringResource(R.string.field_role))
            val roles = MetricRole.entries
            SegmentedControl(roles.map { stringResource(roleLabel(it)) }, roles.indexOf(draft.role), { i -> viewModel.update { it.copy(role = roles[i]) } }, Modifier.fillMaxWidth())
            Text(
                stringResource(if (draft.role == MetricRole.LEADING_INPUT) R.string.role_leading_help else R.string.role_lagging_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        TypePicker(selected = draft.type, locked = state.typeLocked, onSelect = { type -> viewModel.update { it.copy(type = type) } })
        CadencePicker(selected = draft.cadence, onSelect = { cadence -> viewModel.update { it.copy(cadence = cadence) } })

        if (draft.isCountable) CountSection(draft, errors, viewModel)
        when (draft.type) {
            MetricType.SCHEDULED_ACTIVITY -> SlotsSection(draft, state.invalidSlots.takeIf { state.showErrors }.orEmpty(), viewModel)
            MetricType.NUMERIC_TRACKER -> NumericSection(draft, errors, viewModel)
            MetricType.MILESTONE_PROJECT -> MilestoneSection(draft, viewModel)
            else -> Unit
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TypePicker(selected: MetricType, locked: Boolean, onSelect: (MetricType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.field_type))
        GoalyCard(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
            MetricType.entries.forEach { type ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = type == selected, enabled = !locked, role = Role.RadioButton) { onSelect(type) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = type == selected, onClick = null, enabled = !locked || type == selected)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(typeLabel(type)), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(typeHelp(type)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (locked) Text(stringResource(R.string.type_locked), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CadencePicker(selected: Cadence, onSelect: (Cadence) -> Unit) {
    val haptics = LocalGoalyHaptics.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.field_cadence))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Cadence.entries.forEach { cadence ->
                GoalyChip(stringResource(cadenceLabel(cadence)), cadence == selected) { haptics.tick(); onSelect(cadence) }
            }
        }
    }
}

@Composable
private fun GoalyChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = GoalyShapes.pill,
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = LocalGoalyColors.current.hairline),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.inverseSurface,
            selectedLabelColor = MaterialTheme.colorScheme.inverseOnSurface,
        ),
    )
}

@Composable
private fun CountSection(draft: MetricDraft, errors: Set<MetricIssue>, viewModel: MetricEditorViewModel) {
    GoalyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.field_target), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.field_target_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Counter(draft.targetCount, { v -> viewModel.update { it.copy(targetCount = v, floorCount = minOf(it.floorCount, v)) } }, 1..MAX_TARGET)
        }
        Spacer(Modifier.height(12.dp))
        SwitchRow(stringResource(R.string.field_use_floor), stringResource(R.string.field_floor_help), draft.floorEnabled) { on -> viewModel.update { it.copy(floorEnabled = on) } }
        if (draft.floorEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.field_floor), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Counter(draft.floorCount, { v -> viewModel.update { it.copy(floorCount = v) } }, 1..draft.targetCount)
            }
        }
        listOf(MetricIssue.MISSING_TARGET, MetricIssue.FLOOR_OUT_OF_RANGE).filter { it in errors }.forEach {
            Text(stringResource(issueLabel(it)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotsSection(draft: MetricDraft, invalid: Set<Long>, viewModel: MetricEditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FieldLabel(stringResource(R.string.field_slots))
        draft.slots.forEach { slot ->
            var pickTime by remember { mutableStateOf(false) }
            GoalyCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        GoalyChip(stringResource(dayLabel(day)), slot.day == day) { viewModel.updateSlot(slot.key) { it.copy(day = day) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.field_slot_start), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { pickTime = true }) { MonoText(timeText(slot.startMinute), style = GoalyType.metric) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.field_slot_duration), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Counter(slot.durationMinutes, { v -> viewModel.updateSlot(slot.key) { it.copy(durationMinutes = v) } }, 5..720)
                }
                OutlinedTextField(
                    value = slot.location,
                    onValueChange = { v -> viewModel.updateSlot(slot.key) { it.copy(location = v) } },
                    label = { Text(stringResource(R.string.field_slot_location)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.field_slot_flex), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.filter { it != slot.day }.forEach { day ->
                        GoalyChip(stringResource(dayLabel(day)), day in slot.flexDays) {
                            viewModel.updateSlot(slot.key) { it.copy(flexDays = if (day in it.flexDays) it.flexDays - day else it.flexDays + day) }
                        }
                    }
                }
                if (slot.key in invalid) Text(stringResource(R.string.error_slot), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.removeSlot(slot.key) }) { Text(stringResource(R.string.action_remove)) }
            }
            if (pickTime) TimeDialog(slot.startMinute, onDismiss = { pickTime = false }) { minute -> viewModel.updateSlot(slot.key) { it.copy(startMinute = minute) } }
        }
        TextButton(onClick = viewModel::addSlot) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.field_add_slot))
        }
        Text(stringResource(R.string.field_health_connect_later), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(startMinute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val time = rememberTimePickerState(initialHour = startMinute / 60, initialMinute = startMinute % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPick(time.hour * 60 + time.minute); onDismiss() }) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        text = { TimePicker(state = time) },
    )
}

@Composable
private fun NumericSection(draft: MetricDraft, errors: Set<MetricIssue>, viewModel: MetricEditorViewModel) {
    GoalyCard(Modifier.fillMaxWidth()) {
        NumberField(draft.unit, stringResource(R.string.field_unit), KeyboardType.Text) { v -> viewModel.update { it.copy(unit = v) } }
        NumberField(draft.baseline, stringResource(R.string.field_baseline)) { v -> viewModel.update { it.copy(baseline = v) } }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.field_direction), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        val directions = TargetDirection.entries
        SegmentedControl(directions.map { stringResource(directionLabel(it)) }, directions.indexOf(draft.direction), { i -> viewModel.update { it.copy(direction = directions[i]) } }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        NumberField(draft.targetValue, stringResource(R.string.field_target_value)) { v -> viewModel.update { it.copy(targetValue = v) } }
        if (draft.direction == TargetDirection.RANGE) {
            NumberField(draft.targetUpper, stringResource(R.string.field_target_upper)) { v -> viewModel.update { it.copy(targetUpper = v) } }
        }
        SwitchRow(stringResource(R.string.field_rating_scale), "", draft.ratingScale) { on -> viewModel.update { it.copy(ratingScale = on) } }
        listOf(MetricIssue.MISSING_DIRECTION, MetricIssue.RANGE_BOUNDS_INVALID, MetricIssue.SCALE_INVALID).filter { it in errors }.forEach {
            Text(stringResource(issueLabel(it)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun NumberField(value: String, label: String, keyboard: KeyboardType = KeyboardType.Decimal, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MilestoneSection(draft: MetricDraft, viewModel: MetricEditorViewModel) {
    var pickDate by remember { mutableStateOf(false) }
    GoalyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.field_due_date), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { pickDate = true }) {
                Text(draft.dueDay?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) } ?: stringResource(R.string.field_no_due_date))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.field_status), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        val statuses = MilestoneStatus.entries
        SegmentedControl(statuses.map { stringResource(milestoneLabel(it)) }, statuses.indexOf(draft.milestoneStatus), { i -> viewModel.update { it.copy(milestoneStatus = statuses[i]) } }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        FieldLabel(stringResource(R.string.field_tasks))
        draft.tasks.forEach { task ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = task.isDone, onCheckedChange = { viewModel.toggleTaskDone(task.key) })
                OutlinedTextField(
                    value = task.title,
                    onValueChange = { v -> viewModel.updateTask(task.key) { it.copy(title = v) } },
                    placeholder = { Text(stringResource(R.string.field_task_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.removeTask(task.key) }) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_remove))
                }
            }
        }
        TextButton(onClick = viewModel::addTask) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.field_add_task))
        }
    }
    if (pickDate) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = draft.dueDay?.let { it * MILLIS_PER_DAY })
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.update { it.copy(dueDay = dateState.selectedDateMillis?.let { ms -> ms / MILLIS_PER_DAY }) }
                    pickDate = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.update { it.copy(dueDay = null) }; pickDate = false }) { Text(stringResource(R.string.field_no_due_date)) }
            },
        ) { DatePicker(state = dateState) }
    }
}

private fun timeText(minuteOfDay: Int): String =
    "${(minuteOfDay / 60).toString().padStart(2, '0')}:${(minuteOfDay % 60).toString().padStart(2, '0')}"
