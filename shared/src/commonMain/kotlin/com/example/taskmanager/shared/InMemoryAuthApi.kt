package com.example.taskmanager.shared

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.uuid.Uuid

/** A user [InMemoryAuthApi] accepts. */
data class DevelopmentAccount(val user: AuthUser, val password: String)

/**
 * An [AuthApi] in memory with the API's messages, for tests, previews, and UI tests. Tokens are random
 * strings; refresh tokens are single use. [expiresInSeconds] is the access token lifetime it reports.
 */
class InMemoryAuthApi(
    accounts: List<DevelopmentAccount> = developmentAccounts,
    private val expiresInSeconds: Long = 900,
) : AuthApi {
    private val mutex = Mutex()
    private val accounts = accounts.associateBy { it.user.email.orEmpty() }
    private val accessTokens = mutableMapOf<String, AuthUser>()
    private val refreshTokens = mutableMapOf<String, AuthUser>()

    /** How many refreshes succeeded, for tests. */
    var refreshCount: Int = 0
        private set

    override suspend fun signIn(email: String, password: String): TokenResponse {
        val issues = buildList {
            if (email.isBlank()) add(ValidationIssue("email", "Email address is required"))
            if (password.isBlank()) add(ValidationIssue("password", "Password is required"))
        }
        if (issues.isNotEmpty()) throw ApiError.Validation(issues)
        val account = accounts[email.trim().lowercase()]?.takeIf { it.password == password }
            ?: throw ApiError.Unauthorized("Try another email address or password.")
        return mutex.withLock { issue(account.user) }
    }

    override suspend fun refresh(refreshToken: String): TokenResponse = mutex.withLock {
        val user = refreshTokens.remove(refreshToken)
            ?: throw ApiError.Unauthorized("Invalid or expired refresh token")
        refreshCount += 1
        issue(user)
    }

    override suspend fun signOut(refreshToken: String) {
        mutex.withLock { refreshTokens.remove(refreshToken) }
    }

    override suspend fun currentUser(accessToken: String): AuthUser = mutex.withLock {
        accessTokens[accessToken] ?: throw ApiError.Unauthorized("Invalid or expired access token")
    }

    /** Makes every token stop working, as if the server had revoked them. */
    suspend fun revokeAll() = mutex.withLock {
        accessTokens.clear()
        refreshTokens.clear()
    }

    private fun issue(user: AuthUser): TokenResponse {
        val access = "access-${Uuid.random()}"
        val refresh = "refresh-${Uuid.random()}"
        accessTokens[access] = user
        refreshTokens[refresh] = user
        return TokenResponse(access, refresh, "Bearer", expiresInSeconds, user)
    }

    companion object {
        /** alice@example.com and bob@example.com with the password `password`, like `make seed`. */
        val developmentAccounts: List<DevelopmentAccount> = listOf(
            DevelopmentAccount(
                AuthUser("00000000-0000-7000-8000-00000000a11c", "alice@example.com", "Alice", UserRole.USER),
                "password",
            ),
            DevelopmentAccount(
                AuthUser("00000000-0000-7000-8000-000000000b0b", "bob@example.com", "Bob", UserRole.USER),
                "password",
            ),
        )
    }
}
