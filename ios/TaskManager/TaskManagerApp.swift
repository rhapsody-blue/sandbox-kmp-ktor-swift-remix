import Shared
import SwiftUI

@main
struct TaskManagerApp: App {
    private let api: any TaskApi = InMemoryTaskApi(sampleData: true)

    var body: some Scene {
        WindowGroup {
            NavigationStack {
                TaskListView(api: api)
            }
        }
    }
}
