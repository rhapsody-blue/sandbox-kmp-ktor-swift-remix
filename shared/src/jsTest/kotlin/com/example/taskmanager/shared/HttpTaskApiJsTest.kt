package com.example.taskmanager.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest

/** `HttpTaskApi` with the real Js engine (Node's `fetch`), not `MockEngine`. */
class HttpTaskApiJsTest {
    @Test
    fun unreachableServersAreTransportErrors() = runTest {
        // Nothing listens on port 1, and `fetch` refuses it as a bad port anyway.
        val error = assertFailsWith<ApiError.Transport> { HttpTaskApi("http://127.0.0.1:1/api").list() }
        assertEquals(true, error.isRetryable)

        val jsError = assertFailsWith<JsApiError> { createHttpTaskApi("http://127.0.0.1:1/api").list() }
        assertEquals("transport", jsError.kind)
    }
}
