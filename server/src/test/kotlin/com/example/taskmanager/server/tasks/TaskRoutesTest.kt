package com.example.taskmanager.server.tasks

import com.example.taskmanager.server.id
import com.example.taskmanager.server.testApp
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

// Ported from sandbox-swift-axum api/tests/tasks.rs (commit ab192b3).
class TaskRoutesTest {
    private val missingId = "0196f0b4-8a4e-7c1a-9b2f-2d1e0c9a7b11"

    private fun json(text: String): JsonElement = Json.parseToJsonElement(text)

    private fun JsonElement.string(key: String): String? {
        val value = jsonObject[key]
        return if (value == null || value is JsonNull) null else value.jsonPrimitive.content
    }

    private fun isIsoMillis(value: String?): Boolean =
        value != null && value.length == 24 && value.endsWith("Z") && runCatching { Instant.parse(value) }.isSuccess

    @Test
    fun createReturns201WithTheFullTaskShape() = testApp {
        val response = post("/api/tasks", json("""{"title":"  Write docs  ","description":"First draft"}"""))
        assertEquals(HttpStatusCode.Created, response.status)
        val task = response.json
        assertEquals(
            setOf("id", "title", "description", "status", "priority", "dueDate", "createdAt", "updatedAt"),
            task.keys,
        )
        assertTrue(Uuid.parseOrNull(task.id) != null)
        assertEquals("Write docs", task.string("title"))
        assertEquals("First draft", task.string("description"))
        assertEquals("TODO", task.string("status"))
        assertEquals("MEDIUM", task.string("priority"))
        assertEquals(JsonNull, task["dueDate"])
        assertTrue(isIsoMillis(task.string("createdAt")), task.toString())
        assertTrue(isIsoMillis(task.string("updatedAt")), task.toString())
    }

    @Test
    fun createWithoutDescriptionStoresNullAndIgnoresStatus() = testApp {
        val response = post("/api/tasks", json("""{"title":"A","status":"DONE","ownerId":"x"}"""))
        assertEquals(HttpStatusCode.Created, response.status)
        assertEquals(JsonNull, response.json["description"])
        assertEquals("TODO", response.body.string("status"))
    }

    @Test
    fun createRejectsInvalidBodiesWithEveryIssue() = testApp {
        val response = post("/api/tasks", json("""{"title":" ","description":"${"x".repeat(2001)}"}"""))
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(
            json(
                """{"error":"Request validation failed","issues":[
                {"path":"title","message":"Title is required"},
                {"path":"description","message":"Description must be 2000 characters or fewer"}]}""",
            ),
            response.body,
        )
        assertEquals(json("[]"), get("/api/tasks").body)
    }

    @Test
    fun createRejectsNullDescriptionsAndNonObjects() = testApp {
        assertEquals(
            json(
                """[{"path":"title","message":"Title is required"},
                {"path":"description","message":"Description must be a string"}]""",
            ),
            post("/api/tasks", json("""{"description":null}""")).json["issues"],
        )
        assertEquals(
            json("""[{"path":"","message":"Expected an object"}]"""),
            post("/api/tasks", json("[]")).json["issues"],
        )
        // 200 characters after trimming, counted as code points.
        val title = " " + "あ".repeat(199) + "😀 "
        assertEquals(HttpStatusCode.Created, post("/api/tasks", json("""{"title":"$title"}""")).status)
    }

    @Test
    fun malformedJsonReturns400() = testApp {
        val created = createTask("A")
        for ((method, path) in listOf(HttpMethod.Post to "/api/tasks", HttpMethod.Put to "/api/tasks/${created.id}")) {
            val response = request(method, path, """{"title":""")
            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertEquals(json("""{"error":"Malformed JSON in request body"}"""), response.body)
        }
    }

    @Test
    fun listReturnsTasksNewestFirst() = testApp {
        assertEquals(json("[]"), get("/api/tasks").body)
        createTask("First")
        createTask("Second")
        createTask("Third")
        val response = get("/api/tasks")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(
            listOf("Third", "Second", "First"),
            response.body.jsonArray.map { it.string("title") },
        )
    }

