package com.example.taskmanager.server

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class SecurityHeadersTest {
    @Test
    fun everyResponseCarriesTheSecurityHeaders() = testApp {
        val responses = listOf(
            get("/api/health") to HttpStatusCode.OK,
            post("/api/tasks", JsonObject(emptyMap())) to HttpStatusCode.BadRequest,
            get("/api/tasks/00000000-0000-0000-0000-000000000000") to HttpStatusCode.NotFound,
            get("/api/nope") to HttpStatusCode.NotFound,
        )
        for ((response, status) in responses) {
            assertEquals(status, response.status)
            SECURITY_HEADERS.forEach { (name, value) -> assertEquals(value, response.headers[name], name) }
        }
    }
}
