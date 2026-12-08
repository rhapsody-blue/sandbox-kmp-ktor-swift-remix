# Agent guidance

## Documentation maintenance

- Keep `README.md` (how to run things) and this file (how the code is organized and why) in sync with the code. Update them in the same change that makes them stale.
- All comments and strings in source code are in English.

## Project overview

A task management demo with the same CRUD features and a similar (simple) UI as `sandbox-swift`, `sandbox-swift-axum`, and `sandbox-bun-hono-react-router`, built on Kotlin Multiplatform:

- `shared/`: KMP library (jvm, iosArm64, iosSimulatorArm64, js) with the task model, request bodies, validation, and the API clients (`TaskApi`, `AuthApi`, their HTTP and in-memory versions, and `TokenManager`). Used by the server (JVM), the iOS app (Swift export), and the web app (Kotlin/JS).
- `presentation/`: KMP library (jvm, iOS) with the screen state logic (androidx `ViewModel` + `StateFlow`). The iOS app uses it now; a future Android app can use it as is.
- `server/`: Ktor task CRUD API (JVM) on PostgreSQL (Exposed, Flyway), with email + password sign-in (JWT access tokens, rotating refresh tokens) and per-user tasks.
- `web/`: Remix 3 web app (server-rendered, plain forms). An npm project outside the Gradle build that imports `shared`'s Kotlin/JS output.
- `ios/`: SwiftUI app (XcodeGen project) on top of `presentation` and `shared`.
- `openapi/openapi.yaml`: the API contract, copied from `sandbox-swift-axum` with authentication (commit `03654e6`).

### Roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Toolchain, scaffold, Compose, and checks of the risky integrations (iOS state logic in Kotlin, Kotlin/JS from Remix, Remix 3 basics, `<dialog>`, Gradle in container and host) | Done |
| 1 | `shared` (model, validation, HTTP client) and `presentation` (list, detail, form ViewModels) | Done |
| 2 | Task CRUD API (Ktor, Exposed, Flyway, PostgreSQL) | Done |
| 3 | Web app (Remix 3) | Done |
| 4 | iOS app (SwiftUI) | Done |
| 5 | Quality tools and docs | Done |
| 6 (optional) | Authentication (API, web, iOS) | Done |

Specs shared with the other sandboxes:

- Task fields `id`, `title`, `description`, `status`, `priority`, `dueDate`, `createdAt`, `updatedAt`. The UI edits only title, description, and status.
- `status` is `TODO` / `IN_PROGRESS` / `DONE`, labeled "To do" / "In progress" / "Done".
- The title is trimmed, then required with 1–200 characters (code points). The description is optional, with at most 2000 characters.

## Versions

| Tool | Version | Notes |
| --- | --- | --- |
| Kotlin | 2.5.0 | Swift export is Beta in 2.5 |
| Gradle | 9.9.3 (wrapper, SHA-256 pinned) | JDK 21 (Temurin) on the host and in the container |
| kotlinx.coroutines / kotlinx.serialization | 1.11.0 / 1.13.0 | |
| Ktor | 3.6.2 | server (Netty); client engines: Java (JVM), Darwin (iOS), Js |
| androidx.lifecycle (KMP) | 2.11.1 | `ViewModel`, `viewModelScope` |
| Remix | 3.4.0 | Node 24 in the container |
| Tailwind CSS | 4.3.5 | standalone CLI, no PostCSS |
| TypeScript | 7.0.2 | type checking only; Node runs `.ts` through `remix/node-tsx` |
| Exposed / Flyway | 1.6.1 / 13.13.0 | Exposed 1.x packages are `org.jetbrains.exposed.v1.*` |
| PostgreSQL / JDBC driver / HikariCP | 17 / 42.7.15 / 7.1.0 | |
| Swagger UI | 5.32.0 | |
| ktlint / ktlint Gradle plugin | 1.8.0 / 15.0.0 | `org.jlleitschuh.gradle.ktlint`, applied to every project in the root `build.gradle.kts` |
| Biome | 2.6.10 | `web/biome.json` |
| swift-format | Xcode's (`xcrun swift format`) | `ios/.swift-format`, copied from sandbox-swift-axum |
| Xcode / XcodeGen | 27.2 / 2.49.0 | iOS 18 deployment target (Swift export needs it) |

