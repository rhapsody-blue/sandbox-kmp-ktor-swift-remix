package com.example.taskmanager.server

import com.example.taskmanager.shared.ValidationIssue
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The request body as untyped JSON (any content type). Invalid JSON is [AppError.MalformedJson];
 * handlers validate the value themselves, so every field issue is reported at once.
 */
suspend fun ApplicationCall.receiveJsonBody(): JsonElement = try {
    Json.parseToJsonElement(receiveText())
} catch (_: SerializationException) {
    throw AppError.MalformedJson()
}

/** The body as an object, or a validation error at the root. */
fun JsonElement.asObject(): JsonObject =
    this as? JsonObject ?: throw AppError.Validation(listOf(ValidationIssue("", "Expected an object")))

/** A JSON string's content, or `null` for anything else. */
fun JsonElement.stringOrNull(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
