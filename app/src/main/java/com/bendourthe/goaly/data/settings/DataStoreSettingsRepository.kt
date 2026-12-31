package com.bendourthe.goaly.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.repository.SettingsRepository
import com.bendourthe.goaly.domain.repository.WeekStartLocked
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

/**
 * User preferences in a Preferences DataStore named `settings` (backed up with the database).
 * A corrupt file is replaced with defaults; a read error emits defaults.
 *
 * @param hasAnyActivity reports whether any activity log exists, which locks week start.
 */
class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val hasAnyActivity: suspend () -> Boolean,
) : SettingsRepository {

    override val settings: Flow<Settings> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            Settings(
                themeMode = ThemeMode.fromId(prefs[THEME_MODE]),
                onboardingComplete = prefs[ONBOARDING_COMPLETE] ?: false,
                weekStart = WeekStart.fromId(prefs[WEEK_START]),
                hapticsEnabled = prefs[HAPTICS_ENABLED] ?: true,
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.id }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[HAPTICS_ENABLED] = enabled }
    }

    override suspend fun setOnboardingComplete(complete: Boolean) {
        dataStore.edit { it[ONBOARDING_COMPLETE] = complete }
    }

    override suspend fun setWeekStart(weekStart: WeekStart, fromRestore: Boolean): Result<Unit> {
        if (!fromRestore && hasAnyActivity()) return Result.failure(WeekStartLocked())
        dataStore.edit { it[WEEK_START] = weekStart.id }
        return Result.success(Unit)
    }

    companion object {
        const val FILE_NAME = "settings"

        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        private val WEEK_START = stringPreferencesKey("week_start")
        private val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

        /**
         * Creates the app's single settings DataStore (one instance per file per process). Okio storage
         * replaces the file with an atomic move, which also works on Windows JVM test runs.
         */
        fun createDataStore(context: Context): DataStore<Preferences> = PreferenceDataStoreFactory.createWithPath(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { context.preferencesDataStoreFile(FILE_NAME).absolutePath.toPath() },
        )
    }
}
