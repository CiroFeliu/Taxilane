# Tasks

## 1. Core

- [x] 1.1 Write the regression test in `CommandLineToolTest`: a ShogunAi `shogun` link with no writable folder on the `PATH` makes `replaceLegacyLauncher()` fail with `FolderNotOnPath` naming `~/.local/bin` and keeps the link; see it fail before the fix
- [x] 1.2 Add `CommandLineToolError.FolderNotOnPath`, make `replaceLegacyLauncher()` return `Result<CommandLineToolInstallation>`, keep the legacy links when `folderOnPath` is false, and report `restartNeeded = !folderOnPath` on Windows; update the existing replacement tests (the Linux one now keeps the link) and add one for the Windows restart value; verify `./gradlew :core:test --tests '*CommandLineToolTest'` passes
- [x] 1.3 Type `LegacyMigrationSteps.replaceLauncher` as `Result<CommandLineToolInstallation>`, add `restartNeeded` to `LegacyMigrationReport`, set it from the launcher step in `MigrateLegacyLeftoversUseCase`, and wire `LegacyLeftovers`; cover a restart, no restart and a failed step in `MigrateLegacyLeftoversUseCaseTest`; verify the core tests pass

## 2. CLI and desktop app

- [x] 2.1 Print the restart line in `LegacyText.report` and add `restartNeeded` to `LegacyText.json`; cover both values in `LegacyTextTest`; verify `./gradlew :cli:test` passes
- [x] 2.2 Add `leftoversRestart` to `LegacyMigrationStrings` in English and Spanish and show it in `LegacyLeftoversNotice` after a migration that needs it, through a tested helper next to `legacyCommitHint`; verify `./gradlew :desktopApp:test` passes

## 3. Verification

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass

## Workflow follow-up

- Run `code-review high`, fix what holds up, archive the change, commit, push and open the pull request against `develop` with `Closes #382`.
