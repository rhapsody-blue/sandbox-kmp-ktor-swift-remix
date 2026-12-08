package com.example.taskmanager.server.users

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

// The schema comes from the Flyway migrations (V2); DatabaseSchemaTest checks these definitions.

/** A person, independent of how they sign in. */
object UsersTable : Table("users") {
    val id = uuid("id")
    val displayName = text("display_name")
    val role = varchar("role", 20)
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)

    init {
        check("users_role") { role inList UserRole.entries.map { it.name } }
    }
}

/** One sign-in method of a user; `(provider, subject)` is unique. */
object UserIdentitiesTable : Table("user_identities") {
    val provider = text("provider")
    val subject = text("subject")
    val userId = uuid("user_id")
        .references(
            UsersTable.id,
            onDelete = ReferenceOption.CASCADE,
            onUpdate = ReferenceOption.NO_ACTION,
            fkName = "user_identities_user_id_fkey",
        )
    val email = text("email").nullable()
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(provider, subject)

    init {
        index("index_user_identities_by_user_id", false, userId)
        check("user_identities_provider") { provider inList listOf(PASSWORD_PROVIDER) }
    }
}

/** The argon2id hash of a user with a `password` identity. */
object PasswordCredentialsTable : Table("password_credentials") {
    val userId = uuid("user_id")
        .references(
            UsersTable.id,
            onDelete = ReferenceOption.CASCADE,
            onUpdate = ReferenceOption.NO_ACTION,
            fkName = "password_credentials_user_id_fkey",
        )
    val passwordHash = text("password_hash")
    val updatedAt = timestampWithTimeZone("updated_at")

    override val primaryKey = PrimaryKey(userId)
}
