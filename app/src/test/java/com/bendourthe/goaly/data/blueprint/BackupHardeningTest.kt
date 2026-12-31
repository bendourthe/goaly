package com.bendourthe.goaly.data.blueprint

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.SkipReason
import com.bendourthe.goaly.fakes.TestGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Hostile or damaged files: each case must be refused or reported, never crash or corrupt scores. */
@RunWith(AndroidJUnit4::class)
class BackupHardeningTest {

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private fun backup(metrics: String, logs: String) =
        """{"format":"goaly.backup","categories":[{"key":"c","name":"Move","metrics":[$metrics]}],"history":{"activityLogs":[$logs]}}"""

    private val run = """{"key":"run","title":"Run","type":"COUNTER_HABIT","targetCount":3}"""

    private fun log(metricKey: String = "run", extra: String = "", at: String = "2026-12-30T10:00:00Z") =
        """{"metricKey":"$metricKey","occurredAt":"$at","localDate":"2026-12-30"$extra}"""

    @Test
    fun timestampOutsideEpochMillisIsReportedNotThrown() = runTest {
        val file = """{"format":"goaly.backup","categories":[{"key":"c","name":"Move","createdAt":"+300000000-01-01T00:00:00Z","metrics":[$run]}],
            "history":{"activityLogs":[${log(at = "+300000000-01-01T00:00:00Z")}]}}"""

        val report = graph.backup.restoreBackup(file.byteInputStream(), confirmReplace = true).getOrThrow()

        assertEquals(1, report.categoriesAdded)
        assertTrue(report.skipped.single().reason == SkipReason.INVALID_DATE)
        assertTrue(graph.logs.getActivityBetween(0, Long.MAX_VALUE).isEmpty())
    }

    @Test
    fun previewCountsOnlyWhatWillBeRestored() = runTest {
        val future = """{"key":"v2","title":"Future","type":"HABIT_V2","targetCount":1}"""
        val file = backup("$run,$future", listOf(log(), log("v2"), log(extra = ""","count":-5""")).joinToString(","))

        val preview = graph.backup.previewBackup(file.byteInputStream()).getOrThrow()

        assertEquals(1, preview.metrics)
        assertEquals(1, preview.activityLogs)
        assertEquals(3, preview.unrestorable) // the unknown metric, its log, and the negative count
    }

    @Test
    fun badLogValuesAreSkippedAndXpIsClamped() = runTest {
        val logs = listOf(
            log(extra = ""","count":0"""),
            log(extra = ""","count":2000000000"""),
            log(extra = ""","kind":"PARTIAL""""),
            log(extra = ""","xpAwarded":2147483647""", at = "2026-12-30T11:00:00Z"),
        ).joinToString(",")

        val report = graph.backup.restoreBackup(backup(run, logs).byteInputStream(), confirmReplace = true).getOrThrow()

        assertEquals(3, report.skipped.count { it.reason == SkipReason.INVALID_SETTINGS })
        val restored = graph.logs.getActivityBetween(0, Long.MAX_VALUE).single()
        assertEquals(40, restored.xpAwarded)
    }

    @Test
    fun targetAboveTheCountLimitIsRefusedSoScoringCannotOverflow() = runTest {
        val huge = """{"key":"h","title":"Huge","type":"COUNTER_HABIT","cadence":"DAILY","targetCount":306783379}"""
        val blueprint = """{"format":"goaly.blueprint","categories":[{"key":"c","name":"Move","metrics":[$huge]}]}"""

        val report = graph.backup.importBlueprint(blueprint.byteInputStream()).getOrThrow()

        assertEquals(0, report.metricsAdded)
        assertEquals(SkipReason.INVALID_SETTINGS, report.skipped.single().reason)
    }

    @Test
    fun aLogCannotAttachToAnotherMetricsSlot() = runTest {
        val gym = """{"key":"gym","title":"Gym","type":"SCHEDULED_ACTIVITY","targetCount":1,"slots":[{"key":"s","dayOfWeek":"MONDAY","start":"07:00","durationMinutes":60}]}"""
        val swim = """{"key":"swim","title":"Swim","type":"SCHEDULED_ACTIVITY","targetCount":1,"slots":[{"key":"t","dayOfWeek":"TUESDAY","start":"07:00","durationMinutes":60}]}"""
        val logs = listOf(log("gym", ""","slotKey":"t""""), log("swim", ""","slotKey":"t"""", at = "2026-12-30T11:00:00Z")).joinToString(",")

        graph.backup.restoreBackup(backup("$gym,$swim", logs).byteInputStream(), confirmReplace = true).getOrThrow()

        val metrics = graph.goals.observeAllMetrics().first().associateBy { it.title }
        val restored = graph.logs.getActivityBetween(0, Long.MAX_VALUE).associateBy { it.metricId }
        assertNull(restored.getValue(metrics.getValue("Gym").id).slotId)
        assertEquals(graph.goals.observeSlots(metrics.getValue("Swim").id).first().single().id, restored.getValue(metrics.getValue("Swim").id).slotId)
    }

    @Test
    fun blueprintImportCapsCategoriesTrimsNamesAndDropsBlankTasks() = runTest {
        val project = """{"key":"p","title":"Ship","type":"MILESTONE_PROJECT","tasks":[{"key":"a","title":"  "},{"key":"b","title":"Draft"}]}"""
        val categories = (1..52).joinToString(",") { i ->
            val name = if (i == 1) "N".repeat(60) else "Category $i"
            val metrics = if (i == 1) project else ""
            """{"key":"c$i","name":"$name","metrics":[$metrics]}"""
        }

        val report = graph.backup.importBlueprint("""{"format":"goaly.blueprint","categories":[$categories]}""".byteInputStream()).getOrThrow()

        assertEquals(50, report.categoriesAdded)
        assertTrue(report.skipped.any { it.reason == SkipReason.CATEGORY_LIMIT && it.title == "2" })
        val first = graph.goals.observeActiveCategories().first().first()
        assertEquals(40, first.name.length)
        val ship = graph.goals.observeAllMetrics().first().single()
        assertEquals(listOf("Draft"), graph.goals.observeTasks(ship.id).first().map { it.title })
    }
}
