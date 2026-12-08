import Foundation
import Presentation
import Shared
import Testing

@testable import TaskManager

/// The Swift bridge models mirror their Kotlin ViewModels' StateFlows (the state logic itself is
/// tested in Kotlin). Runs against `shared`'s in-memory APIs, plus the real Keychain.
@MainActor
struct BridgeModelTests {
    @Test func listMirrorsLoadingAndDeleting() async throws {
        let model = TaskListModel(api: InMemoryTaskApi(sampleData: true))
        let observing = Task { await model.observe() }
        defer { observing.cancel() }
        #expect(isLoading(model.state))

        model.viewModel.load()
        try await eventually { model.task(id: firstId(model.state) ?? "") != nil }
        let id = try #require(firstId(model.state))
        let count = taskCount(model.state)

        model.viewModel.delete(id: id)
        try await eventually { taskCount(model.state) == count - 1 }
        #expect(model.task(id: id) == nil)
        #expect(model.deleteError == nil)
    }

    @Test func detailMirrorsNotFoundAndDeletion() async throws {
        let api = InMemoryTaskApi(sampleData: false)
        let missing = TaskDetailModel(api: api, id: "missing", initial: nil)
        let observingMissing = Task { await missing.observe() }
        defer { observingMissing.cancel() }
        missing.viewModel.load()
        try await eventually {
            if case .notFound = missing.state.sealedType() { true } else { false }
        }

        // Created through the form model: awaiting the API's suspend functions directly from the
        // main actor isn't allowed (Kotlin classes aren't Sendable).
        let form = TaskFormModel(api: api, task: nil)
        let observingForm = Task { await form.observe() }
        defer { observingForm.cancel() }
        form.viewModel.setTitle(value: "Read me")
        form.viewModel.submit()
        try await eventually { form.state.savedTask != nil }
        let task = try #require(form.state.savedTask)

        let model = TaskDetailModel(api: api, id: task.id, initial: task)
        let observing = Task { await model.observe() }
        defer { observing.cancel() }
        #expect(model.task?.title == "Read me")

        model.viewModel.delete()
        try await eventually { model.isDeleted }
        #expect(!model.isDeleting)
    }

    @Test func formMirrorsErrorsAndTheSavedTask() async throws {
        let model = TaskFormModel(api: InMemoryTaskApi(sampleData: false), task: nil)
        let observing = Task { await model.observe() }
        defer { observing.cancel() }

        model.viewModel.submit()
        try await eventually { model.fieldErrors["title"] == "Title is required" }

        model.viewModel.setTitle(value: "  Write tests ")
        try await eventually { model.state.titleError == nil }  // typing clears the error
        model.viewModel.submit()
        try await eventually { model.state.savedTask != nil }
        #expect(model.state.savedTask?.title == "Write tests")
    }
}

@MainActor
struct AuthModelTests {
    private func makeModel(storage: any TokenStorage = createInMemoryTokenStorage()) -> AuthModel {
        AuthModel(tokens: createTokenManager(auth: createInMemoryAuthApi(), storage: storage))
    }

    @Test func mirrorsSignInErrorsAndSignOut() async throws {
        let model = makeModel()
        let observing = Task { await model.observe() }
        defer { observing.cancel() }
        #expect(model.user == nil)

        model.viewModel.signIn(email: "", password: "")
        try await eventually { model.fieldErrors["email"] == "Email address is required" }
        model.viewModel.signIn(email: "alice@example.com", password: "wrong")
        try await eventually { model.signIn.errorMessage == "Try another email address or password." }

        model.viewModel.signIn(email: "alice@example.com", password: "password")
        try await eventually { model.user?.email == "alice@example.com" }
        #expect(model.signIn.errorMessage == nil)

        model.viewModel.signOut()
        try await eventually { model.user == nil }
        #expect(model.notice == nil)
    }

    @Test func theKeychainKeepsTheSessionUntilSignOut() async throws {
        let storage = createKeychainTokenStorage(service: "com.example.sandboxkmp.tests.\(UUID().uuidString)")
        let first = makeModel(storage: storage)
        let observing = Task { await first.observe() }
        defer { observing.cancel() }
        first.viewModel.signIn(email: "bob@example.com", password: "password")
        try await eventually { first.user != nil }

        // A new launch starts signed in, with the stored user.
        let restored = makeModel(storage: storage)
        #expect(restored.user?.email == "bob@example.com")

        first.viewModel.signOut()
        try await eventually { first.user == nil }
        try await eventually { storage.load() == nil }
        #expect(makeModel(storage: storage).user == nil)
    }
}

// MARK: - Helpers

/// Waits until `condition` holds (the mirrors update asynchronously), failing after `timeout`.
@MainActor
private func eventually(timeout: Duration = .seconds(3), _ condition: () -> Bool) async throws {
    let deadline = ContinuousClock.now + timeout
    while !condition() {
        guard ContinuousClock.now < deadline else {
            Issue.record("Condition not met within \(timeout)")
            return
        }
        try await Task.sleep(for: .milliseconds(10))
    }
}

private func isLoading(_ state: TaskListUiState) -> Bool {
    if case .loading = state.sealedType() { true } else { false }
}

private func firstId(_ state: TaskListUiState) -> String? {
    guard case .loaded(let loaded) = state.sealedType() else { return nil }
    return loaded.value.tasks.first?.id
}

private func taskCount(_ state: TaskListUiState) -> Int {
    guard case .loaded(let loaded) = state.sealedType() else { return 0 }
    return loaded.value.tasks.count
}
