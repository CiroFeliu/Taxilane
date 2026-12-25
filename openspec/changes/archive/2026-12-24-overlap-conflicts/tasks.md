# Tasks

## 1. Temporary directory port

- [x] 1.1 Add `FileManager.createTemporaryDirectory(prefix)` to the port, `NioFileManager` and the fakes, with a scenario in `FileManagerContract`; verified by both contract tests.

## 2. Forecast in core

- [x] 2.1 Add `MergeForecast`, the pairs and the file's own forecast to the overlap model; verified by a unit test of the precedence.
- [x] 2.2 Copy each worktree into a temporary commit and merge the pairs in a temporary repository, in files of their own; verified against real Git: same line, distant lines, uncommitted and new files, three worktrees, rename, drivers, `-merge`, shallow clone, unrelated histories, and nothing changed in the repository.
- [x] 2.3 Call it from `ReadWorktreeOverlapUseCase` for the pairs in scope; verified by unit tests with a scripted executor: older Git, failed copy, failed merge, time limit, temporary directory deleted.

## 3. CLI and guide

- [x] 3.1 Print the forecast in the text and JSON outputs and describe it in the help; verified in `OverlapCommandTest` and `OverlapEndToEndTest`.
- [x] 3.2 Update the text of the `worktrees.overlap` rule; verified in `GuideCommandsTest`.

## 4. Docs

- [x] 4.1 Update the CLI reference and the domain page, in both languages.

## 5. Validation

- [x] 5.1 Run `./gradlew test koverVerify detekt detektBaselineCheck`, the CLI's end-to-end tests and the ratchet against `origin/develop`.
- [x] 5.2 Run `taxilane overlap` from this branch on this repository's worktrees and check the answer and the time it takes.

## Workflow follow-up

- Code review, archive with the roadmap updated in both languages, commit, merge `origin/develop` and open the pull request against `develop`.
