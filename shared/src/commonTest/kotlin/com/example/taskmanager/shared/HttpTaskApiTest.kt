package com.example.taskmanager.shared

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class HttpTaskApiTest {
    private val taskJson =
        """{"id":"t1","title":"A","description":null,"status":"TODO","priority":"MEDIUM","dueDate":null,""" +
            """"createdAt":"2026-12-08T00:00:00.000Z","updatedAt":"2026-12-08T00:00:00.000Z"}"""

    private val requests = mutableListOf<Pair<HttpRequestData, String>>()
    private val tokens = FakeTokens()

    private fun api(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = HttpTaskApi(
        "http://api.test/api/",
        tokens,
        HttpClient(
            MockEngine { request ->
                requests += request to request.body.toByteArray().decodeToString()
                handler(request)
            },
        ),
    )

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    @Test
    fun listGetsTasks() = runTest {
        val tasks = api { json("[$taskJson]") }.list()
        assertEquals(listOf("A"), tasks.map { it.title })
        val (request, _) = requests.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("http://api.test/api/tasks", request.url.toString())
    }

    @Test
    fun requestsCarryTheAccessToken() = runTest {
        api { json("[]") }.list()
        assertEquals("Bearer access-1", requests.single().first.headers[HttpHeaders.Authorization])
    }

    @Test
    fun aRefusedTokenIsRefreshedOnceAndTheRequestRetried() = runTest {
        val tasks = api {
            if (it.headers[HttpHeaders.Authorization] == "Bearer access-1") {
                json("""{"error":"Invalid or expired access token"}""", HttpStatusCode.Unauthorized)
            } else {
                json("[$taskJson]")
            }
        }.list()
        assertEquals(1, tasks.size)
        assertEquals(listOf("access-1"), tokens.rejected)
        assertEquals(
            listOf("Bearer access-1", "Bearer access-2"),
            requests.map { it.first.headers[HttpHeaders.Authorization] },
        )
    }

    @Test
    fun aRefusedFreshTokenEndsTheSession() = runTest {
        val error = assertFailsWith<ApiError.Unauthorized> {
            api { json("""{"error":"Invalid or expired access token"}""", HttpStatusCode.Unauthorized) }.list()
        }
        assertEquals(null, error.apiMessage)
        assertEquals("Your session has expired. Please log in again.", error.userMessage)
        assertEquals(listOf("access-2"), tokens.ended)
        assertEquals(2, requests.size)
    }

    @Test
    fun signedOutCallsFailWithoutARequest() = runTest {
        tokens.token = null
        assertFailsWith<ApiError.Unauthorized> { api { json("[]") }.list() }
        assertEquals(0, requests.size)
    }

    @Test
    fun aRefusedRefreshFailsWithoutRetrying() = runTest {
        tokens.refreshed = null
        assertFailsWith<ApiError.Unauthorized> {
            api { json("""{"error":"Invalid or expired access token"}""", HttpStatusCode.Unauthorized) }.list()
        }
        assertEquals(1, requests.size)
    }

    @Test
    fun createAndUpdateSendJsonBodies() = runTest {
        val api = api {
            json(
                taskJson,
                if (it.method ==
                    HttpMethod.Post
                ) {
                    HttpStatusCode.Created
                } else {
                    HttpStatusCode.OK
                },
            )
        }
        api.create(CreateTaskRequest("A"))
        api.update("t 1", UpdateTaskRequest(description = Patch.Set(null)))
        assertEquals(listOf(HttpMethod.Post, HttpMethod.Put), requests.map { it.first.method })
        assertEquals(listOf("""{"title":"A"}""", """{"description":null}"""), requests.map { it.second })
        assertEquals("http://api.test/api/tasks/t%201", requests[1].first.url.toString())
        assertEquals("application/json", requests[0].first.body.contentType?.toString()?.substringBefore(';'))
    }

    @Test
    fun deleteAcceptsNoContent() = runTest {
        api { respond("", HttpStatusCode.NoContent) }.delete("t1")
        assertEquals(HttpMethod.Delete, requests.single().first.method)
    }

    @Test
    fun badRequestWithIssuesIsValidation() = runTest {
        val error = assertFailsWith<ApiError.Validation> {
            api {
                json(
                    """{"error":"Request validation failed","issues":[{"path":"title","message":"Title is required"}]}""",
                    HttpStatusCode.BadRequest,
                )
            }.create(CreateTaskRequest(""))
        }
        assertEquals(listOf(ValidationIssue("title", "Title is required")), error.issues)
    }

    @Test
    fun badRequestWithoutIssuesIsHttp() = runTest {
        val error = assertFailsWith<ApiError.Http> {
            api {
                json("""{"error":"Malformed JSON in request body"}""", HttpStatusCode.BadRequest)
            }.create(CreateTaskRequest("A"))
        }
        assertEquals(400, error.status)
        assertEquals("Malformed JSON in request body", error.userMessage)
        assertEquals(false, error.isRetryable)
    }

    @Test
    fun notFound() = runTest {
        assertFailsWith<ApiError.NotFound> {
            api { json("""{"error":"Task not found"}""", HttpStatusCode.NotFound) }.get("x")
        }
    }

    @Test
    fun serverErrorsAreRetryableAndHideTheBody() = runTest {
        val error =
            assertFailsWith<ApiError.Http> { api { respond("<html>oops</html>", HttpStatusCode.BadGateway) }.list() }
        assertEquals(502, error.status)
        assertEquals("The server ran into a problem. Please try again.", error.userMessage)
        assertEquals(true, error.isRetryable)
    }

    @Test
    fun unexpectedBodiesAreDecodingErrors() = runTest {
        assertIs<ApiError.Decoding>(assertFailsWith<ApiError> { api { json("""{"tasks":[]}""") }.list() })
        assertIs<ApiError.Decoding>(assertFailsWith<ApiError> { api { json("""[{"id":"1"}]""") }.list() })
    }

    @Test
    fun failedRequestsAreTransportErrors() = runTest {
        val error =
            assertFailsWith<ApiError.Transport> { api { throw IllegalStateException("connection refused") }.list() }
        assertEquals(true, error.isRetryable)
    }
}
