package com.example.taskmanager.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.TaskItem
import com.example.taskmanager.shared.TaskApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TaskListUiState {
    data object Loading : TaskListUiState

    data object Empty : TaskListUiState

    data class Loaded(val tasks: List<TaskItem>) : TaskListUiState

    data class Failed(val message: String) : TaskListUiState
}

class TaskListViewModel(private val api: TaskApi) : ViewModel() {
    private val _state = MutableStateFlow<TaskListUiState>(TaskListUiState.Loading)
    val state: StateFlow<TaskListUiState> = _state.asStateFlow()

    private val _alert = MutableStateFlow<String?>(null)

    /** A one-off error message (for example a failed delete), shown as an alert. */
    val alert: StateFlow<String?> = _alert.asStateFlow()

    fun load() {
        viewModelScope.launch {
            if (_state.value !is TaskListUiState.Loaded) _state.value = TaskListUiState.Loading
            _state.value =
                try {
                    val tasks = api.list()
                    if (tasks.isEmpty()) TaskListUiState.Empty else TaskListUiState.Loaded(tasks)
                } catch (e: ApiError) {
                    TaskListUiState.Failed("An unexpected error occurred.")
                }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            try {
                api.delete(id)
            } catch (e: ApiError.NotFound) {
                // Already gone: reloading removes it from the list.
            } catch (e: ApiError) {
                _alert.value = "The task could not be deleted."
            }
            load()
        }
    }

    fun dismissAlert() {
        _alert.value = null
    }
}
