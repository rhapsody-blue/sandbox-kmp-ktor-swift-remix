package com.example.taskmanager.server

import com.example.taskmanager.server.auth.CurrentUser
import com.example.taskmanager.server.tasks.TaskRepository
import com.example.taskmanager.server.users.UserRepository
import com.example.taskmanager.server.users.UserRole
import com.example.taskmanager.shared.CreateTaskRequest
import com.example.taskmanager.shared.Patch
import com.example.taskmanager.shared.TaskStatus
import com.example.taskmanager.shared.UpdateTaskRequest
import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess
import kotlin.uuid.Uuid

private const val USAGE =
    "usage: users <seed | create EMAIL PASSWORD [NAME] | grant-admin EMAIL | revoke-admin EMAIL>"

/**
 * User administration (there is no sign-up endpoint) and development data, run with
 * `./gradlew :server:users --args="..."` (`make seed`, `make users ARGS="..."`):
 *
 * - `seed`: the development users alice@example.com and bob@example.com (password `password`) and
 *   the other sandboxes' sample tasks. Idempotent.
 * - `create EMAIL PASSWORD [NAME]`, `grant-admin EMAIL`, `revoke-admin EMAIL`.
 *
 * The role is read on every request, so role changes apply without signing in again.
 */
fun main(args: Array<String>) = runBlocking {
    // Two connections: Flyway holds one for its lock while migrating on another.
    AppDatabase(Config.databaseFromEnv(), maximumPoolSize = 2).use { database ->
        database.migrate()
        val users = UserRepository(database.exposed)
        try {
            when {
                args.toList() == listOf("seed") -> seed(users, TaskRepository(database.exposed))
                args.size in 3..4 && args[0] == "create" -> {
                    val name = args.getOrNull(3) ?: args[1].substringBefore('@')
                    val user = users.createPasswordUser(args[1], args[2], name, UserRole.USER)
                    println("Created ${args[1]} (${user.id})")
                }
                args.size == 2 && args[0] in setOf("grant-admin", "revoke-admin") -> {
                    val role = if (args[0] == "grant-admin") UserRole.ADMIN else UserRole.USER
                    require(users.setRole(args[1], role)) { "no user with the email address ${args[1]}" }
                    println("${args[1]} is now ${role.name}")
                }
                else -> throw IllegalArgumentException(USAGE)
            }
        } catch (e: IllegalArgumentException) {
            System.err.println(e.message)
            exitProcess(1)
        }
    }
}

private suspend fun seed(users: UserRepository, tasks: TaskRepository) {
    for ((email, name) in listOf("alice@example.com" to "Alice", "bob@example.com" to "Bob")) {
        if (users.findPasswordLogin(email) == null) {
            users.createPasswordUser(email, "password", name, UserRole.USER)
            println("Created $email (password: password)")
        }
    }
    val samples = listOf(
        Sample(
            "alice@example.com",
            "Prepare project proposal",
            "Outline goals, scope, and timeline.",
            TaskStatus.IN_PROGRESS,
        ),
        Sample(
            "alice@example.com",
            "Review pull requests",
            "Check the open PRs before the weekly sync.",
            TaskStatus.TODO,
        ),
        Sample("bob@example.com", "Set up CI pipeline", null, TaskStatus.DONE),
    )
    for (sample in samples) {
        val owner = users.findPasswordLogin(sample.email)!!.let { CurrentUser(it.userId, UserRole.USER) }
        if (tasks.list(owner).any { it.title == sample.title }) continue
        val task = tasks.create(owner, CreateTaskRequest(sample.title, sample.description))
        if (sample.status != TaskStatus.TODO) {
            tasks.update(owner, Uuid.parse(task.id), UpdateTaskRequest(status = Patch.Set(sample.status)))
        }
        println("Created task \"${sample.title}\" for ${sample.email}")
    }
}

private data class Sample(val email: String, val title: String, val description: String?, val status: TaskStatus)
