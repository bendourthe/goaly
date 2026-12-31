package com.bendourthe.goaly.data.blueprint

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.BlueprintException
import com.bendourthe.goaly.domain.model.BlueprintProblem
import com.bendourthe.goaly.domain.model.SkipReason
import com.bendourthe.goaly.fakes.Fixtures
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
class BlueprintImportTest {

    private val graph = TestGraph()

    @After
    fun tearDown() = graph.db.close()

    private val blueprint = """
        {"format":"goaly.blueprint","name":"Test","categories":[
          {"key":"move","name":"Movement","iconKey":"run","accentKey":"SAGE_EMERALD","metrics":[
            {"key":"gym","title":"Gym","type":"SCHEDULED_ACTIVITY","targetCount":2,"floorCount":1,
             "slots":[{"key":"s1","dayOfWeek":"MONDAY","start":"07:00","durationMinutes":60},
                      {"key":"bad","dayOfWeek":"FUNDAY","start":"07:00","durationMinutes":60}]},
            {"key":"tele","title":"Teleport","type":"TELEPORT","targetCount":1},
            {"key":"broken","title":"Broken","type":"COUNTER_HABIT","targetCount":2,"floorCount":9}
          ]},
          {"key":"old","name":"Old","isArchived":true,"metrics":[]},
          {"key":"work","name":"Work","iconKey":"not-an-icon","accentKey":"NEON","metrics":[
            {"key":"focus","title":"Focus","type":"COUNTER_HABIT","targetCount":3}
          ]}
        ]}
    """.trimIndent()

    @Test
    fun blueprintImportIsAdditive() = runTest {
        val existing = graph.goals.addCategory(Fixtures.category(name = "Mine")).getOrThrow()

        val report = graph.backup.importBlueprint(blueprint.byteInputStream()).getOrThrow()

        assertEquals(2, report.categoriesAdded)
        val names = graph.goals.observeActiveCategories().first().map { it.name }
        assertEquals(listOf("Mine", "Movement", "Work"), names)
        assertEquals(existing, graph.goals.observeActiveCategories().first().first().id)
    }

    @Test
    fun keysAreRemappedSoSlotsBelongToTheirMetric() = runTest {
        graph.backup.importBlueprint(blueprint.byteInputStream()).getOrThrow()

        val gym = graph.goals.observeAllMetrics().first().single { it.title == "Gym" }
        val slots = graph.goals.observeSlots(gym.id).first()
        assertEquals(listOf(DayOfWeek.MONDAY), slots.map { it.dayOfWeek })
    }

    @Test
    fun unknownMetricTypeIsSkippedAndReported() = runTest {
        val report = graph.backup.importBlueprint(blueprint.byteInputStream()).getOrThrow()

        assertEquals(2, report.metricsAdded)
        assertTrue(report.skipped.any { it.title == "Teleport" && it.reason == SkipReason.UNKNOWN_TYPE })
        assertTrue(report.skipped.any { it.title == "Broken" && it.reason == SkipReason.INVALID_SETTINGS })
    }

    @Test
    fun unknownAccentAndIconFallBackToDefaults() = runTest {
        graph.backup.importBlueprint(blueprint.byteInputStream()).getOrThrow()

        val work = graph.goals.observeActiveCategories().first().single { it.name == "Work" }
        assertEquals("flag", work.iconKey)
        assertEquals(com.bendourthe.goaly.domain.model.AccentKey.SLATE_BLUE, work.accentKey)
    }

    @Test
    fun malformedJsonWritesNothing() = runTest {
        val result = graph.backup.importBlueprint("{ broken".byteInputStream())

        assertEquals(BlueprintProblem.NOT_GOALY, (result.exceptionOrNull() as BlueprintException).problem)
        assertTrue(graph.goals.observeAllCategories().first().isEmpty())
    }
}
