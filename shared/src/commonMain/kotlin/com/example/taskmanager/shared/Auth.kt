package com.example.taskmanager.shared

import io.ktor.client.HttpClient
import io.ktor.http.HttpMethod
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Admins see and change every task; users only their own. */
enum class UserRole { USER, ADMIN }

/** `User` in openapi.yaml. */
@Serializable
data class AuthUser(val id: String, val email: String?, val displayName: String, val role: UserRole) {
    val isAdmin: Boolean get() = role == UserRole.ADMIN

    /** "Signed in as" text: the email address, or the name without one. */
    val signInName: String get() = email ?: displayName
}

/** `TokenResponse` in openapi.yaml: the body of a sign-in or refresh. */
@Serializable
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    /** Access token lifetime in seconds. */
    val expiresIn: Long,
    val user: AuthUser,
)

/** What a [TokenStorage] keeps: the tokens, when the access token expires, and the user. */
@Serializable
data class StoredSession(
    val accessToken: String,
    val refreshToken: String,
    val accessTokenExpiresAt: Instant,
    val user: AuthUser,
) {
    /** JSON for storage (the Keychain, a cookie session). */
    fun toJson(): String = TaskJson.encodeToString(serializer(), this)

    // A shortened `toString`: the tokens are secrets.
    override fun toString(): String = "StoredSession(user=${user.id}, accessTokenExpiresAt=$accessTokenExpiresAt)"

    companion object {
        fun from(response: TokenResponse, receivedAt: Instant) = StoredSession(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            accessTokenExpiresAt = receivedAt + response.expiresIn.seconds,
            user = response.user,
        )

        /** The session in [json], or `null` if it can't be read (e.g. written by an older version). */
        fun fromJsonOrNull(json: String): StoredSession? = try {
            TaskJson.decodeFromString(serializer(), json)
        } catch (_: Exception) {
            null
        }
    }
}

/** The `/auth` endpoints. [HttpAuthApi] talks to the server; [InMemoryAuthApi] backs tests and previews. */
interface AuthApi {
    /** 400 for a blank email or password, 401 ("Try another email address or password.") for wrong ones. */
    @Throws(ApiError::class, CancellationException::class)
    suspend fun signIn(email: String, password: String): TokenResponse

    /** A new token pair; 401 when the refresh token is unknown, expired, revoked, or reused. */
    @Throws(ApiError::class, CancellationException::class)
    suspend fun refresh(refreshToken: String): TokenResponse

    /** Revokes the refresh token and every token of the same sign-in. */
    @Throws(ApiError::class, CancellationException::class)
    suspend fun signOut(refreshToken: String)

    @Throws(ApiError::class, CancellationException::class)
    suspend fun currentUser(accessToken: String): AuthUser
}

/** [AuthApi] over HTTP. [baseUrl] is the API root including `/api`. */
class HttpAuthApi(baseUrl: String, client: HttpClient = HttpClient()) : AuthApi {
    private val api = ApiClient(baseUrl, client)

    override suspend fun signIn(email: String, password: String): TokenResponse {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }
        return decodeBody(api.send(HttpMethod.Post, "auth/password", body))
    }

    override suspend fun refresh(refreshToken: String): TokenResponse =
        decodeBody(api.send(HttpMethod.Post, "auth/refresh", buildJsonObject { put("refreshToken", refreshToken) }))

    override suspend fun signOut(refreshToken: String) {
        api.send(HttpMethod.Post, "auth/logout", buildJsonObject { put("refreshToken", refreshToken) })
    }

    override suspend fun currentUser(accessToken: String): AuthUser =
        decodeBody(api.send(HttpMethod.Get, "auth/me", accessToken = accessToken))
}
