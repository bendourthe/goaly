package com.bendourthe.goaly.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.fakes.FakeSettingsRepository
import com.bendourthe.goaly.fakes.RecordingHaptics
import com.bendourthe.goaly.fakes.TestAppGraph
import com.bendourthe.goaly.ui.navigation.GoalyNavHost
import com.bendourthe.goaly.ui.theme.GoalyTheme
import com.bendourthe.goaly.ui.theme.LocalGoalyHaptics
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationShellTest {

    @get:Rule
    val compose = createComposeRule()

    private val app = TestAppGraph()
    private val haptics = RecordingHaptics()

    @After
    fun tearDown() = app.graph.db.close()

    @Test
    fun eachTabShowsItsPlaceholderAndSettingsSwitchesTheme() {
        compose.setContent {
            GoalyTheme(ThemeMode.DARK) {
                CompositionLocalProvider(LocalGoalyHaptics provides haptics) {
                    GoalyNavHost(factory = app.viewModelFactory())
                }
            }
        }

        compose.onNodeWithText("Add a category").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Rituals").performClick()
        compose.onNodeWithText("Weekly Telemetry").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Progress").performClick()
        compose.onNodeWithText("The long view").assertIsDisplayed()
        compose.onNodeWithText("Goals").performClick()
        compose.onNodeWithText("No categories yet").assertIsDisplayed()

        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.waitForIdle()

        assertEquals(ThemeMode.DARK, (app.settingsRepository as FakeSettingsRepository).state.value.themeMode)
        assertEquals(listOf("tick"), haptics.calls)
    }
}