Versions live in `gradle/libs.versions.toml`, `web/package.json` (exact versions), and `compose.yaml`.

## Quality tools

- `make check` (needs `make up`): `lint-kotlin`, `test-kotlin`, `test-api`, `lint-web`, `typecheck-web`, `test-web`, `audit-web`. `make ios-check` (host): `lint-ios`, then `ios-test`. No CI or Git hooks: run them before committing. `format-kotlin` / `format-web` / `format-ios` apply the fixes.
- Kotlin: ktlint with the `intellij_idea` code style (matches `kotlin.code.style=official`), 120 columns, and `blank-line-between-when-conditions` off (`.editorconfig`). The file name must match a file's single class. Gradle's dependencies get no vulnerability scan.
- Web: Biome's recommended rules plus its formatter (2 spaces, single quotes, no semicolons, 120 columns) and import sorting; `.agents/` and the built CSS are excluded. `npm audit` fails on any advisory.
- Swift: `swift format lint --strict` with sandbox-swift-axum's rules. `KotlinSendable.swift` opts out of `AvoidRetroactiveConformances`, which its conformances need.

## Runtime and Gradle

- Compose services: `api` (the only container that runs Gradle: it builds `shared`'s JS library into `web/vendor/shared`, then runs `:server:run`; host port 3011), `web` (Node 24, `npm ci && npm run dev`, host port 3010, starts once `api` is healthy), `postgres` (host port 5440, database `sandbox_kmp_ktor_swift_remix_development`), `postgres-test` (profile `test`, tmpfs, no host port; only for the server tests), `openapi` (Swagger UI, host port 8085; its nginx template proxies `/api/` to `api:3011`; it mounts the `openapi/` directory, because a single-file bind mount goes stale when the file is replaced).
- Gradle runs on the host too, because the iOS build needs Xcode. The `api` container lays named volumes over `.gradle/`, `.kotlin/`, and every `build/` directory, so host and container builds never share outputs and can run at the same time (checked in Phase 0). Add a new Gradle module's `build/` to those volumes. Never run Gradle in a second container on the same volumes: Gradle's file locks don't work across containers (the lock owner is pinged over localhost).
- `kotlin.native.ignoreDisabledTargets=true` (`gradle.properties`) keeps Linux builds quiet about the iOS targets they skip.
- On the host, `KONAN_DATA_DIR` points at the repo's gitignored `.konan/` (the Makefile and the Xcode build phase set it), so nothing lands in `~/.konan`.
- `kotlin-js-store/yarn.lock` is Kotlin/JS's lock file for the npm packages Gradle installs (test runner, `ws`); it is committed. After changing JS dependencies, run `./gradlew kotlinUpgradeYarnLock` on its own.

## Kotlin modules

- `shared/src/commonMain` (one package, `com.example.taskmanager.shared`, so Swift sees flat names):
  - `TaskItem.kt`: `TaskItem` (named so it doesn't clash with Swift's `Task`) and `TaskStatus` (wire values `TODO` / `IN_PROGRESS` / `DONE`, `label`).
  - `TaskRequests.kt`: `CreateTaskRequest` (a `null` description is left out: the API rejects `null` on create) and `UpdateTaskRequest` with `Patch.Unchanged` / `Patch.Set(value)` fields, so "not sent" and "set to `null`" (clears the description) differ. Both build their JSON with `toJson()`.
  - `Validation.kt`: `ValidationIssue` and `TaskValidator.issues(title, description, titleRequired)`, the API's rules and messages (title trimmed, 1–200 code points; description not trimmed, at most 2000 code points).
  - `ApiError.kt`: sealed `ApiError` (`Validation(issues)`, `Unauthorized(apiMessage)`, `NotFound`, `Http(status, apiMessage)`, `Transport`, `Decoding`) with `isRetryable` and `userMessage` (the sandbox-swift-axum wording; 5xx bodies are never shown). `userMessageOf(error)` covers non-`ApiError` failures; it is a function because Swift export can't have a `Throwable` extension and a member both named `userMessage`.
  - `TaskApi.kt`: the interface (`list`, `get`, `create`, `update`, `delete`; ids are strings). Every method is `@Throws(ApiError, CancellationException)`.
  - `ApiClient.kt` (internal): sends JSON requests for both HTTP clients and maps 400 with `issues` → `Validation`, 401 → `Unauthorized` (with the body's `error`), 404 → `NotFound`, other statuses → `Http` (with the body's `error`), failed requests → `Transport` and unreadable 2xx bodies → `Decoding` (only exception class names, never URLs or bodies). What counts as a failed request is per platform (`isTransportFailure`): any `Exception`, and on JS also `kotlin.Error`, which Ktor's Js engine throws when `fetch` fails ("Fail to fetch"; `jsTest/HttpTaskApiJsTest` covers it with Node's real `fetch`). `HttpClient()` picks the platform's engine from the target's dependencies.
  - `HttpTaskApi.kt`: `HttpTaskApi(baseUrl, tokens, client = HttpClient())`, `baseUrl` including `/api`; every request carries a bearer token from `tokens` (an `AccessTokenProvider`). `AccessTokenProvider.withAccessToken` retries a refused (401) request once with a refreshed token and ends the session when that is refused too; the call then fails with `Unauthorized(null)` ("Your session has expired. Please log in again.").
  - `Auth.kt`: `AuthUser` (`isAdmin`, `signInName`), `TokenResponse`, `StoredSession` (tokens, access token expiry, user; JSON for storage; `toString` hides the tokens), `AuthApi` (`signIn`, `refresh`, `signOut`, `currentUser`), and `HttpAuthApi`. `InMemoryAuthApi.kt`: the API's auth behavior in memory (messages, single-use refresh tokens, `revokeAll()`), with `developmentAccounts` alice and bob (password `password`, like `make seed`).
  - `TokenManager.kt`: owns the session over a `TokenStorage` (`TokenStorage.kt`: interface plus `InMemoryTokenStorage`). Hands out access tokens, refreshing 30 s before expiry; refreshes are single flight (a `Mutex`, and `refreshedAccessToken(rejected)` skips the refresh when another call already replaced the rejected token). A refused refresh ends the session; a failed one (offline) keeps it. `session` is a `StateFlow`. The server rotates refresh tokens and revokes the whole sign-in when one is reused, so never refresh the same token twice.
  - `TaskJson.kt`: `TaskJson` (ignore unknown keys, absent fields take defaults). `InMemoryTaskApi.kt`: the API's behavior in memory (validation, 404s, newest first; timestamps advance 1 ms per change), with optional sample tasks.
