package com.example.taskmanager.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class TaskValidatorTest {
    @Test
    fun blankTitleIsRequired() {
        assertEquals(listOf(ValidationIssue("title", "Title is required")), TaskValidator.issues("  ", null))
    }

    @Test
    fun titleLengthCountsCodePoints() {
        assertEquals(emptyList(), TaskValidator.issues("😀".repeat(200), null))
        assertEquals("title", TaskValidator.issues("😀".repeat(201), null).single().path)
    }
}
