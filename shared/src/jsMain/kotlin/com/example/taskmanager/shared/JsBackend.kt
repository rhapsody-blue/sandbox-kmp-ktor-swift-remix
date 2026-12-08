@file:OptIn(ExperimentalJsExport::class)

package com.example.taskmanager.shared

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

// Authentication for the Remix server. It keeps each browser's session (the [StoredSession] JSON) in
// its signed cookie session and builds a [TokenManager] per request from it.

/** [AuthUser] for JavaScript. */
@JsExport
class JsUser(
    val id: String,
    val email: String?,
    val displayName: String,
    val role: String,
    val isAdmin: Boolean,
    /** The email address, or the name without one ("Signed in as ..."). */
    val signInName: String,
)

/**
 * The API for one request of one browser: [tasks] authenticates with the session's tokens and
 * refreshes them when needed. After the request, store [session] again: it changes after a refresh
 * and is `null` once the session is over.
 */
@JsExport
class JsConnection internal constructor(private val manager: TokenManager, val tasks: JsTaskApi) {
    val user: JsUser? get() = manager.user?.toJs()

    fun session(): String? = manager.session.value?.toJson()
}

/** Signs in and out, and connects requests to their session. Methods reject with [JsApiError]. */
@JsExport
open class JsBackend internal constructor(
    authApi: AuthApi,
    private val taskApi: (AccessTokenProvider) -> TaskApi,
    private val clock: Clock = Clock.System,
) {
    private val auth = CoalescingAuthApi(authApi, clock)

    /** Returns the new session JSON. A wrong email address or password is `"unauthorized"`. */
    suspend fun signIn(email: String, password: String): String = rethrowing {
        val storage = InMemoryTokenStorage()
        TokenManager(auth, storage, clock).signIn(email, password)
        storage.session!!.toJson()
    }

    /** Revokes the session on the server; failures are ignored (the browser forgets it either way). */
    suspend fun signOut(session: String) {
        val stored = StoredSession.fromJsonOrNull(session) ?: return
        TokenManager(auth, InMemoryTokenStorage(stored), clock).signOut()
    }

    /** A connection for a request, or `null` without a (readable) session. */
    fun connect(session: String?): JsConnection? {
        val stored = session?.let(StoredSession::fromJsonOrNull) ?: return null
        val manager = TokenManager(auth, InMemoryTokenStorage(stored), clock)
        return JsConnection(manager, JsTaskApi(taskApi(manager)))
    }
}

/** A [JsBackend] in memory for tests, with the development accounts (alice and bob, password `password`). */
@JsExport
class JsInMemoryBackend internal constructor(
    private val authApi: InMemoryAuthApi,
    taskApi: (AccessTokenProvider) -> TaskApi,
) : JsBackend(authApi, taskApi) {
    /** Makes every session stop working, as if the server had revoked them. */
    suspend fun revokeAllSessions() = authApi.revokeAll()
}

/** @param baseUrl the API root including `/api`, e.g. `http://api:3011/api`. */
@JsExport
fun createHttpBackend(baseUrl: String): JsBackend = JsBackend(HttpAuthApi(baseUrl), { HttpTaskApi(baseUrl, it) })

/**
 * Each account has its own [InMemoryTaskApi] (with sample tasks if [sampleData]), reachable only
 * with a token [InMemoryAuthApi] accepts. Access tokens last [accessTokenSeconds] (the API's 900;
 * 0 makes every request refresh).
 */
@JsExport
fun createInMemoryBackend(sampleData: Boolean, accessTokenSeconds: Int = 900): JsInMemoryBackend {
    val auth = InMemoryAuthApi(expiresInSeconds = accessTokenSeconds.toLong())
    val apis = mutableMapOf<String, TaskApi>()
    return JsInMemoryBackend(auth) { tokens ->
        AuthorizedTaskApi(tokens) { token -> apis.getOrPut(auth.currentUser(token).id) { InMemoryTaskApi(sampleData) } }
    }
}

/** A [TaskApi] that looks up the signed-in user's API for each call, like the server checks each request. */
private class AuthorizedTaskApi(
    private val tokens: AccessTokenProvider,
    private val apiFor: suspend (token: String) -> TaskApi,
) : TaskApi {
    override suspend fun list() = call { list() }

    override suspend fun get(id: String) = call { get(id) }

    override suspend fun create(request: CreateTaskRequest) = call { create(request) }

    override suspend fun update(id: String, request: UpdateTaskRequest) = call { update(id, request) }

    override suspend fun delete(id: String) = call { delete(id) }

    private suspend fun <T> call(block: suspend TaskApi.() -> T): T = tokens.withAccessToken { apiFor(it).block() }
}

/**
 * Shares one refresh between the requests that spend the same refresh token within [window]. A
 * browser can send several requests with the same cookie at once (or one more before the refreshed
 * cookie arrives); refreshing for each would reuse a single-use token, and the API would revoke the
 * session. A failed refresh (offline) isn't kept, so the next request tries again.
 */
internal class CoalescingAuthApi(
    private val api: AuthApi,
    private val clock: Clock,
    private val window: Duration = 60.seconds,
) : AuthApi by api {
    private class Refresh(val startedAt: Instant, val result: CompletableDeferred<TokenResponse>)

    private val mutex = Mutex()
    private val refreshes = mutableMapOf<String, Refresh>()

    override suspend fun refresh(refreshToken: String): TokenResponse {
        val (refresh, isOwner) = mutex.withLock {
            val now = clock.now()
            refreshes.values.removeAll { now - it.startedAt > window }
            refreshes[refreshToken]?.let { return@withLock it to false }
            Refresh(now, CompletableDeferred()).also { refreshes[refreshToken] = it } to true
        }
        if (!isOwner) return refresh.result.await()
        try {
            return api.refresh(refreshToken).also { refresh.result.complete(it) }
        } catch (e: Throwable) {
            if (e !is ApiError.Unauthorized) mutex.withLock { refreshes.remove(refreshToken) }
            refresh.result.completeExceptionally(e)
            throw e
        }
    }
}

private fun AuthUser.toJs() = JsUser(id, email, displayName, role.name, isAdmin, signInName)
