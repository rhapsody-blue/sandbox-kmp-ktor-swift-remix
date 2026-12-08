package com.example.taskmanager.presentation

import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.ValidationIssue
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TaskFormViewModelTest : ViewModelTest() {
    @Test
    fun createTrimsAndLeavesOutAnEmptyDescription() = runTest {
        val api = FakeTaskApi(sampleData = false)
        val viewModel = TaskFormViewModel(api)
        assertFalse(viewModel.isEditing)
        assertEquals("Create task", viewModel.submitLabel)

        viewModel.setTitle("  Write docs  ")
        viewModel.setDescription("   ")
        viewModel.submit()

        val saved = assertNotNull(viewModel.state.value.savedTask)
        assertEquals("Write docs", saved.title)
        assertEquals(null, saved.description)
        assertEquals(TaskStatus.TODO, saved.status)
        assertFalse(viewModel.state.value.isSubmitting)
        assertEquals(listOf(saved), api.list())
    }

    @Test
    fun validationErrorsShowBeforeSending() = runTest {
        val api = FakeTaskApi(sampleData = false)
        val viewModel = TaskFormViewModel(api)
        viewModel.setDescription("x".repeat(2001))
        viewModel.submit()
        assertEquals("Title is required", viewModel.state.value.titleError)
        assertEquals("Description must be 2000 characters or fewer", viewModel.state.value.descriptionError)
        assertEquals(emptyList(), api.calls)

        // Editing a field clears its error.
        viewModel.setTitle("A")
        assertEquals(null, viewModel.state.value.titleError)
        assertEquals("Description must be 2000 characters or fewer", viewModel.state.value.descriptionError)
    }

    @Test
    fun apiIssuesGoToTheirFields() = runTest {
        val api = FakeTaskApi(sampleData = false)
        val viewModel = TaskFormViewModel(api)
        viewModel.setTitle("A")
        api.failNext = ApiError.Validation(
            listOf(
                ValidationIssue("title", "Title is taken"),
                ValidationIssue("title", "Second title issue"),
                ValidationIssue("", "Expected an object"),
            ),
        )
        viewModel.submit()
        val state = viewModel.state.value
        assertEquals("Title is taken", state.titleError)
        assertEquals("Expected an object", state.formError)
        assertEquals(null, state.savedTask)
        assertFalse(state.isSubmitting)
    }

    @Test
    fun otherFailuresBecomeTheFormError() = runTest {
        val api = FakeTaskApi(sampleData = false)
        val viewModel = TaskFormViewModel(api)
        viewModel.setTitle("A")
        api.failNext = ApiError.Transport("IOException")
        viewModel.submit()
        assertEquals(
            "Could not reach the server. Check your connection and try again.",
            viewModel.state.value.formError,
        )

        viewModel.submit()
        assertEquals(null, viewModel.state.value.formError)
        assertNotNull(viewModel.state.value.savedTask)
    }

    @Test
    fun editSendsAllFieldsAndClearsAnEmptyDescription() = runTest {
        val api = FakeTaskApi()
        val task = api.list().first { it.description != null }
        val viewModel = TaskFormViewModel(api, task)
        assertTrue(viewModel.isEditing)
        assertEquals("Edit task", viewModel.navigationTitle)
        assertEquals(task.title, viewModel.state.value.title)
        assertEquals(task.description, viewModel.state.value.description)

        viewModel.setDescription("")
        viewModel.setStatus(TaskStatus.DONE)
        viewModel.submit()

        val saved = assertNotNull(viewModel.state.value.savedTask)
        assertEquals(task.id, saved.id)
        assertEquals(null, saved.description)
        assertEquals(TaskStatus.DONE, saved.status)
    }

    @Test
    fun editOfADeletedTaskShowsNotFound() = runTest {
        val api = FakeTaskApi()
        val task = api.list().first()
        api.delete(task.id)
        val viewModel = TaskFormViewModel(api, task)
        viewModel.submit()
        assertEquals("Task not found.", viewModel.state.value.formError)
    }
}
