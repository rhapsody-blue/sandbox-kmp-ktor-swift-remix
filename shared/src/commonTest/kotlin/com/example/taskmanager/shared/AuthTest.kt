package com.example.taskmanager.shared

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AuthTest {
    private val userJson = """{"id":"u1","email":"alice@example.com","displayName":"Alice","role":"ADMIN"}"""
    private val tokenJson =
        """{"accessToken":"a1","refreshToken":"r1","tokenType":"Bearer","expiresIn":900,"user":$userJson}"""

    private val requests = mutableListOf<Pair<HttpRequestData, String>>()

    private fun api(status: HttpStatusCode = HttpStatusCode.OK, body: String = tokenJson) = HttpAuthApi(
        "http://api.test/api",
        HttpClient(
            MockEngine { request ->
                requests += request to request.body.toByteArray().decodeToString()
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            },
        ),
    )

    @Test
    fun signInPostsTheCredentials() = runTest {
        val response = api().signIn("alice@example.com", "pw")
        assertEquals("a1", response.accessToken)
        assertTrue(response.user.isAdmin)
        val (request, body) = requests.single()
        assertEquals("http://api.test/api/auth/password", request.url.toString())
        assertEquals("""{"email":"alice@example.com","password":"pw"}""", body)
        assertNull(request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun refreshLogoutAndMe() = runTest {
        api().refresh("r1")
        api(HttpStatusCode.NoContent, "").signOut("r1")
        api(body = userJson).currentUser("a1")
        assertEquals(
            listOf("auth/refresh", "auth/logout", "auth/me"),
            requests.map { it.first.url.encodedPath.removePrefix("/api/") },
        )
        assertEquals(listOf("""{"refreshToken":"r1"}""", """{"refreshToken":"r1"}""", ""), requests.map { it.second })
        assertEquals("Bearer a1", requests[2].first.headers[HttpHeaders.Authorization])
    }

    @Test
    fun unauthorizedKeepsTheApiMessage() = runTest {
        val error = assertFailsWith<ApiError.Unauthorized> {
            api(HttpStatusCode.Unauthorized, """{"error":"Try another email address or password."}""")
                .signIn("alice@example.com", "wrong")
        }
        assertEquals("Try another email address or password.", error.userMessage)
        assertFalse(error.isRetryable)
    }

    @Test
    fun storedSessionsRoundTripAsJson() {
        val response = TaskJson.decodeFromString(TokenResponse.serializer(), tokenJson)
        val session = StoredSession.from(response, Instant.parse("2026-12-08T00:00:00Z"))
        assertEquals(Instant.parse("2026-12-08T00:15:00Z"), session.accessTokenExpiresAt)
        assertEquals(session, StoredSession.fromJsonOrNull(session.toJson()))
        assertNull(StoredSession.fromJsonOrNull("""{"accessToken":"a1"}"""))
        assertNull(StoredSession.fromJsonOrNull("not json"))
        assertFalse("a1" in session.toString() || "r1" in session.toString(), "no tokens in toString")
    }

    @Test
    fun inMemorySignInValidatesLikeTheApi() = runTest {
        val auth = InMemoryAuthApi()
        val invalid = assertFailsWith<ApiError.Validation> { auth.signIn(" ", "") }
        assertEquals(listOf("email", "password"), invalid.issues.map { it.path })
        assertFailsWith<ApiError.Unauthorized> { auth.signIn("alice@example.com", "Password") }
        assertFailsWith<ApiError.Unauthorized> { auth.signIn("carol@example.com", "password") }
        assertEquals("Bob", auth.signIn(" BOB@example.com", "password").user.displayName)
    }

    @Test
    fun inMemoryRefreshTokensAreSingleUse() = runTest {
        val auth = InMemoryAuthApi()
        val first = auth.signIn("alice@example.com", "password")
        val second = auth.refresh(first.refreshToken)
        assertEquals("Alice", auth.currentUser(second.accessToken).displayName)
        assertFailsWith<ApiError.Unauthorized> { auth.refresh(first.refreshToken) }
        auth.signOut(second.refreshToken)
        assertFailsWith<ApiError.Unauthorized> { auth.refresh(second.refreshToken) }
    }
}
