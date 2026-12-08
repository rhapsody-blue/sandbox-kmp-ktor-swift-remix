package com.example.taskmanager.server.auth

import com.example.taskmanager.server.AppError
import com.example.taskmanager.server.asObject
import com.example.taskmanager.server.receiveJsonBody
import com.example.taskmanager.server.stringOrNull
import com.example.taskmanager.server.users.Passwords
import com.example.taskmanager.server.users.User
import com.example.taskmanager.server.users.UserRepository
import com.example.taskmanager.shared.ValidationIssue
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.json.JsonElement
import org.slf4j.LoggerFactory
import java.time.OffsetDateTime
import kotlin.uuid.Uuid

private val log = LoggerFactory.getLogger("com.example.taskmanager.server.auth")

/** The same message for an unknown email and a wrong password (the Rails sandboxes' wording). */
private fun invalidCredentials() = AppError.Unauthorized("Try another email address or password.")

private fun invalidRefreshToken() = AppError.Unauthorized("Invalid or expired refresh token")

/** `/api/auth` (operation IDs as in openapi.yaml). Every sign-in method ends in [issueTokens]. */
fun Route.authRoutes(keys: TokenKeys, users: UserRepository, refreshTokens: RefreshTokenRepository) {
    suspend fun issueTokens(user: User, familyId: Uuid?): TokenResponse {
        val refreshToken = generateRefreshToken()
        refreshTokens.create(user.id, familyId ?: Uuid.generateV7(), refreshToken)
        return TokenResponse(
            accessToken = keys.signAccessToken(user.id),
            refreshToken = refreshToken,
            tokenType = "Bearer",
            expiresIn = ACCESS_TOKEN_TTL.seconds,
            user = UserResponse(user, users.emailOf(user.id)),
        )
    }

    route("/auth") {
        // signInWithPassword
        post("/password") {
            val (email, password) = parsePasswordSignIn(call.receiveJsonBody())
            val login = users.findPasswordLogin(email)
            val verified = Passwords.verifyAsync(password, login?.passwordHash)
            val user = login?.takeIf { verified }?.let { users.get(it.userId) }
            if (user == null) {
                log.info("auth.sign_in_failed provider=password")
                throw invalidCredentials()
            }
            val tokens = issueTokens(user, familyId = null)
            log.info("auth.signed_in provider=password user_id={}", user.id)
            call.respond(tokens)
        }

        // refreshTokens: rotates a refresh token. Presenting a used one revokes its whole family, so
        // a stolen and replayed token stops working for both the thief and the user.
        post("/refresh") {
            val token = parseRefreshToken(call.receiveJsonBody())
            val stored = refreshTokens.find(token) ?: throw invalidRefreshToken()
            if (stored.revoked || !stored.expiresAt.isAfter(OffsetDateTime.now())) throw invalidRefreshToken()
            if (!refreshTokens.claim(stored.id)) {
                refreshTokens.revokeFamily(stored.familyId)
                log.warn("auth.refresh_token_reused user_id={}", stored.userId)
                throw invalidRefreshToken()
            }
            val user = users.get(stored.userId) ?: throw invalidRefreshToken()
            call.respond(issueTokens(user, stored.familyId))
        }

        // signOut: revokes the token's family. Always 204, so the response reveals nothing.
        post("/logout") {
            val token = parseRefreshToken(call.receiveJsonBody())
            refreshTokens.find(token)?.let {
                refreshTokens.revokeFamily(it.familyId)
                log.info("auth.signed_out user_id={}", it.userId)
            }
            call.respond(HttpStatusCode.NoContent)
        }

        // getCurrentUser
        authenticate(ACCESS_TOKEN_AUTH) {
            get("/me") {
                val user =
                    users.get(call.currentUser.id) ?: throw AppError.Unauthorized("Invalid or expired access token")
                call.respond(UserResponse(user, users.emailOf(user.id)))
            }
        }
    }
}

private fun parsePasswordSignIn(body: JsonElement): Pair<String, String> {
    val fields = body.asObject()
    val issues = mutableListOf<ValidationIssue>()
    val email = requiredString(fields["email"], "email", "Email address is required", issues)
    val password = requiredString(fields["password"], "password", "Password is required", issues)
    if (email == null || password == null) throw AppError.Validation(issues)
    return email to password
}

private fun parseRefreshToken(body: JsonElement): String {
    val issues = mutableListOf<ValidationIssue>()
    return requiredString(body.asObject()["refreshToken"], "refreshToken", "Refresh token is required", issues)
        ?: throw AppError.Validation(issues)
}

/** A non-blank string, or an issue at [path]. */
private fun requiredString(
    value: JsonElement?,
    path: String,
    message: String,
    issues: MutableList<ValidationIssue>,
): String? = value?.stringOrNull()?.takeIf { it.isNotBlank() } ?: run {
    issues += ValidationIssue(path, message)
    null
}
