package com.bendourthe.goaly.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bendourthe.goaly.data.DbTestSupport.category
import com.bendourthe.goaly.data.DbTestSupport.log
import com.bendourthe.goaly.data.DbTestSupport.metric
import com.bendourthe.goaly.data.DbTestSupport.slot
import com.bendourthe.goaly.data.db.GoalyDatabase
import com.bendourthe.goaly.data.db.entity.MilestoneTaskEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MetricDaoTest {

    private lateinit var db: GoalyDatabase
    private var categoryId = 0L

    @Before
    fun setUp() = runTest {
        db = DbTestSupport.inMemoryDatabase()
        categoryId = db.categoryDao().insert(category())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun metricsReorderWithinTheirCategory() = runTest {
        val dao = db.metricDao()
        val first = dao.insert(metric(categoryId, "First", 0))
        val second = dao.insert(metric(categoryId, "Second", 1))

        dao.reorder(categoryId, listOf(second, first))

        assertEquals(listOf("Second", "First"), dao.observeByCategory(categoryId).first().map { it.title })
    }

    @Test
    fun archivedMetricIsListedAsInactive() = runTest {
        val dao = db.metricDao()
        val id = dao.insert(metric(categoryId))

        dao.archive(id, at = 9_000L)

        val inactive = dao.observeInactive().first().single()
        assertEquals(id, inactive.id)
        assertEquals(false, inactive.isActive)
    }

    @Test
    fun slotUpdateKeepsItsIdSoLogsKeepTheirLink() = runTest {
        val dao = db.metricDao()
        val metricId = dao.insert(metric(categoryId))
        val slotId = dao.insertSlot(slot(metricId, day = 1))
        db.logDao().insertActivity(log(metricId, day = 100, slotId = slotId))

        dao.updateSlot(slot(metricId, day = 3).copy(id = slotId))

        assertEquals(3, dao.getAllSlots().single().dayOfWeek)
        assertEquals(slotId, db.logDao().getAllActivity().single().slotId)
    }

    @Test
    fun deletingASlotKeepsTheLogAndClearsItsSlotLink() = runTest {
        val dao = db.metricDao()
        val metricId = dao.insert(metric(categoryId))
        val slotId = dao.insertSlot(slot(metricId))
        db.logDao().insertActivity(log(metricId, day = 100, slotId = slotId))

        dao.deleteSlot(slotId)

        val remaining = db.logDao().getAllActivity().single()
        assertNull(remaining.slotId)
        assertEquals(40, remaining.xpAwarded)
    }

    @Test
    fun milestoneTasksRoundTripAndUpdateInPlace() = runTest {
        val dao = db.metricDao()
        val metricId = dao.insert(metric(categoryId).copy(metricType = "MILESTONE_PROJECT"))
        val taskId = dao.insertTask(MilestoneTaskEntity(metricId = metricId, title = "Draft", isDone = false, sortOrder = 0, doneAt = null))

        dao.updateTask(MilestoneTaskEntity(taskId, metricId, "Draft", isDone = true, sortOrder = 0, doneAt = 7_000L))

        val task = dao.observeTasks(metricId).first().single()
        assertEquals(true, task.isDone)
        assertEquals(7_000L, task.doneAt)
    }
}
