# Tasks

All tests use fakes and temporary AVD folders; no real AVD or emulator is created, stopped or deleted.

## 1. Owner of a copy

- [x] 1.1 Write `AvdCopiesContract` for `FakeAndroidSdk` and `LocalAndroidSdk` (temporary folder, fake executor) with today's behaviour: copy, list by worktree, delete; give the fake's copies the real key
- [x] 1.2 `cloneAvd` takes the repository's path; `AvdFolders.clone` writes `taxilane.ini` before the copy's `.ini` and adds it to an existing copy that lacks it; tests for a new copy, an older one and a record that can't be written
- [x] 1.3 `ownedAvds(repositoryPath, worktreeFolders)` in `AvdFolders`, the port, `LocalAndroidSdk` and the fake; tests for every near miss in the spec (marker in a user's name, duplicated copy, another repository, `.ini` pointing elsewhere, missing worktrees folder, shortened folder name)

## 2. Orphaned copies

- [x] 2.1 `runningAvd(sdk, serial)` with `adb -s <serial> emu avd name`, its parser and timeout; tests for the name, an unexpected answer and no answer
- [x] 2.2 Extract the stop-and-wait of `WorktreeAvdRemoval` into a class of its own that says whether the emulator was running
- [x] 2.3 `DeleteOrphanedAvdsUseCase`: find, then find again and delete; tests for each scenario of "Find the AVD copies of worktrees that are gone" and "Delete orphaned AVD copies"; wire it in `TaxilaneEngine`

## 3. Report the stopped emulator

- [x] 3.1 `AvdDeletion.stoppedEmulators`; tests for running, not running and not exiting
- [x] 3.2 Replace `CleanupReport.deletedAvds` and `avdFailures` with `avds`, and update `MODEL_VOCABULARY_EXCEPTIONS`

## 4. Command line

- [x] 4.1 Move `CleanJson` and `cleanJson` to `CleanJson.kt` and lower the cap of `CommandJson.kt`
- [x] 4.2 `CleanupAvds.kt` with the plan of copies, orphans and emulators; text plan and `avdsToDelete`, `orphanedAvdsToDelete` and `emulatorsToStop` in the JSON; a failed lookup goes to standard error
- [x] 4.3 `--prune-avds`: arguments, help, hint, deletion after the removals leaving out this run's worktrees, and the multirepo notice
- [x] 4.4 `stopped emulator <serial> to delete its AVD` in `clean` and `remove`, once per serial, and in `emulatorsStopped`

## 5. Desktop app

- [x] 5.1 Copies that couldn't be deleted in `hasIssues()`, `CleanupIssues` and the single removal; tests for both paths
- [x] 5.2 Move the board's cleanup options to a holder in `CleanupOptions.kt`; `OrphanedAvds.kt` with the orphans' state; `canCleanUp`; the dialog's option and list; texts in English and Spanish; tests
- [x] 5.3 Count the emulators stopped to delete their copies and the orphans deleted; tests

## 6. Docs and validation

- [x] 6.1 Update `docs/guide/cli.md`, `docs/guide/providers.md`, `docs/guide/desktop-app.md` and `docs/architecture/infrastructure.md` with their `.es.md`
- [x] 6.2 `taxilane build run -- ./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
- [x] 6.3 Check the real output of `emu avd name`, read-only, with an emulator the maintainer already has running; if there is none, say so in the pull request (none was running, so it stays unchecked)
- [x] 6.4 Check the dialog and the notice in the hidden desktop app with test data
- [x] 6.5 `code-review high`, fixes, tests again
- [x] 6.6 Remove the four completed bullets from the roadmap in both languages, keeping "Refreshing a worktree's AVD copy", and archive the change
