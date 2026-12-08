import Shared
import SwiftUI

/// Full-screen error with a Retry button for errors that retrying can fix.
struct ErrorStateView: View {
    let message: String
    let canRetry: Bool
    let retry: () -> Void

    var body: some View {
        ContentUnavailableView {
            Label("Something went wrong", systemImage: "exclamationmark.triangle")
        } description: {
            Text(message)
        } actions: {
            if canRetry {
                Button("Retry", action: retry)
                    .buttonStyle(.bordered)
            }
        }
    }
}

extension View {
    /// The delete confirmation shared by the list and the detail screen.
    func deleteConfirmation(task: Binding<TaskItem?>, onConfirm: @escaping @MainActor (TaskItem) -> Void) -> some View {
        alert(
            "Delete task?",
            isPresented: Binding(get: { task.wrappedValue != nil }, set: { if !$0 { task.wrappedValue = nil } }),
            presenting: task.wrappedValue
        ) { pending in
            Button("Delete task", role: .destructive) { onConfirm(pending) }
            Button("Cancel", role: .cancel) {}
        } message: { pending in
            Text("Delete “\(pending.title)”? This action cannot be undone.")
        }
    }

    /// "Could not delete the task" with the error's message, until dismissed.
    func deleteErrorAlert(_ message: String?, dismiss: @escaping @MainActor () -> Void) -> some View {
        alert(
            "Could not delete the task",
            isPresented: Binding(get: { message != nil }, set: { if !$0 { dismiss() } })
        ) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(message ?? "")
        }
    }
}
