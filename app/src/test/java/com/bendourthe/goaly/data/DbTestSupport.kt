package com.bendourthe.goaly.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bendourthe.goaly.data.db.GoalyDatabase
import com.bendourthe.goaly.data.db.entity.ActivityLogEntity
import com.bendourthe.goaly.data.db.entity.GoalCategoryEntity
import com.bendourthe.goaly.data.db.entity.GoalMetricEntity
import com.bendourthe.goaly.data.db.entity.ScheduleSlotEntity

/** Shared builders for Robolectric database tests. */
object DbTestSupport {

    fun inMemoryDatabase(): GoalyDatabase = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), GoalyDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    fun category(name: String = "Movement", sortOrder: Int = 0) = GoalCategoryEntity(
        name = name,
        description = "",
        iconKey = "run",
        accentKey = "SAGE_EMERALD",
        sortOrder = sortOrder,
        isArchived = false,
        createdAt = 1_000L,
        archivedAt = null,
    )

    fun metric(categoryId: Long, title: String = "Strength", sortOrder: Int = 0) = GoalMetricEntity(
        categoryId = categoryId,
        title = title,
        role = "LEADING_INPUT",
        metricType = "SCHEDULED_ACTIVITY",
        cadence = "WEEKLY",
        cadenceAnchorDay = 0,
        targetCount = 3,
        floorCount = 1,
        unit = null,
        baselineValue = null,
        targetValue = null,
        targetUpperValue = null,
        direction = null,
        scaleMin = null,
        scaleMax = null,
        dueDay = null,
        milestoneStatus = null,
        healthConnectSync = false,
        allowedExerciseTypes = "",
        sortOrder = sortOrder,
        isActive = true,
        createdAt = 1_000L,
        archivedAt = null,
    )

    fun slot(metricId: Long, day: Int = 1) = ScheduleSlotEntity(
        metricId = metricId,
        dayOfWeek = day,
        startMinute = 420,
        durationMinutes = 60,
        locationLabel = "Gym",
        flexSwapDays = "2",
    )

    fun log(
        metricId: Long,
        day: Long,
        xp: Int = 40,
        slotId: Long? = null,
        source: String = "QUICK_LOG",
        externalId: String? = null,
    ) = ActivityLogEntity(
        metricId = metricId,
        slotId = slotId,
        occurredAt = day * 86_400_000L,
        localDay = day,
        count = 1,
        kind = "COMPLETED",
        source = source,
        externalId = externalId,
        durationMinutes = null,
        xpAwarded = xp,
        note = null,
    )
}
