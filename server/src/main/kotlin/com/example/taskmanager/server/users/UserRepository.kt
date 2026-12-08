package com.example.taskmanager.server.users

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.uuid.Uuid

/** The identity provider name for email + password sign-in. */
const val PASSWORD_PROVIDER = "password"

/** Admins see and change every task; users only their own. Stored as the name. */
enum class UserRole { USER, ADMIN }

data class User(val id: Uuid, val displayName: String, val role: UserRole)

/** The user a `password` identity belongs to, with their hash (if they have a credential). */
data class PasswordLogin(val userId: Uuid, val passwordHash: String?)

/** Lower-cases and trims an email address, so lookups ignore case and spaces. */
fun normalizeEmail(email: String): String = email.trim().lowercase()

class UserRepository(private val database: Database) {
    suspend fun get(id: Uuid): User? = tx {
        UsersTable.selectAll().where { UsersTable.id eq id }.singleOrNull()?.let {
            User(it[UsersTable.id], it[UsersTable.displayName], UserRole.valueOf(it[UsersTable.role]))
        }
    }

    /** The user's email address, from their `password` identity. */
    suspend fun emailOf(id: Uuid): String? = tx {
        UserIdentitiesTable.selectAll()
            .where { (UserIdentitiesTable.userId eq id) and (UserIdentitiesTable.provider eq PASSWORD_PROVIDER) }
            .firstNotNullOfOrNull { it[UserIdentitiesTable.email] }
    }

    suspend fun findPasswordLogin(email: String): PasswordLogin? = tx {
        val userId = UserIdentitiesTable.selectAll()
            .where {
                (UserIdentitiesTable.provider eq PASSWORD_PROVIDER) and
                    (UserIdentitiesTable.subject eq normalizeEmail(email))
            }
            .singleOrNull()
            ?.get(UserIdentitiesTable.userId)
            ?: return@tx null
        val hash = PasswordCredentialsTable.selectAll()
            .where { PasswordCredentialsTable.userId eq userId }
            .singleOrNull()
            ?.get(PasswordCredentialsTable.passwordHash)
        PasswordLogin(userId, hash)
    }

    /** Creates a user who signs in with [email] and [password]. Fails if the email address is taken. */
    suspend fun createPasswordUser(email: String, password: String, displayName: String, role: UserRole): User {
        val normalized = normalizeEmail(email)
        require(normalized.isNotEmpty() && '@' in normalized) { "invalid email address: \"$normalized\"" }
        require(password.length >= Passwords.MIN_LENGTH) {
            "the password must be at least ${Passwords.MIN_LENGTH} characters"
        }
        require(findPasswordLogin(normalized) == null) { "a user with the email address $normalized already exists" }
        val hash = Passwords.hashAsync(password)
        return tx {
            val id = Uuid.generateV7()
            val now = now()
            UsersTable.insert {
                it[UsersTable.id] = id
                it[UsersTable.displayName] = displayName
                it[UsersTable.role] = role.name
                it[createdAt] = now
            }
            UserIdentitiesTable.insert {
                it[provider] = PASSWORD_PROVIDER
                it[subject] = normalized
                it[userId] = id
                it[UserIdentitiesTable.email] = normalized
                it[createdAt] = now
            }
            PasswordCredentialsTable.insert {
                it[userId] = id
                it[passwordHash] = hash
                it[updatedAt] = now
            }
            User(id, displayName, role)
        }
    }

    /** Sets the role of the user with [email]. Returns false if there is no such user. */
    suspend fun setRole(email: String, role: UserRole): Boolean {
        val login = findPasswordLogin(email) ?: return false
        return tx { UsersTable.update({ UsersTable.id eq login.userId }) { it[UsersTable.role] = role.name } > 0 }
    }

    private suspend fun <T> tx(block: () -> T): T =
        withContext(Dispatchers.IO) { suspendTransaction(database) { block() } }
}

internal fun now(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS)
