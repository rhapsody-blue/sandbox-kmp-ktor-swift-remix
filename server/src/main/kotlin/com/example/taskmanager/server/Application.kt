package com.example.taskmanager.server

import com.example.taskmanager.server.auth.RefreshTokenRepository
import com.example.taskmanager.server.auth.TokenKeys
import com.example.taskmanager.server.auth.authRoutes
import com.example.taskmanager.server.auth.installAuthentication
import com.example.taskmanager.server.tasks.taskRoutes
import com.example.taskmanager.server.users.UserRepository
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.event.Level
import kotlin.uuid.Uuid

@Serializable
data class HealthBody(val status: String)

fun main() {
    val config = Config.fromEnv()
    val database = AppDatabase(config.database)
    database.migrate()
    val keys = TokenKeys(config.jwtSecret)
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") { module(database.exposed, keys) }.start(wait = true)
}

fun Application.module(database: Database, keys: TokenKeys) {
    val users = UserRepository(database)
    install(SecurityHeaders)
    install(ContentNegotiation) { json() }
    install(CallId) {
        // Keep the client's X-Request-ID if it sent a sane one, otherwise make one; echo it back.
        retrieveFromHeader(HttpHeaders.XRequestId)
        generate { Uuid.random().toString() }
        verify { it.length in 1..200 && it.all { c -> c.isLetterOrDigit() || c in "-_.:" } }
        replyToHeader(HttpHeaders.XRequestId)
    }
    install(CallLogging) {
        level = Level.INFO
        callIdMdc("request_id")
        // Method, path without the query string, and status: no bodies or query strings (they can hold secrets).
        format { call -> "${call.request.httpMethod.value} ${call.request.path()} ${call.response.status()?.value}" }
    }
    installErrorHandling()
    installAuthentication(keys, users)
    routing {
        route("/api") {
            get("/health") { call.respond(HealthBody("ok")) }
            authRoutes(keys, users, RefreshTokenRepository(database))
            taskRoutes(database)
        }
    }
}
