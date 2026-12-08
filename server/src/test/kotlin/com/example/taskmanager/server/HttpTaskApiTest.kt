package com.example.taskmanager.server

import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.HttpTaskApi
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.UpdateTaskRequest
import com.example.taskmanager.shared.ValidationIssue
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** shared's [HttpTaskApi] (what the web and iOS apps use) against the real routes and database. */
class HttpTaskApiTest {
    private fun TestApp.api() = HttpTaskApi(
        "http://localhost/api",
        client.config { defaultRequest { bearerAuth(keys.signAccessToken(user.id)) } },
    )

    @Test
    fun crudRoundTrip() = testApp {
        val api = api()
        assertEquals(emptyList(), api.list())

        val created = api.create(CreateTaskRequest("  Write docs ", "Draft"))
        assertEquals("Write docs", created.title)
        assertEquals("Draft", created.description)
        assertEquals(TaskStatus.TODO, created.status)
        assertEquals(created, api.get(created.id))

        delay(5)
        val updated = api.update(
            created.id,
            UpdateTaskRequest(description = Patch.Set(null), status = Patch.Set(TaskStatus.IN_PROGRESS)),
        )
        assertEquals("Write docs", updated.title)
        assertNull(updated.description)
        assertEquals(TaskStatus.IN_PROGRESS, updated.status)
        assertEquals(created.createdAt, updated.createdAt)
        assertEquals(listOf(updated), api.list())

        api.delete(created.id)
        assertEquals(emptyList(), api.list())
        assertFailsWith<ApiError.NotFound> { api.get(created.id) }
        assertFailsWith<ApiError.NotFound> { api.delete(created.id) }
    }

    @Test
    fun errorsMapToApiErrors() = testApp {
        val api = api()
        val error = assertFailsWith<ApiError.Validation> { api.create(CreateTaskRequest(" ")) }
        assertEquals(listOf(ValidationIssue("title", "Title is required")), error.issues)

        assertFailsWith<ApiError.NotFound> { api.update("not-a-uuid", UpdateTaskRequest(title = Patch.Set("A"))) }

        execute("DROP TABLE tasks")
        val serverError = assertFailsWith<ApiError.Http> { api.list() }
        assertEquals(500, serverError.status)
    }
}
