package com.example.taskmanager.shared

import io.ktor.client.HttpClient
import io.ktor.http.HttpMethod
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.json.JsonObject

/**
 * [TaskApi] over HTTP with the contract's error bodies. [baseUrl] is the API root including `/api`,
 * e.g. `http://localhost:3011/api`. The default [client] uses the platform's engine (Java's HTTP
 * client on the JVM, `URLSession` on iOS, `fetch` on JS).
 *
 * Requests carry an access token from [tokens]. When the API rejects one (401), the request is sent
 * once more with a newer token; if that is rejected too, the session ends ([AccessTokenProvider.endSession])
 * and the call fails with [ApiError.Unauthorized] without a message. Signed out, calls fail the same way.
 */
class HttpTaskApi(baseUrl: String, private val tokens: AccessTokenProvider, client: HttpClient = HttpClient()) :
    TaskApi {
    private val api = ApiClient(baseUrl, client)

    override suspend fun list(): List<TaskItem> = decodeBody(send(HttpMethod.Get, "tasks"))

    override suspend fun get(id: String): TaskItem = decodeBody(send(HttpMethod.Get, taskPath(id)))

    override suspend fun create(request: CreateTaskRequest): TaskItem =
        decodeBody(send(HttpMethod.Post, "tasks", request.toJson()))

    override suspend fun update(id: String, request: UpdateTaskRequest): TaskItem =
        decodeBody(send(HttpMethod.Put, taskPath(id), request.toJson()))

    override suspend fun delete(id: String) {
        send(HttpMethod.Delete, taskPath(id))
    }

    private fun taskPath(id: String) = "tasks/${id.encodeURLPathPart()}"

    private suspend fun send(method: HttpMethod, path: String, body: JsonObject? = null): String =
        tokens.withAccessToken { token -> api.send(method, path, body, token) }
}
