package com.bendourthe.goaly

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AppContainerTest {

    @Test
    fun applicationBuildsItsContainerWithAClock() {
        val application = RuntimeEnvironment.getApplication()

        assertTrue(application is GoalyApplication)
        assertNotNull((application as GoalyApplication).container.clock)
    }
}
