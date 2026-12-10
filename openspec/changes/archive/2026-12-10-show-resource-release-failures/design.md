# Design

## Context

`ProjectWorktrees.remove` plans the release before the removal and, on success, runs `useCases.releaseResources.release(resources)` in a coroutine whose result is dropped. The `cli-desktop-parity` change chose that on purpose ("ignored by the desktop removal"); issue #381 reverses it. `ReleasedResources.failures` is a list of texts built in `core` (the same ones the CLI prints), not `WorktreeError`s.

## Decisions

**A holder of its own.** A `ResourceReleases` class next to `HerdrAppRemovals` runs the release in the project's scope and keeps its failures, with `release(path, plan)` and `dismiss()`. `ProjectWorktrees.kt` is at its length cap, so the state can't live there. Alternative discarded: a `resourceReleaseFailures` property and a dismiss function in `ProjectWorktrees`, which doesn't fit the cap.

**Failures as path and text, not `CleanupFailure`.** `CleanupFailure` carries a `WorktreeError`, and the release reports texts. Wrapping each text in an error type only to unwrap its message adds a type for nothing. The holder keeps `ResourceReleaseFailure(path, detail)`.

**Release still runs in the background.** Stopping an emulator can take up to 30 seconds; the removal keeps finishing as soon as Git is done, and the notice appears when the release ends.

**Failures accumulate.** Removing two worktrees quickly runs two releases; the second's failures are added to the first's, so neither is lost. Dismissing clears them all.

**One line per worktree.** The notice groups the failures by worktree and joins their details, so a worktree with several failures doesn't repeat the same opening on each line.

**Room under the cap.** `CleanupOptions`, a data class with no logic, moves from `ProjectWorktrees.kt` to `CleanupOptions.kt` in the same package, and the file's cap goes down to its new length.

## Left out

- **Clean up's emulator stops.** The cleanup turns a failed `stopSerials` into zero stopped emulators without a notice. It is a different flow, with its own options and report, so it stays a follow-up in the roadmap.
- **A holder replaced mid-release.** The release runs in the project holder's scope, as it did before this change. When the board replaces the holder (the project's settings are saved) while an emulator is being stopped, the release is cancelled and its failures are lost. Moving it to a scope that outlives the holder touches `WorktreeBoard`'s lifecycle and is left for later.

## Risks

- The failure texts come from `core` in English, also in the Spanish interface, as the other removal notices' details do.
