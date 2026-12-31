package com.bendourthe.goaly.domain.xp

import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.fakes.Fixtures.counter
import org.junit.Assert.assertEquals
import org.junit.Test

class XpRulesTest {

    @Test
    fun scheduledActivityEarnsForty() {
        assertEquals(40, XpRules.xpFor(counter(type = MetricType.SCHEDULED_ACTIVITY), LogKind.COMPLETED))
    }

    @Test
    fun counterRepEarnsTwentyFivePerCount() {
        assertEquals(25, XpRules.xpFor(counter(), LogKind.COMPLETED))
        assertEquals(75, XpRules.xpFor(counter(), LogKind.COMPLETED, count = 3))
    }

    @Test
    fun minimumVersionEarnsTwenty() {
        assertEquals(20, XpRules.xpFor(counter(type = MetricType.SCHEDULED_ACTIVITY), LogKind.FLOOR_VERSION))
        assertEquals(20, XpRules.xpFor(counter(), LogKind.FLOOR_VERSION))
    }

    @Test
    fun laggingTelemetryNeverEarnsXp() {
        assertEquals(0, XpRules.xpFor(counter(role = MetricRole.LAGGING_TELEMETRY), LogKind.COMPLETED))
    }

    @Test
    fun outcomeTypesNeverEarnXp() {
        assertEquals(0, XpRules.xpFor(counter(type = MetricType.NUMERIC_TRACKER), LogKind.COMPLETED))
        assertEquals(0, XpRules.xpFor(counter(type = MetricType.EVENT_MICRO_LOG), LogKind.COMPLETED))
    }

    @Test
    fun dailyPulseEarnsFifteen() {
        assertEquals(15, XpRules.DAILY_PULSE_XP)
    }
}
