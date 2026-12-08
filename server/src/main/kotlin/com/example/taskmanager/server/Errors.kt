package com.example.taskmanager.server

import com.example.taskmanager.shared.ValidationIssue
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import org.slf4j.LoggerFactory
import java.sql.SQLException

/** Expected failures, turned into the contract's JSON bodies (`Error` / `ValidationError` in openapi.yaml). */
sealed class AppError(message: String) : RuntimeException(message, null, false, false) {
    /** 401 `{ error }` with `WWW-Authenticate: Bearer`. */
    class Unauthorized(message: String) : AppError(message)

    /** 404 `{ error }`. */
    class NotFound(message: String) : AppError(message)

    /** 400 `{ "error": "Malformed JSON in request body" }`. */
    class MalformedJson : AppError("Malformed JSON in request body")

    /** 400 `{ "error": "Request validation failed", "issues": [...] }`. */
    class Validation(val issues: List<ValidationIssue>) : AppError("Request validation failed")
}

@Serializable
data class ErrorBody(val error: String)

@Serializable
data class ValidationErrorBody(val error: String, val issues: List<ValidationIssue>)

private val log = LoggerFactory.getLogger("com.example.taskmanager.server.Errors")

fun Application.installErrorHandling() {
    install(StatusPages) {
        exception<AppError> { call, error ->
            when (error) {
                is AppError.Unauthorized -> {
                    call.response.headers.append(HttpHeaders.WWWAuthenticate, "Bearer")
                    call.respond(HttpStatusCode.Unauthorized, ErrorBody(error.message!!))
                }
                is AppError.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorBody(error.message!!))
                is AppError.MalformedJson -> call.respond(HttpStatusCode.BadRequest, ErrorBody(error.message!!))
                is AppError.Validation ->
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorBody(error.message!!, error.issues))
            }
        }
        exception<Throwable> { call, cause ->
            // Only a classification: messages can contain SQL or submitted values.
            log.error("request.failed error_kind={}", errorKind(cause))
            call.respond(HttpStatusCode.InternalServerError, ErrorBody("Internal Server Error"))
        }
        status(HttpStatusCode.NotFound) { call, status ->
            if (call.request.path().startsWith("/api")) call.respond(status, ErrorBody("Not Found"))
        }
    }
}

/** e.g. `db.42P01` (undefined table) for SQL errors, otherwise the exception class. */
internal fun errorKind(cause: Throwable): String {
    val sql = generateSequence(cause) { it.cause }.filterIsInstance<SQLException>().firstOrNull()
    return when {
        sql != null -> "db.${sql.sqlState ?: "unknown"}"
        cause is ExposedSQLException -> "db.unknown"
        else -> cause::class.simpleName ?: "unknown"
    }
}
