package com.bendourthe.goaly.ui.dial

import kotlin.math.atan2
import kotlin.math.floor

/**
 * Pure dial geometry, in degrees with 0 pointing right and angles growing clockwise (screen
 * coordinates). Segments start at the top (-90 degrees). Kept free of Compose so it is unit-tested.
 */
object DialGeometry {
    const val START_DEGREES = -90f
    const val GAP_DEGREES = 3f
    const val MIN_SWEEP_DEGREES = 18f
    private const val FULL_CIRCLE = 360f

    data class Arc(val startDegrees: Float, val sweepDegrees: Float)

    /**
     * One arc per segment. A single segment is a full ring with no gap. Gaps shrink (down to zero)
     * before any segment drops below [MIN_SWEEP_DEGREES]; beyond 20 segments sweeps share the circle evenly.
     */
    fun arcs(count: Int): List<Arc> {
        if (count <= 0) return emptyList()
        if (count == 1) return listOf(Arc(START_DEGREES, FULL_CIRCLE))
        val step = FULL_CIRCLE / count
        val sweep = (step - GAP_DEGREES).coerceAtLeast(minOf(MIN_SWEEP_DEGREES, step))
        return (0 until count).map { index -> Arc(START_DEGREES + index * step + (step - sweep) / 2f, sweep) }
    }

    /** The angle of point (x, y) around (cx, cy) in the same convention as [arcs]. */
    fun angleOf(x: Float, y: Float, cx: Float, cy: Float): Float =
        Math.toDegrees(atan2((y - cy).toDouble(), (x - cx).toDouble())).toFloat()

    /** The segment whose share of the circle contains [angleDegrees] (taps in a gap go to the nearer half). */
    fun segmentAt(angleDegrees: Float, count: Int): Int? {
        if (count <= 0) return null
        val fromTop = ((angleDegrees - START_DEGREES) % FULL_CIRCLE + FULL_CIRCLE) % FULL_CIRCLE
        return floor(fromTop / (FULL_CIRCLE / count)).toInt().coerceIn(0, count - 1)
    }
}
