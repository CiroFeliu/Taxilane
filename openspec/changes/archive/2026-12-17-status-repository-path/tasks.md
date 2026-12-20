## 1. Parse the path

- [x] 1.1 Give `CliCommand.Status` an optional `path` and make `parseStatus` accept at most one positional path (`'status' takes at most one path`, exit code 2 for two; unknown options still fail); verify with parser tests in `cli`.

## 2. Read the status by directory

- [x] 2.1 Move the read behind `status` and the status line helpers from `TaxilaneCli.kt` into `StatusCommand.kt`, with a read that takes the directory and returns the data and separate printing; make `multirepoContext` take the directory; leave one dispatch line in `TaxilaneCli`; verify the existing status and multirepo status tests pass unchanged.
- [x] 2.2 Resolve the path with `absolute()`, fail with `no folder at <path>` (exit 1, nothing on stdout) when it doesn't exist or isn't a folder, and keep `No Git repository found at <path>` for a folder outside a repository; verify with CLI tests for the spec's scenarios (other directory, linked worktree, subfolder, relative path, multirepo folder, not a repository, missing path).
- [x] 2.3 Add an end-to-end test in `cli/src/e2eTest` that runs `status --json <path>` from a temporary directory against a real repository and compares it with `status --json` run inside; verify with `./gradlew :cli:e2eTest`.
- [x] 2.4 Lower `TaxilaneCli.kt`'s cap in `ArchitectureExceptions.kt` to its new length (and set `StatusCommand.kt` under the general cap); verify with `./gradlew :core:test --tests 'dev.taxilane.architecture.*'`.

## 3. Document

- [x] 3.1 Update `taxilane help status` in `CliHelp.kt`, and `docs/guide/cli.md` and `docs/guide/cli.es.md` (the synopsis, the `status` section and an example); verify the help test and `mkdocs build --strict`.

## 4. Validate

- [x] 4.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [x] 4.2 Run the built CLI by hand: `taxilane status --json <this worktree>` from `/tmp` matches the output inside it, and a non-repository folder exits with code 1.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change, updating the roadmap if it mentions this, then commit and push.
- Update with `develop`, then open the pull request against `develop` with `Closes #433`, assigned to CiroFeliu, and move #433 to In review.
