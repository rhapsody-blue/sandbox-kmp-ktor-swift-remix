package com.example.taskmanager.server.auth

import com.example.taskmanager.server.PASSWORD
import com.example.taskmanager.server.Response
import com.example.taskmanager.server.TestApp
import com.example.taskmanager.server.testApp
import com.example.taskmanager.server.users.UserRole
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** `/api/auth` and access tokens (ported from sandbox-swift-axum's `tests/auth.rs`). */
class AuthTest {
    private suspend fun TestApp.signIn(email: String, password: String): Response {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }
        return requestWithToken(HttpMethod.Post, "/api/auth/password", body.toString(), null)
    }

    private suspend fun TestApp.refresh(refreshToken: String): Response = requestWithToken(
        HttpMethod.Post,
        "/api/auth/refresh",
        buildJsonObject { put("refreshToken", refreshToken) }.toString(),
        null,
    )

    private suspend fun TestApp.me(accessToken: String?) =
        requestWithToken(HttpMethod.Get, "/api/auth/me", null, accessToken)

    private fun Response.string(key: String) = json.getValue(key).jsonPrimitive.content

    private fun assertUnauthorized(response: Response, message: String) {
        assertEquals(HttpStatusCode.Unauthorized, response.status, response.text)
        assertEquals(Json.parseToJsonElement("""{"error":"$message"}"""), response.body)
        assertEquals("Bearer", response.headers[HttpHeaders.WWWAuthenticate])
    }

    @Test
    fun passwordSignInIssuesTokensForTheUser() = testApp {
        // Email addresses are matched without case and surrounding spaces.
        val response = signIn("  Alice@Example.com ", PASSWORD)

        assertEquals(HttpStatusCode.OK, response.status, response.text)
        assertEquals("Bearer", response.string("tokenType"))
        assertEquals(JsonPrimitive(900), response.json["expiresIn"])
        assertEquals(3, response.string("accessToken").split('.').size)
        assertEquals(43, response.string("refreshToken").length)
        val expectedUser = Json.parseToJsonElement(
            """{"id":"${user.id}","email":"alice@example.com","displayName":"alice","role":"USER"}""",
        )
        assertEquals(expectedUser, response.json["user"])

        // The access token authenticates API calls.
        val current = me(response.string("accessToken"))
        assertEquals(HttpStatusCode.OK, current.status)
        assertEquals(expectedUser, current.body)
    }

    @Test
    fun wrongPasswordsAndUnknownEmailsGetTheSame401() = testApp {
        val message = "Try another email address or password."
        assertUnauthorized(signIn("alice@example.com", "wrong password"), message)
        assertUnauthorized(signIn("nobody@example.com", PASSWORD), message)
        assertUnauthorized(signIn("alice@example.com", "x".repeat(2000)), message)
    }

    @Test
    fun signInValidatesTheBody() = testApp {
        val empty = requestWithToken(HttpMethod.Post, "/api/auth/password", "{}", null)
        assertEquals(HttpStatusCode.BadRequest, empty.status)
        assertEquals(
            Json.parseToJsonElement(
                """[{"path":"email","message":"Email address is required"},""" +
                    """{"path":"password","message":"Password is required"}]""",
            ),
            empty.json["issues"],
        )
        assertEquals(HttpStatusCode.BadRequest, signIn(" ", PASSWORD).status)

        val malformed = requestWithToken(HttpMethod.Post, "/api/auth/password", """{"email":""", null)
        assertEquals(HttpStatusCode.BadRequest, malformed.status)
        assertEquals(Json.parseToJsonElement("""{"error":"Malformed JSON in request body"}"""), malformed.body)
    }

    @Test
    fun refreshRotatesTokensAndDetectsReuse() = testApp {
        val first = signIn("alice@example.com", PASSWORD).string("refreshToken")

        val rotated = refresh(first)
        assertEquals(HttpStatusCode.OK, rotated.status, rotated.text)
        val second = rotated.string("refreshToken")
        assertNotEquals(first, second)
        assertEquals(HttpStatusCode.OK, me(rotated.string("accessToken")).status)

        // Replaying the used token revokes the whole family, including the new one.
        val message = "Invalid or expired refresh token"
        assertUnauthorized(refresh(first), message)
        assertUnauthorized(refresh(second), message)

        // Signing in again starts a new family.
        val again = signIn("alice@example.com", PASSWORD).string("refreshToken")
        assertEquals(HttpStatusCode.OK, refresh(again).status)
    }

    @Test
    fun refreshRejectsUnknownExpiredAndMissingTokens() = testApp {
        val message = "Invalid or expired refresh token"
        assertUnauthorized(refresh("not-a-token"), message)

        val token = signIn("alice@example.com", PASSWORD).string("refreshToken")
        execute("UPDATE refresh_tokens SET expires_at = now() - interval '1 second'")
        assertUnauthorized(refresh(token), message)

        val missing = requestWithToken(HttpMethod.Post, "/api/auth/refresh", "{}", null)
        assertEquals(HttpStatusCode.BadRequest, missing.status)
        assertEquals(
            Json.parseToJsonElement("""[{"path":"refreshToken","message":"Refresh token is required"}]"""),
            missing.json["issues"],
        )
    }

    @Test
    fun logoutRevokesTheRefreshToken() = testApp {
        val token = signIn("alice@example.com", PASSWORD).string("refreshToken")
        val body = buildJsonObject { put("refreshToken", token) }.toString()

        assertEquals(
            HttpStatusCode.NoContent,
            requestWithToken(HttpMethod.Post, "/api/auth/logout", body, null).status,
        )
        assertUnauthorized(refresh(token), "Invalid or expired refresh token")

        // Unknown tokens are accepted too, so the response reveals nothing.
        val unknown = buildJsonObject { put("refreshToken", "unknown") }.toString()
        assertEquals(
            HttpStatusCode.NoContent,
            requestWithToken(HttpMethod.Post, "/api/auth/logout", unknown, null).status,
        )
    }

    @Test
    fun protectedEndpointsRequireAValidAccessToken() = testApp {
        for (path in listOf("/api/tasks", "/api/auth/me")) {
            assertUnauthorized(requestWithToken(HttpMethod.Get, path, null, null), "Bearer access token required")
            assertUnauthorized(
                requestWithToken(HttpMethod.Get, path, null, "not.a.jwt"),
                "Invalid or expired access token",
            )
        }

        val expired = keys.signAccessToken(user.id, Instant.now().minusSeconds(3600))
        assertUnauthorized(
            requestWithToken(HttpMethod.Get, "/api/tasks", null, expired),
            "Invalid or expired access token",
        )
        val otherKey = TokenKeys("another-secret-another-secret-12345").signAccessToken(user.id)
        assertUnauthorized(
            requestWithToken(HttpMethod.Get, "/api/tasks", null, otherKey),
            "Invalid or expired access token",
        )

        // A token for a deleted user stops working at once.
        val bob = createUser("bob@example.com", UserRole.USER)
        execute("DELETE FROM users WHERE id = '${bob.id}'")
        assertUnauthorized(asUser(bob).get("/api/tasks"), "Invalid or expired access token")
    }

    @Test
    fun deletingAUserCascades() = testApp {
        createTask("Mine")
        signIn("alice@example.com", PASSWORD)
        execute("DELETE FROM users WHERE id = '${user.id}'")
        for (table in listOf("tasks", "user_identities", "password_credentials", "refresh_tokens")) {
            assertEquals(0, count(table), table)
        }
    }

    @Test
    fun parsesBearerHeaders() {
        assertEquals("abc", bearerToken("Bearer abc"))
        assertEquals("abc", bearerToken("bearer  abc "))
        assertEquals(null, bearerToken("Basic abc"))
        assertEquals(null, bearerToken("Bearer "))
        assertEquals(null, bearerToken("Bearer a b"))
        assertEquals(null, bearerToken("Bearer"))
    }
}
