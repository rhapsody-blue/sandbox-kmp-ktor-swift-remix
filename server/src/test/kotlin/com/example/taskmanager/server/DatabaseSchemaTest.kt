package com.example.taskmanager.server

import com.example.taskmanager.server.auth.RefreshTokensTable
import com.example.taskmanager.server.tasks.TasksTable
import com.example.taskmanager.server.users.PasswordCredentialsTable
import com.example.taskmanager.server.users.UserIdentitiesTable
import com.example.taskmanager.server.users.UsersTable
import org.jetbrains.exposed.v1.core.ExperimentalDatabaseMigrationApi
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseSchemaTest {
    /** The Exposed table definitions match the schema the Flyway migrations create. */
    @OptIn(ExperimentalDatabaseMigrationApi::class)
    @Test
    fun tablesMatchTheMigrations() = testApp {
        val statements = transaction(exposed) {
            MigrationUtils.statementsRequiredForDatabaseMigration(
                UsersTable,
                UserIdentitiesTable,
                PasswordCredentialsTable,
                RefreshTokensTable,
                TasksTable,
                withLogs = false,
            )
        }
        assertEquals(emptyList(), statements)
    }
}
