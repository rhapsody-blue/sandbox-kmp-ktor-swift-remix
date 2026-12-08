import Foundation
import Shared
import SwiftUI

@main
struct TaskManagerApp: App {
    private let api = AppEnvironment.makeTaskApi()

    var body: some Scene {
        WindowGroup {
            RootView(api: api)
        }
    }
}

/// Chooses the API at launch.
@MainActor
enum AppEnvironment {
    /// UI tests launch the app with this argument to use `shared`'s in-memory API (empty).
    static let inMemoryAPIArgument = "-ui-testing-in-memory-api"

    static func makeTaskApi() -> any TaskApi {
        if ProcessInfo.processInfo.arguments.contains(inMemoryAPIArgument) {
            return InMemoryTaskApi(sampleData: false)
        }
        return createHttpTaskApi(baseUrl: apiBaseURL)
    }

    /// `APIBaseURL` from Info.plist (including `/api`), set per configuration in `Config/*.xcconfig`.
    static var apiBaseURL: String {
        guard let value = Bundle.main.object(forInfoDictionaryKey: "APIBaseURL") as? String,
            URL(string: value) != nil
        else {
            fatalError("APIBaseURL is missing from Info.plist")
        }
        return value
    }
}
