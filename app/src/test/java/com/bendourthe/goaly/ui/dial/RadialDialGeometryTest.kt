package com.bendourthe.goaly.ui.dial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadialDialGeometryTest {

    private val epsilon = 0.001f

    @Test
    fun zeroSegmentsHasNoArcs() {
        assertTrue(DialGeometry.arcs(0).isEmpty())
        assertNull(DialGeometry.segmentAt(0f, 0))
    }

    @Test
    fun oneSegmentIsAFullRingWithoutAGap() {
        val arc = DialGeometry.arcs(1).single()
        assertEquals(-90f, arc.startDegrees, epsilon)
        assertEquals(360f, arc.sweepDegrees, epsilon)
    }

    @Test
    fun threeSegmentsShareTheCircleWithThreeDegreeGaps() {
        val arcs = DialGeometry.arcs(3)
        arcs.forEach { assertEquals(117f, it.sweepDegrees, epsilon) }
        assertEquals(-88.5f, arcs[0].startDegrees, epsilon)
        assertEquals(arcs[0].startDegrees + 120f, arcs[1].startDegrees, epsilon)
    }

    @Test
    fun eightAndTwelveSegmentsKeepEqualGaps() {
        listOf(8, 12).forEach { n ->
            val arcs = DialGeometry.arcs(n)
            assertEquals(n, arcs.size)
            val step = 360f / n
            arcs.zipWithNext().forEach { (a, b) -> assertEquals(step, b.startDegrees - a.startDegrees, epsilon) }
            arcs.forEach { assertEquals(step - DialGeometry.GAP_DEGREES, it.sweepDegrees, epsilon) }
        }
    }

    @Test
    fun manySegmentsNeverDropBelowTheMinimumSweepUntilTheCircleIsFull() {
        assertEquals(18f, DialGeometry.arcs(20).first().sweepDegrees, epsilon)
        assertEquals(15f, DialGeometry.arcs(24).first().sweepDegrees, epsilon)
    }

    @Test
    fun tapsMapToTheSegmentUnderThem() {
        // Top of the circle is the start of segment 0; right (0 degrees) is a quarter turn later.
        assertEquals(0, DialGeometry.segmentAt(-89f, 4))
        assertEquals(1, DialGeometry.segmentAt(1f, 4))
        assertEquals(2, DialGeometry.segmentAt(91f, 4))
        assertEquals(3, DialGeometry.segmentAt(181f, 4))
        assertEquals(0, DialGeometry.segmentAt(45f, 1))
    }

    @Test
    fun angleOfUsesScreenCoordinates() {
        assertEquals(0f, DialGeometry.angleOf(10f, 0f, 0f, 0f), epsilon)
        assertEquals(90f, DialGeometry.angleOf(0f, 10f, 0f, 0f), epsilon)
        assertEquals(-90f, DialGeometry.angleOf(0f, -10f, 0f, 0f), epsilon)
    }
}
