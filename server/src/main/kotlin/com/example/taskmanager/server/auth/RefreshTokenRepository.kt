package com.example.taskmanager.server.auth

import com.example.taskmanager.server.users.now
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.OffsetDateTime
import kotlin.uuid.Uuid

data class StoredRefreshToken(
    val id: Uuid,
    val userId: Uuid,
    val familyId: Uuid,
    val expiresAt: OffsetDateTime,
    val revoked: Boolean,
)

class RefreshTokenRepository(private val database: Database) {
    /** Stores the hash of a new [token]; [familyId] continues a rotation chain. */
    suspend fun create(userId: Uuid, familyId: Uuid, token: String) = tx {
        val now = now()
        RefreshTokensTable.insert {
            it[id] = Uuid.generateV7()
            it[RefreshTokensTable.userId] = userId
            it[RefreshTokensTable.familyId] = familyId
            it[tokenHash] = hashRefreshToken(token)
            it[expiresAt] = now + REFRESH_TOKEN_TTL
            it[createdAt] = now
        }
    }

    suspend fun find(token: String): StoredRefreshToken? = tx {
        RefreshTokensTable.selectAll().where { RefreshTokensTable.tokenHash eq hashRefreshToken(token) }
            .singleOrNull()
            ?.let {
                StoredRefreshToken(
                    id = it[RefreshTokensTable.id],
                    userId = it[RefreshTokensTable.userId],
                    familyId = it[RefreshTokensTable.familyId],
                    expiresAt = it[RefreshTokensTable.expiresAt],
                    revoked = it[RefreshTokensTable.revokedAt] != null,
                )
            }
    }

    /** Marks the token used if it is still unused and unrevoked. Of two concurrent claims only one wins. */
    suspend fun claim(id: Uuid): Boolean = tx {
        RefreshTokensTable.update({
            (RefreshTokensTable.id eq id) and RefreshTokensTable.usedAt.isNull() and
                RefreshTokensTable.revokedAt.isNull()
        }) { it[usedAt] = now() } > 0
    }

    suspend fun revokeFamily(familyId: Uuid) = tx {
        RefreshTokensTable.update({
            (RefreshTokensTable.familyId eq familyId) and RefreshTokensTable.revokedAt.isNull()
        }) { it[revokedAt] = now() }
    }

    private suspend fun <T> tx(block: () -> T): T =
        withContext(Dispatchers.IO) { suspendTransaction(database) { block() } }
}
