package com.example.taskmanager.shared

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant

/** `HttpTaskApi` with the real Js engine (Node's `fetch`), not `MockEngine`. */
class HttpTaskApiJsTest {
    @Test
    fun unreachableServersAreTransportErrors() = runTest {
        // Nothing listens on port 1, and `fetch` refuses it as a bad port anyway.
        val error = assertFailsWith<ApiError.Transport> { HttpTaskApi("http://127.0.0.1:1/api", FakeTokens()).list() }
        assertEquals(true, error.isRetryable)

        val session = StoredSession(
            "access",
            "refresh",
            Instant.parse("2999-01-01T00:00:00Z"),
            InMemoryAuthApi.developmentAccounts.first().user,
        )
        val connection = createHttpBackend("http://127.0.0.1:1/api").connect(session.toJson())!!
        val jsError = assertFailsWith<JsApiError> { connection.tasks.list() }
        assertEquals("transport", jsError.kind)
    }
}
