# Proposal

## Why

Each worktree's emulator runs its own copy of an AVD, several GB each once used, and Taxilane deletes that copy when it removes the worktree.
Four gaps remain: a worktree removed with `git worktree remove` or by another tool leaves its copy behind forever; the JSON plan of `taxilane clean` doesn't list the copies it would delete; `taxilane clean` stops a removed worktree's emulator to delete its copy without saying so, against what its spec says; and the desktop app says nothing when a copy can't be deleted.

## What Changes

- Every AVD copy records the repository and the worktree it was made for, in a file inside its own folder. A copy made before this change gets the record the next time its emulator starts.
- `taxilane clean --delete-orphaned-avds` lists the copies whose worktree no longer exists and, with `--yes`, deletes them, stopping the emulator that runs one first. Without the option, orphaned copies are left alone. The option's name is provisional until the maintainer chooses it.
- A copy only counts as orphaned with proof that Taxilane made it for a worktree of this repository that is gone. Anything else is kept.
- The desktop app's cleanup offers the same, checked by default and listing the copies, as it does with orphaned simulators.
- `taxilane clean --json` without `--yes` lists the copies it would delete and the emulators it would stop.
- `taxilane clean` and `taxilane remove` say when they stopped an emulator to delete its copy, also without `--stop-emulators`; the text plan announces it, and the JSON and the desktop app's cleanup count include it.
- The desktop app shows the copies a cleanup or a removal couldn't delete, with the reason.

Out of scope: refreshing a copy from its original AVD, which stays in the roadmap.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `emulator-provider`: copies record their owner; orphaned copies are found and deleted; a removal reports the emulator it stopped.
- `command-line-tool`: the option for orphaned copies, the emulators stopped without `--stop-emulators`, and the JSON plan of the cleanup.
- `worktree-cleanup`: the desktop app's option for orphaned copies and its report of the copies that couldn't be deleted.

## Impact

- `core`: `AvdFolders`, the `AndroidSdk` port with `LocalAndroidSdk` and its fake, `StartWorktreeEmulatorUseCase`, `WorktreeAvdRemoval`, `CleanupReport`, and a new use case for orphaned copies wired in `TaxilaneEngine`.
- `cli`: `clean` (arguments, help, plan, output, JSON) and the output and JSON of `remove`.
- `desktopApp`: cleanup dialog, cleanup result, cleanup issues, texts in English and Spanish.
- Docs: `docs/guide/cli.md`, `docs/guide/providers.md`, `docs/guide/desktop-app.md`, `docs/architecture/infrastructure.md`, the roadmap, and their Spanish translations.
- JSON: only new fields.
