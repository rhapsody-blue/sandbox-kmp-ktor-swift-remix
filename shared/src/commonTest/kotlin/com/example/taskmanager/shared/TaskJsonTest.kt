package com.example.taskmanager.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class TaskJsonTest {
    @Test
    fun decodesATaskAndIgnoresUnknownKeys() {
        val task = TaskJson.decodeFromString(
            TaskItem.serializer(),
            """
            {"id":"0192a0b0-0000-7000-8000-000000000001","title":"Write docs","description":null,
             "status":"IN_PROGRESS","priority":"HIGH","dueDate":"2026-12-31T00:00:00.000Z",
             "createdAt":"2026-12-08T01:02:03.456Z","updatedAt":"2026-12-08T01:02:03.456+00:00","ownerId":"x"}
            """.trimIndent(),
        )
        assertEquals("Write docs", task.title)
        assertEquals(null, task.description)
        assertEquals(TaskStatus.IN_PROGRESS, task.status)
        assertEquals("HIGH", task.priority)
        assertEquals(Instant.parse("2026-12-31T00:00:00Z"), task.dueDate)
        assertEquals(Instant.fromEpochMilliseconds(1796691723456), task.createdAt)
        assertEquals(task.createdAt, task.updatedAt)
    }

    @Test
    fun absentOptionalFieldsTakeTheirDefaults() {
        val task = TaskJson.decodeFromString(
            TaskItem.serializer(),
            """{"id":"1","title":"A","status":"DONE","createdAt":"2026-12-08T00:00:00Z","updatedAt":"2026-12-08T00:00:00Z"}""",
        )
        assertEquals(null, task.description)
        assertEquals("MEDIUM", task.priority)
        assertEquals(null, task.dueDate)
    }

    @Test
    fun createLeavesOutANullDescription() {
        assertEquals("""{"title":"A"}""", CreateTaskRequest("A").toJson().toString())
        assertEquals("""{"title":"A","description":"B"}""", CreateTaskRequest("A", "B").toJson().toString())
    }

    @Test
    fun updateDistinguishesUnchangedFromNull() {
        assertEquals("{}", UpdateTaskRequest().toJson().toString())
        assertEquals("""{"description":null}""", UpdateTaskRequest(description = Patch.Set(null)).toJson().toString())
        assertEquals(
            """{"title":"A","description":"B","status":"IN_PROGRESS"}""",
            UpdateTaskRequest(Patch.Set("A"), Patch.Set("B"), Patch.Set(TaskStatus.IN_PROGRESS)).toJson().toString(),
        )
    }
}
