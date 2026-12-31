package com.bendourthe.goaly.domain.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.LogKind
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.TestGraph
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickLogTest {

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private suspend fun categoryId() = graph.goals.addCategory(category()).getOrThrow()

    private suspend fun addMetric(metric: com.bendourthe.goaly.domain.model.Metric) = graph.goals.addMetric(metric).getOrThrow()

    @Test
    fun scheduledActivityLogsTodaysSlotAndEarnsForty() = runTest {
        val metricId = addMetric(counter(categoryId = categoryId(), type = MetricType.SCHEDULED_ACTIVITY))
        graph.goals.saveSlot(ScheduleSlot(metricId = metricId, dayOfWeek = DayOfWeek.MONDAY, startMinute = 420, durationMinutes = 60))
        val wednesdaySlot = graph.goals.saveSlot(ScheduleSlot(metricId = metricId, dayOfWeek = DayOfWeek.WEDNESDAY, startMinute = 420, durationMinutes = 60)).getOrThrow()

        val result = graph.quickLog(metricId)

        assertEquals(40, (result as QuickLogResult.Logged).xp)
        val log = graph.logs.getActivityBetween(0, Long.MAX_VALUE).single()
        assertEquals(wednesdaySlot, log.slotId)
        assertEquals(Fixtures.TODAY.toEpochDay(), log.localDay)
        assertEquals(LogSource.QUICK_LOG, log.source)
        assertEquals(40, log.xpAwarded)
    }

    @Test
    fun counterLogEarnsTwentyFiveAndMinimumVersionTwenty() = runTest {
        val metricId = addMetric(counter(categoryId = categoryId()))

        assertEquals(25, (graph.quickLog(metricId) as QuickLogResult.Logged).xp)
        assertEquals(20, (graph.quickLog(metricId, LogKind.FLOOR_VERSION) as QuickLogResult.Logged).xp)
        assertEquals(45, graph.xp.observeTotal().first())
    }

    @Test
    fun unknownMetricIsRejected() = runTest {
        assertEquals(QuickLogResult.Rejected(QuickLogResult.Reason.NOT_FOUND), graph.quickLog(404))
    }

    @Test
    fun archivedMetricOrCategoryIsRejectedAndWritesNothing() = runTest {
        val categoryId = categoryId()
        val archivedMetric = addMetric(counter(categoryId = categoryId))
        graph.goals.archiveMetric(archivedMetric, at = 1)
        assertEquals(QuickLogResult.Rejected(QuickLogResult.Reason.INACTIVE), graph.quickLog(archivedMetric))

        val otherCategory = graph.goals.addCategory(category(name = "Old")).getOrThrow()
        val metricInArchived = addMetric(counter(categoryId = otherCategory))
        graph.goals.archiveCategory(otherCategory, at = 1)
        assertEquals(QuickLogResult.Rejected(QuickLogResult.Reason.INACTIVE), graph.quickLog(metricInArchived))

        assertTrue(graph.logs.getActivityBetween(0, Long.MAX_VALUE).isEmpty())
    }

    @Test
    fun laggingMetricIsNotLoggable() = runTest {
        val metricId = addMetric(counter(categoryId = categoryId(), role = MetricRole.LAGGING_TELEMETRY))
        assertEquals(QuickLogResult.Rejected(QuickLogResult.Reason.NOT_LOGGABLE), graph.quickLog(metricId))
    }

    @Test
    fun metricWithValidationIssuesNeedsAttention() = runTest {
        val metricId = addMetric(counter(categoryId = categoryId(), target = 2, floor = 5))
        assertEquals(QuickLogResult.Rejected(QuickLogResult.Reason.NEEDS_ATTENTION), graph.quickLog(metricId))
    }

    @Test
    fun undoRemovesTheLogAndItsXp() = runTest {
        val metricId = addMetric(counter(categoryId = categoryId()))
        val logged = graph.quickLog(metricId) as QuickLogResult.Logged

        graph.quickLog.undo(logged.logId).getOrThrow()

        assertTrue(graph.logs.getActivityBetween(0, Long.MAX_VALUE).isEmpty())
        assertEquals(0, graph.xp.observeTotal().first())
    }
}
