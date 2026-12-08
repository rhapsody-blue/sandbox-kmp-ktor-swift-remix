import Foundation
import Presentation
import Shared
import SwiftUI

/// Bridges the Kotlin `TaskListViewModel` to SwiftUI: mirrors its StateFlows
/// into observable properties while the view is on screen.
@MainActor @Observable
final class TaskListModel {
    @ObservationIgnored let viewModel: TaskListViewModel
    private(set) var state: TaskListUiState
    private(set) var alert: String?

    init(api: any TaskApi) {
        viewModel = TaskListViewModel(api: api)
        state = viewModel.state.value
        alert = viewModel.alert.value
    }

    /// Runs until the surrounding SwiftUI `.task` is cancelled.
    func observe() async {
        async let state: Void = observeState()
        async let alert: Void = observeAlert()
        _ = await (state, alert)
    }

    private func observeState() async {
        do {
            for try await value in viewModel.state.asAsyncSequence() { state = value }
        } catch {}
    }

    private func observeAlert() async {
        do {
            for try await value in viewModel.alert.asAsyncSequence() { alert = value }
        } catch {}
    }

    isolated deinit {
        NSLog("TaskListModel deinit")
        clearViewModel(viewModel: viewModel)
    }
}

struct TaskListView: View {
    let api: any TaskApi
    @State private var model: TaskListModel
    @State private var isCreating = false

    init(api: any TaskApi) {
        self.api = api
        _model = State(initialValue: TaskListModel(api: api))
    }

    var body: some View {
        content
            .navigationTitle("Tasks")
            .toolbar {
                Button("New task", systemImage: "plus") { isCreating = true }
            }
            .task {
                model.viewModel.load()
                await model.observe()
            }
            .refreshable { model.viewModel.load() }
            .sheet(isPresented: $isCreating, onDismiss: { model.viewModel.load() }) {
                TaskFormView(api: api)
            }
            .alert(
                "Error", isPresented: .constant(model.alert != nil),
                actions: { Button("OK", role: .cancel) { model.viewModel.dismissAlert() } },
                message: { Text(model.alert ?? "") })
    }

    @ViewBuilder private var content: some View {
        switch model.state.sealedType() {
        case .loading:
            ProgressView()
        case .empty:
            ContentUnavailableView {
                Label("No tasks yet", systemImage: "checklist")
            } actions: {
                Button("Create task") { isCreating = true }
            }
        case .loaded(let loaded):
            List(loaded.value.tasks, id: \.id) { task in
                VStack(alignment: .leading) {
                    Text(task.title)
                    if let description = task.descriptionText {
                        Text(description).lineLimit(1).foregroundStyle(.secondary)
                    }
                    Text(task.status.label).font(.caption).foregroundStyle(.secondary)
                }
                .swipeActions {
                    Button("Delete", systemImage: "trash", role: .destructive) {
                        model.viewModel.delete(id: task.id)
                    }
                }
            }
        case .failed(let failed):
            ContentUnavailableView {
                Label(failed.value.message, systemImage: "exclamationmark.triangle")
            } actions: {
                Button("Retry") { model.viewModel.load() }
            }
        }
    }
}
