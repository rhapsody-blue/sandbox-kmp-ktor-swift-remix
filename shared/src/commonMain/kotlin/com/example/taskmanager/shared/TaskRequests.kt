package com.example.taskmanager.shared

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * Body of `POST /api/tasks`. A `null` [description] is left out of the JSON: the API rejects
 * `"description": null` on create.
 */
data class CreateTaskRequest(val title: String, val description: String? = null) {
    fun toJson(): JsonObject = buildJsonObject {
        put("title", JsonPrimitive(title))
        if (description != null) put("description", JsonPrimitive(description))
    }
}

/** A field of a partial update: left out of the request, or set (possibly to `null`). */
sealed interface Patch<out T> {
    data object Unchanged : Patch<Nothing>

    data class Set<out T>(val value: T) : Patch<T>
}

/**
 * Body of `PUT /api/tasks/{id}`. [Patch.Unchanged] fields are left out; `description = Set(null)`
 * sends `null`, which clears the description.
 */
data class UpdateTaskRequest(
    val title: Patch<String> = Patch.Unchanged,
    val description: Patch<String?> = Patch.Unchanged,
    val status: Patch<TaskStatus> = Patch.Unchanged,
) {
    fun toJson(): JsonObject = buildJsonObject {
        if (title is Patch.Set) put("title", JsonPrimitive(title.value))
        if (description is Patch.Set) put("description", description.value?.let(::JsonPrimitive) ?: JsonNull)
        if (status is Patch.Set) put("status", JsonPrimitive(status.value.name))
    }
}
