# CLAUDE.md

@AGENTS.md

## Claude Code specific notes

- Run Gradle on the host through the Makefile (`make test-kotlin`, `make shared-js`) so `KONAN_DATA_DIR` points at `.konan/`. Run web commands in the container (`make test-web`, `make typecheck-web`), not with the host's Node.
- After Kotlin changes, run `make test-kotlin`. After changes to `shared`'s JS surface, also run `make shared-js` and `make typecheck-web test-web`. After iOS or `presentation` changes, run `make ios-build`.
- Read the installed Remix docs (`web/node_modules/remix/INDEX.md`) before using a Remix API; Remix 3 is not Remix 2 or React Router.
