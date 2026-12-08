package com.example.taskmanager.server

import io.ktor.client.HttpClient
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.sql.DriverManager
import kotlin.uuid.Uuid
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * Runs [block] against the app on a fresh database (`test_<uuid>`) on the `TEST_DATABASE_URL` server
 * with the migrations applied, so tests run in parallel without cleanup. The databases disappear with
 * the tmpfs `postgres-test` container.
 */
fun testApp(block: suspend TestApp.() -> Unit) {
    val url = createTestDatabase()
    AppDatabase(url, maximumPoolSize = 2).use { database ->
        database.migrate()
        testApplication {
            application { module(database.exposed) }
            TestApp(this, url, database.exposed).block()
        }
    }
}

private fun createTestDatabase(): DatabaseUrl {
    val url = System.getenv("TEST_DATABASE_URL")
        ?: error("TEST_DATABASE_URL is not set: run the server tests with `make test-api`")
    val server = DatabaseUrl.parse(url)
    val name = "test_" + Uuid.random().toHexString()
    DriverManager.getConnection(server.jdbcUrl, server.user, server.password).use { connection ->
        connection.createStatement().use { it.execute("CREATE DATABASE \"$name\"") }
    }
    return server.withDatabase(name)
}

class Response(val status: HttpStatusCode, val headers: Headers, val text: String) {
    /** The body as JSON; `null` for an empty body. */
    val body: JsonElement = if (text.isEmpty()) JsonNull else Json.parseToJsonElement(text)
    val json: JsonObject get() = body.jsonObject
}

class TestApp(
    private val builder: ApplicationTestBuilder,
    private val databaseUrl: DatabaseUrl,
    /** The app's own connection pool, for Exposed queries in tests. */
    val exposed: Database,
) {
    val client: HttpClient get() = builder.client

    suspend fun request(method: HttpMethod, path: String, body: String? = null): Response {
        val response: HttpResponse = client.request(path) {
            this.method = method
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        return Response(response.status, response.headers, response.bodyAsText())
    }

    suspend fun get(path: String) = request(HttpMethod.Get, path)

    suspend fun post(path: String, body: JsonElement) = request(HttpMethod.Post, path, body.toString())

    suspend fun put(path: String, body: JsonElement) = request(HttpMethod.Put, path, body.toString())

    suspend fun delete(path: String) = request(HttpMethod.Delete, path)

    suspend fun createTask(title: String): JsonObject =
        post("/api/tasks", buildJsonObject { put("title", title) }).json

    /** Runs SQL directly, bypassing the API. */
    fun execute(sql: String) {
        DriverManager.getConnection(databaseUrl.jdbcUrl, databaseUrl.user, databaseUrl.password).use { connection ->
            connection.createStatement().use { it.execute(sql) }
        }
    }
}

val JsonObject.id: String get() = getValue("id").jsonPrimitive.content
