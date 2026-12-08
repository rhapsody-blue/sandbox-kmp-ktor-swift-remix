package com.example.taskmanager.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable

@Serializable
data class ErrorBody(val error: String)

@Serializable
data class HealthBody(val status: String)

fun main() {
    val port = System.getenv("PORT")?.toInt() ?: 3011
    embeddedServer(Netty, port = port, host = "0.0.0.0", module = Application::module).start(wait = true)
}

fun Application.module() {
    install(ContentNegotiation) { json() }
    install(StatusPages) {
        status(HttpStatusCode.NotFound) { call, status ->
            if (call.request.path().startsWith("/api")) call.respond(status, ErrorBody("Not Found"))
        }
        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Unhandled ${cause::class.simpleName}")
            call.respond(HttpStatusCode.InternalServerError, ErrorBody("Internal Server Error"))
        }
    }
    routing {
        route("/api") {
            get("/health") { call.respond(HealthBody("ok")) }
        }
    }
}
