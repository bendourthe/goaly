package com.bendourthe.goaly.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.Cadence
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricIssue
import com.bendourthe.goaly.domain.model.MetricRole
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.model.MetricType
import com.bendourthe.goaly.domain.model.MilestoneStatus
import com.bendourthe.goaly.domain.model.MilestoneTask
import com.bendourthe.goaly.domain.model.ScheduleSlot
import com.bendourthe.goaly.domain.model.TargetDirection
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import com.bendourthe.goaly.domain.repository.TransactionRunner
import com.bendourthe.goaly.domain.repository.WriteFailure
import java.time.DayOfWeek
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A slot being edited. [key] is stable for the UI; [id] is 0 until saved. */
data class SlotDraft(
    val key: Long,
    val id: Long = 0,
    val day: DayOfWeek = DayOfWeek.MONDAY,
    val startMinute: Int = DEFAULT_START,
    val durationMinutes: Int = DEFAULT_DURATION,
    val location: String = "",
    val flexDays: Set<DayOfWeek> = emptySet(),
) {
    companion object {
        const val DEFAULT_START = 7 * 60
        const val DEFAULT_DURATION = 60
    }
}

data class TaskDraft(val key: Long, val id: Long = 0, val title: String = "", val isDone: Boolean = false, val doneAt: Long? = null)

/** Every field of the metric form; numeric readings are kept as text until saved. */
data class MetricDraft(
    val title: String = "",
    val role: MetricRole = MetricRole.LEADING_INPUT,
    val type: MetricType = MetricType.COUNTER_HABIT,
    val cadence: Cadence = Cadence.WEEKLY,
    val targetCount: Int = 3,
    val floorEnabled: Boolean = true,
    val floorCount: Int = 1,
    val unit: String = "",
    val baseline: String = "",
    val targetValue: String = "",
    val targetUpper: String = "",
    val direction: TargetDirection = TargetDirection.HIGHER_IS_BETTER,
    val ratingScale: Boolean = false,
    val dueDay: Long? = null,
    val milestoneStatus: MilestoneStatus = MilestoneStatus.ON_TRACK,
    val slots: List<SlotDraft> = emptyList(),
    val tasks: List<TaskDraft> = emptyList(),
) {
    val isCountable: Boolean get() = type == MetricType.COUNTER_HABIT || type == MetricType.SCHEDULED_ACTIVITY
}

data class MetricEditorState(
    val isNew: Boolean,
    val loaded: Boolean,
    val draft: MetricDraft = MetricDraft(),
    val original: MetricDraft = MetricDraft(),
    val issues: List<MetricIssue> = emptyList(),
    val invalidSlots: Set<Long> = emptySet(),
    /** True once the metric has logs: changing type would detach its history. */
    val typeLocked: Boolean = false,
    val showErrors: Boolean = false,
    val saving: Boolean = false,
) {
    val canSave: Boolean get() = issues.isEmpty() && invalidSlots.isEmpty() && !saving
    val isDirty: Boolean get() = draft != original
}

