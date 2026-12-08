package com.example.taskmanager.server

import com.example.taskmanager.server.tasks.TaskRepository
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.UpdateTaskRequest
import kotlin.uuid.Uuid
import kotlinx.coroutines.runBlocking

/** Development data: the other sandboxes' sample tasks. Idempotent (skips titles that exist). */
fun main() = runBlocking {
    // Two connections: Flyway holds one for its lock while migrating on another.
    AppDatabase(Config.fromEnv().database, maximumPoolSize = 2).use { database ->
        database.migrate()
        val tasks = TaskRepository(database.exposed)
        val existing = tasks.list().map { it.title }.toSet()
        val samples = listOf(
            Triple("Prepare project proposal", "Outline goals, scope, and timeline.", TaskStatus.IN_PROGRESS),
            Triple("Review pull requests", "Check the open PRs before the weekly sync.", TaskStatus.TODO),
            Triple("Set up CI pipeline", null, TaskStatus.DONE),
        )
        for ((title, description, status) in samples) {
            if (title in existing) continue
            val task = tasks.create(CreateTaskRequest(title, description))
            if (status != TaskStatus.TODO) {
                tasks.update(Uuid.parse(task.id), UpdateTaskRequest(status = Patch.Set(status)))
            }
            println("Created task \"$title\"")
        }
    }
}
