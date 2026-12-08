package com.example.taskmanager.server.auth

import com.example.taskmanager.server.ErrorBody
import com.example.taskmanager.server.users.UserRepository
import com.example.taskmanager.server.users.UserRole
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import kotlin.uuid.Uuid

/** The `Authentication` provider name for access tokens. */
const val ACCESS_TOKEN_AUTH = "access-token"

/**
 * Who is calling. Task code sees only this, never how the user signed in. The role is read from the
 * database on every request.
 */
data class CurrentUser(val id: Uuid, val role: UserRole) {
    val isAdmin: Boolean get() = role == UserRole.ADMIN
}

/** The caller of a route inside `authenticate(ACCESS_TOKEN_AUTH)`. */
val ApplicationCall.currentUser: CurrentUser
    get() = principal<CurrentUser>() ?: error("currentUser outside authenticate(ACCESS_TOKEN_AUTH)")

/**
 * Verifies `Authorization: Bearer <access token>`, then loads the user, so deleted users are rejected
 * and role changes apply at once. Failures are 401 `{ error }` with `WWW-Authenticate: Bearer`.
 */
fun Application.installAuthentication(keys: TokenKeys, users: UserRepository) {
    install(Authentication) {
        jwt(ACCESS_TOKEN_AUTH) {
            verifier(keys.verifier)
            validate { credential ->
                val id = credential.payload.subject?.let { Uuid.parseOrNull(it) } ?: return@validate null
                users.get(id)?.let { CurrentUser(it.id, it.role) }
            }
            challenge { _, _ ->
                val header = call.request.headers[HttpHeaders.Authorization]
                val message = if (header == null || bearerToken(header) == null) {
                    "Bearer access token required"
                } else {
                    "Invalid or expired access token"
                }
                call.response.headers.append(HttpHeaders.WWWAuthenticate, "Bearer")
                call.respond(HttpStatusCode.Unauthorized, ErrorBody(message))
            }
        }
    }
}

/** The token of an `Authorization` header value (`Bearer <token>`, any case). */
internal fun bearerToken(value: String): String? {
    val parts = value.trim().split(' ', limit = 2)
    if (parts.size != 2 || !parts[0].equals("bearer", ignoreCase = true)) return null
    return parts[1].trim().takeIf { it.isNotEmpty() && ' ' !in it }
}
