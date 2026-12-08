package com.example.taskmanager.server.tasks

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * The only serialization of a task (`Task` in openapi.yaml): camelCase and explicit fields, so a
 * column added later is never exposed by accident. `null` fields are written as `null`.
 */
@Serializable
data class TaskResponse(
    val id: String,
    val title: String,
    val description: String?,
    val status: String,
    val priority: String,
    val dueDate: String?,
    val createdAt: String,
    val updatedAt: String,
)

private val timestampFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

/** RFC 3339 in UTC with milliseconds (`2026-12-08T12:00:00.123Z`), like JavaScript's `toISOString()`. */
fun formatTimestamp(instant: Instant): String = timestampFormat.format(instant)
