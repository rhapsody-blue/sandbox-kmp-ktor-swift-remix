package com.example.taskmanager.server

import io.ktor.server.application.createApplicationPlugin

/** Headers for a JSON API that is never rendered as a page or framed; sent with every response. */
val SECURITY_HEADERS: Map<String, String> = mapOf(
    "X-Content-Type-Options" to "nosniff",
    "X-Frame-Options" to "DENY",
    "Referrer-Policy" to "no-referrer",
    "Content-Security-Policy" to "default-src 'none'; frame-ancestors 'none'",
)

val SecurityHeaders = createApplicationPlugin("SecurityHeaders") {
    onCall { call ->
        SECURITY_HEADERS.forEach { (name, value) -> call.response.headers.append(name, value) }
    }
}
