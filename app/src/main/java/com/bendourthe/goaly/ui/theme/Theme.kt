package com.bendourthe.goaly.ui.theme

import android.graphics.Color as AndroidColor
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.bendourthe.goaly.domain.model.ThemeMode

/**
 * The Goaly theme: Matte Obsidian (dark) or Warm Architectural Paper (light), no dynamic color.
 * Also provides spacing, reduce-motion, haptics, and sets system bar icons to match the theme.
 */
@Composable
fun GoalyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, dark) {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        onDispose { }
    }

    CompositionLocalProvider(
        LocalGoalyColors provides if (dark) GoalyDarkExtras else GoalyLightExtras,
        LocalGoalySpacing provides GoalySpacing(),
        LocalReduceMotion provides reduceMotion,
        LocalGoalyHaptics provides rememberGoalyHaptics(hapticsEnabled),
    ) {
        MaterialTheme(
            colorScheme = if (dark) GoalyDarkColors else GoalyLightColors,
            typography = GoalyTypography,
            shapes = GoalyMaterialShapes,
            content = content,
        )
    }
}
