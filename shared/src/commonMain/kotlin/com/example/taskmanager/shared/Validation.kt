package com.example.taskmanager.shared

import kotlinx.serialization.Serializable

@Serializable
data class ValidationIssue(val path: String, val message: String)

/** The API's validation rules and messages, shared by the server and the clients. */
object TaskValidator {
    const val TITLE_MAX_LENGTH: Int = 200
    const val DESCRIPTION_MAX_LENGTH: Int = 2000

    /**
     * @param title `null` means "not sent" (allowed only when [titleRequired] is false).
     * @param description `null` means "no description".
     */
    fun issues(title: String?, description: String?, titleRequired: Boolean = true): List<ValidationIssue> {
        val issues = mutableListOf<ValidationIssue>()
        if (title != null) {
            val trimmed = title.trim()
            if (trimmed.isEmpty()) {
                issues += ValidationIssue("title", "Title is required")
            } else if (trimmed.codePointLength() > TITLE_MAX_LENGTH) {
                issues += ValidationIssue("title", "Title must be $TITLE_MAX_LENGTH characters or fewer")
            }
        } else if (titleRequired) {
            issues += ValidationIssue("title", "Title is required")
        }
        if (description != null && description.codePointLength() > DESCRIPTION_MAX_LENGTH) {
            issues += ValidationIssue("description", "Description must be $DESCRIPTION_MAX_LENGTH characters or fewer")
        }
        return issues
    }
}

/** Counts Unicode code points, as PostgreSQL counts characters. */
internal fun String.codePointLength(): Int {
    var count = 0
    var i = 0
    while (i < length) {
        val c = this[i]
        i += if (c.isHighSurrogate() && i + 1 < length && this[i + 1].isLowSurrogate()) 2 else 1
        count++
    }
    return count
}
