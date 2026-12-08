@file:OptIn(ExperimentalJsExport::class)

package com.example.taskmanager.shared

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlin.coroutines.cancellation.CancellationException

// The whole JavaScript surface of `shared`, used by the Remix server as `#shared`. Common types are
// not exported directly (`List`, `Instant`, and sealed classes map poorly): these wrappers use
// arrays, strings, and plain classes, and `suspend` functions become Promise-returning ones.

/** [TaskItem] for JavaScript: timestamps as ISO 8601 strings, the status as its wire value plus its label. */
@JsExport
class JsTask(
    val id: String,
    val title: String,
    val description: String?,
    val status: String,
    val statusLabel: String,
    val createdAt: String,
    val updatedAt: String,
)

@JsExport
class JsTaskStatus(val value: String, val label: String)

@JsExport
class JsValidationIssue(val path: String, val message: String)

/**
 * [ApiError] for JavaScript. [kind] is `"validation"`, `"notFound"`, `"http"`, `"transport"`, or
 * `"decoding"`; [issues] is filled for `"validation"` and [status] for `"http"`.
 */
@JsExport
class JsApiError(
    val kind: String,
    message: String,
    val status: Int?,
    val issues: Array<JsValidationIssue>,
    val userMessage: String,
    val retryable: Boolean,
) : Exception(message)

/** Promise-based [TaskApi]. Every method rejects with [JsApiError] on failure. */
@JsExport
class JsTaskApi internal constructor(private val api: TaskApi) {
    suspend fun list(): Array<JsTask> = rethrowing { api.list().map { it.toJs() }.toTypedArray() }

    suspend fun get(id: String): JsTask = rethrowing { api.get(id).toJs() }

    suspend fun create(title: String, description: String?): JsTask =
        rethrowing { api.create(CreateTaskRequest(title, description)).toJs() }

    /** Sets all three fields (the edit form always sends them). A `null` description clears it. */
    suspend fun update(id: String, title: String, description: String?, status: String): JsTask = rethrowing {
        val parsed = TaskStatus.entries.find { it.name == status }
            ?: throw ApiError.Validation(
                listOf(ValidationIssue("status", "Status must be one of TODO, IN_PROGRESS, DONE")),
            )
        api.update(
            id,
            UpdateTaskRequest(
                title = Patch.Set(title),
                description = Patch.Set(description),
                status = Patch.Set(parsed),
            ),
        ).toJs()
    }

    suspend fun delete(id: String): Unit = rethrowing { api.delete(id) }
}

/** @param baseUrl the API root including `/api`, e.g. `http://api:3011/api`. */
@JsExport
fun createHttpTaskApi(baseUrl: String): JsTaskApi = JsTaskApi(HttpTaskApi(baseUrl))

@JsExport
fun createInMemoryTaskApi(sampleData: Boolean): JsTaskApi = JsTaskApi(InMemoryTaskApi(sampleData))

@JsExport
fun taskStatuses(): Array<JsTaskStatus> = TaskStatus.entries.map { JsTaskStatus(it.name, it.label) }.toTypedArray()

/** [TaskValidator.issues] for a create or edit form. */
@JsExport
fun validateTask(title: String?, description: String?): Array<JsValidationIssue> =
    TaskValidator.issues(title, description).map { it.toJs() }.toTypedArray()

/** GET `<baseUrl>/api/health` and return the body. Rejects with a `"transport"` [JsApiError]. */
@JsExport
suspend fun fetchHealth(baseUrl: String): String = rethrowing {
    try {
        HttpClient().use { client -> client.get("$baseUrl/api/health").bodyAsText() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw ApiError.Transport(e::class.simpleName ?: "request failed")
    }
}

private inline fun <T> rethrowing(block: () -> T): T = try {
    block()
} catch (e: ApiError) {
    throw JsApiError(
        kind = when (e) {
            is ApiError.Validation -> "validation"
            is ApiError.NotFound -> "notFound"
            is ApiError.Http -> "http"
            is ApiError.Transport -> "transport"
            is ApiError.Decoding -> "decoding"
        },
        message = e.message.orEmpty(),
        status = (e as? ApiError.Http)?.status,
        issues = (e as? ApiError.Validation)?.issues.orEmpty().map { it.toJs() }.toTypedArray(),
        userMessage = e.userMessage,
        retryable = e.isRetryable,
    )
}

private fun ValidationIssue.toJs() = JsValidationIssue(path, message)

private fun TaskItem.toJs() = JsTask(
    id = id,
    title = title,
    description = description,
    status = status.name,
    statusLabel = status.label,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(),
)
