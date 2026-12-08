package com.example.taskmanager.server

import com.example.taskmanager.server.auth.TokenKeys
import com.example.taskmanager.server.users.User
import com.example.taskmanager.server.users.UserRepository
import com.example.taskmanager.server.users.UserRole
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.exposed.v1.jdbc.Database
import java.sql.DriverManager
import kotlin.uuid.Uuid

/** The password of every user [testApp] and [TestApp.createUser] create. */
const val PASSWORD = "correct horse"

private const val TEST_SECRET = "test-secret-test-secret-test-secret!"

/**
 * Runs [block] against the app on a fresh database (`test_<uuid>`) on the `TEST_DATABASE_URL` server
 * with the migrations applied, so tests run in parallel without cleanup. The databases disappear with
 * the tmpfs `postgres-test` container. Requests are sent as alice@example.com (a `USER`), with an
 * access token signed directly; [TestApp.asUser] switches users.
 */
fun testApp(block: suspend TestApp.() -> Unit) {
    val url = createTestDatabase()
    AppDatabase(url, maximumPoolSize = 2).use { database ->
        database.migrate()
        val keys = TokenKeys(TEST_SECRET)
        testApplication {
            application { module(database.exposed, keys) }
            val users = UserRepository(database.exposed)
            val alice = users.createPasswordUser("alice@example.com", PASSWORD, "alice", UserRole.USER)
            TestApp(this, url, database.exposed, keys, alice).block()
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
    val keys: TokenKeys,
    /** Whose access token [request] sends. */
    val user: User,
) {
    /** A client without credentials. */
    val client: HttpClient get() = builder.client

    val users = UserRepository(exposed)

    /** The same app, sending [other]'s access token. */
    fun asUser(other: User) = TestApp(builder, databaseUrl, exposed, keys, other)

    /** Creates a user who signs in with [PASSWORD]. */
    suspend fun createUser(email: String, role: UserRole = UserRole.USER): User =
        users.createPasswordUser(email, PASSWORD, email.substringBefore('@'), role)

    suspend fun request(method: HttpMethod, path: String, body: String? = null): Response =
        requestWithToken(method, path, body, keys.signAccessToken(user.id))

    /** A request with [token] as the bearer token, or without `Authorization` for `null`. */
    suspend fun requestWithToken(method: HttpMethod, path: String, body: String?, token: String?): Response {
        val response: HttpResponse = client.request(path) {
            this.method = method
            if (token != null) bearerAuth(token)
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

    suspend fun createTask(title: String): JsonObject = post("/api/tasks", buildJsonObject { put("title", title) }).json

    /** The number of rows in [table], bypassing the API. */
    fun count(table: String): Int =
        DriverManager.getConnection(databaseUrl.jdbcUrl, databaseUrl.user, databaseUrl.password).use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT count(*) FROM \"$table\"").use {
                    it.next()
                    it.getInt(1)
                }
            }
        }

    /** Runs SQL directly, bypassing the API. */
    fun execute(sql: String) {
        DriverManager.getConnection(databaseUrl.jdbcUrl, databaseUrl.user, databaseUrl.password).use { connection ->
            connection.createStatement().use { it.execute(sql) }
        }
    }
}

val JsonObject.id: String get() = getValue("id").jsonPrimitive.content
