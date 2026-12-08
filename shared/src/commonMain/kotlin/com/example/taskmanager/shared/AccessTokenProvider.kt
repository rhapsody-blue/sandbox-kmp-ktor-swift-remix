package com.example.taskmanager.shared

import kotlin.coroutines.cancellation.CancellationException

/** Where [HttpTaskApi] gets access tokens. [TokenManager] is the implementation. */
interface AccessTokenProvider {
    /** A current access token (refreshed first when it is about to expire), or `null` when signed out. */
    @Throws(ApiError::class, CancellationException::class)
    suspend fun accessToken(): String?

    /**
     * A token other than [rejected], which the API refused: refreshes, unless another call already
     * did. `null` when the refresh was refused too and the session has ended.
     */
    @Throws(ApiError::class, CancellationException::class)
    suspend fun refreshedAccessToken(rejected: String): String?

    /** Ends the session if [rejected] is still its access token (the API refused even a fresh token). */
    @Throws(CancellationException::class)
    suspend fun endSession(rejected: String)
}

/**
 * Runs [block] with an access token. When the API refuses it (401), runs it once more with a newer
 * token; when that is refused too, ends the session. Fails with [ApiError.Unauthorized] without a
 * message once the session is over (or when signed out).
 */
internal suspend fun <T> AccessTokenProvider.withAccessToken(block: suspend (token: String) -> T): T {
    val token = accessToken() ?: throw ApiError.Unauthorized(null)
    try {
        return block(token)
    } catch (_: ApiError.Unauthorized) {
        val fresh = refreshedAccessToken(token) ?: throw ApiError.Unauthorized(null)
        try {
            return block(fresh)
        } catch (_: ApiError.Unauthorized) {
            endSession(fresh)
            throw ApiError.Unauthorized(null)
        }
    }
}
