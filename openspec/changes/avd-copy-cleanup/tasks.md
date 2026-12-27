# Tasks

All tests use fakes and temporary AVD folders; no real AVD or emulator is created, stopped or deleted.

## 1. Owner of a copy

- [ ] 1.1 Write `AvdCopiesContract` for `FakeAndroidSdk` and `LocalAndroidSdk` (temporary folder, fake executor) with today's behaviour: copy, list by worktree, delete; give the fake's copies the real key
- [ ] 1.2 `cloneAvd` takes the repository's path; `AvdFolders.clone` writes `taxilane.ini` before the copy's `.ini` and adds it to an existing copy that lacks it; tests for a new copy, an older one and a record that can't be written
- [ ] 1.3 `ownedAvds(repositoryPath, worktreeFolders)` in `AvdFolders`, the port, `LocalAndroidSdk` and the fake; tests for every near miss in the spec (marker in a user's name, duplicated copy, another repository, `.ini` pointing elsewhere, missing worktrees folder, shortened folder name)

## 2. Orphaned copies

- [ ] 2.1 `runningAvd(sdk, serial)` with `adb -s <serial> emu avd name`, its parser and timeout; tests for the name, an unexpected answer and no answer
- [ ] 2.2 Extract the stop-and-wait of `WorktreeAvdRemoval` into a class of its own that says whether the emulator was running
- [ ] 2.3 `DeleteOrphanedAvdsUseCase`: find, then find again and delete; tests for each scenario of "Find the AVD copies of worktrees that are gone" and "Delete orphaned AVD copies"; wire it in `TaxilaneEngine`

## 3. Report the stopped emulator

- [ ] 3.1 `AvdDeletion.stoppedEmulator`; tests for running, not running and not exiting
- [ ] 3.2 Replace `CleanupReport.deletedAvds` and `avdFailures` with `avds`, and update `MODEL_VOCABULARY_EXCEPTIONS`

## 4. Command line

- [ ] 4.1 Move `CleanJson` and `cleanJson` to `CleanJson.kt` and lower the cap of `CommandJson.kt`
- [ ] 4.2 `CleanupAvds.kt` with the plan of copies, orphans and emulators; text plan and `avdsToDelete`, `orphanedAvdsToDelete` and `emulatorsToStop` in the JSON; a failed lookup goes to standard error
- [ ] 4.3 The orphans option (with the name the maintainer chose): arguments, help, hint, deletion after the removals leaving out this run's worktrees, and the multirepo notice
- [ ] 4.4 `stopped emulator <serial> to delete its AVD` in `clean` and `remove`, once per serial, and in `emulatorsStopped`

## 5. Desktop app

- [ ] 5.1 Copies that couldn't be deleted in `hasIssues()`, `CleanupIssues` and the single removal; tests for both paths
- [ ] 5.2 Move the board's cleanup options to a holder in `CleanupOptions.kt`; `OrphanedAvds.kt` with the orphans' state; `canCleanUp`; the dialog's option and list; texts in English and Spanish; tests
- [ ] 5.3 Count the emulators stopped to delete their copies and the orphans deleted; tests

## 6. Docs and validation

- [ ] 6.1 Update `docs/guide/cli.md`, `docs/guide/providers.md`, `docs/guide/desktop-app.md` and `docs/architecture/infrastructure.md` with their `.es.md`
- [ ] 6.2 `taxilane build run -- ./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
- [ ] 6.3 Check the real output of `emu avd name`, read-only, with an emulator the maintainer already has running; if there is none, say so in the pull request
- [ ] 6.4 Check the dialog and the notice in the hidden desktop app with test data
- [ ] 6.5 `code-review high`, fixes, tests again
- [ ] 6.6 Remove the four completed bullets from the roadmap in both languages, keeping "Refreshing a worktree's AVD copy", and archive the change
