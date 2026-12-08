# Host-side shortcuts. The API, PostgreSQL, the web app and Swagger UI run in Docker Compose;
# Gradle also runs on the host for iOS (Kotlin/Native needs Xcode).

# Kotlin/Native toolchains go to the repo's gitignored .konan/ instead of ~/.konan.
export KONAN_DATA_DIR := $(CURDIR)/.konan

GRADLE := ./gradlew --console=plain
IOS_DESTINATION ?= platform=iOS Simulator,name=iPhone 18 Pro

.PHONY: up down logs shared-js seed test test-kotlin test-api test-web typecheck-web ios-project ios-build ios-test

up:
	docker compose up -d

down:
	docker compose down

logs:
	docker compose logs -f

# Rebuild shared's Kotlin/JS library into web/vendor/shared; the web server restarts on its own.
shared-js:
	$(GRADLE) :shared:exportToWeb

# Insert the sample tasks that are missing (idempotent). Needs `make up`.
seed:
	docker compose exec api ./gradlew --console=plain :server:seed

test: test-kotlin test-api test-web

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

ios-project:
	cd ios && xcodegen generate

ios-build: ios-project
	xcodebuild build -project ios/TaskManager.xcodeproj -scheme TaskManager \
		-destination '$(IOS_DESTINATION)' -derivedDataPath ios/build -quiet

# Swift bridge tests and the UI tests (in-memory API, no server needed). Takes a few minutes.
ios-test: ios-project
	xcodebuild test -project ios/TaskManager.xcodeproj -scheme TaskManager \
		-destination '$(IOS_DESTINATION)' -derivedDataPath ios/build -quiet
