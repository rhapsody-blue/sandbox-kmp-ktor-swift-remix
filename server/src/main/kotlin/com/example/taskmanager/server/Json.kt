package com.example.taskmanager.server

import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * The request body as untyped JSON (any content type). Invalid JSON is [AppError.MalformedJson];
 * handlers validate the value themselves, so every field issue is reported at once.
 */
suspend fun ApplicationCall.receiveJsonBody(): JsonElement =
    try {
        Json.parseToJsonElement(receiveText())
    } catch (_: SerializationException) {
        throw AppError.MalformedJson()
    }
