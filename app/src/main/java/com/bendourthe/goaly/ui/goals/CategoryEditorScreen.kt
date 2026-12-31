package com.bendourthe.goaly.ui.goals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.ui.components.AccentSwatchPicker
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.GoalyTopBar
import com.bendourthe.goaly.ui.components.IconPicker
import com.bendourthe.goaly.ui.theme.CategoryIcons
import com.bendourthe.goaly.ui.theme.GoalyShapes
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import com.bendourthe.goaly.ui.theme.accentColor

/**
 * Full-screen editor frame: a Save action, and a discard confirmation when leaving with unsaved
 * changes through the back arrow or the system back gesture.
 */
@Composable
internal fun EditorScaffold(
    title: String,
    isDirty: Boolean,
    canSave: Boolean,
    onSave: () -> Unit,
    onExit: () -> Unit,
    snackbar: SnackbarHostState,
    content: @Composable ColumnScope.() -> Unit,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val requestExit = { if (isDirty) confirmDiscard = true else onExit() }
    BackHandler(onBack = requestExit)
    Scaffold(
        topBar = {
            GoalyTopBar(title, onBack = requestExit) {
                TextButton(onClick = onSave, enabled = canSave) { Text(stringResource(R.string.action_save)) }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; onExit() }) { Text(stringResource(R.string.action_discard)) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun CategoryEditorScreen(viewModel: CategoryEditorViewModel, onDone: (Long?) -> Unit) {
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
    EditorScaffold(
        title = stringResource(if (state.isNew) R.string.category_new else R.string.category_edit),
        isDirty = state.isDirty,
        canSave = state.loaded && !state.saving,
        onSave = viewModel::save,
        onExit = { onDone(null) },
        snackbar = snackbar,
    ) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = viewModel::setName,
            label = { Text(stringResource(R.string.field_name)) },
            singleLine = true,
            isError = state.showErrors && state.nameError,
            supportingText = { if (state.showErrors && state.nameError) Text(stringResource(R.string.error_name_required)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.description,
            onValueChange = viewModel::setDescription,
            label = { Text(stringResource(R.string.field_description)) },
            modifier = Modifier.fillMaxWidth(),
        )
        CategoryPreview(name = draft.name.ifBlank { stringResource(R.string.field_name) }, iconKey = draft.iconKey, accent = draft.accentKey)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FieldLabel(stringResource(R.string.field_icon))
            IconPicker(selected = draft.iconKey, accent = draft.accentKey, onSelect = viewModel::setIcon)
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FieldLabel(stringResource(R.string.field_accent))
            AccentSwatchPicker(selected = draft.accentKey, onSelect = viewModel::setAccent)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CategoryPreview(name: String, iconKey: String, accent: com.bendourthe.goaly.domain.model.AccentKey) {
    val color = accentColor(accent)
    GoalyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(36.dp).clip(GoalyShapes.pill).background(color))
            Spacer(Modifier.width(12.dp))
            Icon(painterResource(CategoryIcons.drawable(iconKey)), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(name, style = MaterialTheme.typography.titleMedium)
        }
    }
}
