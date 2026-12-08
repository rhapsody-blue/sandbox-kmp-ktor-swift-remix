import Foundation
import Presentation
import Shared
import SwiftUI

@main
struct TaskManagerApp: App {
    @State private var services = AppEnvironment.makeServices()

    var body: some Scene {
        WindowGroup {
            RootView(api: services.taskApi)
                .environment(services.auth)
                .task {
                    // Pick up role changes made since the last launch.
                    await services.auth.refreshUser()
                }
                .task { await services.auth.observe() }
        }
    }
}

/// The objects the app runs on, created once at launch.
@MainActor
struct AppServices {
    let auth: AuthModel
    let taskApi: any TaskApi
}

/// Chooses the APIs at launch.
@MainActor
enum AppEnvironment {
    /// UI tests launch the app with this argument to use `shared`'s in-memory APIs (the development
    /// users alice@example.com / bob@example.com with the password `password`, and no tasks) and a
    /// session that is not kept between launches. The in-memory task API is shared by both users.
    static let inMemoryAPIArgument = "-ui-testing-in-memory-api"

    static func makeServices() -> AppServices {
        if ProcessInfo.processInfo.arguments.contains(inMemoryAPIArgument) {
            let tokens = createTokenManager(auth: createInMemoryAuthApi(), storage: createInMemoryTokenStorage())
            return AppServices(auth: AuthModel(tokens: tokens), taskApi: InMemoryTaskApi(sampleData: false))
        }
        let storage = createKeychainTokenStorage(service: Bundle.main.bundleIdentifier ?? "TaskManager")
        let tokens = createTokenManager(auth: createHttpAuthApi(baseUrl: apiBaseURL), storage: storage)
        return AppServices(
            auth: AuthModel(tokens: tokens), taskApi: createHttpTaskApi(baseUrl: apiBaseURL, tokens: tokens))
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
