import Foundation
import Presentation
import Shared

/// Bridges the Kotlin `AuthViewModel` to SwiftUI: who is signed in, the sign-in form, and the
/// "session expired" notice. Created once at launch and observed for the app's lifetime.
@MainActor @Observable
final class AuthModel {
    @ObservationIgnored let viewModel: AuthViewModel
    private(set) var state: AuthState
    private(set) var notice: String?
    private(set) var signIn: SignInState

    init(tokens: TokenManager) {
        viewModel = AuthViewModel(tokens: tokens)
        state = viewModel.state.value
        notice = viewModel.notice.value
        signIn = viewModel.signIn.value
    }

    /// The signed-in user, or nil.
    var user: AuthUser? {
        if case .signedIn(let signedIn) = state.sealedType() { signedIn.value.user } else { nil }
    }

    /// Field errors by field name (`email`, `password`), for announcing them.
    var fieldErrors: [String: String] {
        var errors: [String: String] = [:]
        errors["email"] = signIn.emailError
        errors["password"] = signIn.passwordError
        return errors
    }

    func refreshUser() async {
        try? await viewModel.refreshUser()
    }

    func observe() async {
        async let state: Void = observeState()
        async let notice: Void = observeNotice()
        async let signIn: Void = observeSignIn()
        _ = await (state, notice, signIn)
    }

    private func observeState() async {
        do {
            for try await value in viewModel.state.asAsyncSequence() { state = value }
        } catch {}
    }

    private func observeNotice() async {
        do {
            for try await value in viewModel.notice.asAsyncSequence() { notice = value }
        } catch {}
    }

    private func observeSignIn() async {
        do {
            for try await value in viewModel.signIn.asAsyncSequence() { signIn = value }
        } catch {}
    }

    isolated deinit {
        clearViewModel(viewModel: viewModel)
    }
}
