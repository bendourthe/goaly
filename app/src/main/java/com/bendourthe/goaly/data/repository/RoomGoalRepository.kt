package com.bendourthe.goaly.data.repository

import com.bendourthe.goaly.data.db.dao.CategoryDao
import com.bendourthe.goaly.data.db.dao.MetricDao
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MilestoneTask
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.repository.GoalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomGoalRepository(
    private val categoryDao: CategoryDao,
    private val metricDao: MetricDao,
) : GoalRepository {

    override fun observeActiveCategories(): Flow<List<Category>> =
        categoryDao.observeActive().map { rows -> rows.map { it.toDomain() } }

    override fun observeArchivedCategories(): Flow<List<Category>> =
        categoryDao.observeArchived().map { rows -> rows.map { it.toDomain() } }

    override fun observeAllCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeMetrics(categoryId: Long): Flow<List<Metric>> =
        metricDao.observeByCategory(categoryId).map { rows -> rows.map { it.toDomain() } }

    override fun observeAllMetrics(): Flow<List<Metric>> =
        metricDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeInactiveMetrics(): Flow<List<Metric>> =
        metricDao.observeInactive().map { rows -> rows.map { it.toDomain() } }

    override fun observeAllSlots(): Flow<List<ScheduleSlot>> =
        metricDao.observeAllSlots().map { rows -> rows.map { it.toDomain() } }

    override fun observeSlots(metricId: Long): Flow<List<ScheduleSlot>> =
        metricDao.observeSlots(metricId).map { rows -> rows.map { it.toDomain() } }

    override fun observeTasks(metricId: Long): Flow<List<MilestoneTask>> =
        metricDao.observeTasks(metricId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun getCategory(id: Long): Category? = categoryDao.getById(id)?.toDomain()

    override suspend fun getMetric(id: Long): Metric? = metricDao.getById(id)?.toDomain()

    override suspend fun addCategory(category: Category): Result<Long> = writeCatching {
        val next = (categoryDao.maxSortOrder() ?: -1) + 1
        categoryDao.insert(category.copy(id = 0, sortOrder = next).toEntity())
    }

    override suspend fun updateCategory(category: Category): Result<Unit> =
        writeCatching { categoryDao.update(category.toEntity()) }

    override suspend fun archiveCategory(id: Long, at: Long): Result<Unit> =
        writeCatching { categoryDao.archive(id, at) }

    override suspend fun restoreCategory(id: Long): Result<Unit> = writeCatching { categoryDao.restore(id) }

    override suspend fun deleteCategory(id: Long): Result<Unit> = writeCatching { categoryDao.delete(id) }

    override suspend fun reorderCategories(ids: List<Long>): Result<Unit> =
        writeCatching { categoryDao.reorder(ids) }

    override suspend fun addMetric(metric: Metric): Result<Long> = writeCatching {
        val next = (metricDao.maxSortOrder(metric.categoryId) ?: -1) + 1
        metricDao.insert(metric.copy(id = 0, sortOrder = next).toEntity())
    }

    override suspend fun updateMetric(metric: Metric): Result<Unit> =
        writeCatching { metricDao.update(metric.toEntity()) }

    override suspend fun archiveMetric(id: Long, at: Long): Result<Unit> = writeCatching { metricDao.archive(id, at) }

    override suspend fun restoreMetric(id: Long): Result<Unit> = writeCatching { metricDao.restore(id) }

    override suspend fun deleteMetric(id: Long): Result<Unit> = writeCatching { metricDao.delete(id) }

    override suspend fun reorderMetrics(categoryId: Long, ids: List<Long>): Result<Unit> =
        writeCatching { metricDao.reorder(categoryId, ids) }

    override suspend fun saveSlot(slot: ScheduleSlot): Result<Long> = writeCatching {
        if (slot.id == 0L) {
            metricDao.insertSlot(slot.toEntity())
        } else {
            metricDao.updateSlot(slot.toEntity())
            slot.id
        }
    }

    override suspend fun deleteSlot(id: Long): Result<Unit> = writeCatching { metricDao.deleteSlot(id) }

    override suspend fun saveTask(task: MilestoneTask): Result<Long> = writeCatching {
        if (task.id == 0L) {
            metricDao.insertTask(task.toEntity())
        } else {
            metricDao.updateTask(task.toEntity())
            task.id
        }
    }

    override suspend fun deleteTask(id: Long): Result<Unit> = writeCatching { metricDao.deleteTask(id) }
}
