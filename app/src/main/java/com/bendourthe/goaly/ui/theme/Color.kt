package com.bendourthe.goaly.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Depth comes from tonal surfaces and 1dp hairlines, never shadows or gradients.
// Surface Level 1 (cards) = surfaceContainerLow; Surface Level 2 (interactive) = surfaceContainerHigh.

/** Matte Obsidian (dark). */
val GoalyDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFF2F4F7),
    onPrimary = Color(0xFF0A0C0F),
    primaryContainer = Color(0xFF1B2029),
    onPrimaryContainer = Color(0xFFF2F4F7),
    secondary = Color(0xFF8A93A2),
    onSecondary = Color(0xFF0A0C0F),
    background = Color(0xFF0A0C0F),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF0A0C0F),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF1B2029),
    onSurfaceVariant = Color(0xFF8A93A2),
    surfaceContainerLowest = Color(0xFF07090B),
    surfaceContainerLow = Color(0xFF13161C),
    surfaceContainer = Color(0xFF161A21),
    surfaceContainerHigh = Color(0xFF1B2029),
    surfaceContainerHighest = Color(0xFF222833),
    outline = Color(0xFF2C3340),
    outlineVariant = Color(0xFF222732),
    inverseSurface = Color(0xFFF2F4F7),
    inverseOnSurface = Color(0xFF0A0C0F),
    // Snackbar actions sit on inverseSurface; Material's default here is purple, which the spec rules out.
    inversePrimary = Color(0xFF3D805E),
    error = Color(0xFFD96B52),
    onError = Color(0xFF0A0C0F),
    scrim = Color(0xFF000000),
)

/** Warm Architectural Paper (light). */
val GoalyLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF14171C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEFECE6),
    onPrimaryContainer = Color(0xFF14171C),
    secondary = Color(0xFF5C6470),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F5F2),
    onBackground = Color(0xFF14171C),
    surface = Color(0xFFF6F5F2),
    onSurface = Color(0xFF14171C),
    surfaceVariant = Color(0xFFEFECE6),
    onSurfaceVariant = Color(0xFF5C6470),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3F1EC),
    surfaceContainerHigh = Color(0xFFEFECE6),
    surfaceContainerHighest = Color(0xFFE8E5DE),
    outline = Color(0xFFDCDAD3),
    outlineVariant = Color(0xFFE4E2DC),
    inverseSurface = Color(0xFF14171C),
    inverseOnSurface = Color(0xFFF6F5F2),
    inversePrimary = Color(0xFF5FA682),
    error = Color(0xFFBA4E36),
    onError = Color(0xFFFFFFFF),
    scrim = Color(0xFF000000),
)

/** Goaly tokens Material does not name. */
@Immutable
data class GoalyColors(
    val hairline: Color,
    val mutedGrid: Color,
    val shieldRing: Color,
    val success: Color,
    val warning: Color,
    val isDark: Boolean,
)

val GoalyDarkExtras = GoalyColors(
    hairline = Color(0xFF222732),
    mutedGrid = Color(0xFF2C3340),
    shieldRing = Color(0xFFB4BECC),
    success = Color(0xFF5FA682),
    warning = Color(0xFFCFA64B),
    isDark = true,
)

val GoalyLightExtras = GoalyColors(
    hairline = Color(0xFFE4E2DC),
    mutedGrid = Color(0xFFDCDAD3),
    shieldRing = Color(0xFF525C6A),
    success = Color(0xFF3D805E),
    warning = Color(0xFFA88128),
    isDark = false,
)

val LocalGoalyColors = staticCompositionLocalOf { GoalyDarkExtras }
