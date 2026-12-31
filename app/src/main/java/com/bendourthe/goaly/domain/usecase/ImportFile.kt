package com.bendourthe.goaly.domain.usecase

import com.bendourthe.goaly.domain.model.BackupPreview
import com.bendourthe.goaly.domain.model.BlueprintException
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.ImportReport
import com.bendourthe.goaly.domain.repository.BackupRepository
import com.bendourthe.goaly.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

sealed interface ImportOutcome {
    data class Imported(val report: ImportReport) : ImportOutcome

    /** A backup: restoring replaces everything, so the user must confirm with these counts first. */
    data class NeedsConfirmation(val preview: BackupPreview, val bytes: ByteArray) : ImportOutcome {
        override fun equals(other: Any?): Boolean = other is NeedsConfirmation && other.preview == preview && other.bytes.contentEquals(bytes)
        override fun hashCode(): Int = 31 * preview.hashCode() + bytes.contentHashCode()
    }

    data class Problem(val problem: BlueprintProblem) : ImportOutcome
}

/**
 * Opens Goaly files for onboarding, Settings, and the share sheet. Backups need confirmation;
 * blueprints import additively. Any successful import that adds categories marks onboarding
 * complete, so a user who imports from the share sheet lands on their goals.
 */
class ImportFile(
    private val backup: BackupRepository,
    private val settings: SettingsRepository,
    private val io: CoroutineDispatcher,
) {
    /** Detects the format: a backup asks for confirmation, a blueprint imports right away. */
    suspend fun open(bytes: ByteArray): ImportOutcome {
        val preview = withContext(io) { backup.previewBackup(bytes.inputStream()) }
        return preview.fold(
            onSuccess = { ImportOutcome.NeedsConfirmation(it, bytes) },
            onFailure = { error ->
                if ((error as? BlueprintException)?.problem == BlueprintProblem.NOT_A_BACKUP) importBlueprint(bytes) else problemOf(error)
            },
        )
    }

    suspend fun importBlueprint(bytes: ByteArray): ImportOutcome =
        withContext(io) { backup.importBlueprint(bytes.inputStream()) }.fold(onSuccess = { finish(it) }, onFailure = ::problemOf)

    suspend fun preview(bytes: ByteArray): ImportOutcome =
        withContext(io) { backup.previewBackup(bytes.inputStream()) }.fold(onSuccess = { ImportOutcome.NeedsConfirmation(it, bytes) }, onFailure = ::problemOf)

    suspend fun restore(bytes: ByteArray): ImportOutcome =
        withContext(io) { backup.restoreBackup(bytes.inputStream(), confirmReplace = true) }.fold(onSuccess = { finish(it) }, onFailure = ::problemOf)

    private suspend fun finish(report: ImportReport): ImportOutcome {
        if (report.categoriesAdded > 0) settings.setOnboardingComplete(true)
        return ImportOutcome.Imported(report)
    }

    private fun problemOf(error: Throwable): ImportOutcome =
        ImportOutcome.Problem((error as? BlueprintException)?.problem ?: BlueprintProblem.WRITE_FAILED)
}
