package com.example.taskmanager.shared

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class TokenManagerTest {
    private val auth = InMemoryAuthApi()
    private val storage = InMemoryTokenStorage()
    private val clock = TestClock()
    private val manager = TokenManager(auth, storage, clock)

    private suspend fun signedIn(): String {
        manager.signIn("Alice@Example.com ", "password")
        return manager.accessToken()!!
    }

    @Test
    fun signInStoresTheSession() = runTest {
        val user = manager.signIn("alice@example.com", "password")
        assertEquals("alice@example.com", user.email)
        val session = assertNotNull(storage.session)
        assertEquals(session, manager.session.value)
        assertEquals(clock.current + 15.minutes, session.accessTokenExpiresAt)
        assertEquals(session.accessToken, manager.accessToken())
    }

    @Test
    fun aFailedSignInKeepsNoSession() = runTest {
        val error = assertFailsWith<ApiError.Unauthorized> { manager.signIn("alice@example.com", "wrong") }
        assertEquals("Try another email address or password.", error.userMessage)
        assertNull(manager.session.value)
        assertNull(manager.accessToken())
    }

    @Test
    fun theTokenIsRefreshedShortlyBeforeItExpires() = runTest {
        val first = signedIn()
        clock.advance(14.minutes + 29.seconds)
        assertEquals(first, manager.accessToken())
        clock.advance(2.seconds)
        val second = manager.accessToken()
        assertNotEquals(first, second)
        assertEquals(second, storage.session?.accessToken)
        assertEquals(1, auth.refreshCount)
    }

    @Test
    fun concurrentCallersShareOneRefresh() = runTest {
        val first = signedIn()
        clock.advance(15.minutes)
        val tokens = List(3) { async { manager.accessToken() } }.awaitAll()
        assertEquals(1, tokens.toSet().size)
        assertNotEquals(first, tokens.first())
        assertEquals(1, auth.refreshCount)
    }

    @Test
    fun aTokenRejectedAfterAnotherRefreshIsNotRefreshedAgain() = runTest {
        val first = signedIn()
        val second = manager.refreshedAccessToken(first)
        assertEquals(second, manager.refreshedAccessToken(first))
        assertEquals(1, auth.refreshCount)
    }

    @Test
    fun aRefusedRefreshEndsTheSession() = runTest {
        val token = signedIn()
        auth.revokeAll()
        assertNull(manager.refreshedAccessToken(token))
        assertNull(manager.session.value)
        assertNull(storage.session)
    }

    @Test
    fun aFailedRefreshKeepsTheSession() = runTest {
        val manager = TokenManager(OfflineRefresh(auth), storage, clock)
        manager.signIn("alice@example.com", "password")
        clock.advance(15.minutes)
        assertFailsWith<ApiError.Transport> { manager.accessToken() }
        assertNotNull(manager.session.value)
    }

    @Test
    fun endSessionOnlyEndsTheSessionThatOwnsTheToken() = runTest {
        val first = signedIn()
        manager.refreshedAccessToken(first)
        manager.endSession(first)
        assertNotNull(manager.session.value)
        manager.endSession(manager.accessToken()!!)
        assertNull(manager.session.value)
    }

    @Test
    fun signOutForgetsAndRevokesTheSession() = runTest {
        signedIn()
        val refreshToken = storage.session!!.refreshToken
        manager.signOut()
        assertNull(manager.session.value)
        assertNull(storage.session)
        assertFailsWith<ApiError.Unauthorized> { auth.refresh(refreshToken) }
    }

    @Test
    fun refreshUserReloadsTheUser() = runTest {
        signedIn()
        assertEquals("Alice", manager.refreshUser()?.displayName)
        auth.revokeAll()
        assertNull(manager.refreshUser())
        assertNull(manager.session.value)
    }

    @Test
    fun aStoredSessionIsPickedUp() = runTest {
        signedIn()
        val restored = TokenManager(auth, InMemoryTokenStorage(storage.session), clock)
        assertEquals("alice@example.com", restored.user?.email)
        assertEquals(storage.session?.accessToken, restored.accessToken())
    }

    private class OfflineRefresh(api: AuthApi) : AuthApi by api {
        override suspend fun refresh(refreshToken: String): TokenResponse = throw ApiError.Transport("offline")
    }
}
