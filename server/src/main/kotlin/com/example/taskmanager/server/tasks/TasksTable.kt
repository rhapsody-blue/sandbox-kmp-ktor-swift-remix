package com.example.taskmanager.server.tasks

import com.example.taskmanager.server.users.UsersTable
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.TaskValidator
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.between
import org.jetbrains.exposed.v1.core.charLength
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/**
 * The `tasks` table. The schema itself comes from the Flyway migrations (`db/migration`);
 * DatabaseSchemaTest checks that this definition still matches them.
 */
object TasksTable : Table("tasks") {
    val id = uuid("id")
    val title = text("title")
    val description = text("description").nullable()
    val status = varchar("status", 20)
    val priority = varchar("priority", 20)
    val dueDate = timestampWithTimeZone("due_date").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
    val ownerId = uuid("owner_id")
        .references(
            UsersTable.id,
            onDelete = ReferenceOption.CASCADE,
            onUpdate = ReferenceOption.NO_ACTION,
            fkName = "tasks_owner_id_fkey",
        )

    override val primaryKey = PrimaryKey(id)

    init {
        // Declared so the schema check sees them; the migration's index is `created_at DESC`.
        index("index_tasks_by_created_at", false, createdAt)
        index("index_tasks_by_owner_id", false, ownerId)
        check("tasks_title_length") { title.charLength().between(1, TaskValidator.TITLE_MAX_LENGTH) }
        check("tasks_description_length") { description.charLength() lessEq TaskValidator.DESCRIPTION_MAX_LENGTH }
        check("tasks_status") { status inList TaskStatus.entries.map { it.name } }
        check("tasks_priority") { priority inList listOf("LOW", "MEDIUM", "HIGH") }
    }
}
