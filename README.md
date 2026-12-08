# sandbox-kmp-ktor-swift-remix

Task management app with the same CRUD features and a similar UI as
`sandbox-swift`, `sandbox-swift-axum`, and `sandbox-bun-hono-react-router`,
built on Kotlin Multiplatform: shared Kotlin code for a Ktor API, a SwiftUI iOS
app, and a Remix 3 web app.

| Directory | What |
| --- | --- |
| `shared/` | Kotlin Multiplatform library: task model, validation, API client (JVM, iOS, JS) |
| `presentation/` | Kotlin Multiplatform screen state logic (ViewModels) for iOS (and Android later) |
| `server/` | Ktor API (JVM) |
| `web/` | Remix 3 web app (server-rendered), using `shared` through Kotlin/JS |
| `ios/` | SwiftUI iOS app (XcodeGen), using `presentation` and `shared` through Swift export |
| `openapi/openapi.yaml` | API contract, served by Swagger UI |

Status: Phase 5 (quality tools and docs). Authentication is a later, optional phase.

## Requirements

- Docker Desktop (or another Docker Compose-compatible engine) for the API, the web app, PostgreSQL, and Swagger UI.
- JDK 21 on the host (for example `brew install --cask temurin@21`) for Gradle; the iOS build runs Kotlin/Native on the host.
- Xcode 27 or later with an iOS simulator, and [XcodeGen](https://github.com/yonaskolb/XcodeGen) (`brew install xcodegen`), for the iOS app.

## Getting started

Start everything (the first start downloads Gradle and dependencies and takes a few minutes):

```sh
docker compose up
```

| URL | What |
| --- | --- |
| <http://localhost:3010/> | Web app |
| <http://localhost:3011/api/health> | API health check |
| <http://localhost:8085/> | Swagger UI for `openapi/openapi.yaml` (proxies `/api/` to the API) |

The web app renders every page on the server and uses plain HTML forms, so it
works without JavaScript. Its forms are protected against CSRF with a signed
session cookie; outside development (`npm start`), set `SESSION_SECRET` to a
random string.

Host ports are chosen so this sandbox can run next to the others: web 3010,
API 3011, PostgreSQL 5440, Swagger UI 8085. The web server restarts on source
changes. After changing `shared`, rebuild its JavaScript output for the web app:

```sh
make shared-js
```

Sample tasks for the API (adds only the missing ones, so it can be run again):

```sh
make seed
```

The API applies its database migrations (`server/src/main/resources/db/migration`)
on startup. After changing server code, restart it with `docker compose restart api`.

## iOS app

Generate the Xcode project, then build and run the `TaskManager` scheme in
Xcode (iOS 18 or later). The build runs Gradle to compile the Kotlin code first.
The app talks to the API at `http://localhost:3011/api` (`ios/Config/*.xcconfig`),
which the simulator reaches while `docker compose up` runs; a physical device
can't reach it.

```sh
make ios-project
```

```sh
open ios/TaskManager.xcodeproj
```

Kotlin/Native keeps its toolchain in the repo's `.konan/` (gitignored, about
1.6 GB); Gradle's caches are in `~/.gradle` on the host and in Docker volumes for
the container.

## Tests

```sh
make test
```

This runs the Kotlin tests on the host (`shared` and `presentation` on JVM,
JS, and the iOS simulator), the server tests in the `api` container, and the
web tests in the `web` container. The server tests need `docker compose up`
running; they start a throwaway PostgreSQL (`postgres-test`, in memory) and
create a fresh database per test. To run only them:

```sh
make test-api
```

The iOS tests (Swift bridge tests and UI tests against an in-memory API, no
server needed) are separate because they take a few minutes:

```sh
make ios-test
```

## Quality checks

Everything except iOS (ktlint, the Kotlin tests, the server tests, Biome, the
TypeScript check, the web tests, and `npm audit`); needs `docker compose up`:

```sh
make check
```

iOS (`swift format lint --strict`, then `make ios-test`), on the host:

```sh
make ios-check
```

Fix formatting with `make format-kotlin` (ktlint), `make format-web` (Biome),
and `make format-ios` (swift format). Rules live in `.editorconfig`,
`web/biome.json`, and `ios/.swift-format`.

## Production builds

There is no production Dockerfile or deployment. To try production mode
locally:

- API: `./gradlew :server:installDist` builds `server/build/install/server`
  (`bin/server` plus `lib/`); it needs `DATABASE_URL` and reads `PORT`
  (default 3011), and migrates the database on startup.
- Web: `npm start` in `web/` builds minified CSS and serves with
  `NODE_ENV=production` (fingerprinted, long-cached assets). It needs
  `SESSION_SECRET` and `API_URL` (the API root without `/api`) and reads `PORT`.
