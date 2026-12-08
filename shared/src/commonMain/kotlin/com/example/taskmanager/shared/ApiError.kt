package com.example.taskmanager.shared

/** Errors from [TaskApi]. Screens show [userMessage]; [isRetryable] decides whether to offer Retry. */
sealed class ApiError(message: String) : Exception(message) {
    /** 400 with per-field issues. */
    class Validation(val issues: List<ValidationIssue>) : ApiError("Request validation failed")

    /**
     * 401: sign-in failed (with the API's message), or the session is over (no message, or the
     * access token was refused after a refresh).
     */
    class Unauthorized(val apiMessage: String?) : ApiError(apiMessage ?: "Unauthorized")

    /** 404. */
    class NotFound : ApiError("Task not found")

    /** Any other HTTP error status, with the API's `error` message if there was one. */
    class Http(val status: Int, val apiMessage: String?) : ApiError(apiMessage ?: "HTTP $status")

    /** The request did not complete (offline, timeout, server down, ...). */
    class Transport(message: String) : ApiError(message)

    /** The response body did not match the contract. */
    class Decoding(message: String) : ApiError(message)

    /** Whether retrying the same request can succeed. Client errors (4xx) cannot. */
    val isRetryable: Boolean
        get() = when (this) {
            is Transport -> true
            is Http -> status >= 500
            is Validation, is Unauthorized, is NotFound, is Decoding -> false
        }

    /** A short message for the UI. Only the API's own `error` text of a non-5xx response is shown verbatim. */
    val userMessage: String
        get() = when (this) {
            is Validation -> "Please fix the errors below."
            is Unauthorized -> apiMessage ?: SESSION_EXPIRED_MESSAGE
            is NotFound -> "Task not found."
            is Http if status >= 500 -> "The server ran into a problem. Please try again."
            is Http -> apiMessage ?: "The request failed (HTTP $status)."
            is Transport -> "Could not reach the server. Check your connection and try again."
            is Decoding -> "The server sent an unexpected response."
        }

    companion object {
        /** For failures that are not [ApiError]s (bugs). */
        const val UNEXPECTED_MESSAGE: String = "An unexpected error occurred."

        /** Shown on the sign-in screen after a session ends on its own (the refresh token was refused). */
        const val SESSION_EXPIRED_MESSAGE: String = "Your session has expired. Please log in again."
    }
}

/**
 * [ApiError.userMessage], or a generic message for anything else. (A function, not a `Throwable`
 * extension property: Swift export can't have both an extension and a member named `userMessage`.)
 */
fun userMessageOf(error: Throwable): String = (error as? ApiError)?.userMessage ?: ApiError.UNEXPECTED_MESSAGE
