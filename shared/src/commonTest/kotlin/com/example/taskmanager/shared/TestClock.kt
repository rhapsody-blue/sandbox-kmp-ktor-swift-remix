package com.example.taskmanager.shared

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

class TestClock(var current: Instant = Instant.parse("2026-12-08T00:00:00Z")) : Clock {
    override fun now(): Instant = current

    fun advance(by: Duration) {
        current += by
    }
}
