# Host-side shortcuts. The API, PostgreSQL, the web app and Swagger UI run in Docker Compose;
# Gradle also runs on the host for iOS (Kotlin/Native needs Xcode).

# Kotlin/Native toolchains go to the repo's gitignored .konan/ instead of ~/.konan.
export KONAN_DATA_DIR := $(CURDIR)/.konan

GRADLE := ./gradlew --console=plain
IOS_DESTINATION ?= platform=iOS Simulator,name=iPhone 18 Pro

.PHONY: up down logs shared-js seed users check test test-kotlin test-api test-web typecheck-web \
	lint-kotlin format-kotlin lint-web format-web audit-web \
	ios-check lint-ios format-ios ios-project ios-build ios-test

up:
	docker compose up -d

down:
	docker compose down

logs:
	docker compose logs -f

# Rebuild shared's Kotlin/JS library into web/vendor/shared; the web server restarts on its own.
shared-js:
	$(GRADLE) :shared:exportToWeb

# Development users alice@example.com / bob@example.com (password `password`) and their sample
# tasks; adds only what is missing. Needs `make up`.
seed:
	docker compose exec api ./gradlew --console=plain -q :server:users --args=seed

# User administration, e.g. make users ARGS="create carol@example.com secret-password Carol",
# ARGS="grant-admin carol@example.com", ARGS="revoke-admin carol@example.com".
users:
	docker compose exec api ./gradlew --console=plain -q :server:users --args="$(ARGS)"

# Everything but iOS: lint, types, tests, and the npm audit. Needs `make up` (server tests). iOS: `make ios-check`.
check: lint-kotlin test-kotlin test-api lint-web typecheck-web test-web audit-web

test: test-kotlin test-api test-web

# ktlint (rules in .editorconfig) over every module and the Gradle scripts.
lint-kotlin:
	$(GRADLE) ktlintCheck

format-kotlin:
	$(GRADLE) ktlintFormat

# shared and presentation on jvm, js and iosSimulatorArm64.
test-kotlin:
	$(GRADLE) :shared:allTests :presentation:allTests

# Server tests need PostgreSQL, so they run in the api container (the only Gradle container) against
# the tmpfs postgres-test service. Needs `make up`.
test-api:
	docker compose --profile test up -d --wait postgres-test
	docker compose exec api ./gradlew --console=plain :server:test

# The web container's node_modules volume is filled by `npm ci` on first use.
WEB_RUN := docker compose run --rm --no-deps web sh -c '[ -d node_modules/remix ] || npm ci; exec "$$@"' --

test-web: shared-js
	$(WEB_RUN) npm test

typecheck-web: shared-js
	$(WEB_RUN) npm run typecheck

# Biome: formatting, lint rules, and import order (web/biome.json).
lint-web:
	$(WEB_RUN) npm run lint

format-web:
	$(WEB_RUN) npm run format

audit-web:
	$(WEB_RUN) npm audit --no-update-notifier

SWIFT_SOURCES := ios/TaskManager ios/TaskManagerTests ios/TaskManagerUITests

# Swift formatting and lint rules (ios/.swift-format), then the simulator tests.
ios-check: lint-ios ios-test

lint-ios:
	xcrun swift format lint --strict --configuration ios/.swift-format -r $(SWIFT_SOURCES)

format-ios:
	xcrun swift format format -i --configuration ios/.swift-format -r $(SWIFT_SOURCES)

ios-project:
	cd ios && xcodegen generate

ios-build: ios-project
	xcodebuild build -project ios/TaskManager.xcodeproj -scheme TaskManager \
		-destination '$(IOS_DESTINATION)' -derivedDataPath ios/build -quiet

# Swift bridge tests and the UI tests (in-memory API, no server needed). Takes a few minutes.
ios-test: ios-project
	xcodebuild test -project ios/TaskManager.xcodeproj -scheme TaskManager \
		-destination '$(IOS_DESTINATION)' -derivedDataPath ios/build -quiet
