package com.example.taskmanager.presentation

import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.InMemoryTaskApi
import com.example.taskmanager.shared.TaskApi
import com.example.taskmanager.shared.TaskItem
import com.example.taskmanager.shared.UpdateTaskRequest

/** [InMemoryTaskApi] whose next call fails with [failNext], recording what was called. */
class FakeTaskApi(sampleData: Boolean = true) : TaskApi {
    private val delegate = InMemoryTaskApi(sampleData)
    var failNext: ApiError? = null
    val calls = mutableListOf<String>()

    private fun call(name: String) {
        calls += name
        failNext?.let {
            failNext = null
            throw it
        }
    }

    override suspend fun list(): List<TaskItem> = call("list").let { delegate.list() }

    override suspend fun get(id: String): TaskItem = call("get").let { delegate.get(id) }

    override suspend fun create(request: CreateTaskRequest): TaskItem = call("create").let { delegate.create(request) }

    override suspend fun update(id: String, request: UpdateTaskRequest): TaskItem =
        call("update").let { delegate.update(id, request) }

    override suspend fun delete(id: String) = call("delete").let { delegate.delete(id) }
}
