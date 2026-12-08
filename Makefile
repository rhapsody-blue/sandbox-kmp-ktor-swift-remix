# Host-side shortcuts. The API, PostgreSQL, the web app and Swagger UI run in Docker Compose;
# Gradle also runs on the host for iOS (Kotlin/Native needs Xcode).

# Kotlin/Native toolchains go to the repo's gitignored .konan/ instead of ~/.konan.
export KONAN_DATA_DIR := $(CURDIR)/.konan

GRADLE := ./gradlew --console=plain
IOS_DESTINATION ?= platform=iOS Simulator,name=iPhone 18 Pro

.PHONY: up down logs shared-js test test-kotlin test-web typecheck-web ios-project ios-build

up:
	docker compose up -d

down:
	docker compose down

logs:
	docker compose logs -f

# Rebuild shared's Kotlin/JS library into web/vendor/shared; the web server restarts on its own.
shared-js:
	$(GRADLE) :shared:exportToWeb

test: test-kotlin test-web

# shared and presentation on jvm, js and iosSimulatorArm64; server on the JVM.
test-kotlin:
	$(GRADLE) :shared:allTests :presentation:allTests :server:test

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