    @Test
    fun getReturnsTheTaskOr404() = testApp {
        val created = createTask("Find me")
        val response = get("/api/tasks/${created.id}")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(created, response.body)

        for (missing in listOf(missingId, "not-a-uuid")) {
            val notFound = get("/api/tasks/$missing")
            assertEquals(HttpStatusCode.NotFound, notFound.status, missing)
            assertEquals(json("""{"error":"Task not found"}"""), notFound.body)
        }
    }

    @Test
    fun updateChangesOnlyTheGivenFields() = testApp {
        val created = post("/api/tasks", json("""{"title":"Original","description":"Keep me"}""")).json
        val path = "/api/tasks/${created.id}"
        delay(5) // so updatedAt differs at millisecond precision

        val response = put(path, json("""{"status":"IN_PROGRESS"}"""))
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Original", response.body.string("title"))
        assertEquals("Keep me", response.body.string("description"))
        assertEquals("IN_PROGRESS", response.body.string("status"))
        assertEquals(created["createdAt"], response.json["createdAt"])
        assertNotEquals(created["updatedAt"], response.json["updatedAt"])

        val renamed = put(path, json("""{"title":"  Renamed ","description":null}"""))
        assertEquals(HttpStatusCode.OK, renamed.status)
        assertEquals("Renamed", renamed.body.string("title"))
        assertEquals(JsonNull, renamed.json["description"])
        assertEquals("IN_PROGRESS", renamed.body.string("status"))

        // The response matches what was stored.
        assertEquals(renamed.body, get(path).body)

        // An empty body changes nothing.
        val unchanged = put(path, json("{}"))
        assertEquals(HttpStatusCode.OK, unchanged.status)
        assertEquals(renamed.body, unchanged.body)
    }

    @Test
    fun updateValidatesBeforeLookingUpTheTask() = testApp {
        val created = createTask("A")
        val path = "/api/tasks/${created.id}"

        val response = put(path, json("""{"title":"","status":"ARCHIVED"}"""))
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(
            json(
                """[{"path":"title","message":"Title is required"},
                {"path":"status","message":"Status must be one of TODO, IN_PROGRESS, DONE"}]""",
            ),
            response.json["issues"],
        )
        assertEquals(created, get(path).body)

        assertEquals(
            json(
                """[{"path":"title","message":"Title must be a string"},
                {"path":"status","message":"Status must be one of TODO, IN_PROGRESS, DONE"}]""",
            ),
            put(path, json("""{"title":null,"status":"todo"}""")).json["issues"],
        )
        assertEquals(HttpStatusCode.BadRequest, put("/api/tasks/$missingId", json("""{"title":1}""")).status)

        val notFound = put("/api/tasks/$missingId", json("""{"title":"B"}"""))
        assertEquals(HttpStatusCode.NotFound, notFound.status)
        assertEquals(json("""{"error":"Task not found"}"""), notFound.body)
    }

    @Test
    fun deleteReturns204Then404() = testApp {
        val created = createTask("Remove me")
        val path = "/api/tasks/${created.id}"

        val response = delete(path)
        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals("", response.text)

        assertEquals(HttpStatusCode.NotFound, get(path).status)
        val again = delete(path)
        assertEquals(HttpStatusCode.NotFound, again.status)
        assertEquals(json("""{"error":"Task not found"}"""), again.body)
        assertEquals(HttpStatusCode.NotFound, delete("/api/tasks/not-a-uuid").status)
    }

    @Test
    fun databaseCheckConstraintsBackUpTheValidation() = testApp {
        val tooLong = runCatching {
            execute(
                "INSERT INTO tasks (id, title, status, priority, created_at, updated_at) " +
                    "VALUES (gen_random_uuid(), repeat('x', 201), 'TODO', 'MEDIUM', now(), now())",
            )
        }
        assertTrue(tooLong.isFailure)

        execute("UPDATE tasks SET status = 'ARCHIVED'") // no rows yet, nothing to violate
        createTask("A")
        assertTrue(runCatching { execute("UPDATE tasks SET status = 'ARCHIVED'") }.isFailure)
    }

    @Test
    fun databaseErrorsReturnAGeneric500() = testApp {
        execute("DROP TABLE tasks")
        val response = get("/api/tasks")
        assertEquals(HttpStatusCode.InternalServerError, response.status)
        assertEquals(json("""{"error":"Internal Server Error"}"""), response.body)
    }
}
