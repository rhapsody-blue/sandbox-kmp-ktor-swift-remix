package com.example.taskmanager.shared

// Ktor's Js engine reports a failed `fetch` (refused connection, unknown host, blocked port) as
// `kotlin.Error("Fail to fetch")`, not an Exception.
internal actual fun isTransportFailure(error: Throwable): Boolean = error is Exception || error is Error
