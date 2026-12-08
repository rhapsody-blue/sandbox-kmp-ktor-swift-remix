package com.example.taskmanager.shared

/** An [AccessTokenProvider] that hands out [token], then [refreshed] for a rejected one, and records calls. */
class FakeTokens(var token: String? = "access-1", var refreshed: String? = "access-2") : AccessTokenProvider {
    val rejected = mutableListOf<String>()
    val ended = mutableListOf<String>()

    override suspend fun accessToken(): String? = token

    override suspend fun refreshedAccessToken(rejected: String): String? {
        this.rejected += rejected
        return refreshed
    }

    override suspend fun endSession(rejected: String) {
        ended += rejected
    }
}
