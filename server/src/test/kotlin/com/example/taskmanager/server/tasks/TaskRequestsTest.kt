package com.example.taskmanager.server.tasks

import com.example.taskmanager.server.AppError
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.UpdateTaskRequest
import com.example.taskmanager.shared.ValidationIssue
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskRequestsTest {
    private fun json(text: String) = Json.parseToJsonElement(text)

    private fun issuesOf(block: () -> Unit): List<ValidationIssue> =
        assertFailsWith<AppError.Validation>(block = block).issues

    @Test
    fun createTrimsTheTitleButNotTheDescription() {
        assertEquals(
            CreateTaskRequest("Title", "  body  "),
            parseCreate(json("""{"title":"  Title ","description":"  body  ","status":"DONE"}""")),
        )
        assertEquals(CreateTaskRequest("Title"), parseCreate(json("""{"title":"Title"}""")))
    }

    @Test
    fun createReportsEveryIssue() {
        assertEquals(
            listOf(
                ValidationIssue("title", "Title must be a string"),
                ValidationIssue("description", "Description must be a string"),
            ),
            issuesOf { parseCreate(json("""{"title":5,"description":null}""")) },
        )
        assertEquals(
            listOf(ValidationIssue("title", "Title must be 200 characters or fewer")),
            issuesOf { parseCreate(json("""{"title":"${"x".repeat(201)}"}""")) },
        )
        assertEquals(listOf(ValidationIssue("", "Expected an object")), issuesOf { parseCreate(json("\"x\"")) })
    }

    @Test
    fun updateDistinguishesAbsentFromNull() {
        val cleared = parseUpdate(json("""{"description":null}"""))
        assertEquals(UpdateTaskRequest(description = Patch.Set(null)), cleared)
        assertFalse(cleared.isEmpty)

        val empty = parseUpdate(json("{}"))
        assertEquals(UpdateTaskRequest(), empty)
        assertTrue(empty.isEmpty)

        assertEquals(
            UpdateTaskRequest(title = Patch.Set("New"), status = Patch.Set(TaskStatus.DONE)),
            parseUpdate(json("""{"title":" New ","status":"DONE"}""")),
        )
    }

    @Test
    fun updateRejectsNullTitlesAndUnknownStatuses() {
        assertEquals(
            listOf(
                ValidationIssue("title", "Title must be a string"),
                ValidationIssue("description", "Description must be 2000 characters or fewer"),
                ValidationIssue("status", "Status must be one of TODO, IN_PROGRESS, DONE"),
            ),
            issuesOf { parseUpdate(json("""{"title":null,"description":"${"x".repeat(2001)}","status":null}""")) },
        )
    }
}
