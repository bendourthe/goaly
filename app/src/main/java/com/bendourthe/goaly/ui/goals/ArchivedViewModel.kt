package com.bendourthe.goaly.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.model.Metric
import com.bendourthe.goaly.domain.repository.GoalRepository
import com.bendourthe.goaly.domain.repository.LogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArchivedUiState(
    val categories: List<Category> = emptyList(),
    /** Inactive metrics whose category is still active. */
    val metrics: List<Metric> = emptyList(),
)

/** A pending permanent delete awaiting confirmation, with the number of logs it removes. */
data class DeleteRequest(val name: String, val logCount: Int, val categoryId: Long? = null, val metricId: Long? = null)

class ArchivedViewModel(
    private val goals: GoalRepository,
    private val logs: LogRepository,
) : ViewModel() {

    val state: StateFlow<ArchivedUiState> = combine(
        goals.observeArchivedCategories(),
        goals.observeInactiveMetrics(),
        goals.observeActiveCategories(),
    ) { archived, inactive, active ->
        val activeIds = active.map { it.id }.toSet()
        ArchivedUiState(archived, inactive.filter { it.categoryId in activeIds })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ArchivedUiState())

    private val _deleteRequest = MutableStateFlow<DeleteRequest?>(null)
    val deleteRequest: StateFlow<DeleteRequest?> = _deleteRequest.asStateFlow()

    fun restoreCategory(id: Long) {
        viewModelScope.launch { goals.restoreCategory(id) }
    }

    fun restoreMetric(id: Long) {
        viewModelScope.launch { goals.restoreMetric(id) }
    }

    fun requestDeleteCategory(category: Category) {
        viewModelScope.launch {
            val metricIds = goals.observeMetrics(category.id).first().map { it.id }
            val count = metricIds.sumOf { logs.countActivityForMetric(it) }
            _deleteRequest.value = DeleteRequest(category.name, count, categoryId = category.id)
        }
    }

    fun requestDeleteMetric(metric: Metric) {
        viewModelScope.launch {
            _deleteRequest.value = DeleteRequest(metric.title, logs.countActivityForMetric(metric.id), metricId = metric.id)
        }
    }

    fun confirmDelete() {
        val request = _deleteRequest.value ?: return
        _deleteRequest.value = null
        viewModelScope.launch {
            request.categoryId?.let { goals.deleteCategory(it) }
            request.metricId?.let { goals.deleteMetric(it) }
        }
    }

    fun cancelDelete() {
        _deleteRequest.value = null
    }
}
