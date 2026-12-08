package com.example.taskmanager.shared

import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject

/**
 * [TaskApi] over HTTP with the contract's error bodies. [baseUrl] is the API root including `/api`,
 * e.g. `http://localhost:3011/api`. The default [client] uses the platform's engine (Java's HTTP
 * client on the JVM, `URLSession` on iOS, `fetch` on JS).
 */
class HttpTaskApi(baseUrl: String, private val client: HttpClient = HttpClient()) : TaskApi {
    private val baseUrl = baseUrl.trimEnd('/')

    override suspend fun list(): List<TaskItem> = decode(send(HttpMethod.Get, "tasks"))

    override suspend fun get(id: String): TaskItem = decode(send(HttpMethod.Get, taskPath(id)))

    override suspend fun create(request: CreateTaskRequest): TaskItem =
        decode(send(HttpMethod.Post, "tasks", request.toJson()))

    override suspend fun update(id: String, request: UpdateTaskRequest): TaskItem =
        decode(send(HttpMethod.Put, taskPath(id), request.toJson()))

    override suspend fun delete(id: String) {
        send(HttpMethod.Delete, taskPath(id))
    }

    private fun taskPath(id: String) = "tasks/${id.encodeURLPathPart()}"

    /** Sends the request and returns the body of a 2xx response. Other outcomes become [ApiError]s. */
    private suspend fun send(method: HttpMethod, path: String, body: JsonObject? = null): String {
        val response: HttpResponse
        val text: String
        try {
            response = client.request("$baseUrl/$path") {
                this.method = method
                accept(ContentType.Application.Json)
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(TaskJson.encodeToString(JsonObject.serializer(), body))
                }
            }
            text = response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (!isTransportFailure(e)) throw e
            // Only the exception type: messages can contain URLs or response data.
            throw ApiError.Transport(e::class.simpleName ?: "request failed")
        }
        if (response.status.isSuccess()) return text

        val error = try {
            TaskJson.decodeFromString(ErrorBody.serializer(), text)
        } catch (_: Exception) {
            null
        }
        throw when (val status = response.status.value) {
            400 if error?.issues != null -> ApiError.Validation(error.issues)
            404 -> ApiError.NotFound()
            else -> ApiError.Http(status, error?.error)
        }
    }

    private inline fun <reified T> decode(text: String): T =
        try {
            TaskJson.decodeFromString(text)
        } catch (e: SerializationException) {
            throw ApiError.Decoding(e::class.simpleName ?: "decoding failed")
        } catch (e: IllegalArgumentException) {
            throw ApiError.Decoding(e::class.simpleName ?: "decoding failed")
        }

    @Serializable
    private class ErrorBody(val error: String? = null, val issues: List<ValidationIssue>? = null)
}

/**
 * Whether [error], thrown while sending a request or reading its body, means the request didn't
 * complete. Exceptions on every platform; on JS also `Error`, which Ktor's Js engine throws when
 * `fetch` fails ("Fail to fetch").
 */
internal expect fun isTransportFailure(error: Throwable): Boolean
