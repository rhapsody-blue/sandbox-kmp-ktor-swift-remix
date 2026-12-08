package com.example.taskmanager.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.taskmanager.shared.ApiError
import com.example.taskmanager.shared.AuthUser
import com.example.taskmanager.shared.TokenManager
import com.example.taskmanager.shared.userMessageOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface AuthState {
    data object SignedOut : AuthState

    data class SignedIn(val user: AuthUser) : AuthState
}

/** The sign-in form's state. Texts follow the Rails sandboxes' login page. */
data class SignInState(
    val isSigningIn: Boolean = false,
    /** A failed sign-in: the API's message ("Try another email address or password."), or a network error. */
    val errorMessage: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
)

/**
 * The app's sign-in state over a [TokenManager]: the signed-in user, the sign-in form, and signing
 * out. When the session ends on its own (a refresh was refused), it switches to [AuthState.SignedOut]
 * with the "session expired" [notice].
 */
class AuthViewModel(private val tokens: TokenManager) : ViewModel() {
    private val _state = MutableStateFlow(stateOf(tokens.user))
    val state: StateFlow<AuthState> = _state.asStateFlow()

    /** Shown on the sign-in screen, e.g. after the session expired. */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _signIn = MutableStateFlow(SignInState())
    val signIn: StateFlow<SignInState> = _signIn.asStateFlow()

    /** The signed-in user, or `null`. */
    val user: AuthUser? get() = (_state.value as? AuthState.SignedIn)?.user

    init {
        viewModelScope.launch {
            tokens.session.collect { session ->
                if (session == null && _state.value is AuthState.SignedIn) {
                    _notice.value = ApiError.SESSION_EXPIRED_MESSAGE
                }
                _state.value = stateOf(session?.user)
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (_signIn.value.isSigningIn) return
        _signIn.value = SignInState(isSigningIn = true)
        viewModelScope.launch {
            try {
                val user = tokens.signIn(email, password)
                _notice.value = null
                _state.value = AuthState.SignedIn(user)
                _signIn.value = SignInState()
            } catch (e: ApiError.Validation) {
                fun first(path: String) = e.issues.firstOrNull { it.path == path }?.message
                _signIn.value = SignInState(emailError = first("email"), passwordError = first("password"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _signIn.value = SignInState(errorMessage = userMessageOf(e))
            }
        }
    }

    /** Signs out at once; the server is told in the background. */
    fun signOut() {
        _notice.value = null
        _signIn.value = SignInState()
        _state.value = AuthState.SignedOut
        viewModelScope.launch { tokens.signOut() }
    }

    /**
     * Updates the user (e.g. a role change) from the API. An ended session shows up in [state];
     * other failures (offline) keep the stored user.
     */
    suspend fun refreshUser() {
        if (_state.value !is AuthState.SignedIn) return
        try {
            tokens.refreshUser()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep the stored user.
        }
    }

    private fun stateOf(user: AuthUser?): AuthState = user?.let { AuthState.SignedIn(it) } ?: AuthState.SignedOut
}
