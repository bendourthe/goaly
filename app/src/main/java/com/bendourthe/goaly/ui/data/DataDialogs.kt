package com.bendourthe.goaly.ui.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.SkipReason
import java.io.IOException

/** The largest file read from a content URI; the codec refuses anything over 5 MB anyway. */
private const val MAX_READ_BYTES = 6_000_000

/** Reads a picked or shared file, or null when it cannot be opened or is too large. Call off the main thread. */
fun readUri(context: Context, uri: Uri): ByteArray? = try {
    context.contentResolver.openInputStream(uri)?.use { input ->
        // A bounded manual read: InputStream.readNBytes needs API 33 on Android, and minSdk is 28.
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        var tooLarge = false
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_READ_BYTES) {
                tooLarge = true
                break
            }
            out.write(buffer, 0, read)
        }
        if (tooLarge) null else out.toByteArray()
    }
} catch (e: IOException) {
    null
} catch (e: SecurityException) {
    null
}

@StringRes
fun problemMessage(problem: BlueprintProblem): Int = when (problem) {
    BlueprintProblem.NOT_GOALY -> R.string.problem_not_goaly
    BlueprintProblem.TOO_LARGE -> R.string.problem_too_large
    BlueprintProblem.NEWER_VERSION -> R.string.problem_newer_version
    BlueprintProblem.NOT_A_BACKUP -> R.string.problem_not_a_backup
    BlueprintProblem.CONFIRMATION_REQUIRED, BlueprintProblem.WRITE_FAILED -> R.string.problem_write_failed
}

@StringRes
private fun skipReason(reason: SkipReason): Int = when (reason) {
    SkipReason.UNKNOWN_TYPE -> R.string.skip_unknown_type
    SkipReason.UNKNOWN_ROLE -> R.string.skip_unknown_role
    SkipReason.UNKNOWN_CADENCE -> R.string.skip_unknown_cadence
    SkipReason.UNKNOWN_DIRECTION -> R.string.skip_unknown_direction
    SkipReason.INVALID_SETTINGS -> R.string.skip_invalid_settings
    SkipReason.MISSING_REFERENCE -> R.string.skip_missing_reference
    SkipReason.INVALID_DATE -> R.string.skip_invalid_date
    SkipReason.CATEGORY_LIMIT -> R.string.skip_category_limit
    SkipReason.METRIC_LIMIT -> R.string.skip_metric_limit
}

/** The report lists at most this many skipped entries; the rest are counted. */
private const val MAX_SKIPPED_SHOWN = 12

/** Shows the pending restore, the import report, or a problem, whichever [state] holds. */
@Composable
fun DataDialogs(state: DataUiState, onConfirmRestore: () -> Unit, onDismiss: () -> Unit) {
    state.pendingRestore?.let { pending ->
        val p = pending.preview
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.data_restore_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.data_restore_body, p.categories, p.metrics, p.activityLogs, p.existingCategories, p.existingActivityLogs))
                    if (p.unrestorable > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.data_restore_unrestorable, p.unrestorable), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onConfirmRestore) { Text(stringResource(R.string.data_restore_confirm), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    state.report?.let { report ->
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.report_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.report_added, report.categoriesAdded, report.metricsAdded))
                    if (report.skipped.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.report_skipped_header), style = MaterialTheme.typography.labelLarge)
                        report.skipped.take(MAX_SKIPPED_SHOWN).forEach { Text(stringResource(R.string.report_skipped_item, it.title, stringResource(skipReason(it.reason))), style = MaterialTheme.typography.bodySmall) }
                        if (report.skipped.size > MAX_SKIPPED_SHOWN) {
                            Text(stringResource(R.string.report_skipped_more, report.skipped.size - MAX_SKIPPED_SHOWN), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    report.settingsError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.report_settings_error), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
        )
    }
    state.problem?.let { problem ->
        AlertDialog(
            onDismissRequest = onDismiss,
            text = { Text(stringResource(problemMessage(problem))) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}
