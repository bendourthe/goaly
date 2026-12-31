package com.bendourthe.goaly.data.blueprint

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.fakes.TestGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TemplateAssetsTest {

    private val templates = AssetTemplateSource(ApplicationProvider.getApplicationContext())

    @Test
    fun threeTemplatesAreListedWithTheirCategories() = runTest {
        val listed = templates.list()
        assertEquals(listOf("balanced-week", "creative-practice", "training-block"), listed.map { it.id })
        assertTrue(listed.all { it.name.isNotBlank() && it.categories.size == 3 })
    }

    @Test
    fun everyBundledTemplateImportsCleanly() = runTest {
        templates.list().forEach { template ->
            val graph = TestGraph()
            try {
                val report = templates.open(template.id).use { graph.backup.importBlueprint(it) }.getOrThrow()

                assertTrue("${template.id} skipped ${report.skipped}", report.skipped.isEmpty())
                assertEquals(3, report.categoriesAdded)
                assertTrue(graph.goals.observeAllSlots().first().isNotEmpty())
            } finally {
                graph.db.close()
            }
        }
    }

    @Test
    fun templatesTogetherCoverEveryMetricType() = runTest {
        val types = mutableSetOf<MetricType>()
        templates.list().forEach { template ->
            val graph = TestGraph()
            try {
                templates.open(template.id).use { graph.backup.importBlueprint(it) }.getOrThrow()
                types += graph.goals.observeAllMetrics().first().map { it.type }
            } finally {
                graph.db.close()
            }
        }
        assertEquals(MetricType.entries.toSet(), types)
    }
}
