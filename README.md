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

Status: Phase 6 (authentication) done: every user signs in and sees only their own tasks.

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

Create the development users and their sample tasks, then sign in (in the web
app and the iOS app) as `alice@example.com` or `bob@example.com` with the
password `password`. Each user sees only their own tasks; an admin sees all of
them. The seed adds only what is missing, so it can be run again:

```sh
make seed
```

Manage users with `make users`:

```sh
make users ARGS="create carol@example.com 'a long password' Carol"
```

```sh
make users ARGS="grant-admin alice@example.com"
```

`revoke-admin EMAIL` takes the role back. Roles are read on every request, so
a change applies without signing in again ("Signed in as … (admin)" updates on
the next page load or app launch).

The web app renders every page on the server and uses plain HTML forms, so it
works without JavaScript. Its session cookie (signed, HttpOnly) holds the CSRF
token and the API tokens; outside development (`npm start`), set
`SESSION_SECRET` to a random string.

The API signs access tokens (15 minutes) with `JWT_SECRET`; Compose sets a
development value. Refresh tokens last 30 days, are single use, and are
revoked on logout. Swagger UI can call the task endpoints after
`POST /api/auth/password`: copy the `accessToken` into Authorize.

Host ports are chosen so this sandbox can run next to the others: web 3010,
API 3011, PostgreSQL 5440, Swagger UI 8085. The web server restarts on source
changes. After changing `shared`, rebuild its JavaScript output for the web app:

```sh
make shared-js
```

The API applies its database migrations (`server/src/main/resources/db/migration`)
on startup. After changing server code, restart it with `docker compose restart api`.

## iOS app

Generate the Xcode project, then build and run the `TaskManager` scheme in
Xcode (iOS 18 or later). The build runs Gradle to compile the Kotlin code first.
The app talks to the API at `http://localhost:3011/api` (`ios/Config/*.xcconfig`),
which the simulator reaches while `docker compose up` runs; a physical device
can't reach it. Sign in with a development user (see above); the session is
kept in the Keychain, so the app stays signed in across launches until you log
out from the account menu.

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

The iOS tests (Swift bridge tests and UI tests against in-memory APIs, no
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
  (`bin/server` plus `lib/`); it needs `DATABASE_URL` and `JWT_SECRET` (at
  least 32 bytes, random) and reads `PORT` (default 3011), and migrates the
  database on startup.
- Web: `npm start` in `web/` builds minified CSS and serves with
  `NODE_ENV=production` (fingerprinted, long-cached assets). It needs
  `SESSION_SECRET` and `API_URL` (the API root without `/api`) and reads `PORT`.
