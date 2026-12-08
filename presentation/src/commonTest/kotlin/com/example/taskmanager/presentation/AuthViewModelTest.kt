package com.example.taskmanager.presentation

import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.AuthApi
import com.example.taskmanager.shared.InMemoryAuthApi
import com.example.taskmanager.shared.InMemoryTokenStorage
import com.example.taskmanager.shared.TokenManager
import com.example.taskmanager.shared.TokenResponse
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class AuthViewModelTest : ViewModelTest() {
    private val auth = InMemoryAuthApi()
    private val storage = InMemoryTokenStorage()
    private val tokens = TokenManager(auth, storage)

    @Test
    fun signInSwitchesToTheUser() = runTest {
        val viewModel = AuthViewModel(tokens)
        assertEquals(AuthState.SignedOut, viewModel.state.value)

        viewModel.signIn("alice@example.com", "password")

        val state = assertIs<AuthState.SignedIn>(viewModel.state.value)
        assertEquals("Alice", state.user.displayName)
        assertEquals(SignInState(), viewModel.signIn.value)
        assertEquals("alice@example.com", storage.session?.user?.email)
    }

    @Test
    fun aStoredSessionStartsSignedIn() = runTest {
        tokens.signIn("bob@example.com", "password")
        val viewModel = AuthViewModel(TokenManager(auth, InMemoryTokenStorage(storage.session)))
        assertEquals("Bob", viewModel.user?.displayName)
    }

    @Test
    fun wrongCredentialsShowTheApiMessage() = runTest {
        val viewModel = AuthViewModel(tokens)
        viewModel.signIn("alice@example.com", "wrong")
        assertEquals(
            SignInState(errorMessage = "Try another email address or password."),
            viewModel.signIn.value,
        )
        assertEquals(AuthState.SignedOut, viewModel.state.value)
    }

    @Test
    fun blankFieldsShowFieldErrors() = runTest {
        val viewModel = AuthViewModel(tokens)
        viewModel.signIn(" ", "")
        assertEquals(
            SignInState(emailError = "Email address is required", passwordError = "Password is required"),
            viewModel.signIn.value,
        )
    }

    @Test
    fun networkErrorsShowTheTransportMessage() = runTest {
        val viewModel = AuthViewModel(TokenManager(Offline(auth), storage))
        viewModel.signIn("alice@example.com", "password")
        assertEquals(
            "Could not reach the server. Check your connection and try again.",
            viewModel.signIn.value.errorMessage,
        )
    }

    @Test
    fun signOutShowsNoNotice() = runTest {
        val viewModel = AuthViewModel(tokens)
        viewModel.signIn("alice@example.com", "password")
        viewModel.signOut()
        assertEquals(AuthState.SignedOut, viewModel.state.value)
        assertNull(viewModel.notice.value)
        assertNull(storage.session)
    }

    @Test
    fun anEndedSessionSignsOutWithTheExpiredNotice() = runTest {
        val viewModel = AuthViewModel(tokens)
        viewModel.signIn("alice@example.com", "password")
        auth.revokeAll()
        viewModel.refreshUser()

        assertEquals(AuthState.SignedOut, viewModel.state.value)
        assertEquals("Your session has expired. Please log in again.", viewModel.notice.value)

        viewModel.signIn("alice@example.com", "password")
        assertNull(viewModel.notice.value)
    }

    @Test
    fun refreshUserKeepsTheUserWhenOffline() = runTest {
        tokens.signIn("alice@example.com", "password")
        val viewModel = AuthViewModel(TokenManager(Offline(auth), storage))
        viewModel.refreshUser()
        assertEquals("Alice", viewModel.user?.displayName)
    }

    private class Offline(api: AuthApi) : AuthApi by api {
        override suspend fun signIn(email: String, password: String): TokenResponse =
            throw ApiError.Transport("offline")

        override suspend fun currentUser(accessToken: String) = throw ApiError.Transport("offline")
    }
}
