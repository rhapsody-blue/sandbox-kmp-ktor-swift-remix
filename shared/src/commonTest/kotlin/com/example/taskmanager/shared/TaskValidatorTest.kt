package com.example.taskmanager.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class TaskValidatorTest {
    private val titleRequired = ValidationIssue("title", "Title is required")
    private val titleTooLong = ValidationIssue("title", "Title must be 200 characters or fewer")
    private val descriptionTooLong = ValidationIssue("description", "Description must be 2000 characters or fewer")

    @Test
    fun titleIsRequiredAfterTrimming() {
        assertEquals(listOf(titleRequired), TaskValidator.issues("", null))
        assertEquals(listOf(titleRequired), TaskValidator.issues(" \t\n ", null))
        assertEquals(listOf(titleRequired), TaskValidator.issues(null, null))
        assertEquals(emptyList(), TaskValidator.issues("  Write docs  ", null))
    }

    @Test
    fun titleIsOptionalWhenNotRequired() {
        assertEquals(emptyList(), TaskValidator.issues(null, null, titleRequired = false))
        assertEquals(listOf(titleRequired), TaskValidator.issues(" ", null, titleRequired = false))
    }

    @Test
    fun titleLimitCountsCodePointsAfterTrimming() {
        assertEquals(emptyList(), TaskValidator.issues("a".repeat(200), null))
        assertEquals(listOf(titleTooLong), TaskValidator.issues("a".repeat(201), null))
        assertEquals(emptyList(), TaskValidator.issues("  " + "a".repeat(200) + "  ", null))
        // Emoji are two UTF-16 units but one code point, as PostgreSQL's char_length counts them.
        assertEquals(emptyList(), TaskValidator.issues("😀".repeat(200), null))
        assertEquals(listOf(titleTooLong), TaskValidator.issues("😀".repeat(201), null))
        assertEquals(emptyList(), TaskValidator.issues("あ".repeat(200), null))
    }

    @Test
    fun descriptionLimitIsNotTrimmed() {
        assertEquals(emptyList(), TaskValidator.issues("A", "あ".repeat(2000)))
        assertEquals(listOf(descriptionTooLong), TaskValidator.issues("A", "あ".repeat(2001)))
        assertEquals(listOf(descriptionTooLong), TaskValidator.issues("A", " ".repeat(2001)))
    }

    @Test
    fun reportsEveryIssueAtOnce() {
        assertEquals(listOf(titleRequired, descriptionTooLong), TaskValidator.issues("", "x".repeat(2001)))
    }
}
