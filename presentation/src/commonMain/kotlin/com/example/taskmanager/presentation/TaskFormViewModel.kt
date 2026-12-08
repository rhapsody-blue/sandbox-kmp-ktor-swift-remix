package com.example.taskmanager.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.TaskApi
import com.example.taskmanager.shared.TaskItem
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.TaskValidator
import com.example.taskmanager.shared.UpdateTaskRequest
import com.example.taskmanager.shared.ValidationIssue
import com.example.taskmanager.shared.userMessageOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class TaskFormState(
    val title: String = "",
    val description: String = "",
    val status: TaskStatus = TaskStatus.TODO,
    val titleError: String? = null,
    val descriptionError: String? = null,
    val statusError: String? = null,
    /** An error that is not about one field (network, server, not found). */
    val formError: String? = null,
    val isSubmitting: Boolean = false,
    /** Set once the task is saved; the form should then close. */
    val savedTask: TaskItem? = null,
)

/**
 * The create form (`task == null`) or the edit form for [task]. Texts follow sandbox-rails-hotwire.
 * Fields are validated with the API's rules before sending; the API's own issues are shown the same way.
 */
class TaskFormViewModel(private val api: TaskApi, val task: TaskItem? = null) : ViewModel() {
    private val _state = MutableStateFlow(
        TaskFormState(
            title = task?.title.orEmpty(),
            description = task?.description.orEmpty(),
            status = task?.status ?: TaskStatus.TODO,
        ),
    )
    val state: StateFlow<TaskFormState> = _state.asStateFlow()

    val isEditing: Boolean get() = task != null
    val navigationTitle: String get() = if (isEditing) "Edit task" else "Create a task"
    val subtitle: String get() =
        if (isEditing) "Make changes to keep things up to date." else "Write it down, then make it happen."
    val submitLabel: String get() = if (isEditing) "Save changes" else "Create task"

    /** The status choices of the edit form, in display order. */
    val statuses: List<TaskStatus> get() = TaskStatus.entries

    fun setTitle(value: String) = _state.update { it.copy(title = value, titleError = null) }

    fun setDescription(value: String) = _state.update { it.copy(description = value, descriptionError = null) }

    fun setStatus(value: TaskStatus) = _state.update { it.copy(status = value, statusError = null) }

    /**
     * Validates and saves. Title and description are trimmed; an empty description is left out on
     * create and cleared (`null`) on edit.
     */
    fun submit() {
        val current = _state.value
        if (current.isSubmitting || current.savedTask != null) return
        val title = current.title.trim()
        val description = current.description.trim().ifEmpty { null }

        val issues = TaskValidator.issues(title, description)
        if (issues.isNotEmpty()) {
            _state.value = current.withIssues(issues)
            return
        }
        _state.value =
            current.copy(
                titleError = null,
                descriptionError = null,
                statusError = null,
                formError = null,
                isSubmitting = true,
            )

        viewModelScope.launch {
            try {
                val saved = if (task == null) {
                    api.create(CreateTaskRequest(title, description))
                } else {
                    api.update(
                        task.id,
                        UpdateTaskRequest(Patch.Set(title), Patch.Set(description), Patch.Set(current.status)),
                    )
                }
                _state.update { it.copy(isSubmitting = false, savedTask = saved) }
            } catch (e: ApiError.Validation) {
                _state.update { it.withIssues(e.issues).copy(isSubmitting = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isSubmitting = false, formError = userMessageOf(e)) }
            }
        }
    }

    /** The first issue per field goes next to it; issues for other paths become the form error. */
    private fun TaskFormState.withIssues(issues: List<ValidationIssue>): TaskFormState {
        fun first(path: String) = issues.firstOrNull { it.path == path }?.message
        val other = issues.filter { it.path !in FIELDS }.map { it.message }
        return copy(
            titleError = first("title"),
            descriptionError = first("description"),
            statusError = first("status"),
            formError = other.distinct().joinToString(" ").ifEmpty { null },
        )
    }

    private companion object {
        val FIELDS = setOf("title", "description", "status")
    }
}
