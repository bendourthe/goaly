package com.bendourthe.goaly.ui.data

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendourthe.goaly.R
import com.bendourthe.goaly.ui.onboarding.GOALY_FILE_TYPES
import com.bendourthe.goaly.ui.settings.SettingsSection
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Settings "Data" card: export a backup or blueprint, import a blueprint, restore a backup. */
@Composable
fun DataSection(viewModel: DataViewModel, snackbar: SnackbarHostState) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(R.string.data_exported)
    LaunchedEffect(state.exported) {
        if (state.exported) {
            viewModel.dismiss()
            snackbar.showSnackbar(savedMessage)
        }
    }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(includeHistory = true) { context.contentResolver.openOutputStream(uri) }
    }
    val exportBlueprint = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(includeHistory = false) { context.contentResolver.openOutputStream(uri) }
    }
    fun pickThen(action: (ByteArray) -> Unit) = { uri: android.net.Uri? ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) { readUri(context, uri) }
                if (bytes != null) action(bytes) else viewModel.unreadable()
            }
        }
    }
    val importBlueprint = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), pickThen(viewModel::importBlueprint))
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), pickThen(viewModel::requestRestore))
    val today = LocalDate.now()

    SettingsSection(stringResource(R.string.settings_section_data)) {
        DataRow(R.string.data_export_backup, R.string.data_export_backup_body) { exportBackup.launch("goaly-backup-$today.json") }
        Divider()
        DataRow(R.string.data_export_blueprint, R.string.data_export_blueprint_body) { exportBlueprint.launch("goaly-blueprint-$today.json") }
        Divider()
        DataRow(R.string.data_import_blueprint, R.string.data_import_blueprint_body) { importBlueprint.launch(GOALY_FILE_TYPES) }
        Divider()
        DataRow(R.string.data_restore_backup, R.string.data_restore_backup_body) { restoreBackup.launch(GOALY_FILE_TYPES) }
    }
    DataDialogs(state = state.copy(exported = false), onConfirmRestore = viewModel::confirmRestore, onDismiss = viewModel::dismiss)
}

@Composable
private fun DataRow(title: Int, body: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = LocalGoalyColors.current.hairline)
