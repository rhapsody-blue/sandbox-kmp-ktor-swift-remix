package com.example.taskmanager.shared

import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A task as returned by the API (`Task` in openapi.yaml). Named `TaskItem` to avoid clashing with Swift concurrency's `Task`. */
@Serializable
data class TaskItem(
    val id: String,
    val title: String,
    val description: String? = null,
    val status: TaskStatus = TaskStatus.TODO,
    val priority: String = "MEDIUM",
    val dueDate: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
)

@Serializable
enum class TaskStatus(val label: String) {
    @SerialName("TODO")
    TODO("To do"),

    @SerialName("IN_PROGRESS")
    IN_PROGRESS("In progress"),

    @SerialName("DONE")
    DONE("Done"),
}
