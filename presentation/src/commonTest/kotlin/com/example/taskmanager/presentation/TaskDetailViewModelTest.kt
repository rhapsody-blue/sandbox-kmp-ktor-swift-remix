package com.example.taskmanager.presentation

import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.InMemoryTaskApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TaskDetailViewModelTest : ViewModelTest() {
    private suspend fun firstTask(api: FakeTaskApi) = api.list().first().also { api.calls.clear() }

    @Test
    fun showsTheInitialTaskAtOnceThenRefreshes() = runTest {
        val api = FakeTaskApi()
        val task = firstTask(api)
        val viewModel = TaskDetailViewModel(api, task.id, initial = task.copy(title = "Stale"))
        assertEquals("Stale", assertIs<TaskDetailUiState.Loaded>(viewModel.state.value).task.title)
        viewModel.load()
        assertEquals(task, assertIs<TaskDetailUiState.Loaded>(viewModel.state.value).task)
    }

    @Test
    fun missingTaskIsNotFound() = runTest {
        val viewModel = TaskDetailViewModel(FakeTaskApi(), "missing")
        assertEquals(TaskDetailUiState.Loading, viewModel.state.value)
        viewModel.load()
        assertEquals(TaskDetailUiState.NotFound, viewModel.state.value)
    }

    @Test
    fun failureWithoutATaskIsFailedButKeepsATaskItHas() = runTest {
        val api = FakeTaskApi()
        val task = firstTask(api)
        api.failNext = ApiError.Transport("IOException")
        val viewModel = TaskDetailViewModel(api, task.id)
        viewModel.refresh()
        assertIs<TaskDetailUiState.Failed>(viewModel.state.value)

        viewModel.refresh()
        api.failNext = ApiError.Transport("IOException")
        viewModel.refresh()
        assertEquals(task, assertIs<TaskDetailUiState.Loaded>(viewModel.state.value).task)
    }

    @Test
    fun taskSavedReplacesTheTask() = runTest {
        val api = FakeTaskApi()
        val task = firstTask(api)
        val viewModel = TaskDetailViewModel(api, task.id, initial = task)
        viewModel.taskSaved(task.copy(title = "Edited"))
        assertEquals("Edited", assertIs<TaskDetailUiState.Loaded>(viewModel.state.value).task.title)
        assertEquals(emptyList(), api.calls)
    }

    @Test
    fun deleteMarksTheScreenForClosing() = runTest {
        val api = FakeTaskApi()
        val task = firstTask(api)
        val viewModel = TaskDetailViewModel(api, task.id, initial = task)
        viewModel.delete()
        assertTrue(viewModel.isDeleted.value)
        assertFalse(viewModel.isDeleting.value)
        viewModel.delete()
        assertEquals(listOf("delete"), api.calls)
    }

    @Test
    fun deletingAMissingTaskCountsAsDeleted() = runTest {
        val viewModel = TaskDetailViewModel(InMemoryTaskApi(), "missing")
        viewModel.delete()
        assertTrue(viewModel.isDeleted.value)
    }

    @Test
    fun failedDeleteShowsAnAlert() = runTest {
        val api = FakeTaskApi()
        val task = firstTask(api)
        val viewModel = TaskDetailViewModel(api, task.id, initial = task)
        api.failNext = ApiError.Http(503, null)
        viewModel.delete()
        assertFalse(viewModel.isDeleted.value)
        assertEquals("The server ran into a problem. Please try again.", viewModel.deleteError.value)
        viewModel.dismissDeleteError()
        assertEquals(null, viewModel.deleteError.value)
    }
}
