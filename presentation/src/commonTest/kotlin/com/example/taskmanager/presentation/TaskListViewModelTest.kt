package com.example.taskmanager.presentation

import com.example.taskmanager.shared.InMemoryTaskApi
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class TaskListViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun loadsThenDeletes() = runTest {
        val viewModel = TaskListViewModel(InMemoryTaskApi(sampleData = true))
        viewModel.load()
        val loaded = assertIs<TaskListUiState.Loaded>(viewModel.state.value)
        assertEquals(3, loaded.tasks.size)

        viewModel.delete(loaded.tasks.first().id)
        assertEquals(2, assertIs<TaskListUiState.Loaded>(viewModel.state.value).tasks.size)
    }

    @Test
    fun emptyList() = runTest {
        val viewModel = TaskListViewModel(InMemoryTaskApi())
        viewModel.load()
        assertEquals(TaskListUiState.Empty, viewModel.state.value)
    }

    @Test
    fun clearViewModelCancelsItsScope() {
        val viewModel = TaskListViewModel(InMemoryTaskApi())
        clearViewModel(viewModel)
        assertFalse(viewModel.viewModelScope.isActive)
    }
}
