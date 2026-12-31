package com.bendourthe.goaly.data.blueprint

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.ActivityLog
import com.bendourthe.goaly.domain.model.BlueprintException
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.LogSource
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.MicroLog
import com.bendourthe.goaly.domain.model.MilestoneStatus
import com.bendourthe.goaly.domain.model.MilestoneTask
import com.bendourthe.goaly.domain.model.NumericReading
import com.bendourthe.goaly.domain.model.RitualSession
import com.bendourthe.goaly.domain.model.RitualType
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.Settings
import com.bendourthe.goaly.domain.model.TargetDirection
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.model.WeekModeType
import com.bendourthe.goaly.domain.model.WeekStart
import com.bendourthe.goaly.domain.model.WeekStatus
import com.bendourthe.goaly.fakes.FakeSettingsRepository
import com.bendourthe.goaly.fakes.Fixtures
import com.bendourthe.goaly.fakes.Fixtures.category
import com.bendourthe.goaly.fakes.Fixtures.counter
import com.bendourthe.goaly.fakes.TestGraph
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {

    private val sourceSettings = FakeSettingsRepository(
        Settings(themeMode = ThemeMode.DARK, onboardingComplete = true, weekStart = WeekStart.SUNDAY, hapticsEnabled = false),
    )
    private val source = TestGraph(settingsRepository = sourceSettings)
    private val targetSettings = FakeSettingsRepository()
    private val target = TestGraph(settingsRepository = targetSettings)

    @After
    fun tearDown() {
        source.db.close()
        target.db.close()
    }

    /** Seeds every table, including a slot-linked log, a done task, and an archived category. */
    private suspend fun seed() {
        val g = source.goals
        val move = g.addCategory(category(name = "Movement")).getOrThrow()
        val old = g.addCategory(category(name = "Old")).getOrThrow()
        g.archiveCategory(old, at = Fixtures.millisAt(Fixtures.TODAY.minusDays(3)))

        val gym = g.addMetric(counter(categoryId = move, type = MetricType.SCHEDULED_ACTIVITY, title = "Gym", target = 3, floor = 1)).getOrThrow()
        val slot = g.saveSlot(ScheduleSlot(metricId = gym, dayOfWeek = DayOfWeek.WEDNESDAY, startMinute = 450, durationMinutes = 50, locationLabel = "Club", flexSwapDays = setOf(DayOfWeek.THURSDAY))).getOrThrow()
        val hr = g.addMetric(counter(categoryId = move, type = MetricType.NUMERIC_TRACKER, role = MetricRole.LAGGING_TELEMETRY, target = null, floor = null, title = "HR").copy(direction = TargetDirection.LOWER_IS_BETTER, unit = "bpm", baselineValue = 62.0, targetValue = 56.0)).getOrThrow()
        val project = g.addMetric(counter(categoryId = move, type = MetricType.MILESTONE_PROJECT, target = null, floor = null, title = "Ship").copy(milestoneStatus = MilestoneStatus.BLOCKED, dueDay = Fixtures.TODAY.plusDays(40).toEpochDay())).getOrThrow()
        g.saveTask(MilestoneTask(metricId = project, title = "Draft", isDone = true, doneAt = Fixtures.millisAt(Fixtures.TODAY))).getOrThrow()
        val retired = g.addMetric(counter(categoryId = move, title = "Retired")).getOrThrow()
        g.archiveMetric(retired, at = Fixtures.millisAt(Fixtures.TODAY.minusDays(1)))

        source.logs.addActivity(ActivityLog(metricId = gym, slotId = slot, occurredAt = Fixtures.millisAt(Fixtures.TODAY), localDay = Fixtures.TODAY.toEpochDay(), source = LogSource.QUICK_LOG, xpAwarded = 40, note = "felt good")).getOrThrow()
        source.logs.addActivity(ActivityLog(metricId = gym, occurredAt = Fixtures.millisAt(Fixtures.TODAY.minusDays(2)), localDay = Fixtures.TODAY.minusDays(2).toEpochDay(), source = LogSource.HEALTH_CONNECT, externalId = "hc-7", durationMinutes = 48, xpAwarded = 40)).getOrThrow()
        source.logs.addReading(NumericReading(metricId = hr, value = 59.0, recordedAt = Fixtures.millisAt(Fixtures.TODAY), localDay = Fixtures.TODAY.toEpochDay())).getOrThrow()
        source.logs.addMicroLog(MicroLog(metricId = gym, categoryId = move, context = "Late meeting", measure = "20 min", adjustment = "Pack bag the night before", createdAt = Fixtures.millisAt(Fixtures.TODAY), localDay = Fixtures.TODAY.toEpochDay())).getOrThrow()
        source.rituals.completeRitual(RitualSession(type = RitualType.DAILY_PULSE, periodKey = Fixtures.TODAY.toEpochDay(), startedAt = Fixtures.millisAt(Fixtures.TODAY), completedAt = Fixtures.millisAt(Fixtures.TODAY) + 60_000, xpAwarded = 15)).getOrThrow()
        source.weeks.setMode(Fixtures.WEEK_START.toEpochDay(), WeekModeType.FLOOR, at = 5).getOrThrow()
        source.weeks.storeClosedStatus(Fixtures.WEEK_START.minusWeeks(1).toEpochDay(), WeekStatus.FLOOR_SHIELD, at = 6).getOrThrow()
    }

    private suspend fun exportBackup(): ByteArray =
        ByteArrayOutputStream().also { source.backup.export(it, includeHistory = true).getOrThrow() }.toByteArray()

    @Test
    fun backupRoundTripPreservesEveryRowAndLink() = runTest {
        seed()
        val bytes = exportBackup()

        val report = target.backup.restoreBackup(bytes.inputStream(), confirmReplace = true).getOrThrow()

        assertTrue(report.skipped.isEmpty())
        val sCats = source.goals.observeAllCategories().first()
        val tCats = target.goals.observeAllCategories().first()
        assertEquals(sCats.map { listOf(it.name, it.accentKey, it.iconKey, it.isArchived, it.sortOrder, it.createdAt, it.archivedAt) }, tCats.map { listOf(it.name, it.accentKey, it.iconKey, it.isArchived, it.sortOrder, it.createdAt, it.archivedAt) })

        val sMetrics = source.goals.observeAllMetrics().first().map { it.copy(id = 0, categoryId = 0) }
        val tMetrics = target.goals.observeAllMetrics().first().map { it.copy(id = 0, categoryId = 0) }
        assertEquals(sMetrics, tMetrics)

        val tGym = target.goals.observeAllMetrics().first().single { it.title == "Gym" }
        val tSlot = target.goals.observeSlots(tGym.id).first().single()
        assertEquals(listOf(DayOfWeek.WEDNESDAY, 450, 50, "Club", setOf(DayOfWeek.THURSDAY)), listOf(tSlot.dayOfWeek, tSlot.startMinute, tSlot.durationMinutes, tSlot.locationLabel, tSlot.flexSwapDays))

        val tLogs = target.logs.getActivityBetween(0, Long.MAX_VALUE)
        assertEquals(tSlot.id, tLogs.single { it.note == "felt good" }.slotId)
        val sLogs = source.logs.getActivityBetween(0, Long.MAX_VALUE)
        assertEquals(sLogs.map { it.copy(id = 0, metricId = 0, slotId = null) }, tLogs.map { it.copy(id = 0, metricId = 0, slotId = null) })

        val tProject = target.goals.observeAllMetrics().first().single { it.title == "Ship" }
        assertTrue(target.goals.observeTasks(tProject.id).first().single().isDone)

        assertEquals(1, target.db.logDao().getAllReadings().size)
        val micro = target.db.logDao().getAllMicroLogs().single()
        assertEquals(tGym.id, micro.metricId)
        assertEquals(tGym.categoryId, micro.categoryId)
        assertEquals(15, target.db.xpDao().observeTotal().first() - 80)
        assertEquals(source.db.weekDao().getAll(), target.db.weekDao().getAll())
    }

    @Test
    fun restoreAppliesSettingsButNeverOnboarding() = runTest {
        seed()
        target.backup.restoreBackup(exportBackup().inputStream(), confirmReplace = true).getOrThrow()

        val restored = targetSettings.state.value
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertEquals(WeekStart.SUNDAY, restored.weekStart)
        assertFalse(restored.hapticsEnabled)
        assertFalse(restored.onboardingComplete)
    }

    @Test
    fun restoreReplacesExistingData() = runTest {
        seed()
        target.goals.addCategory(category(name = "Will be replaced")).getOrThrow()

        target.backup.restoreBackup(exportBackup().inputStream(), confirmReplace = true).getOrThrow()

        assertFalse(target.goals.observeAllCategories().first().any { it.name == "Will be replaced" })
    }

    @Test
    fun restoreRequiresConfirmation() = runTest {
        seed()
        target.goals.addCategory(category(name = "Keep me")).getOrThrow()

        val result = target.backup.restoreBackup(exportBackup().inputStream(), confirmReplace = false)

        assertEquals(BlueprintProblem.CONFIRMATION_REQUIRED, (result.exceptionOrNull() as BlueprintException).problem)
        assertEquals(listOf("Keep me"), target.goals.observeAllCategories().first().map { it.name })
    }

    @Test
    fun failedRestoreLeavesExistingDataUntouched() = runTest {
        target.goals.addCategory(category(name = "Keep me")).getOrThrow()
        // Two logs share (source, external_id): the unique index fails mid-transaction.
        val corrupt = """
            {"format":"goaly.backup","categories":[{"key":"c","name":"New","metrics":[{"key":"m","title":"Run","type":"COUNTER_HABIT","targetCount":1}]}],
             "history":{"activityLogs":[
               {"metricKey":"m","occurredAt":"2026-12-30T10:00:00Z","localDate":"2026-12-30","source":"HEALTH_CONNECT","externalId":"dup"},
               {"metricKey":"m","occurredAt":"2026-12-30T11:00:00Z","localDate":"2026-12-30","source":"HEALTH_CONNECT","externalId":"dup"}]}}
        """.trimIndent()

        val result = target.backup.restoreBackup(corrupt.byteInputStream(), confirmReplace = true)

        assertEquals(BlueprintProblem.WRITE_FAILED, (result.exceptionOrNull() as BlueprintException).problem)
        assertEquals(listOf("Keep me"), target.goals.observeAllCategories().first().map { it.name })
        assertTrue(target.logs.getActivityBetween(0, Long.MAX_VALUE).isEmpty())
    }

    @Test
    fun blueprintFileIsNotAcceptedAsABackup() = runTest {
        seed()
        val blueprint = ByteArrayOutputStream().also { source.backup.export(it, includeHistory = false).getOrThrow() }.toByteArray()

        val result = target.backup.restoreBackup(blueprint.inputStream(), confirmReplace = true)

        assertEquals(BlueprintProblem.NOT_A_BACKUP, (result.exceptionOrNull() as BlueprintException).problem)
    }

    @Test
    fun blueprintExportHoldsOnlyActiveStructure() = runTest {
        seed()
        val text = ByteArrayOutputStream().also { source.backup.export(it, includeHistory = false).getOrThrow() }.toString(Charsets.UTF_8.name())
        val dto = (BlueprintCodec.decode(text.byteInputStream()) as ParseResult.Valid).dto

        assertEquals(BlueprintCodec.FORMAT_BLUEPRINT, dto.format)
        assertEquals(listOf("Movement"), dto.categories.map { it.name })
        assertFalse(dto.categories.single().metrics.any { it.title == "Retired" })
        assertEquals(null, dto.history)
        assertEquals(null, dto.settings)
    }

    @Test
    fun previewCountsBothSides() = runTest {
        seed()
        target.goals.addCategory(category(name = "Existing")).getOrThrow()

        val preview = target.backup.previewBackup(exportBackup().inputStream()).getOrThrow()

        assertEquals(2, preview.categories)
        assertEquals(4, preview.metrics)
        assertEquals(2, preview.activityLogs)
        assertEquals(1, preview.existingCategories)
    }

    @Test
    fun settingsAreWrittenAfterCommit() = runTest {
        seed()
        val failingSettings = object : com.bendourthe.goaly.domain.repository.SettingsRepository by targetSettings {
            override suspend fun setThemeMode(mode: ThemeMode) = throw IOException("disk full")
        }
        val graph = TestGraph(settingsRepository = failingSettings)
        try {
            val report = graph.backup.restoreBackup(exportBackup().inputStream(), confirmReplace = true).getOrThrow()

            assertNotNull(report.settingsError)
            assertEquals(2, graph.goals.observeAllCategories().first().size)
        } finally {
            graph.db.close()
        }
    }
}
