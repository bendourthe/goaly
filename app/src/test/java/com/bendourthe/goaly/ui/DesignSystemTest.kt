package com.bendourthe.goaly.ui

import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.CategoryIconKeys
import com.bendourthe.goaly.ui.theme.AccentPalette
import com.bendourthe.goaly.ui.theme.GoalyDarkColors
import com.bendourthe.goaly.ui.theme.GoalyLightColors
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers AccentPaletteTest and StringsCopyTest from the plan. */
class DesignSystemTest {

    private fun argb(color: androidx.compose.ui.graphics.Color): Long = (color.value shr 32).toLong()

    @Test
    fun everyAccentHasDistinctDarkAndLightValues() {
        AccentKey.entries.forEach { key ->
            val accent = AccentPalette.accent(key)
            assertNotEquals("$key needs separate dark and light values", accent.dark, accent.light)
        }
        assertEquals(8, AccentKey.entries.map { AccentPalette.color(it, isDark = true) }.distinct().size)
    }

    @Test
    fun accentValuesMatchTheSpec() {
        assertEquals(0xFFE08A3CL, argb(AccentPalette.color(AccentKey.BURNT_AMBER, isDark = true)))
        assertEquals(0xFF2E7878L, argb(AccentPalette.color(AccentKey.DEEP_TEAL, isDark = false)))
    }

    @Test
    fun canvasAndCardTokensMatchTheSpec() {
        assertEquals(0xFF0A0C0FL, argb(GoalyDarkColors.background))
        assertEquals(0xFF13161CL, argb(GoalyDarkColors.surfaceContainerLow))
        assertEquals(0xFF1B2029L, argb(GoalyDarkColors.surfaceContainerHigh))
        assertEquals(0xFFF6F5F2L, argb(GoalyLightColors.background))
        assertEquals(0xFFFFFFFFL, argb(GoalyLightColors.surfaceContainerLow))
        assertEquals(0xFFEFECE6L, argb(GoalyLightColors.surfaceContainerHigh))
    }

    @Test
    fun everyIconKeyHasADrawable() {
        val drawables = File("src/main/res/drawable").list().orEmpty().toSet()
        CategoryIconKeys.ALL.forEach { key -> assertTrue("missing ic_cat_$key", "ic_cat_$key.xml" in drawables) }
    }

    @Test
    fun userCopyHasNoExclamationMarksOrEmoji() {
        val strings = File("src/main/res/values/strings.xml").readText()
        val values = Regex("<string[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL).findAll(strings).map { it.groupValues[1] }.toList()
        assertTrue(values.size > 10)
        values.forEach { value ->
            assertTrue("exclamation mark in: $value", '!' !in value)
            val emoji = value.codePoints().anyMatch { it in 0x1F000..0x1FAFF || it in 0x2600..0x27BF }
            assertTrue("emoji in: $value", !emoji)
        }
    }
}
