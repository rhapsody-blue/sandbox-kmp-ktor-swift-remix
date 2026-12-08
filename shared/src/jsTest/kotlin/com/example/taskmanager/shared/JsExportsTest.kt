package com.example.taskmanager.shared

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JsExportsTest {
    private suspend fun tasks(): JsTaskApi {
        val backend = createInMemoryBackend(sampleData = true)
        return backend.connect(backend.signIn("alice@example.com", "password"))!!.tasks
    }

    @Test
    fun updatesAllFieldsAndClearsTheDescription() = runTest {
        val api = tasks()
        val task = api.list().first { it.description != null }
        val updated = api.update(task.id, "Edited", null, "DONE")
        assertEquals("Edited", updated.title)
        assertEquals(null, updated.description)
        assertEquals("DONE", updated.status)
        assertEquals("Done", updated.statusLabel)
    }

    @Test
    fun errorsBecomeJsApiErrors() = runTest {
        val api = tasks()
        val notFound = assertFailsWith<JsApiError> { api.get("missing") }
        assertEquals("notFound", notFound.kind)
        assertEquals("Task not found.", notFound.userMessage)

        val id = api.list().first().id
        val invalid = assertFailsWith<JsApiError> { api.update(id, " ", null, "LATER") }
        assertEquals("validation", invalid.kind)
        assertEquals(listOf("status"), invalid.issues.map { it.path })
    }

    @Test
    fun statusesInDisplayOrder() {
        assertEquals(
            listOf("TODO" to "To do", "IN_PROGRESS" to "In progress", "DONE" to "Done"),
            taskStatuses().map { it.value to it.label },
        )
    }
}
