package com.example.taskmanager.server

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthTest {
    @Test
    fun healthReturnsOk() = testApplication {
        application { module() }
        val response = client.get("/api/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("""{"status":"ok"}""", response.bodyAsText())
    }

    @Test
    fun unknownApiPathReturnsJson404() = testApplication {
        application { module() }
        val response = client.get("/api/nope")
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals("""{"error":"Not Found"}""", response.bodyAsText())
    }
}
