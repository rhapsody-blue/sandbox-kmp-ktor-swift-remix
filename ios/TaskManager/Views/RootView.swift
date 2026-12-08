import Shared
import SwiftUI

/// The sign-in screen, or the task screens of the signed-in user.
struct RootView: View {
    @Environment(AuthModel.self) private var auth
    let api: any TaskApi

    var body: some View {
        switch auth.state.sealedType() {
        case .signedOut:
            SignInView()
        case .signedIn(let signedIn):
            // A new user gets fresh screens, so no tasks carry over between accounts.
            SignedInView(api: api)
                .id(signedIn.value.user.id)
        }
    }
}

/// Navigation root after signing in: the task list, with task details pushed by id.
private struct SignedInView: View {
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
