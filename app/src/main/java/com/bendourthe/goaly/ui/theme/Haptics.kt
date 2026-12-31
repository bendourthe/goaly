package com.bendourthe.goaly.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Semantic haptics. Screens call intent-named methods; the mapping to platform types lives here.
 * Rich types need API 30 (confirm, reject) or 34 (ticks, toggles); older devices fall back or stay silent.
 */
interface GoalyHaptics {
    /** A light tick: a chip toggle, a segmented choice, a quick log. */
    fun tick()

    /** A step forward in a wizard. */
    fun stepTick()

    /** A completed action such as finishing a ritual. */
    fun confirm()

    /** A refused or undone action. */
    fun reject()

    fun shieldOn()

    fun shieldOff()

    /** The start of a drag-to-reorder. */
    fun dragStart()
}

private class PlatformHaptics(private val feedback: HapticFeedback, private val enabled: Boolean) : GoalyHaptics {
    private fun perform(type: HapticFeedbackType) {
        if (enabled) feedback.performHapticFeedback(type)
    }

    override fun tick() = perform(HapticFeedbackType.SegmentTick)
    override fun stepTick() = perform(HapticFeedbackType.SegmentFrequentTick)
    override fun confirm() = perform(HapticFeedbackType.Confirm)
    override fun reject() = perform(HapticFeedbackType.Reject)
    override fun shieldOn() = perform(HapticFeedbackType.ToggleOn)
    override fun shieldOff() = perform(HapticFeedbackType.ToggleOff)
    override fun dragStart() = perform(HapticFeedbackType.LongPress)
}

object NoHaptics : GoalyHaptics {
    override fun tick() = Unit
    override fun stepTick() = Unit
    override fun confirm() = Unit
    override fun reject() = Unit
    override fun shieldOn() = Unit
    override fun shieldOff() = Unit
    override fun dragStart() = Unit
}

val LocalGoalyHaptics = staticCompositionLocalOf<GoalyHaptics> { NoHaptics }

@Composable
fun rememberGoalyHaptics(enabled: Boolean): GoalyHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback, enabled) { PlatformHaptics(feedback, enabled) }
}
