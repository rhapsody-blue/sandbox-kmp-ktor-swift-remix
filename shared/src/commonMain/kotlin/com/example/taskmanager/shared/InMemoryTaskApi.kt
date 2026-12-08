package com.example.taskmanager.shared

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * A [TaskApi] in memory, for tests, previews, and UI tests. It applies the API's validation and
 * returns the same errors. Timestamps advance by a millisecond per change, so the order is stable.
 */
class InMemoryTaskApi(sampleData: Boolean = false) : TaskApi {
    private val mutex = Mutex()
    private val tasks = mutableListOf<TaskItem>()
    private var lastTime: Instant = Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds())

    init {
        if (sampleData) {
            tasks += newTask("Book flights", null, TaskStatus.DONE)
            tasks += newTask("Review pull request", null, TaskStatus.IN_PROGRESS)
            tasks += newTask("Prepare project proposal", "Outline and budget", TaskStatus.TODO)
        }
    }

    override suspend fun list(): List<TaskItem> = mutex.withLock { tasks.sortedByDescending { it.createdAt } }

    override suspend fun get(id: String): TaskItem = mutex.withLock { find(id) }

    override suspend fun create(request: CreateTaskRequest): TaskItem {
        val issues = TaskValidator.issues(request.title, request.description)
        if (issues.isNotEmpty()) throw ApiError.Validation(issues)
        return mutex.withLock {
            newTask(request.title.trim(), request.description, TaskStatus.TODO).also { tasks += it }
        }
    }

    override suspend fun update(id: String, request: UpdateTaskRequest): TaskItem {
        val title = (request.title as? Patch.Set)?.value
        val description = (request.description as? Patch.Set)?.value
        val issues = TaskValidator.issues(title, description, titleRequired = false)
        if (issues.isNotEmpty()) throw ApiError.Validation(issues)
        return mutex.withLock {
            val task = find(id)
            val updated = task.copy(
                title = title?.trim() ?: task.title,
                description = if (request.description is Patch.Set) description else task.description,
                status = (request.status as? Patch.Set)?.value ?: task.status,
                updatedAt = tick(),
            )
            tasks[tasks.indexOf(task)] = updated
            updated
        }
    }

    override suspend fun delete(id: String) {
        mutex.withLock { if (!tasks.removeAll { it.id == id }) throw ApiError.NotFound() }
    }

    private fun find(id: String): TaskItem = tasks.find { it.id == id } ?: throw ApiError.NotFound()

    private fun newTask(title: String, description: String?, status: TaskStatus): TaskItem {
        val now = tick()
        return TaskItem(
            id = Uuid.generateV7().toString(),
            title = title,
            description = description,
            status = status,
            createdAt = now,
            updatedAt = now,
        )
    }

    private fun tick(): Instant {
        lastTime += 1.milliseconds
        return lastTime
    }
}
