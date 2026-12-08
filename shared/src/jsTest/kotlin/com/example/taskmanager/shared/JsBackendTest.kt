package com.example.taskmanager.shared

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

class JsBackendTest {
    @Test
    fun aWrongPasswordIsUnauthorizedWithTheApiMessage() = runTest {
        val error = assertFailsWith<JsApiError> { createInMemoryBackend(false).signIn("alice@example.com", "nope") }
        assertEquals("unauthorized", error.kind)
        assertEquals("Try another email address or password.", error.userMessage)
    }

    @Test
    fun eachUserSeesOnlyTheirTasks() = runTest {
        val backend = createInMemoryBackend(false)
        val alice = backend.connect(backend.signIn("alice@example.com", "password"))!!
        val bob = backend.connect(backend.signIn("bob@example.com", "password"))!!
        alice.tasks.create("Alice's", null)
        assertEquals(listOf("Alice's"), alice.tasks.list().map { it.title })
        assertEquals(0, bob.tasks.list().size)
        assertEquals("alice@example.com", alice.user?.signInName)
        assertEquals(false, alice.user?.isAdmin)
    }

    @Test
    fun withoutAReadableSessionThereIsNoConnection() {
        val backend = createInMemoryBackend(false)
        assertNull(backend.connect(null))
        assertNull(backend.connect("""{"accessToken":"x"}"""))
    }

    @Test
    fun aRevokedSessionEnds() = runTest {
        val backend = createInMemoryBackend(false)
        val connection = backend.connect(backend.signIn("alice@example.com", "password"))!!
        backend.revokeAllSessions()
        val error = assertFailsWith<JsApiError> { connection.tasks.list() }
        assertEquals("unauthorized", error.kind)
        assertEquals("Your session has expired. Please log in again.", error.userMessage)
        assertNull(connection.session())
        assertNull(connection.user)
    }

    @Test
    fun anExpiredAccessTokenIsRefreshedAndTheNewSessionReturned() = runTest {
        val auth = InMemoryAuthApi(expiresInSeconds = 0)
        val backend = JsInMemoryBackend(auth) { tokens -> HttpTaskApiStub(tokens, auth) }
        val session = backend.signIn("alice@example.com", "password")
        val connection = backend.connect(session)!!
        connection.tasks.list()
        assertNotEquals(session, connection.session())
        assertEquals(1, auth.refreshCount)
    }

    @Test
    fun signOutRevokesTheSession() = runTest {
        val backend = createInMemoryBackend(false)
        val session = backend.signIn("alice@example.com", "password")
        backend.signOut(session)
        backend.signOut("garbage")
        val connection = backend.connect(session)!!
        // The access token still works until it expires; the refresh token doesn't.
        assertEquals(0, connection.tasks.list().size)
        val stored = StoredSession.fromJsonOrNull(session)!!
        assertFailsWith<ApiError.Unauthorized> { InMemoryAuthApi().refresh(stored.refreshToken) }
    }

    @Test
    fun requestsWithTheSameRefreshTokenShareTheRefresh() = runTest {
        val auth = InMemoryAuthApi()
        val clock = TestClock()
        val coalescing = CoalescingAuthApi(auth, clock)
        val refreshToken = auth.signIn("alice@example.com", "password").refreshToken
        val first = coalescing.refresh(refreshToken)
        assertEquals(first, coalescing.refresh(refreshToken))
        assertEquals(1, auth.refreshCount)

        clock.advance(61.seconds)
        assertFailsWith<ApiError.Unauthorized> { coalescing.refresh(refreshToken) }
        assertNotNull(coalescing.refresh(first.refreshToken))
    }

    /** A task API that only checks the token with [auth], like the server does. */
    private class HttpTaskApiStub(private val tokens: AccessTokenProvider, private val auth: AuthApi) :
        TaskApi by InMemoryTaskApi(false) {
        override suspend fun list(): List<TaskItem> = tokens.withAccessToken {
            auth.currentUser(it)
            emptyList()
        }
    }
}
