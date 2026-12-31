package com.bendourthe.goaly.ui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.AccentKey

/** A category accent with values calibrated separately for dark and light surfaces. */
data class Accent(val dark: Color, val light: Color, @StringRes val label: Int) {
    fun forTheme(isDark: Boolean): Color = if (isDark) dark else light
}

object AccentPalette {
    private val accents: Map<AccentKey, Accent> = mapOf(
        AccentKey.BURNT_AMBER to Accent(Color(0xFFE08A3C), Color(0xFFC46D20), R.string.accent_burnt_amber),
        AccentKey.SAGE_EMERALD to Accent(Color(0xFF5FA682), Color(0xFF3D805E), R.string.accent_sage_emerald),
        AccentKey.SLATE_BLUE to Accent(Color(0xFF5D89B3), Color(0xFF3B6894), R.string.accent_slate_blue),
        AccentKey.BRUSHED_TITANIUM to Accent(Color(0xFFB4BECC), Color(0xFF525C6A), R.string.accent_brushed_titanium),
        AccentKey.TERRACOTTA_CORAL to Accent(Color(0xFFD96B52), Color(0xFFBA4E36), R.string.accent_terracotta_coral),
        AccentKey.OCHRE_GOLD to Accent(Color(0xFFCFA64B), Color(0xFFA88128), R.string.accent_ochre_gold),
        AccentKey.DEEP_TEAL to Accent(Color(0xFF4E9A9A), Color(0xFF2E7878), R.string.accent_deep_teal),
        AccentKey.MUTED_PLUM to Accent(Color(0xFF9A7AA0), Color(0xFF78587E), R.string.accent_muted_plum),
    )

    fun accent(key: AccentKey): Accent = accents.getValue(key)

    fun color(key: AccentKey, isDark: Boolean): Color = accent(key).forTheme(isDark)
}

/** The accent color for [key] in the active theme. */
@Composable
@ReadOnlyComposable
fun accentColor(key: AccentKey): Color = AccentPalette.color(key, LocalGoalyColors.current.isDark)
