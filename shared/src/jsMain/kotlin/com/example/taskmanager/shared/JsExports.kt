@file:OptIn(ExperimentalJsExport::class)

package com.example.taskmanager.shared

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

/**
 * Plain, JS-friendly view of [TaskItem]: strings instead of `Instant`, the
 * status as its wire value plus its label.
 */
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
class JsValidationIssue(val path: String, val message: String)

/**
 * [ApiError] as seen from TypeScript. `kind` is one of `"notFound"`, `"validation"`, `"http"`,
 * `"transport"`; `issues` is filled for `"validation"`, `status` for `"http"`.
 */
@JsExport
class JsApiError(
    val kind: String,
    message: String,
    val status: Int?,
    val issues: Array<JsValidationIssue>,
) : Exception(message)

/** Promise-based facade over [TaskApi] for the Remix server. Failures reject with [JsApiError]. */
@JsExport
class JsTaskApi internal constructor(private val api: TaskApi) {
    suspend fun list(): Array<JsTask> = rethrowing { api.list().map { it.toJs() }.toTypedArray() }

    suspend fun get(id: String): JsTask = rethrowing { api.get(id).toJs() }

    suspend fun create(title: String, description: String?): JsTask =
        rethrowing { api.create(title, description).toJs() }

    suspend fun delete(id: String) = rethrowing { api.delete(id) }
}

private inline fun <T> rethrowing(block: () -> T): T =
    try {
        block()
    } catch (e: ApiError) {
        throw when (e) {
            is ApiError.NotFound -> JsApiError("notFound", e.message.orEmpty(), null, emptyArray())
            is ApiError.Validation -> JsApiError(
                "validation",
                e.message.orEmpty(),
                null,
                e.issues.map { JsValidationIssue(it.path, it.message) }.toTypedArray(),
            )
            is ApiError.Http -> JsApiError("http", e.message.orEmpty(), e.status, emptyArray())
            is ApiError.Transport -> JsApiError("transport", e.message.orEmpty(), null, emptyArray())
        }
    }

@JsExport
fun createInMemoryTaskApi(sampleData: Boolean): JsTaskApi = JsTaskApi(InMemoryTaskApi(sampleData))

@JsExport
fun validateTask(title: String?, description: String?): Array<JsValidationIssue> =
    TaskValidator.issues(title, description)
        .map { JsValidationIssue(it.path, it.message) }
        .toTypedArray()

/** Phase 0 check that Ktor Client (Js engine) works from Node: GET `<baseUrl>/api/health`. */
@JsExport
suspend fun fetchHealth(baseUrl: String): String =
    HttpClient().use { client -> client.get("$baseUrl/api/health").bodyAsText() }

private fun TaskItem.toJs() = JsTask(
    id = id,
    title = title,
    description = description,
    status = status.name,
    statusLabel = status.label,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(),
)
