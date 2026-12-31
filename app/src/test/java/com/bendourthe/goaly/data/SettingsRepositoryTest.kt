package com.bendourthe.goaly.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bendourthe.goaly.data.settings.DataStoreSettingsRepository
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.repository.WeekStartLocked
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun repository(
        scope: CoroutineScope,
        file: File = File(folder.root, "settings.preferences_pb"),
        hasActivity: Boolean = false,
        defaultWeekStart: WeekStart = WeekStart.MONDAY,
        dataStore: DataStore<Preferences> = dataStore(scope, file),
    ) = DataStoreSettingsRepository(
        dataStore = dataStore,
        isWeekStartLocked = { hasActivity },
        defaultWeekStart = defaultWeekStart,
    )

    private fun dataStore(scope: CoroutineScope, file: File) = PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = { file.absolutePath.toPath() },
    )

    private fun TestScope.dataStoreScope(): CoroutineScope = backgroundScope

    @Test
    fun defaultsAreReturnedWhenNothingIsStored() = runTest {
        assertEquals(Settings(), repository(dataStoreScope()).settings.first())
    }

    // One write per test: on Windows JVM runs, DataStore cannot replace an existing file it just
    // wrote (the OS refuses the rename), while Android and Linux CI allow it. Each setter still
    // round-trips through the real DataStore file.

    @Test
    fun themeModeRoundTrips() = runTest {
        val repository = repository(dataStoreScope())
        repository.setThemeMode(ThemeMode.LIGHT)
        assertEquals(Settings(themeMode = ThemeMode.LIGHT), repository.settings.first())
    }

    @Test
    fun hapticsFlagRoundTrips() = runTest {
        val repository = repository(dataStoreScope())
        repository.setHapticsEnabled(false)
        assertEquals(Settings(hapticsEnabled = false), repository.settings.first())
    }

    @Test
    fun onboardingFlagRoundTrips() = runTest {
        val repository = repository(dataStoreScope())
        repository.setOnboardingComplete(true)
        assertEquals(Settings(onboardingComplete = true), repository.settings.first())
    }

    @Test
    fun weekStartRoundTripsWhileNoActivityExists() = runTest {
        val repository = repository(dataStoreScope())
        assertTrue(repository.setWeekStart(WeekStart.SUNDAY).isSuccess)
        assertEquals(Settings(weekStart = WeekStart.SUNDAY), repository.settings.first())
    }

    @Test
    fun corruptFileIsReplacedWithDefaults() = runTest {
        val file = folder.newFile("corrupt.preferences_pb").apply { writeBytes(byteArrayOf(0x7F, 0x00, 0x13, 0x37, 0x42)) }

        assertEquals(Settings(), repository(dataStoreScope(), file = file).settings.first())
    }

    @Test
    fun weekStartIsLockedOnceActivityExists() = runTest {
        val repository = repository(dataStoreScope(), hasActivity = true)

        val result = repository.setWeekStart(WeekStart.SUNDAY)

        assertTrue(result.exceptionOrNull() is WeekStartLocked)
        assertEquals(WeekStart.MONDAY, repository.settings.first().weekStart)
    }

    @Test
    fun unsetWeekStartReadsAsTheLocaleDefault() = runTest {
        val repository = repository(dataStoreScope(), defaultWeekStart = WeekStart.SUNDAY)

        assertEquals(WeekStart.SUNDAY, repository.settings.first().weekStart)
    }

    @Test
    fun finishingOnboardingFreezesTheEffectiveWeekStart() = runTest {
        val store = dataStore(dataStoreScope(), File(folder.root, "freeze.preferences_pb"))
        val repository = repository(dataStoreScope(), defaultWeekStart = WeekStart.SUNDAY, dataStore = store)

        repository.setOnboardingComplete(true)

        assertEquals("SUNDAY", store.data.first()[stringPreferencesKey("week_start")])
    }

    @Test
    fun localeWeekStartFollowsTheLocale() {
        assertEquals(WeekStart.SUNDAY, DataStoreSettingsRepository.weekStartFor(Locale.US))
        assertEquals(WeekStart.MONDAY, DataStoreSettingsRepository.weekStartFor(Locale.FRANCE))
    }

    @Test
    fun restoreMayStillSetWeekStartWhenActivityExists() = runTest {
        val repository = repository(dataStoreScope(), hasActivity = true)

        assertTrue(repository.setWeekStart(WeekStart.SUNDAY, fromRestore = true).isSuccess)
        assertEquals(WeekStart.SUNDAY, repository.settings.first().weekStart)
    }
}
