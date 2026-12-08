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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TaskListUiState {
    data object Loading : TaskListUiState

    data object Empty : TaskListUiState

    /** [refreshError] is set when a later refresh failed; the tasks shown are then the previous ones. */
    data class Loaded(val tasks: List<TaskItem>, val refreshError: String? = null) : TaskListUiState

    data class Failed(val message: String, val canRetry: Boolean) : TaskListUiState
}

/** The task list: loading, empty state, errors with Retry, and deleting a row. */
class TaskListViewModel(private val api: TaskApi) : ViewModel() {
    private val _state = MutableStateFlow<TaskListUiState>(TaskListUiState.Loading)
    val state: StateFlow<TaskListUiState> = _state.asStateFlow()

    /** Shown as an alert ("Could not delete the task") until [dismissDeleteError]. */
    private val _deleteError = MutableStateFlow<String?>(null)
    val deleteError: StateFlow<String?> = _deleteError.asStateFlow()

    /** Loads (or reloads) the list. A reload keeps showing the current tasks while it runs. */
    fun load() {
        viewModelScope.launch { fetch() }
    }

    /** [load] that returns when done, for pull-to-refresh. */
    suspend fun refresh() {
        viewModelScope.launch { fetch() }.join()
    }

    /** Deletes a task. A task that is already gone counts as deleted. */
    fun delete(id: String) {
        viewModelScope.launch {
            try {
                api.delete(id)
            } catch (_: ApiError.NotFound) {
                // Deleted elsewhere: the outcome the user asked for.
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _deleteError.value = userMessageOf(e)
                return@launch
            }
            _state.update { state ->
                if (state !is TaskListUiState.Loaded) return@update state
                val tasks = state.tasks.filterNot { it.id == id }
                if (tasks.isEmpty()) TaskListUiState.Empty else state.copy(tasks = tasks)
            }
        }
    }

    fun dismissDeleteError() {
        _deleteError.value = null
    }

    private suspend fun fetch() {
        val current = _state.value
        if (current !is TaskListUiState.Loaded) _state.value = TaskListUiState.Loading
        _state.value = try {
            val tasks = api.list()
            if (tasks.isEmpty()) TaskListUiState.Empty else TaskListUiState.Loaded(tasks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (current is TaskListUiState.Loaded) {
                current.copy(refreshError = userMessageOf(e))
            } else {
                TaskListUiState.Failed(userMessageOf(e), canRetry = (e as? ApiError)?.isRetryable ?: true)
            }
        }
    }
}
