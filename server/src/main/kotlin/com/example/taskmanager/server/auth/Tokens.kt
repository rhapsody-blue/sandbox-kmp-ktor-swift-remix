package com.example.taskmanager.server.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.example.taskmanager.server.users.User
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import kotlin.uuid.Uuid

// Self-issued tokens:
// - Access token: a short-lived HS256 JWT (`sub` = user id). The role is not in the token; the
//   authentication reads it from the database on every request, so role changes and deleted users
//   take effect at once.
// - Refresh token: 32 random bytes (base64url), stored only as a SHA-256 hash, single use, rotated
//   on every refresh.

val ACCESS_TOKEN_TTL: Duration = Duration.ofMinutes(15)
val REFRESH_TOKEN_TTL: Duration = Duration.ofDays(30)

/** The minimum `JWT_SECRET` length in bytes (256 bits for HS256). */
const val SECRET_MIN_LENGTH = 32

private const val ISSUER = "sandbox-kmp-ktor-swift-remix"
private const val AUDIENCE = "sandbox-kmp-ktor-swift-remix-api"

/** Signs and verifies access tokens with an HS256 [secret]. */
class TokenKeys(secret: String) {
    init {
        require(secret.toByteArray().size >= SECRET_MIN_LENGTH) {
            "JWT_SECRET must be at least $SECRET_MIN_LENGTH bytes"
        }
    }

    private val algorithm = Algorithm.HMAC256(secret)

    val verifier: JWTVerifier = JWT.require(algorithm)
        .withIssuer(ISSUER)
        .withAudience(AUDIENCE)
        .withClaimPresence("sub")
        .withClaimPresence("iat")
        .withClaimPresence("exp")
        .acceptLeeway(0)
        .build()

    fun signAccessToken(userId: Uuid, now: Instant = Instant.now()): String = JWT.create()
        .withSubject(userId.toString())
        .withIssuer(ISSUER)
        .withAudience(AUDIENCE)
        .withIssuedAt(now)
        .withExpiresAt(now + ACCESS_TOKEN_TTL)
        // A random id, so two tokens issued in the same second differ (clients compare them).
        .withJWTId(Uuid.random().toString())
        .sign(algorithm)
}

/** `TokenResponse` in openapi.yaml: the body of every successful sign-in and refresh. */
@Serializable
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    /** Access token lifetime in seconds. */
    val expiresIn: Long,
    val user: UserResponse,
)

/** `User` in openapi.yaml. */
@Serializable
data class UserResponse(val id: String, val email: String?, val displayName: String, val role: String) {
    constructor(user: User, email: String?) : this(user.id.toString(), email, user.displayName, user.role.name)
}

private val random = SecureRandom()

fun generateRefreshToken(): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))

/** Hex SHA-256. Refresh tokens are random, so a fast unsalted hash is enough. */
fun hashRefreshToken(token: String): String =
    MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString("") { "%02x".format(it) }
