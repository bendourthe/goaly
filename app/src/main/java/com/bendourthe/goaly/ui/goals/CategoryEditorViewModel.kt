package com.bendourthe.goaly.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.Category
import com.bendourthe.goaly.domain.repository.GoalRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoryDraft(
    val name: String = "",
    val description: String = "",
    val iconKey: String = Category.DEFAULT_ICON_KEY,
    val accentKey: AccentKey = AccentKey.SAGE_EMERALD,
)

data class CategoryEditorState(
    val isNew: Boolean,
    val loaded: Boolean,
    val draft: CategoryDraft = CategoryDraft(),
    val original: CategoryDraft = CategoryDraft(),
    val showErrors: Boolean = false,
    val saving: Boolean = false,
) {
    val nameError: Boolean get() = draft.name.isBlank() || draft.name.trim().length > MAX_NAME
    val canSave: Boolean get() = !nameError && !saving
    val isDirty: Boolean get() = draft != original

    companion object {
        const val MAX_NAME = 40
    }
}

sealed interface EditorEvent {
    data class Saved(val id: Long) : EditorEvent
    data object Failed : EditorEvent
}

class CategoryEditorViewModel(
    private val goals: GoalRepository,
    private val now: () -> Long,
    private val categoryId: Long?,
    private val afterSave: suspend (Long) -> Unit = {},
) : ViewModel() {

    private val _state = MutableStateFlow(CategoryEditorState(isNew = categoryId == null, loaded = categoryId == null))
    val state: StateFlow<CategoryEditorState> = _state.asStateFlow()

    private val eventChannel = Channel<EditorEvent>(Channel.BUFFERED)
    val events: Flow<EditorEvent> = eventChannel.receiveAsFlow()

    private var existing: Category? = null

    init {
        if (categoryId != null) {
            viewModelScope.launch {
                val category = goals.getCategory(categoryId)
                existing = category
                val draft = category?.let { CategoryDraft(it.name, it.description, it.iconKey, it.accentKey) } ?: CategoryDraft()
                _state.update { it.copy(loaded = true, draft = draft, original = draft) }
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(draft = it.draft.copy(name = value)) }
    fun setDescription(value: String) = _state.update { it.copy(draft = it.draft.copy(description = value)) }
    fun setIcon(key: String) = _state.update { it.copy(draft = it.draft.copy(iconKey = key)) }
    fun setAccent(key: AccentKey) = _state.update { it.copy(draft = it.draft.copy(accentKey = key)) }

    fun save() {
        val current = _state.value
        if (current.nameError) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true) }
        val draft = current.draft
        viewModelScope.launch {
            val base = existing
            val result = if (base == null) {
                goals.addCategory(Category(name = draft.name.trim(), description = draft.description.trim(), iconKey = draft.iconKey, accentKey = draft.accentKey, createdAt = now()))
            } else {
                goals.updateCategory(base.copy(name = draft.name.trim(), description = draft.description.trim(), iconKey = draft.iconKey, accentKey = draft.accentKey)).map { base.id }
            }
            result
                .onSuccess { id ->
                    afterSave(id)
                    _state.update { it.copy(saving = false, original = it.draft) }
                    eventChannel.send(EditorEvent.Saved(id))
                }
                .onFailure {
                    _state.update { it.copy(saving = false) }
                    eventChannel.send(EditorEvent.Failed)
                }
        }
    }
}
