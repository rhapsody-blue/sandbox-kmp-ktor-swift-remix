package com.example.taskmanager.shared

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InMemoryTaskApiTest {
    @Test
    fun createsUpdatesAndDeletes() = runTest {
        val api = InMemoryTaskApi()
        val first = api.create(CreateTaskRequest("  First  "))
        val second = api.create(CreateTaskRequest("Second", "Notes"))
        assertEquals("First", first.title)
        assertEquals(listOf("Second", "First"), api.list().map { it.title })

        val updated = api.update(
            second.id,
            UpdateTaskRequest(description = Patch.Set(null), status = Patch.Set(TaskStatus.DONE)),
        )
        assertEquals("Second", updated.title)
        assertEquals(null, updated.description)
        assertEquals(TaskStatus.DONE, updated.status)
        assertEquals(updated, api.get(second.id))

        api.delete(first.id)
        assertFailsWith<ApiError.NotFound> { api.get(first.id) }
        assertFailsWith<ApiError.NotFound> { api.delete(first.id) }
    }

    @Test
    fun appliesTheApiValidation() = runTest {
        val api = InMemoryTaskApi(sampleData = true)
        assertEquals(3, api.list().size)
        assertFailsWith<ApiError.Validation> { api.create(CreateTaskRequest(" ")) }
        val id = api.list().first().id
        val error = assertFailsWith<ApiError.Validation> { api.update(id, UpdateTaskRequest(title = Patch.Set(""))) }
        assertEquals("title", error.issues.single().path)
        assertFailsWith<ApiError.NotFound> { api.update("missing", UpdateTaskRequest()) }
    }
}
