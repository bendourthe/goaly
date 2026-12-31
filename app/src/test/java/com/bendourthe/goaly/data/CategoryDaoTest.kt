package com.bendourthe.goaly.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.data.DbTestSupport.category
import com.bendourthe.goaly.data.DbTestSupport.log
import com.bendourthe.goaly.data.DbTestSupport.metric
import com.bendourthe.goaly.data.db.GoalyDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryDaoTest {

    private lateinit var db: GoalyDatabase

    @Before
    fun setUp() {
        db = DbTestSupport.inMemoryDatabase()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun activeCategoriesFollowSortOrder() = runTest {
        val dao = db.categoryDao()
        dao.insert(category("B", sortOrder = 1))
        dao.insert(category("A", sortOrder = 0))

        assertEquals(listOf("A", "B"), dao.observeActive().first().map { it.name })
    }

    @Test
    fun reorderWritesTheGivenOrder() = runTest {
        val dao = db.categoryDao()
        val a = dao.insert(category("A", 0))
        val b = dao.insert(category("B", 1))
        val c = dao.insert(category("C", 2))

        dao.reorder(listOf(c, a, b))

        assertEquals(listOf("C", "A", "B"), dao.observeActive().first().map { it.name })
    }

    @Test
    fun archivedCategoryLeavesActiveListAndCanBeRestored() = runTest {
        val dao = db.categoryDao()
        val id = dao.insert(category("A"))

        dao.archive(id, at = 5_000L)
        assertTrue(dao.observeActive().first().isEmpty())
        assertEquals(5_000L, dao.observeArchived().first().single().archivedAt)

        dao.restore(id)
        assertNull(dao.observeActive().first().single().archivedAt)
    }

    @Test
    fun deletingACategoryCascadesToMetricsAndLogs() = runTest {
        val categoryId = db.categoryDao().insert(category())
        val metricId = db.metricDao().insert(metric(categoryId))
        db.logDao().insertActivity(log(metricId, day = 100))

        db.categoryDao().delete(categoryId)

        assertTrue(db.metricDao().getAll().isEmpty())
        assertTrue(db.logDao().getAllActivity().isEmpty())
    }
}
