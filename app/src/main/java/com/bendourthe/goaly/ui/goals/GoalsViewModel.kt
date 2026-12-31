package com.bendourthe.goaly.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.model.MetricRules
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.scoring.DialSegment
import com.bendourthe.goaly.domain.usecase.ObserveDialState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MetricRow(val metric: Metric, val needsAttention: Boolean)

data class CategoryRow(
    val category: Category,
    val metrics: List<MetricRow>,
    /** This week's progress and goal across scored metrics; goal 0 when nothing is scored. */
    val progress: Int,
    val goal: Int,
)

data class GoalsUiState(val loading: Boolean = true, val categories: List<CategoryRow> = emptyList())

sealed interface GoalsMessage {
    data class CategoryArchived(val id: Long, val name: String) : GoalsMessage
    data class MetricArchived(val id: Long, val title: String) : GoalsMessage
    data object SaveFailed : GoalsMessage
}

/**
 * The Goals list. Drag reordering updates a pending order immediately and persists it on drop;
 * the pending order is kept until the database reflects it, so the list never flickers back.
 */
class GoalsViewModel(
    private val goals: GoalRepository,
    observeDialState: ObserveDialState,
    private val now: () -> Long,
) : ViewModel() {

    private val pendingCategoryOrder = MutableStateFlow<List<Long>?>(null)
    private val pendingMetricOrder = MutableStateFlow<Map<Long, List<Long>>>(emptyMap())

    private val segments: Flow<Map<Long, DialSegment>> = observeDialState()
        .map { state -> state.segments.associateBy { it.categoryId } }
        .onStart { emit(emptyMap()) }

    val state: StateFlow<GoalsUiState> = combine(
        goals.observeActiveCategories(),
        goals.observeAllMetrics(),
        segments,
        pendingCategoryOrder,
        pendingMetricOrder,
    ) { categories, metrics, segmentsById, categoryOrder, metricOrders ->
        val ordered = categoryOrder?.let { order -> categories.sortedBy { order.indexOf(it.id).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE } } ?: categories
        GoalsUiState(
            loading = false,
            categories = ordered.map { category ->
                val own = metrics.filter { it.categoryId == category.id && it.isActive }
                val order = metricOrders[category.id]
                val sorted = order?.let { o -> own.sortedBy { o.indexOf(it.id).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE } } ?: own
                val segment = segmentsById[category.id]
                CategoryRow(
                    category = category,
                    metrics = sorted.map { MetricRow(it, needsAttention = !MetricRules.isValid(it)) },
                    progress = segment?.progress ?: 0,
                    goal = segment?.goal ?: 0,
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GoalsUiState())

    private val messageChannel = Channel<GoalsMessage>(Channel.BUFFERED)
    val messages: Flow<GoalsMessage> = messageChannel.receiveAsFlow()

    fun moveCategory(from: Int, to: Int) {
        val current = pendingCategoryOrder.value ?: state.value.categories.map { it.category.id }
        if (from !in current.indices || to !in current.indices) return
        pendingCategoryOrder.value = current.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun commitCategoryOrder() {
        val order = pendingCategoryOrder.value ?: return
        viewModelScope.launch {
            goals.reorderCategories(order)
                .onSuccess { goals.observeActiveCategories().first { list -> list.map { it.id } == order } }
                .onFailure { messageChannel.send(GoalsMessage.SaveFailed) }
            pendingCategoryOrder.value = null
        }
    }

    fun moveMetric(categoryId: Long, from: Int, to: Int) {
        val current = pendingMetricOrder.value[categoryId]
            ?: state.value.categories.firstOrNull { it.category.id == categoryId }?.metrics?.map { it.metric.id }
            ?: return
        if (from !in current.indices || to !in current.indices) return
        pendingMetricOrder.value = pendingMetricOrder.value + (categoryId to current.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun commitMetricOrder(categoryId: Long) {
        val order = pendingMetricOrder.value[categoryId] ?: return
        viewModelScope.launch {
            goals.reorderMetrics(categoryId, order)
                .onSuccess { goals.observeMetrics(categoryId).first { list -> list.filter { it.isActive }.map { it.id } == order } }
                .onFailure { messageChannel.send(GoalsMessage.SaveFailed) }
            pendingMetricOrder.value = pendingMetricOrder.value - categoryId
        }
    }

    fun archiveCategory(category: Category) {
        viewModelScope.launch {
            goals.archiveCategory(category.id, now())
                .onSuccess { messageChannel.send(GoalsMessage.CategoryArchived(category.id, category.name)) }
                .onFailure { messageChannel.send(GoalsMessage.SaveFailed) }
        }
    }

    fun restoreCategory(id: Long) {
        viewModelScope.launch { goals.restoreCategory(id).onFailure { messageChannel.send(GoalsMessage.SaveFailed) } }
    }

    fun archiveMetric(metric: Metric) {
        viewModelScope.launch {
            goals.archiveMetric(metric.id, now())
                .onSuccess { messageChannel.send(GoalsMessage.MetricArchived(metric.id, metric.title)) }
                .onFailure { messageChannel.send(GoalsMessage.SaveFailed) }
        }
    }

    fun restoreMetric(id: Long) {
        viewModelScope.launch { goals.restoreMetric(id).onFailure { messageChannel.send(GoalsMessage.SaveFailed) } }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
