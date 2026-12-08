package com.example.taskmanager.presentation

import androidx.lifecycle.viewModelScope
import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.TaskItem
import com.example.taskmanager.shared.ValidationIssue
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

class TaskListViewModelTest : ViewModelTest() {
    @Test
    fun startsLoadingThenShowsTasksNewestFirst() = runTest {
        val viewModel = TaskListViewModel(FakeTaskApi())
        assertEquals(TaskListUiState.Loading, viewModel.state.value)
        viewModel.load()
        val loaded = assertIs<TaskListUiState.Loaded>(viewModel.state.value)
        assertEquals(
            listOf("Prepare project proposal", "Review pull request", "Book flights"),
            loaded.tasks.map(TaskItem::title),
        )
    }

    @Test
    fun emptyList() = runTest {
        val viewModel = TaskListViewModel(FakeTaskApi(sampleData = false))
        viewModel.refresh()
        assertEquals(TaskListUiState.Empty, viewModel.state.value)
    }

    @Test
    fun failureOffersRetryOnlyWhenItCanHelp() = runTest {
        val api = FakeTaskApi()
        val viewModel = TaskListViewModel(api)
        api.failNext = ApiError.Transport("IOException")
        viewModel.load()
        assertEquals(
            TaskListUiState.Failed("Could not reach the server. Check your connection and try again.", canRetry = true),
            viewModel.state.value,
        )

        api.failNext = ApiError.Http(403, "Forbidden")
        viewModel.load()
        assertEquals(TaskListUiState.Failed("Forbidden", canRetry = false), viewModel.state.value)

        viewModel.load()
        assertIs<TaskListUiState.Loaded>(viewModel.state.value)
    }

    @Test
    fun failedRefreshKeepsTheTasks() = runTest {
        val api = FakeTaskApi()
        val viewModel = TaskListViewModel(api)
        viewModel.load()
        api.failNext = ApiError.Http(500, null)
        viewModel.refresh()
        val loaded = assertIs<TaskListUiState.Loaded>(viewModel.state.value)
        assertEquals(3, loaded.tasks.size)
        assertEquals("The server ran into a problem. Please try again.", loaded.refreshError)

        viewModel.refresh()
        assertEquals(null, assertIs<TaskListUiState.Loaded>(viewModel.state.value).refreshError)
    }

    @Test
    fun deleteRemovesTheRowWithoutReloading() = runTest {
        val api = FakeTaskApi()
        val viewModel = TaskListViewModel(api)
        viewModel.load()
        val ids = assertIs<TaskListUiState.Loaded>(viewModel.state.value).tasks.map { it.id }

        viewModel.delete(ids[0])
        assertEquals(ids.drop(1), assertIs<TaskListUiState.Loaded>(viewModel.state.value).tasks.map { it.id })
        assertEquals(listOf("list", "delete"), api.calls)

        // Already deleted elsewhere: removed all the same.
        api.failNext = ApiError.NotFound()
        viewModel.delete(ids[1])
        viewModel.delete(ids[2])
        assertEquals(TaskListUiState.Empty, viewModel.state.value)
        assertEquals(null, viewModel.deleteError.value)
    }

    @Test
    fun failedDeleteKeepsTheRowAndShowsAnAlert() = runTest {
        val api = FakeTaskApi()
        val viewModel = TaskListViewModel(api)
        viewModel.load()
        val id = assertIs<TaskListUiState.Loaded>(viewModel.state.value).tasks.first().id

        api.failNext = ApiError.Validation(listOf(ValidationIssue("id", "bad")))
        viewModel.delete(id)
        assertEquals(3, assertIs<TaskListUiState.Loaded>(viewModel.state.value).tasks.size)
        assertEquals("Please fix the errors below.", viewModel.deleteError.value)

        viewModel.dismissDeleteError()
        assertEquals(null, viewModel.deleteError.value)
    }

    @Test
    fun clearViewModelCancelsItsScope() {
        val viewModel = TaskListViewModel(FakeTaskApi())
        clearViewModel(viewModel)
        assertFalse(viewModel.viewModelScope.isActive)
    }
}
