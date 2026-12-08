package com.example.taskmanager.shared

import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Errors from [TaskApi]; the screens show different messages for each. */
sealed class ApiError(message: String) : Exception(message) {
    class NotFound : ApiError("Task not found")

    class Validation(val issues: List<ValidationIssue>) : ApiError("Request validation failed")

    class Http(val status: Int, message: String) : ApiError(message)

    class Transport(message: String) : ApiError(message)
}

interface TaskApi {
    @Throws(ApiError::class, kotlin.coroutines.cancellation.CancellationException::class)
    suspend fun list(): List<TaskItem>

    @Throws(ApiError::class, kotlin.coroutines.cancellation.CancellationException::class)
    suspend fun get(id: String): TaskItem

    @Throws(ApiError::class, kotlin.coroutines.cancellation.CancellationException::class)
    suspend fun create(title: String, description: String?): TaskItem

    @Throws(ApiError::class, kotlin.coroutines.cancellation.CancellationException::class)
    suspend fun delete(id: String)
}

/** An in-memory [TaskApi] for tests and UI tests. Applies the API's validation. */
class InMemoryTaskApi(sampleData: Boolean = false) : TaskApi {
    private val mutex = Mutex()
    private val tasks = mutableListOf<TaskItem>()

    init {
        if (sampleData) {
            listOf("Prepare project proposal", "Review pull requests", "Plan sprint").forEach { title ->
                tasks += newTask(title, null)
            }
        }
    }

    override suspend fun list(): List<TaskItem> = mutex.withLock { tasks.sortedByDescending { it.createdAt } }

    override suspend fun get(id: String): TaskItem = mutex.withLock { tasks.find { it.id == id } ?: throw ApiError.NotFound() }

    override suspend fun create(title: String, description: String?): TaskItem {
        val issues = TaskValidator.issues(title, description)
        if (issues.isNotEmpty()) throw ApiError.Validation(issues)
        return mutex.withLock { newTask(title.trim(), description).also { tasks += it } }
    }

    override suspend fun delete(id: String) {
        mutex.withLock { if (!tasks.removeAll { it.id == id }) throw ApiError.NotFound() }
    }

    private fun newTask(title: String, description: String?): TaskItem {
        val now = Clock.System.now()
        return TaskItem(id = Uuid.generateV7().toString(), title = title, description = description, createdAt = now, updatedAt = now)
    }
}
