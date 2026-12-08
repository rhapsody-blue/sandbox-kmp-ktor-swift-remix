import Foundation
import Presentation
import Shared
import SwiftUI

@MainActor @Observable
final class TaskFormModel {
    @ObservationIgnored let viewModel: TaskFormViewModel
    private(set) var state: TaskFormState

    init(api: any TaskApi) {
        viewModel = TaskFormViewModel(api: api, task: nil)
        state = viewModel.state.value
    }

    func observe() async {
        do {
            for try await value in viewModel.state.asAsyncSequence() { state = value }
        } catch {}
    }

    isolated deinit {
        NSLog("TaskFormModel deinit")
        clearViewModel(viewModel: viewModel)
    }
}

struct TaskFormView: View {
    @State private var model: TaskFormModel
    // The text fields own their text and push every change to Kotlin. Binding a
    // TextField straight to the Kotlin state breaks Japanese IME composition
    // (the marked text and the cursor jump), as Phase 0 showed.
    @State private var title = ""
    @State private var description = ""
    @Environment(\.dismiss) private var dismiss

    init(api: any TaskApi) {
        _model = State(initialValue: TaskFormModel(api: api))
    }

    var body: some View {
        NavigationStack {
            Form {
                if let error = model.state.formError {
                    Text(error).foregroundStyle(.red)
                }
                Section {
                    TextField("e.g. Prepare project proposal", text: $title)
                        .onChange(of: title) { _, value in model.viewModel.setTitle(value: value) }
                    if let error = model.state.titleError {
                        Text(error).foregroundStyle(.red).font(.footnote)
                    }
                } header: {
                    Text("Task name")
                }
                Section {
                    TextField("Description", text: $description, axis: .vertical)
                        .onChange(of: description) { _, value in model.viewModel.setDescription(value: value) }
                    if let error = model.state.descriptionError {
                        Text(error).foregroundStyle(.red).font(.footnote)
                    }
                } header: {
                    Text("Description")
                }
            }
            .navigationTitle(model.viewModel.navigationTitle)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(model.viewModel.submitLabel) { model.viewModel.submit() }
                        .disabled(model.state.isSubmitting)
                }
            }
            .task { await model.observe() }
            .onChange(of: model.state.savedTask != nil) { _, saved in
                if saved { dismiss() }
            }
        }
    }
}
