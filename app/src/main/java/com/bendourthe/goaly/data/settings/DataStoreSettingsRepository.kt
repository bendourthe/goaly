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
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

/**
 * User preferences in a Preferences DataStore named `settings` (backed up with the database).
 * A corrupt file is replaced with defaults; a read error emits defaults.
 *
 * @param isWeekStartLocked reports whether history exists (an activity log or a closed week), which
 *   locks week start so stored week keys stay aligned with it.
 * @param defaultWeekStart the week start used until the user picks one (the device locale's).
 */
class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val isWeekStartLocked: suspend () -> Boolean,
    private val defaultWeekStart: WeekStart = WeekStart.MONDAY,
) : SettingsRepository {

    override val settings: Flow<Settings> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            Settings(
                themeMode = ThemeMode.fromId(prefs[THEME_MODE]),
                onboardingComplete = prefs[ONBOARDING_COMPLETE] ?: false,
                weekStart = prefs[WEEK_START]?.let(WeekStart::fromId) ?: defaultWeekStart,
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
        dataStore.edit { prefs ->
            prefs[ONBOARDING_COMPLETE] = complete
            // Freeze the effective week start, so a later locale change cannot move week keys.
            if (complete && prefs[WEEK_START] == null) prefs[WEEK_START] = defaultWeekStart.id
        }
    }

    override suspend fun setWeekStart(weekStart: WeekStart, fromRestore: Boolean): Result<Unit> {
        if (!fromRestore && isWeekStartLocked()) return Result.failure(WeekStartLocked())
        dataStore.edit { it[WEEK_START] = weekStart.id }
        return Result.success(Unit)
    }

    companion object {
        const val FILE_NAME = "settings"

        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        private val WEEK_START = stringPreferencesKey("week_start")
        private val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

        /** The first day of the week for [locale]: Sunday where the locale says so, otherwise Monday. */
        fun weekStartFor(locale: Locale): WeekStart =
            if (WeekFields.of(locale).firstDayOfWeek == DayOfWeek.SUNDAY) WeekStart.SUNDAY else WeekStart.MONDAY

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
