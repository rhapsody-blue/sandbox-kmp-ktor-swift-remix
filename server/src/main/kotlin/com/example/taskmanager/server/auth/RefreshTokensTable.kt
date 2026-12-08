package com.example.taskmanager.server.auth

import com.example.taskmanager.server.users.UsersTable
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/**
 * Refresh tokens, stored as SHA-256 hashes. Each refresh uses a token once (`used_at`) and issues a
 * new one in the same `family_id`; presenting a used token again revokes the whole family.
 */
object RefreshTokensTable : Table("refresh_tokens") {
    val id = uuid("id")
    val userId = uuid("user_id")
        .references(
            UsersTable.id,
            onDelete = ReferenceOption.CASCADE,
            onUpdate = ReferenceOption.NO_ACTION,
            fkName = "refresh_tokens_user_id_fkey",
        )
    val familyId = uuid("family_id")
    val tokenHash = text("token_hash")
    val expiresAt = timestampWithTimeZone("expires_at")
    val usedAt = timestampWithTimeZone("used_at").nullable()
    val revokedAt = timestampWithTimeZone("revoked_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)

    init {
        index("index_refresh_tokens_by_user_id", false, userId)
        index("index_refresh_tokens_by_family_id", false, familyId)
        uniqueIndex("index_refresh_tokens_by_token_hash", tokenHash)
    }
}
