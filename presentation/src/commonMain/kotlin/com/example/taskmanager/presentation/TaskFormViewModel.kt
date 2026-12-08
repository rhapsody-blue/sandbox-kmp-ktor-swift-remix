package com.example.taskmanager.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.TaskApi
import com.example.taskmanager.shared.TaskValidator
import com.example.taskmanager.shared.ValidationIssue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TaskFormState(
    val title: String = "",
    val description: String = "",
    val titleError: String? = null,
    val descriptionError: String? = null,
    val formError: String? = null,
    val isSubmitting: Boolean = false,
    /** Set once the task is saved; the screen then closes. */
    val savedTaskId: String? = null,
)

class TaskFormViewModel(private val api: TaskApi) : ViewModel() {
    private val _state = MutableStateFlow(TaskFormState())
    val state: StateFlow<TaskFormState> = _state.asStateFlow()

    fun setTitle(value: String) = _state.update { it.copy(title = value, titleError = null) }

    fun setDescription(value: String) = _state.update { it.copy(description = value, descriptionError = null) }

    fun submit() {
        val current = _state.value
        if (current.isSubmitting) return
        val description = current.description.ifBlank { null }
        val issues = TaskValidator.issues(current.title, description)
        if (issues.isNotEmpty()) {
            _state.value = current.withIssues(issues)
            return
        }
        _state.value = current.copy(isSubmitting = true, formError = null)
        viewModelScope.launch {
            _state.value =
                try {
                    val task = api.create(current.title, description)
                    _state.value.copy(isSubmitting = false, savedTaskId = task.id)
                } catch (e: ApiError.Validation) {
                    _state.value.copy(isSubmitting = false).withIssues(e.issues)
                } catch (e: ApiError) {
                    _state.value.copy(isSubmitting = false, formError = "An unexpected error occurred.")
                }
        }
    }
}

private fun TaskFormState.withIssues(issues: List<ValidationIssue>) =
    copy(
        titleError = issues.firstOrNull { it.path == "title" }?.message,
        descriptionError = issues.firstOrNull { it.path == "description" }?.message,
    )
