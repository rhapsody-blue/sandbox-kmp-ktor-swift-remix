import Presentation
import Shared
import SwiftUI

/// The task list with the account menu (ported from sandbox-swift-axum).
struct TaskListView: View {
    @Environment(AuthModel.self) private var auth
    let model: TaskListModel
    let api: any TaskApi
    /// Called with a task created from this screen.
    let onCreated: (TaskItem) -> Void

    @State private var isCreating = false
    @State private var pendingDeletion: TaskItem?

    var body: some View {
        List {
            Section {
                if case .loaded(let loaded) = model.state.sealedType() {
                    if let refreshError = loaded.value.refreshError {
                        // A refresh failed: keep the previous list and offer a retry.
                        ErrorRow(message: refreshError) { model.viewModel.load() }
                    }
                    ForEach(loaded.value.tasks, id: \.id) { task in
                        NavigationLink(value: task.id) {
                            TaskRow(task: task)
                        }
                        .swipeActions {
                            Button("Delete", systemImage: "trash", role: .destructive) {
                                pendingDeletion = task
                            }
                            .accessibilityLabel("Delete \(task.title)")
                        }
                    }
                }
            } header: {
                Text("Create and manage your tasks.")
                    .textCase(nil)
            }
        }
        .accessibilityIdentifier("tasks")
        .overlay { overlay }
        .navigationTitle("Tasks")
        .toolbar {
            ToolbarItem(placement: .topBarLeading) { accountMenu }
            ToolbarItem(placement: .primaryAction) {
                Button("New task", systemImage: "plus") { isCreating = true }
            }
        }
        .task {
            model.viewModel.load()
            await model.observe()
        }
        .refreshable { try? await model.viewModel.refresh() }
        .sheet(isPresented: $isCreating) {
            TaskFormView(model: TaskFormModel(api: api, task: nil), onSaved: onCreated)
        }
        .deleteConfirmation(task: $pendingDeletion) { task in
            model.viewModel.delete(id: task.id)
        }
        .deleteErrorAlert(model.deleteError) { model.viewModel.dismissDeleteError() }
    }

    /// "Signed in as EMAIL (admin)" and Log out, like the web app's sidebar.
    private var accountMenu: some View {
        Menu {
            if let user = auth.user {
                Section("Signed in as \(user.signInName)\(user.isAdmin ? " (admin)" : "")") {
                    Button("Log out", systemImage: "rectangle.portrait.and.arrow.right", role: .destructive) {
                        auth.viewModel.signOut()
                    }
                }
            }
        } label: {
            Label("Account", systemImage: "person.crop.circle")
        }
        .accessibilityIdentifier("account_menu")
    }

    @ViewBuilder private var overlay: some View {
        switch model.state.sealedType() {
        case .loading:
            ProgressView()
        case .empty:
            ContentUnavailableView {
                Label("No tasks yet", systemImage: "checklist")
            } description: {
                Text("Create a task to get started.")
            } actions: {
                Button("Create task") { isCreating = true }
                    .buttonStyle(.borderedProminent)
            }
        case .failed(let failed):
            ErrorStateView(message: failed.value.message, canRetry: failed.value.canRetry) {
                model.viewModel.load()
            }
        case .loaded:
            EmptyView()
        }
    }
}

private struct TaskRow: View {
    let task: TaskItem

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(task.title)
                    .font(.body.weight(.medium))
                    .lineLimit(2)
                if let description = task.descriptionText {
                    Text(description)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }
            Spacer(minLength: 0)
            StatusBadge(status: task.status)
        }
        .accessibilityElement(children: .combine)
    }
}

private struct ErrorRow: View {
    let message: String
    let retry: () -> Void

    var body: some View {
        HStack {
            Label(message, systemImage: "exclamationmark.circle")
                .font(.footnote)
                .foregroundStyle(.red)
            Spacer()
            Button("Retry", action: retry)
                .font(.footnote)
        }
    }
}

#Preview {
    let api = InMemoryTaskApi(sampleData: true)
    NavigationStack {
        TaskListView(model: TaskListModel(api: api), api: api) { _ in }
    }
    .environment(
        AuthModel(tokens: createTokenManager(auth: createInMemoryAuthApi(), storage: createInMemoryTokenStorage())))
}
