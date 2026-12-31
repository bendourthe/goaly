package com.bendourthe.goaly.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.ui.components.GoalyCard
import com.bendourthe.goaly.ui.components.GoalyTopBar
import com.bendourthe.goaly.ui.components.SegmentedControl
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics

/**
 * App settings: theme, haptics, week start, and the Data section (export, import, restore)
 * supplied through [extraSections].
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    extraSections: @Composable ColumnScope.(SnackbarHostState) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val weekStartLockedMessage = stringResource(R.string.settings_week_start_locked)
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                SettingsMessage.WEEK_START_LOCKED -> snackbar.showSnackbar(weekStartLockedMessage)
            }
        }
    }
    Scaffold(
        topBar = { GoalyTopBar(stringResource(R.string.settings_title), onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSection(stringResource(R.string.settings_section_appearance)) {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                val modes = ThemeMode.entries
                SegmentedControl(
                    options = listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                    selectedIndex = modes.indexOf(state.settings.themeMode),
                    onSelect = { viewModel.setThemeMode(modes[it]) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SettingsSection(stringResource(R.string.settings_section_feel)) {
                SwitchRow(
                    title = stringResource(R.string.settings_haptics),
                    body = stringResource(R.string.settings_haptics_body),
                    checked = state.settings.hapticsEnabled,
                    onCheckedChange = viewModel::setHapticsEnabled,
                )
            }
            SettingsSection(stringResource(R.string.settings_section_week)) {
                Text(stringResource(R.string.settings_week_start), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                val starts = WeekStart.entries
                SegmentedControl(
                    options = listOf(stringResource(R.string.week_start_monday), stringResource(R.string.week_start_sunday)),
                    selectedIndex = starts.indexOf(state.settings.weekStart),
                    onSelect = { viewModel.setWeekStart(starts[it]) },
                    enabled = !state.weekStartLocked,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.weekStartLocked) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.settings_week_start_locked), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            extraSections(snackbar)
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** lumifold SettingsSectionCard pattern: a label above a hairline card. */
@Composable
fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        GoalyCard(Modifier.fillMaxWidth(), content = content)
    }
}

/** A full-row toggle (lumifold SwitchRow pattern). */
@Composable
fun SwitchRow(title: String, body: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val haptics = LocalGoalyHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch) { haptics.tick(); onCheckedChange(it) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    }
}
