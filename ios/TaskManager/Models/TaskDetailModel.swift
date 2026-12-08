import Foundation
import Presentation
import Shared

/// Bridges the Kotlin `TaskDetailViewModel` to SwiftUI.
@MainActor @Observable
final class TaskDetailModel {
    @ObservationIgnored let viewModel: TaskDetailViewModel
    private(set) var state: TaskDetailUiState
    private(set) var isDeleting: Bool
    private(set) var deleteError: String?
    /// Set once the task is deleted; the screen then closes.
    private(set) var isDeleted: Bool

    /// - Parameter initial: the task as the list knows it, shown until `load()` returns.
    init(api: any TaskApi, id: String, initial: TaskItem?) {
        viewModel = TaskDetailViewModel(api: api, id: id, initial: initial)
        state = viewModel.state.value
        isDeleting = viewModel.isDeleting.value
        deleteError = viewModel.deleteError.value
        isDeleted = viewModel.isDeleted.value
    }

    /// The task when it is loaded.
    var task: TaskItem? {
        guard case .loaded(let loaded) = state.sealedType() else { return nil }
        return loaded.value.task
    }

    func observe() async {
        async let state: Void = observeState()
        async let deleting: Void = observeIsDeleting()
        async let deleted: Void = observeIsDeleted()
        async let deleteError: Void = observeDeleteError()
        _ = await (state, deleting, deleted, deleteError)
    }

    private func observeState() async {
        do {
            for try await value in viewModel.state.asAsyncSequence() { state = value }
        } catch {}
    }

    private func observeIsDeleting() async {
        do {
            for try await value in viewModel.isDeleting.asAsyncSequence() { isDeleting = value }
        } catch {}
    }

    private func observeIsDeleted() async {
        do {
            for try await value in viewModel.isDeleted.asAsyncSequence() { isDeleted = value }
        } catch {}
    }

    private func observeDeleteError() async {
        do {
            for try await value in viewModel.deleteError.asAsyncSequence() { deleteError = value }
        } catch {}
    }

    isolated deinit {
        clearViewModel(viewModel: viewModel)
    }
}
