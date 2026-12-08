package com.example.taskmanager.shared

internal actual fun isTransportFailure(error: Throwable): Boolean = error is Exception
