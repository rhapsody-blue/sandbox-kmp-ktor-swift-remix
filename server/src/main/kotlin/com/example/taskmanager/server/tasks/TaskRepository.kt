package com.example.taskmanager.server.tasks

import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.UpdateTaskRequest
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update

/** Task queries. Each call is one transaction on the IO dispatcher (JDBC blocks). `null` means "no such task". */
class TaskRepository(private val database: Database) {
    suspend fun list(): List<TaskResponse> = tx {
        TasksTable.selectAll().orderBy(TasksTable.createdAt, SortOrder.DESC).map { it.toResponse() }
    }

    suspend fun get(id: Uuid): TaskResponse? = tx { find(id) }

    suspend fun create(request: CreateTaskRequest): TaskResponse = tx {
        val id = Uuid.generateV7()
        val now = now()
        TasksTable.insert {
            it[TasksTable.id] = id
            it[title] = request.title
            it[description] = request.description
            it[status] = "TODO"
            it[priority] = "MEDIUM"
            it[createdAt] = now
            it[updatedAt] = now
        }
        find(id)!!
    }

    /** An empty request changes nothing, `updatedAt` included. */
    suspend fun update(id: Uuid, request: UpdateTaskRequest): TaskResponse? = tx {
        if (!request.isEmpty) {
            TasksTable.update({ TasksTable.id eq id }) {
                (request.title as? Patch.Set)?.let { patch -> it[title] = patch.value }
                (request.description as? Patch.Set)?.let { patch -> it[description] = patch.value }
                (request.status as? Patch.Set)?.let { patch -> it[status] = patch.value.name }
                it[updatedAt] = now()
            }
        }
        find(id)
    }

    /** Returns whether a task was deleted. */
    suspend fun delete(id: Uuid): Boolean = tx { TasksTable.deleteWhere { TasksTable.id eq id } > 0 }

    private fun find(id: Uuid): TaskResponse? =
        TasksTable.selectAll().where { TasksTable.id eq id }.singleOrNull()?.toResponse()

    private suspend fun <T> tx(block: () -> T): T =
        withContext(Dispatchers.IO) { suspendTransaction(database) { block() } }

    // PostgreSQL keeps microseconds.
    private fun now(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS)
}

private fun ResultRow.toResponse() = TaskResponse(
    id = this[TasksTable.id].toString(),
    title = this[TasksTable.title],
    description = this[TasksTable.description],
    status = this[TasksTable.status],
    priority = this[TasksTable.priority],
    dueDate = this[TasksTable.dueDate]?.let { formatTimestamp(it.toInstant()) },
    createdAt = formatTimestamp(this[TasksTable.createdAt].toInstant()),
    updatedAt = formatTimestamp(this[TasksTable.updatedAt].toInstant()),
)
