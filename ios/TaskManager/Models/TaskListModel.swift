import Foundation
import Presentation
import Shared

/// Bridges the Kotlin `TaskListViewModel` to SwiftUI: mirrors its StateFlows into observable
/// properties while the screen observes them (`observe()` in the view's `.task`).
@MainActor @Observable
final class TaskListModel {
    @ObservationIgnored let viewModel: TaskListViewModel
    private(set) var state: TaskListUiState
    private(set) var deleteError: String?

    init(api: any TaskApi) {
        viewModel = TaskListViewModel(api: api)
        state = viewModel.state.value
        deleteError = viewModel.deleteError.value
    }

    /// The loaded task with `id`, to show at once when its details open.
    func task(id: String) -> TaskItem? {
        guard case .loaded(let loaded) = state.sealedType() else { return nil }
        return loaded.value.tasks.first { $0.id == id }
    }

    /// Runs until the surrounding SwiftUI `.task` is cancelled.
    func observe() async {
        async let state: Void = observeState()
        async let deleteError: Void = observeDeleteError()
        _ = await (state, deleteError)
    }

    private func observeState() async {
        do {
            for try await value in viewModel.state.asAsyncSequence() { state = value }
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