- Tests (`shared/src/commonTest`, run on jvm, js, and iosSimulatorArm64): validation (blank, code points, limits), JSON (unknown keys, defaults, `null` vs. absent), `HttpTaskApi` and `HttpAuthApi` against Ktor's `MockEngine` (requests, bearer tokens, the 401 retry, every error class), `InMemoryTaskApi`, `InMemoryAuthApi`, and `TokenManager` (expiry with a `TestClock`, single-flight refresh, session end). `shared/src/jsTest` covers the JS surface.
- `shared/src/iosMain/SwiftNames.kt`, `presentation/src/iosMain/SwiftNames.kt`: Swift-only aliases (see Swift export below). `shared/src/iosMain/Factories.kt`: factories for Swift; `KeychainTokenStorage.kt`: the Keychain `TokenStorage`.
- `shared/src/jsMain/JsExports.kt` and `JsBackend.kt`: the whole JS surface (see Kotlin/JS below).
- `presentation/src/commonMain`: ViewModels over a `TaskApi` (and `AuthViewModel` over a `TokenManager`). Each exposes `StateFlow`s, starts work in `viewModelScope`, and has a `suspend fun refresh()` for pull-to-refresh. Texts follow sandbox-swift-axum.
  - `TaskListViewModel`: `TaskListUiState` (`Loading` / `Empty` / `Loaded(tasks, refreshError)` / `Failed(message, canRetry)`); a failed reload keeps the tasks and sets `refreshError`. `delete(id)` removes the row without reloading (an already deleted task counts as deleted) or sets `deleteError`.
  - `TaskDetailViewModel(api, id, initial)`: `TaskDetailUiState` (`Loading` / `Loaded(task)` / `NotFound` / `Failed`); `initial` shows at once; a failed refresh keeps the task. `taskSaved(task)` takes the edit form's result. `delete()` sets `isDeleted` (the screen closes) or `deleteError`.
  - `TaskFormViewModel(api, task)`: create (`task == null`) or edit. `TaskFormState` holds the fields, per-field errors, `formError`, `isSubmitting`, and `savedTask` (the form closes when set). `submit()` trims, validates with `TaskValidator` first, then creates (empty description left out) or updates all three fields (empty description cleared); API issues go to their fields and other paths to `formError`. `navigationTitle` / `subtitle` / `submitLabel` / `statuses` for the views.
  - `AuthViewModel(tokens)`: `AuthState` (`SignedOut` / `SignedIn(user)`, starting from the stored session), `signIn` (`SignInState`: `isSigningIn`, `errorMessage`, `emailError`, `passwordError`), `notice` ("Your session has expired. Please log in again." when the session ends without `signOut()`), `signIn(email, password)`, `signOut()` (signed out at once, the server is told in the background), and `refreshUser()` (role changes; failures keep the stored user).
  - `clearViewModel(viewModel)` for Swift (see below). Tests use `FakeTaskApi` (fails the next call on demand) with `Dispatchers.Main` set to an unconfined test dispatcher.

