import Presentation
import Shared
import SwiftUI

/// Email + password sign-in, with the texts of the Rails sandboxes' login page. Ported from
/// sandbox-swift-axum.
struct SignInView: View {
    @Environment(AuthModel.self) private var auth
    @State private var email = ""
    @State private var password = ""
    @FocusState private var focusedField: Field?

    private enum Field { case email, password }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                header

                if let notice = auth.notice {
                    message(notice, systemImage: "clock.badge.exclamationmark")
                        .accessibilityIdentifier("sign_in_notice")
                }
                if let error = auth.signIn.errorMessage {
                    message(error, systemImage: "exclamationmark.circle")
                        .accessibilityIdentifier("sign_in_error")
                }

                VStack(alignment: .leading, spacing: 16) {
                    field("Email address", error: auth.signIn.emailError) {
                        TextField("you@example.com", text: $email)
                            .textContentType(.username)
                            .keyboardType(.emailAddress)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .focused($focusedField, equals: .email)
                            .submitLabel(.next)
                            .onSubmit { focusedField = .password }
                            .accessibilityLabel("Email address")
                            .accessibilityIdentifier("sign_in_email")
                    }
                    field("Password", error: auth.signIn.passwordError) {
                        SecureField("Password", text: $password)
                            .textContentType(.password)
                            .focused($focusedField, equals: .password)
                            .submitLabel(.go)
                            .onSubmit(signIn)
                            .accessibilityLabel("Password")
                            .accessibilityIdentifier("sign_in_password")
                    }
                }

                Button(action: signIn) {
                    Text(auth.signIn.isSigningIn ? "Logging in…" : "Log in")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
                .disabled(auth.signIn.isSigningIn)
                .accessibilityIdentifier("sign_in_submit")
            }
            .padding(24)
            .frame(maxWidth: 420)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .onAppear { focusedField = .email }
        .onChange(of: auth.signIn) { _, state in
            guard !state.isSigningIn else { return }
            // After a failed attempt, go back to the field to fix.
            if state.emailError != nil {
                focusedField = .email
            } else if state.passwordError != nil || state.errorMessage != nil {
                focusedField = .password
            }
            announce(state.errorMessage)
        }
        .onChange(of: auth.fieldErrors) { _, errors in
            announce(errors.isEmpty ? nil : errors.values.sorted().joined(separator: " "))
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 8) {
            Image(systemName: "checkmark")
                .font(.title2.bold())
                .foregroundStyle(.white)
                .frame(width: 44, height: 44)
                .background(.tint, in: .rect(cornerRadius: 12))
                .accessibilityHidden(true)
                .padding(.bottom, 8)
            Text("Welcome to Task Manager")
                .font(.title.bold())
                .accessibilityAddTraits(.isHeader)
            Text("Sign in to create and manage your tasks.")
                .foregroundStyle(.secondary)
        }
        .padding(.top, 40)
    }

    private func field(
        _ label: String, error: String?, @ViewBuilder content: () -> some View
    ) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            // The field itself carries the label for VoiceOver.
            Text(label)
                .font(.footnote.weight(.semibold))
                .accessibilityHidden(true)
            content()
                .padding(12)
                .background(.background.secondary, in: .rect(cornerRadius: 10))
            if let error {
                Text(error)
                    .font(.footnote)
                    .foregroundStyle(.red)
            }
        }
    }

    private func message(_ text: String, systemImage: String) -> some View {
        Label(text, systemImage: systemImage)
            .font(.subheadline)
            .foregroundStyle(.red)
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(.red.opacity(0.08), in: .rect(cornerRadius: 10))
    }

    /// VoiceOver users hear errors that appear away from the focused control.
    private func announce(_ message: String?) {
        guard let message else { return }
        AccessibilityNotification.Announcement(message).post()
    }

    private func signIn() {
        focusedField = nil
        auth.viewModel.signIn(email: email, password: password)
    }
}

#Preview {
    SignInView()
        .environment(
            AuthModel(tokens: createTokenManager(auth: createInMemoryAuthApi(), storage: createInMemoryTokenStorage())))
}
