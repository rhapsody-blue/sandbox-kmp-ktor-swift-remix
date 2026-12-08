package com.example.taskmanager.server.tasks

import com.example.taskmanager.server.AppError
import com.example.taskmanager.server.auth.ACCESS_TOKEN_AUTH
import com.example.taskmanager.server.auth.currentUser
import com.example.taskmanager.server.receiveJsonBody
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory
import kotlin.uuid.Uuid

private val log = LoggerFactory.getLogger("com.example.taskmanager.server.tasks")

private fun taskNotFound() = AppError.NotFound("Task not found")

/** `/api/tasks` (operation IDs as in openapi.yaml). Every route needs an access token. */
fun Route.taskRoutes(database: Database) {
    val tasks = TaskRepository(database)
    authenticate(ACCESS_TOKEN_AUTH) { taskRoutes(tasks) }
}

private fun Route.taskRoutes(tasks: TaskRepository) {
    route("/tasks") {
        // listTasks: the tasks visible to the caller, newest first.
        get { call.respond(tasks.list(call.currentUser)) }

        // createTask: the caller becomes the owner (an `ownerId` in the body is ignored).
        post {
            val request = parseCreate(call.receiveJsonBody())
            val task = tasks.create(call.currentUser, request)
            log.info("task.created task_id={}", task.id)
            call.respond(HttpStatusCode.Created, task)
        }

        // getTask
        get("/{id}") { call.respond(tasks.get(call.currentUser, call.taskId()) ?: throw taskNotFound()) }

        // updateTask: validates the body before looking up the task, so an invalid body is 400 even
        // for an unknown id (the order of the Hono handler chain).
        put("/{id}") {
            val request = parseUpdate(call.receiveJsonBody())
            val task = tasks.update(call.currentUser, call.taskId(), request) ?: throw taskNotFound()
            if (!request.isEmpty) log.info("task.updated task_id={}", task.id)
            call.respond(task)
        }

        // deleteTask
        delete("/{id}") {
            val id = call.taskId()
            if (!tasks.delete(call.currentUser, id)) throw taskNotFound()
            log.info("task.deleted task_id={}", id)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

/** Path ids that are not UUIDs are treated like missing tasks (404), not as validation errors. */
private fun RoutingCall.taskId(): Uuid = parameters["id"]?.let { Uuid.parseOrNull(it) } ?: throw taskNotFound()
