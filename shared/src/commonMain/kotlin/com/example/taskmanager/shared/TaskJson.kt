package com.example.taskmanager.shared

import kotlinx.serialization.json.Json

/** JSON settings for the API contract: unknown keys are ignored, absent optional fields take their defaults. */
val TaskJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}