class MetricEditorViewModel(
    private val goals: GoalRepository,
    private val logs: LogRepository,
    private val transactions: TransactionRunner,
    private val today: () -> Long,
    private val now: () -> Long,
    private val categoryId: Long,
    private val metricId: Long?,
) : ViewModel() {

    private val _state = MutableStateFlow(MetricEditorState(isNew = metricId == null, loaded = metricId == null))
    val state: StateFlow<MetricEditorState> = _state.asStateFlow()

    private val eventChannel = Channel<EditorEvent>(Channel.BUFFERED)
    val events: Flow<EditorEvent> = eventChannel.receiveAsFlow()

    private var existing: Metric? = null
    private var originalSlotIds: Set<Long> = emptySet()
    private var originalTaskIds: Set<Long> = emptySet()
    private var nextKey = -1L

    init {
        revalidate()
        if (metricId != null) viewModelScope.launch { load(metricId) }
    }

    private suspend fun load(id: Long) {
        val metric = goals.getMetric(id) ?: return
        existing = metric
        val slots = goals.observeSlots(id).first()
        val tasks = goals.observeTasks(id).first()
        originalSlotIds = slots.map { it.id }.toSet()
        originalTaskIds = tasks.map { it.id }.toSet()
        val draft = MetricDraft(
            title = metric.title,
            role = metric.role,
            type = metric.type,
            cadence = metric.cadence,
            targetCount = metric.targetCount ?: 3,
            floorEnabled = metric.floorCount != null,
            floorCount = metric.floorCount ?: 1,
            unit = metric.unit.orEmpty(),
            baseline = metric.baselineValue?.let(::numberText).orEmpty(),
            targetValue = metric.targetValue?.let(::numberText).orEmpty(),
            targetUpper = metric.targetUpperValue?.let(::numberText).orEmpty(),
            direction = metric.direction ?: TargetDirection.HIGHER_IS_BETTER,
            ratingScale = metric.scaleMin != null,
            dueDay = metric.dueDay,
            milestoneStatus = metric.milestoneStatus ?: MilestoneStatus.ON_TRACK,
            slots = slots.map { SlotDraft(it.id, it.id, it.dayOfWeek, it.startMinute, it.durationMinutes, it.locationLabel, it.flexSwapDays) },
            tasks = tasks.map { TaskDraft(it.id, it.id, it.title, it.isDone, it.doneAt) },
        )
        val locked = logs.countActivityForMetric(id) > 0
        _state.update { it.copy(loaded = true, draft = draft, original = draft, typeLocked = locked) }
        revalidate()
    }

    fun update(transform: (MetricDraft) -> MetricDraft) {
        _state.update { current ->
            val next = transform(current.draft)
            current.copy(draft = if (current.typeLocked) next.copy(type = current.draft.type) else next)
        }
        revalidate()
    }

    fun addSlot() = update { it.copy(slots = it.slots + SlotDraft(key = nextKey--)) }
    fun updateSlot(key: Long, transform: (SlotDraft) -> SlotDraft) = update { d -> d.copy(slots = d.slots.map { if (it.key == key) transform(it) else it }) }
    fun removeSlot(key: Long) = update { d -> d.copy(slots = d.slots.filterNot { it.key == key }) }

    fun addTask() = update { it.copy(tasks = it.tasks + TaskDraft(key = nextKey--)) }
    fun updateTask(key: Long, transform: (TaskDraft) -> TaskDraft) = update { d -> d.copy(tasks = d.tasks.map { if (it.key == key) transform(it) else it }) }
    fun removeTask(key: Long) = update { d -> d.copy(tasks = d.tasks.filterNot { it.key == key }) }
    fun moveTask(from: Int, to: Int) = update { d ->
        if (from !in d.tasks.indices || to !in d.tasks.indices) d else d.copy(tasks = d.tasks.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun toggleTaskDone(key: Long) = updateTask(key) { task ->
        val done = !task.isDone
        task.copy(isDone = done, doneAt = if (done) now() else null)
    }

    private fun revalidate() {
        _state.update { current ->
            val metric = buildMetric(current.draft)
            val invalidSlots = if (current.draft.type == MetricType.SCHEDULED_ACTIVITY) {
                current.draft.slots.filter { MetricRules.validateSlot(slotOf(it, 0)).isNotEmpty() }.map { it.key }.toSet()
            } else {
                emptySet()
            }
            current.copy(issues = MetricRules.validate(metric), invalidSlots = invalidSlots)
        }
    }

    /** The domain metric this draft would save; per-type fields outside its type are cleared. */
    private fun buildMetric(draft: MetricDraft): Metric {
        val base = existing
        val numeric = draft.type == MetricType.NUMERIC_TRACKER
        val milestone = draft.type == MetricType.MILESTONE_PROJECT
        return Metric(
            id = base?.id ?: 0,
            categoryId = categoryId,
            title = draft.title.trim(),
            role = draft.role,
            type = draft.type,
            cadence = draft.cadence,
            cadenceAnchorDay = base?.cadenceAnchorDay ?: today(),
            targetCount = if (draft.isCountable) draft.targetCount else null,
            floorCount = if (draft.isCountable && draft.floorEnabled) draft.floorCount else null,
            unit = if (numeric) draft.unit.trim().ifEmpty { null } else null,
            baselineValue = if (numeric) draft.baseline.toDoubleOrNull() else null,
            targetValue = if (numeric) draft.targetValue.toDoubleOrNull() else null,
            targetUpperValue = if (numeric && draft.direction == TargetDirection.RANGE) draft.targetUpper.toDoubleOrNull() else null,
            direction = if (numeric) draft.direction else null,
            scaleMin = if (numeric && draft.ratingScale) RATING_MIN else null,
            scaleMax = if (numeric && draft.ratingScale) RATING_MAX else null,
            dueDay = if (milestone) draft.dueDay else null,
            milestoneStatus = if (milestone) draft.milestoneStatus else null,
            healthConnectSync = base?.healthConnectSync ?: false,
            allowedExerciseTypes = base?.allowedExerciseTypes ?: emptyList(),
            sortOrder = base?.sortOrder ?: 0,
            isActive = base?.isActive ?: true,
            createdAt = base?.createdAt ?: now(),
            archivedAt = base?.archivedAt,
        )
    }

    private fun slotOf(draft: SlotDraft, metricId: Long) = ScheduleSlot(
        id = draft.id,
        metricId = metricId,
        dayOfWeek = draft.day,
        startMinute = draft.startMinute,
        durationMinutes = draft.durationMinutes,
        locationLabel = draft.location.trim(),
        flexSwapDays = draft.flexDays - draft.day,
    )

    fun save() {
        val current = _state.value
        if (!current.canSave) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true) }
        val draft = current.draft
        val metric = buildMetric(draft)
        viewModelScope.launch {
            try {
                val id = transactions.inTransaction {
                    val id = if (existing == null) goals.addMetric(metric).getOrThrow() else metric.id.also { goals.updateMetric(metric).getOrThrow() }
                    val keptSlots = if (draft.type == MetricType.SCHEDULED_ACTIVITY) draft.slots else emptyList()
                    (originalSlotIds - keptSlots.map { it.id }.toSet()).forEach { goals.deleteSlot(it).getOrThrow() }
                    keptSlots.forEach { goals.saveSlot(slotOf(it, id)).getOrThrow() }
                    val keptTasks = if (draft.type == MetricType.MILESTONE_PROJECT) draft.tasks.filter { it.title.isNotBlank() } else emptyList()
                    (originalTaskIds - keptTasks.map { it.id }.toSet()).forEach { goals.deleteTask(it).getOrThrow() }
                    keptTasks.forEachIndexed { index, task ->
                        goals.saveTask(MilestoneTask(task.id, id, task.title.trim(), task.isDone, index, task.doneAt)).getOrThrow()
                    }
                    id
                }
                _state.update { it.copy(saving = false, original = it.draft) }
                eventChannel.send(EditorEvent.Saved(id))
            } catch (e: WriteFailure) {
                _state.update { it.copy(saving = false) }
                eventChannel.send(EditorEvent.Failed)
            }
        }
    }

    private fun numberText(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    private companion object {
        const val RATING_MIN = 1
        const val RATING_MAX = 5
    }
}
