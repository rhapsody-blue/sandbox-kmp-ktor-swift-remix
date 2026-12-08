package com.example.taskmanager.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.serialization.json.Json

class HealthTest {
    @Test
    fun healthReturnsOkWithARequestId() = testApp {
        val response = get("/api/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(Json.parseToJsonElement("""{"status":"ok"}"""), response.body)
        assertNotNull(response.headers[HttpHeaders.XRequestId])
    }

    @Test
    fun unknownApiRoutesReturnJson404() = testApp {
        val response = get("/api/nope")
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals(Json.parseToJsonElement("""{"error":"Not Found"}"""), response.body)
    }
}
