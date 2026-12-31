package com.bendourthe.goaly.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.runtime.staticCompositionLocalOf

/** True when the system animator duration scale is 0; every animation then snaps. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Restrained motion: springs for arcs, MileStone page timings for navigation. */
object GoalyMotion {
    private const val FADE_OUT_MS = 140
    private const val FADE_IN_MS = 220
    private const val DRIFT_PERCENT = 12

    fun <T> arcSpring(reduceMotion: Boolean): AnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 180f)

    fun pageEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) {
            EnterTransition.None
        } else {
            fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS)) + slideInHorizontally(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS)) { it * DRIFT_PERCENT / 100 }
        }

    fun pageExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) ExitTransition.None else fadeOut(tween(FADE_OUT_MS))

    fun tabEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) EnterTransition.None else fadeIn(tween(FADE_IN_MS))

    fun tabExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) ExitTransition.None else fadeOut(tween(FADE_OUT_MS))
}
