package com.example.taskmanager.server.tasks

import com.example.taskmanager.server.auth.CurrentUser
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.UpdateTaskRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.uuid.Uuid

/**
 * Task queries for a [viewer]: users see only their own tasks, admins every task. Other users' tasks
 * are reported like missing ones (`null`). Each call is one transaction on the IO dispatcher (JDBC
 * blocks).
 */
class TaskRepository(private val database: Database) {
    /** The tasks [viewer] may see, newest first. */
    suspend fun list(viewer: CurrentUser): List<TaskResponse> = tx {
        TasksTable.selectAll()
            .apply { if (!viewer.isAdmin) where { TasksTable.ownerId eq viewer.id } }
            .orderBy(TasksTable.createdAt, SortOrder.DESC)
            .map { it.toResponse() }
    }

    suspend fun get(viewer: CurrentUser, id: Uuid): TaskResponse? = tx { find(viewer, id) }

    /** [owner] becomes the owner. */
    suspend fun create(owner: CurrentUser, request: CreateTaskRequest): TaskResponse = tx {
        val id = Uuid.generateV7()
        val now = now()
        TasksTable.insert {
            it[TasksTable.id] = id
            it[ownerId] = owner.id
            it[title] = request.title
            it[description] = request.description
            it[status] = "TODO"
            it[priority] = "MEDIUM"
            it[createdAt] = now
            it[updatedAt] = now
        }
        find(owner, id)!!
    }

    /** An empty request changes nothing, `updatedAt` included. */
    suspend fun update(viewer: CurrentUser, id: Uuid, request: UpdateTaskRequest): TaskResponse? = tx {
        if (find(viewer, id) == null) return@tx null
        if (!request.isEmpty) {
            TasksTable.update({ TasksTable.id eq id }) {
                (request.title as? Patch.Set)?.let { patch -> it[title] = patch.value }
                (request.description as? Patch.Set)?.let { patch -> it[description] = patch.value }
                (request.status as? Patch.Set)?.let { patch -> it[status] = patch.value.name }
                it[updatedAt] = now()
            }
        }
        find(viewer, id)
    }

    /** Returns whether a task was deleted. */
    suspend fun delete(viewer: CurrentUser, id: Uuid): Boolean = tx {
        TasksTable.deleteWhere { visible(viewer, id) } > 0
    }

    private fun find(viewer: CurrentUser, id: Uuid): TaskResponse? =
        TasksTable.selectAll().where { visible(viewer, id) }.singleOrNull()?.toResponse()

    private fun visible(viewer: CurrentUser, id: Uuid): Op<Boolean> =
        if (viewer.isAdmin) TasksTable.id eq id else (TasksTable.id eq id) and (TasksTable.ownerId eq viewer.id)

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
