import Shared
import SwiftUI

/// Navigation root: the task list, with task details pushed by id.
struct RootView: View {
    let api: any TaskApi
    @State private var list: TaskListModel
    @State private var path: [String] = []
    /// A task created in the form, shown at once on its details screen.
    @State private var created: TaskItem?

    init(api: any TaskApi) {
        self.api = api
        _list = State(initialValue: TaskListModel(api: api))
    }

    var body: some View {
        NavigationStack(path: $path) {
            TaskListView(model: list, api: api) { task in
                // Like the web apps, show the new task after creating it.
                created = task
                path.append(task.id)
            }
            .navigationDestination(for: String.self) { id in
                TaskDetailView(
                    model: TaskDetailModel(api: api, id: id, initial: list.task(id: id) ?? created(id: id)),
                    api: api)
            }
        }
        .onChange(of: path.isEmpty) { _, isEmpty in
            // Back on the list: pick up edits and deletions made on the details screen.
            if isEmpty { list.viewModel.load() }
        }
    }

    private func created(id: String) -> TaskItem? {
        created?.id == id ? created : nil
    }
}
