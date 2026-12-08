package com.example.taskmanager.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.TaskApi
import com.example.taskmanager.shared.TaskItem
import com.example.taskmanager.shared.userMessageOf
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TaskDetailUiState {
    data object Loading : TaskDetailUiState

    data class Loaded(val task: TaskItem) : TaskDetailUiState

    data object NotFound : TaskDetailUiState

    data class Failed(val message: String, val canRetry: Boolean) : TaskDetailUiState
}

/**
 * One task. [initial] (e.g. the row the user tapped) shows at once and is refreshed by [load].
 * After a successful [delete], [isDeleted] turns true and the screen should close.
 */
class TaskDetailViewModel(private val api: TaskApi, val id: String, initial: TaskItem? = null) : ViewModel() {
    private val _state = MutableStateFlow(initial?.let(TaskDetailUiState::Loaded) ?: TaskDetailUiState.Loading)
    val state: StateFlow<TaskDetailUiState> = _state.asStateFlow()

    private val _isDeleting = MutableStateFlow(false)
    val isDeleting: StateFlow<Boolean> = _isDeleting.asStateFlow()

    /** Shown as an alert ("Could not delete the task") until [dismissDeleteError]. */
    private val _deleteError = MutableStateFlow<String?>(null)
    val deleteError: StateFlow<String?> = _deleteError.asStateFlow()

    private val _isDeleted = MutableStateFlow(false)
    val isDeleted: StateFlow<Boolean> = _isDeleted.asStateFlow()

    fun load() {
        viewModelScope.launch { fetch() }
    }

    /** [load] that returns when done, for pull-to-refresh. */
    suspend fun refresh() {
        viewModelScope.launch { fetch() }.join()
    }

    /** Shows the task returned by the edit form without another request. */
    fun taskSaved(task: TaskItem) {
        if (task.id == id) _state.value = TaskDetailUiState.Loaded(task)
    }

    /** Deletes the task. A task that is already gone counts as deleted. */
    fun delete() {
        if (_isDeleting.value || _isDeleted.value) return
        _isDeleting.value = true
        viewModelScope.launch {
            try {
                api.delete(id)
                _isDeleted.value = true
            } catch (_: ApiError.NotFound) {
                _isDeleted.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _deleteError.value = userMessageOf(e)
            } finally {
                _isDeleting.value = false
            }
        }
    }

    fun dismissDeleteError() {
        _deleteError.value = null
    }

    private suspend fun fetch() {
        val current = _state.value
        if (current !is TaskDetailUiState.Loaded) _state.value = TaskDetailUiState.Loading
        _state.value = try {
            TaskDetailUiState.Loaded(api.get(id))
        } catch (_: ApiError.NotFound) {
            TaskDetailUiState.NotFound
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Keep showing the task we have when a refresh fails.
            if (current is TaskDetailUiState.Loaded) {
                current
            } else {
                TaskDetailUiState.Failed(userMessageOf(e), canRetry = (e as? ApiError)?.isRetryable ?: true)
            }
        }
    }
}
