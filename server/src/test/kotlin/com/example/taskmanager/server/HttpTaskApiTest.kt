package com.example.taskmanager.server

import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.HttpAuthApi
import com.example.taskmanager.shared.HttpTaskApi
import com.example.taskmanager.shared.InMemoryTokenStorage
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.TokenManager
import com.example.taskmanager.shared.UpdateTaskRequest
import com.example.taskmanager.shared.ValidationIssue
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * shared's [HttpAuthApi], [TokenManager], and [HttpTaskApi] (what the web and iOS apps use) against
 * the real routes and database.
 */
class HttpTaskApiTest {
    private class Session(val tokens: TokenManager, val storage: InMemoryTokenStorage, val tasks: HttpTaskApi)

    private class MovableClock : Clock {
        var offset = 0.minutes

        override fun now(): Instant = Clock.System.now() + offset
    }

    private suspend fun TestApp.signIn(email: String = "alice@example.com", clock: Clock = Clock.System): Session {
        val storage = InMemoryTokenStorage()
        val tokens = TokenManager(HttpAuthApi("http://localhost/api", client), storage, clock)
        tokens.signIn(email, PASSWORD)
        return Session(tokens, storage, HttpTaskApi("http://localhost/api", tokens, client))
    }

    private suspend fun TestApp.api() = signIn().tasks

    @Test
    fun signInReturnsTheUser() = testApp {
        val session = signIn()
        val user = assertNotNull(session.tokens.user)
        assertEquals("alice@example.com", user.email)
        assertEquals(false, user.isAdmin)
        assertEquals(user, session.tokens.refreshUser())
        val error = assertFailsWith<ApiError.Unauthorized> {
            TokenManager(
                HttpAuthApi("http://localhost/api", client),
                InMemoryTokenStorage(),
            ).signIn("alice@example.com", "nope")
        }
        assertEquals("Try another email address or password.", error.userMessage)
    }

    @Test
    fun usersSeeOnlyTheirTasks() = testApp {
        createUser("bob@example.com")
        val alice = signIn()
        val bob = signIn("bob@example.com")
        val task = alice.tasks.create(CreateTaskRequest("Alice's"))
        assertEquals(emptyList(), bob.tasks.list())
        assertFailsWith<ApiError.NotFound> { bob.tasks.get(task.id) }
    }

    @Test
    fun anExpiringTokenIsRefreshedBeforeTheRequest() = testApp {
        val clock = MovableClock()
        val session = signIn(clock = clock)
        val first = session.storage.session!!
        clock.offset = 15.minutes
        assertEquals(emptyList(), session.tasks.list())
        val second = session.storage.session!!
        assertNotEquals(first.accessToken, second.accessToken)
        assertNotEquals(first.refreshToken, second.refreshToken)
    }

    @Test
    fun aRefusedTokenIsRefreshedAndTheRequestRetried() = testApp {
        val session = signIn()
        val stored = session.storage.session!!
        // The server refuses this access token, but the refresh token is still good.
        val tokens = TokenManager(
            HttpAuthApi("http://localhost/api", client),
            InMemoryTokenStorage(stored.copy(accessToken = "not-a-jwt")),
        )
        assertEquals(emptyList(), HttpTaskApi("http://localhost/api", tokens, client).list())
        assertNotEquals(stored.refreshToken, tokens.session.value?.refreshToken)
    }

    @Test
    fun aRevokedSessionEndsOnTheNextRefresh() = testApp {
        val session = signIn()
        val stored = session.storage.session!!
        val copy = TokenManager(
            HttpAuthApi("http://localhost/api", client),
            InMemoryTokenStorage(stored.copy(accessToken = "not-a-jwt")),
        )
        session.tokens.signOut()
        assertNull(session.tokens.session.value)
        val error = assertFailsWith<ApiError.Unauthorized> { HttpTaskApi("http://localhost/api", copy, client).list() }
        assertTrue(error.apiMessage == null)
        assertNull(copy.session.value)
    }

    @Test
    fun crudRoundTrip() = testApp {
        val api = api()
        assertEquals(emptyList(), api.list())

        val created = api.create(CreateTaskRequest("  Write docs ", "Draft"))
        assertEquals("Write docs", created.title)
        assertEquals("Draft", created.description)
        assertEquals(TaskStatus.TODO, created.status)
        assertEquals(created, api.get(created.id))

        delay(5)
        val updated = api.update(
            created.id,
            UpdateTaskRequest(description = Patch.Set(null), status = Patch.Set(TaskStatus.IN_PROGRESS)),
        )
        assertEquals("Write docs", updated.title)
        assertNull(updated.description)
        assertEquals(TaskStatus.IN_PROGRESS, updated.status)
        assertEquals(created.createdAt, updated.createdAt)
        assertEquals(listOf(updated), api.list())

        api.delete(created.id)
        assertEquals(emptyList(), api.list())
        assertFailsWith<ApiError.NotFound> { api.get(created.id) }
        assertFailsWith<ApiError.NotFound> { api.delete(created.id) }
    }

    @Test
    fun errorsMapToApiErrors() = testApp {
        val api = api()
        val error = assertFailsWith<ApiError.Validation> { api.create(CreateTaskRequest(" ")) }
        assertEquals(listOf(ValidationIssue("title", "Title is required")), error.issues)

        assertFailsWith<ApiError.NotFound> { api.update("not-a-uuid", UpdateTaskRequest(title = Patch.Set("A"))) }

        execute("DROP TABLE tasks")
        val serverError = assertFailsWith<ApiError.Http> { api.list() }
        assertEquals(500, serverError.status)
    }
}
