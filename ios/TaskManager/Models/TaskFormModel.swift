import Foundation
import Presentation
import Shared

/// Bridges the Kotlin `TaskFormViewModel` (create when `task` is nil, edit otherwise) to SwiftUI.
@MainActor @Observable
final class TaskFormModel {
    @ObservationIgnored let viewModel: TaskFormViewModel
    private(set) var state: TaskFormState

    init(api: any TaskApi, task: TaskItem?) {
        viewModel = TaskFormViewModel(api: api, task: task)
        state = viewModel.state.value
    }

    /// Field errors by field name (`title`, `description`, `status`), for announcing them.
    var fieldErrors: [String: String] {
        var errors: [String: String] = [:]
        errors["title"] = state.titleError
        errors["description"] = state.descriptionError
        errors["status"] = state.statusError
        return errors
    }

    func observe() async {
        do {
            for try await value in viewModel.state.asAsyncSequence() { state = value }
        } catch {}
    }

    isolated deinit {
        clearViewModel(viewModel: viewModel)
    }
}