## Server

`server/src/main/kotlin/com/example/taskmanager/server/` implements `openapi/openapi.yaml` with the behavior of sandbox-swift-axum (its `tests/tasks.rs` is ported):

- `Config.kt`: `PORT` (default 3011), `DATABASE_URL` (`postgresql://user:password@host:port/db`, turned into a JDBC URL), and `JWT_SECRET` (at least 32 bytes); `toString` hides the credentials and the secret.
- `AppDatabase.kt`: `AppDatabase` (HikariCP pool, Exposed `Database`, `migrate()` runs Flyway). `main` migrates before it starts serving. Flyway needs two connections (one holds its lock), so a pool of 1 hangs.
- `Application.kt`: `Application.module(database, keys)` installs `SecurityHeaders` (`SecurityHeaders.kt`: `nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, and `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'` on every response, errors included), JSON, `CallId` (reuses a valid `X-Request-ID` or generates one, echoes it, and puts it in the log MDC as `request_id`), `CallLogging` (`METHOD path status`), error handling, authentication, and the routes.
- `Errors.kt`: `AppError` (`NotFound`, `MalformedJson`, `Validation(issues)`, `Unauthorized(message)` with `WWW-Authenticate: Bearer`) mapped by StatusPages to the contract's bodies. Unknown `/api/*` → 404 `{"error":"Not Found"}`. Anything else → 500 `{"error":"Internal Server Error"}`, logged as `request.failed error_kind=...` (the exception class, or `db.<SQLState>`), never the message.
- `tasks/TaskRequests.kt`: request bodies are parsed from `JsonElement` by hand, so every issue is reported at once and an absent field differs from `null`. Limits and messages come from `TaskValidator` in `shared`; the title is trimmed; unknown keys (and `status` on create) are ignored; `description: null` clears on update but is rejected on create. `PUT` validates before it looks up the task.
- `tasks/TasksTable.kt` (Exposed DSL, no DAO), `tasks/TaskRepository.kt` (queries in `suspendTransaction` on `Dispatchers.IO`; UUIDv7 ids; timestamps truncated to microseconds, PostgreSQL's precision), `tasks/TaskResponse.kt` (timestamps as `yyyy-MM-ddTHH:mm:ss.SSSZ`), `tasks/TaskRoutes.kt` (a non-UUID id is a 404; logs `task.created` / `task.updated` / `task.deleted` with `task_id`).
- Authentication, ported from sandbox-swift-axum (same endpoints, messages, and token rules):
  - `users/`: `UsersTable`, `UserIdentitiesTable` (provider `password` + subject, ready for more providers), `PasswordCredentialsTable`; `Passwords.kt` (argon2id from Bouncy Castle in PHC format, m=19456 t=2 p=1; a dummy hash for unknown emails keeps timing even; 8–1024 characters); `UserRepository.kt` (`UserRole` `USER` / `ADMIN`, emails trimmed and lowercased).
  - `auth/Tokens.kt`: HS256 access tokens (15 min; `sub`, `iss`, `aud`, `iat`, `exp`, and a random `jti` so two tokens never match), opaque refresh tokens (32 random bytes, stored as SHA-256, 30 days). `auth/RefreshTokenRepository.kt`: `claim` uses a refresh token atomically; reusing a used one revokes its whole family (sign-in).
  - `auth/CurrentUser.kt`: Ktor's `jwt` auth (`ACCESS_TOKEN_AUTH`) loads the user on every request (so role changes apply at once) and answers 401 JSON with `WWW-Authenticate: Bearer`. `auth/AuthRoutes.kt`: `POST /auth/password`, `/auth/refresh`, `/auth/logout`, `GET /auth/me`.
  - Tasks have an `owner_id`; `TaskRepository` scopes every query by the viewer: users see their own, admins all; another user's task is a 404.
- `Users.kt`: the `:server:users` CLI (`make seed`, `make users ARGS=...`): `seed` (alice and bob with the password `password`, plus their sample tasks; adds only what is missing), `create EMAIL PASSWORD [NAME]`, `grant-admin EMAIL`, `revoke-admin EMAIL`.
- Schema: Flyway migrations in `src/main/resources/db/migration` are the source of truth (`V<n>__name.sql`; never edit an applied one). `TasksTable` mirrors them, including the index and the CHECK constraints (which back up the validation), and `DatabaseSchemaTest` fails when Exposed's `MigrationUtils` finds a difference.
- Tests (`make test-api`) run in the `api` container, the only Gradle container, against `postgres-test` (`TEST_DATABASE_URL`). `testApp {}` (`TestApp.kt`) creates a fresh `test_<uuid>` database per test, migrates it, creates alice, and runs Ktor's `testApplication` with requests signed as alice (`asUser`, `createUser`, `requestWithToken` for others), so tests need no cleanup. `HttpTaskApiTest` runs `shared`'s `HttpAuthApi`, `TokenManager`, and `HttpTaskApi` against the real routes through the test client (sign-in, isolation, refresh before expiry and after a 401, revoked sessions). Test logging is at WARN (`logback-test.xml`); the two `request.failed error_kind=db.42P01` lines come from the tests that drop the table on purpose.

## iOS and Swift export

- `presentation` has `xcodeIntegration {}`; the Xcode pre-build script runs `./gradlew :presentation:embedSwiftExportForXcode`, which also exports `shared` (an `api` dependency) as the Swift module `Shared`. `ENABLE_USER_SCRIPT_SANDBOXING = NO` is required. `ios/TaskManager.xcodeproj` is generated by XcodeGen and not committed.
- App layout (`ios/`), ported from sandbox-swift-axum: `TaskManager/TaskManagerApp.swift` (`AppEnvironment`: a `TokenManager` over `createHttpAuthApi` and `createKeychainTokenStorage` (service = bundle id), and `createHttpTaskApi(baseUrl:tokens:)`, for `APIBaseURL` from Info.plist, set in `Config/*.xcconfig` to `http://localhost:3011/api`; `-ui-testing-in-memory-api` switches to `InMemoryAuthApi`, in-memory token storage, and an empty `InMemoryTaskApi` shared by all users), `Models/` (the bridge models, including `AuthModel`, and `KotlinSendable.swift`), `Views/` (sign-in, root navigation, list with the account menu, detail, form sheet, status badge, error state and delete confirmation). `TaskManager/Info.plist` is generated by XcodeGen from `project.yml` and committed; `NSAllowsLocalNetworking` allows plain HTTP to localhost.
- Navigation: `RootView` shows `SignInView` while signed out and the task screens (re-created per user with `.id(user.id)`) while signed in; an ended session switches back to sign-in with the notice. The signed-in part owns the list model and a `NavigationStack` path of task ids. A row (or a task just created) opens its details at once from the `TaskItem` it already has (`initial`), then refreshes. Coming back to the list reloads it, which picks up edits and deletions made on the details screen (the ViewModels don't share state, unlike swift-axum's `TaskStore`).
- `shared/src/iosMain/Factories.kt`: `createHttpTaskApi(baseUrl:tokens:)`, `createHttpAuthApi`, `createInMemoryAuthApi`, `createTokenManager`, `createInMemoryTokenStorage`, `createKeychainTokenStorage`, because Swift export has no default arguments (`HttpTaskApi` needs a Ktor client). Swift can't implement Kotlin interfaces through Swift export, so the Keychain storage is Kotlin (`KeychainTokenStorage`, `platform.Security`; `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
- SwiftUI bridge per screen: a `@MainActor @Observable` model owns the Kotlin ViewModel, mirrors each `StateFlow` in `.task {}` with `for try await value in flow.asAsyncSequence()`, and calls `clearViewModel(viewModel:)` from an `isolated deinit` (Swift has no `ViewModelStoreOwner`). Views switch over `state.sealedType()` exhaustively; each case's payload is `.value`.
- Text fields own their text in SwiftUI `@State` and push changes with `.onChange` to the ViewModel's setters. Don't bind a `TextField` straight to a Kotlin `StateFlow`.
- Swift export makes every Kotlin class non-Sendable, so awaiting a ViewModel's `suspend fun` (a nonisolated `async` function) from the main actor fails with "sending ... risks causing data races". `ios/TaskManager/Models/KotlinSendable.swift` declares the ViewModels `@retroactive @unchecked Sendable` (their state is in `StateFlow`s and their work runs on the main dispatcher). Only ViewModels belong there. `NonisolatedNonsendingByDefault` in the app doesn't help: the generated module is compiled separately.
- `shared`'s `api` dependencies (coroutines, serialization, Ktor client) are exported to Swift too. A name clash between them and our code breaks the generated Swift (as the `Throwable.userMessage` extension did), so check `make ios-build` after changing public Kotlin API.
- Swift export pitfalls: a Kotlin property named `description` is silently dropped (it clashes with Swift's `description`), so iOS code reads `descriptionText` from the `iosMain` aliases. Kotlin classes are not `Sendable`. `kotlin.time.Instant` is exported as a class, enums as Swift enums, `suspend` functions as `async throws`.

## Kotlin/JS and the web app

- `shared`'s `js` target builds a Node ES module library with TypeScript declarations (`task-manager-shared.mjs` / `.d.mts`, ES2020). `:shared:exportToWeb` syncs it to `web/vendor/shared` (gitignored), and `web/package.json` maps it to the subpath import `#shared`. No npm install is needed after rebuilding, and `node --watch` restarts the server when it changes.
- `JsExports.kt` and `JsBackend.kt` keep the JS surface small and JS-friendly: `createHttpBackend(baseUrl)` / `createInMemoryBackend(sampleData, accessTokenSeconds?)` return a `JsBackend` (`signIn(email, password)` → session JSON, `signOut(session)`, `connect(session)` → a `JsConnection` or `null`). A `JsConnection` is one request's view of one browser session: `tasks` (a `JsTaskApi` over a `TokenManager` built from the session), `user` (`JsUser`), and `session()` (the session JSON after the request: changed after a refresh, `null` once ended). The in-memory backend gives each account its own task store and has `revokeAllSessions()`. Refreshes of the same refresh token within 60 s share one call (`CoalescingAuthApi`): a browser can send several requests with one cookie, and refreshing for each would trip the API's reuse detection. `JsTaskApi`'s `suspend` methods become `Promise`-returning methods ( `update(id, title, description, status)` sets all three fields), `JsTask` (strings instead of `Instant`, `status` plus `statusLabel`), `taskStatuses()`, `validateTask`, `fetchHealth`, and `JsApiError` (an `Error` subclass with `kind` `"validation"` / `"unauthorized"` / `"notFound"` / `"http"` / `"transport"` / `"decoding"`, `issues`, `status`, `userMessage`, `retryable`; check it with `instanceof`). Don't `@JsExport` common types directly: `List` and `Instant` don't map well.
- `web/` follows the Remix project layout. The installed Remix docs are the reference: `web/node_modules/remix/INDEX.md` and `guides/`, and the skill in `web/.agents/skills/remix/SKILL.md`.
  - `app/routes.ts`: `home` (`/`, the task list), `login = form('/login')`, `logout` (`POST /logout`), and `tasks = resources('/tasks')` without `index` (`new`, `create`, `show`, `edit`, `update`, `destroy`).
  - `app/router.tsx`: `createAppRouter({ backend, sessionCookie })` (tests pass an in-memory backend) and the app's `router` (`shared`'s HTTP backend for `API_URL`, default `http://localhost:3011`). Middleware order: `securityHeaders()`, static files, `formData()`, `methodOverride()`, `cop()` + session + `csrf()`, `asyncContext()`, `render()`, `renderErrors()`, `authentication()` (`context.backend`, `context.taskApi`). `defaultHandler` renders "Page not found" (404).
  - `app/actions/controller.tsx` (`assets`, `home`, `logout`) and `task-list-page.tsx`; `app/actions/auth/` (the login page and its controller); `app/actions/tasks/` (the `routes.tasks` controller, its pages, and `task-form.tsx`); `app/ui/` (document, sidebar layout, page blocks, alerts, icons, Tailwind class helpers, status badge, delete button with its dialog, error pages); `app/middleware/` (`auth.ts`, `csrf.ts`, `errors.tsx`, `security-headers.ts`); `app/data/` (`API_URL` and the `Backend` type, `JsApiError` helpers).
  - The UI (markup, classes, texts) is ported from sandbox-dioxus, which matches sandbox-go-nuxtjs and sandbox-bun-hono-react-router; `app/styles/theme.css` is its theme.
- Pages are plain server-rendered HTML with no browser script, so everything works without JavaScript. Forms post and redirect (303). Invalid input is shown again with its errors and the input kept (422): `shared`'s `validateTask` first, then the API's 400 issues. `PUT` and `DELETE` come from a hidden `_method` field. Forms have `novalidate`, so the server's messages show instead of the browser's.
- Errors: an unknown task is "Task not found." in the layout (404); an unknown URL is "Page not found" without the layout (404); a failed save keeps the form and shows an alert (500); anything else thrown by an action (API unreachable, 5xx) reaches `renderErrors()`, which logs `request.failed ... error_kind=` (the `JsApiError` kind, never its message) and renders the "unexpected error" page (500) with a Retry link for `GET`s. Deleting a task that is already gone counts as deleted.
- Authentication (`app/middleware/auth.ts`): the session holds `shared`'s session JSON under `auth`. Every request but `/login` and `/assets/*` needs it, or goes to `/login` (303); a signed-in visit to `/login` goes home. Each request gets `backend.connect(session)`; afterwards the (possibly refreshed) session is written back, or removed when it ended. An `"unauthorized"` error from an action means the API ended the session: the browser goes to `/login` with the flashed notice "Your session has expired. Please log in again." (actions rethrow it instead of showing their own alert). The login form (texts from sandbox-rails-hotwire) shows the API's messages (422; field errors for blank fields), regenerates the session id on success, and logout revokes the refresh token at the API and destroys the session. The sidebar's account section ("Signed in as EMAIL (admin)" and a Log out form, from sandbox-bun-hono-react-router) reads the request's user through `currentAccount()` (`getContext()` from `asyncContext()`), so pages don't pass the user down.
- CSRF: `cop()` rejects cross-site posts by `Sec-Fetch-Site` / `Origin`, and `csrf()` checks the session's synchronizer token in each form's hidden `_csrf` field (`getCsrfToken(context)`, passed to pages as `csrfToken`). The session is a signed, HttpOnly cookie (`__session`, `SameSite=Lax`) holding the CSRF token and the API tokens; `SESSION_SECRET` signs it and is required with `NODE_ENV=production` (development uses a fixed secret).
- The Remix browser runtime is left out on purpose: once `run()` boots, form posts become in-place frame navigations and an open `<dialog>` stays open over the updated page. Add it only together with a `clientEntry` that needs it.
- Security headers (`app/middleware/security-headers.ts`, first in the middleware): `nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, and `X-Frame-Options: DENY` on every response (copied into a new `Response`, since redirects have immutable headers), and Remix's `csp()` on HTML responses: `default-src 'none'; style-src 'self'; img-src 'self'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'`. That works only because pages have no script, inline style, or other origin; anything that adds one needs a nonce (`getCspNonce`) or a looser policy.
- Delete confirmations: each delete button has its own native `<dialog>` (`delete-task-<id>`), opened and closed with Invoker Commands (`commandfor` / `command="show-modal"` / `"close"`), whose form posts `_method=DELETE`.
- Tests (`make test-web`, `remix test`): `app/testing.ts` builds the app on `createInMemoryBackend(false)` with a cookie jar that signs in through `/login` before its first request (`signInAs`, default alice; `null` stays signed out), `tasks()` for the signed-in user's data, `authSession()`, a settable `cookie` (to replay an older one), and `unreachableBackend()` (in-memory sign-in, refused task calls). Controller tests go through `router.fetch` (status codes, redirects, errors, CSRF); `app/ui/components.test.tsx` renders components with `renderToString`.
- Styles: Tailwind's CLI builds `app/styles/app.css` (Tailwind + `theme.css`) into `app/styles/public/app.css` (gitignored), which the asset server serves.
