package com.example.taskmanager.shared

import kotlin.coroutines.cancellation.CancellationException

/** The task operations of the API. [HttpTaskApi] talks to the server; [InMemoryTaskApi] backs tests and previews. */
interface TaskApi {
    /** Newest first. */
    @Throws(ApiError::class, CancellationException::class)
    suspend fun list(): List<TaskItem>

    @Throws(ApiError::class, CancellationException::class)
    suspend fun get(id: String): TaskItem

    @Throws(ApiError::class, CancellationException::class)
    suspend fun create(request: CreateTaskRequest): TaskItem

    @Throws(ApiError::class, CancellationException::class)
    suspend fun update(id: String, request: UpdateTaskRequest): TaskItem

    @Throws(ApiError::class, CancellationException::class)
    suspend fun delete(id: String)
}
