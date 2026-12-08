package com.example.taskmanager.shared

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Owns the signed-in session: signs in and out through [auth], keeps the tokens in [storage], and
 * hands [HttpTaskApi] access tokens, refreshing them [refreshMargin] before they expire.
 *
 * Refreshes are single flight: concurrent requests wait for one refresh instead of each spending the
 * (single-use) refresh token. A refused refresh ends the session; a failed one (offline) keeps it.
 */
class TokenManager(
    private val auth: AuthApi,
    private val storage: TokenStorage,
    private val clock: Clock = Clock.System,
    private val refreshMargin: Duration = 30.seconds,
) : AccessTokenProvider {
    private val mutex = Mutex()
    private val _session = MutableStateFlow(storage.load())

    /** The current session; `null` when signed out. */
    val session: StateFlow<StoredSession?> = _session.asStateFlow()

    /** The signed-in user, or `null`. */
    val user: AuthUser? get() = _session.value?.user

    @Throws(ApiError::class, CancellationException::class)
    suspend fun signIn(email: String, password: String): AuthUser {
        val response = auth.signIn(email, password)
        mutex.withLock { store(StoredSession.from(response, clock.now())) }
        return response.user
    }

    /** Ends the session here, then revokes it on the server; a failed revocation is ignored. */
    @Throws(CancellationException::class)
    suspend fun signOut() {
        val ended = mutex.withLock { _session.value?.also { clear() } } ?: return
        try {
            auth.signOut(ended.refreshToken)
        } catch (_: ApiError) {
            // Signed out locally either way; the refresh token expires on its own.
        }
    }

    /** Reloads the user (e.g. after a role change) and returns it, or `null` once the session is over. */
    @Throws(ApiError::class, CancellationException::class)
    suspend fun refreshUser(): AuthUser? {
        val user = try {
            withAccessToken { token -> auth.currentUser(token) }
        } catch (_: ApiError.Unauthorized) {
            return null
        }
        mutex.withLock { _session.value?.let { store(it.copy(user = user)) } }
        return user
    }

    override suspend fun accessToken(): String? = mutex.withLock {
        val session = _session.value ?: return null
        if (clock.now() < session.accessTokenExpiresAt - refreshMargin) session.accessToken else refreshLocked(session)
    }

    override suspend fun refreshedAccessToken(rejected: String): String? = mutex.withLock {
        val session = _session.value ?: return null
        if (session.accessToken != rejected) session.accessToken else refreshLocked(session)
    }

    override suspend fun endSession(rejected: String) {
        mutex.withLock { if (_session.value?.accessToken == rejected) clear() }
    }

    private suspend fun refreshLocked(session: StoredSession): String? {
        val response = try {
            auth.refresh(session.refreshToken)
        } catch (_: ApiError.Unauthorized) {
            clear()
            return null
        }
        store(StoredSession.from(response, clock.now()))
        return response.accessToken
    }

    private fun store(session: StoredSession) {
        storage.save(session)
        _session.value = session
    }

    private fun clear() {
        storage.clear()
        _session.value = null
    }
}
