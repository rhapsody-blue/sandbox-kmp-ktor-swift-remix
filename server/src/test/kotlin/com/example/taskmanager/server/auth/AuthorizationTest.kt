package com.example.taskmanager.server.auth

import com.example.taskmanager.server.Response
import com.example.taskmanager.server.id
import com.example.taskmanager.server.testApp
import com.example.taskmanager.server.users.UserRole
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Users see only their own tasks; admins every task (ported from sandbox-swift-axum's `tests/authorization.rs`). */
class AuthorizationTest {
    private fun Response.titles() = body.jsonArray.map { it.jsonObject.getValue("title").jsonPrimitive.content }

    private val notFound = Json.parseToJsonElement("""{"error":"Task not found"}""")

    @Test
    fun usersSeeAndChangeOnlyTheirOwnTasks() = testApp {
        val bob = asUser(createUser("bob@example.com"))
        val alices = createTask("Alice's")
        bob.createTask("Bob's")

        assertEquals(listOf("Alice's"), get("/api/tasks").titles())
        assertEquals(listOf("Bob's"), bob.get("/api/tasks").titles())

        // Another user's task looks exactly like a missing one.
        val path = "/api/tasks/${alices.id}"
        for (response in listOf(
            bob.get(path),
            bob.put(path, buildJsonObject { put("title", "Hijacked") }),
            bob.delete(path),
        )) {
            assertEquals(HttpStatusCode.NotFound to notFound, response.status to response.body)
        }
        assertEquals(alices, get(path).json)
    }

    @Test
    fun theOwnerComesFromTheTokenNotTheBody() = testApp {
        val bob = asUser(createUser("bob@example.com"))
        val response = bob.post(
            "/api/tasks",
            buildJsonObject {
                put("title", "Mine")
                put("ownerId", user.id.toString())
            },
        )
        assertEquals(HttpStatusCode.Created, response.status)
        assertNull(response.json["ownerId"])
        assertEquals(emptyList(), get("/api/tasks").titles())
        assertEquals(listOf("Mine"), bob.get("/api/tasks").titles())
    }

    @Test
    fun adminsSeeAndChangeEveryTask() = testApp {
        val admin = asUser(createUser("admin@example.com", UserRole.ADMIN))
        val alices = createTask("Alice's")
        admin.createTask("Admin's")

        assertEquals(listOf("Admin's", "Alice's"), admin.get("/api/tasks").titles())
        assertEquals(listOf("Alice's"), get("/api/tasks").titles())

        val path = "/api/tasks/${alices.id}"
        assertEquals(HttpStatusCode.OK, admin.put(path, buildJsonObject { put("status", "DONE") }).status)
        assertEquals("DONE", get(path).json.getValue("status").jsonPrimitive.content)
        assertEquals(HttpStatusCode.NoContent, admin.delete(path).status)
        assertEquals(HttpStatusCode.NotFound, get(path).status)
    }

    @Test
    fun roleChangesApplyWithoutSigningInAgain() = testApp {
        val bob = asUser(createUser("bob@example.com"))
        createTask("Alice's")
        assertEquals(emptyList(), bob.get("/api/tasks").titles())

        assertTrue(users.setRole("bob@example.com", UserRole.ADMIN))
        assertEquals(listOf("Alice's"), bob.get("/api/tasks").titles())
        assertEquals("ADMIN", bob.get("/api/auth/me").json.getValue("role").jsonPrimitive.content)

        assertTrue(users.setRole("BOB@example.com", UserRole.USER))
        assertEquals(emptyList(), bob.get("/api/tasks").titles())
        assertFalse(users.setRole("nobody@example.com", UserRole.ADMIN))
    }

    @Test
    fun duplicateEmailsAndShortPasswordsAreRejected() = testApp {
        val duplicate = runCatching { users.createPasswordUser("ALICE@example.com", "password", "A", UserRole.USER) }
        assertTrue(duplicate.exceptionOrNull()?.message.orEmpty().contains("already exists"))
        val short = runCatching { users.createPasswordUser("carol@example.com", "short", "C", UserRole.USER) }
        assertTrue(short.exceptionOrNull()?.message.orEmpty().contains("at least 8"))
    }
}
