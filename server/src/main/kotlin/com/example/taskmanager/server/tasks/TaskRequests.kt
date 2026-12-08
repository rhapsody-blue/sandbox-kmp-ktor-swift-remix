package com.example.taskmanager.server.tasks

import com.example.taskmanager.server.AppError
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.TaskValidator
import com.example.taskmanager.shared.UpdateTaskRequest
import com.example.taskmanager.shared.ValidationIssue
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Request bodies of the task endpoints (`CreateTask` / `UpdateTask` in openapi.yaml), parsed from
// untyped JSON so every issue is reported at once and "absent" differs from `null`. Unknown keys
// are ignored (`status` on create too). Limits and messages come from TaskValidator in shared.

/** The title is required and trimmed; the description is optional, not trimmed, and can't be `null`. */
fun parseCreate(body: JsonElement): CreateTaskRequest {
    val fields = body.asObject()
    val issues = mutableListOf<ValidationIssue>()
    val title = if ("title" in fields) {
        title(fields.getValue("title"), issues)
    } else {
        issues += ValidationIssue("title", "Title is required")
        null
    }
    val description = fields["description"]?.let { description(it, nullable = false, issues) }
    if (issues.isNotEmpty() || title == null) throw AppError.Validation(issues)
    return CreateTaskRequest(title, (description as? Patch.Set)?.value)
}

/** A partial update: absent fields stay unchanged, `description: null` clears the description. */
fun parseUpdate(body: JsonElement): UpdateTaskRequest {
    val fields = body.asObject()
    val issues = mutableListOf<ValidationIssue>()
    val title = fields["title"]?.let { title(it, issues) }
    val description = fields["description"]?.let { description(it, nullable = true, issues) }
    val status = fields["status"]?.let { status(it, issues) }
    if (issues.isNotEmpty()) throw AppError.Validation(issues)
    return UpdateTaskRequest(
        title = title?.let { Patch.Set(it) } ?: Patch.Unchanged,
        description = description ?: Patch.Unchanged,
        status = status?.let { Patch.Set(it) } ?: Patch.Unchanged,
    )
}

/** True when the update changes nothing (an empty body). */
val UpdateTaskRequest.isEmpty: Boolean
    get() = title is Patch.Unchanged && description is Patch.Unchanged && status is Patch.Unchanged

private fun JsonElement.asObject(): JsonObject =
    this as? JsonObject ?: throw AppError.Validation(listOf(ValidationIssue("", "Expected an object")))

private fun JsonElement.stringOrNull(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun title(value: JsonElement, issues: MutableList<ValidationIssue>): String? {
    val raw = value.stringOrNull() ?: run {
        issues += ValidationIssue("title", "Title must be a string")
        return null
    }
    val problems = TaskValidator.issues(raw, null)
    issues += problems
    return if (problems.isEmpty()) raw.trim() else null
}

private fun description(value: JsonElement, nullable: Boolean, issues: MutableList<ValidationIssue>): Patch<String?>? {
    if (value is JsonNull && nullable) return Patch.Set(null)
    val text = value.stringOrNull() ?: run {
        issues += ValidationIssue("description", "Description must be a string")
        return null
    }
    val problems = TaskValidator.issues(null, text, titleRequired = false)
    issues += problems
    return if (problems.isEmpty()) Patch.Set(text) else null
}

private fun status(value: JsonElement, issues: MutableList<ValidationIssue>): TaskStatus? {
    val parsed = value.stringOrNull()?.let { name -> TaskStatus.entries.find { it.name == name } }
    if (parsed == null) issues += ValidationIssue("status", "Status must be one of TODO, IN_PROGRESS, DONE")
    return parsed
}
