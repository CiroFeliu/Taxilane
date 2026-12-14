# Proposal

Issue: #381 (https://github.com/CiroFeliu/Taxilane/issues/381)

## Why

When the desktop app removes a worktree, it releases the worktree's resources (its running emulator and simulator, and its idle Gradle daemons) in the background and discards the result. The `failures` of the returned `ReleasedResources` are lost, so when the emulator can't be stopped the removal looks fine, the emulator keeps running and the app says nothing. The command line already prints the same failures on standard error.

## What Changes

- Removing a worktree from the desktop app keeps the result of releasing its resources.
- When the release reports failures, the worktree's project shows a warning notice naming the worktree and each failure, until the user dismisses it, like the notices for Herdr, Orca and the headless app.
- Failures of several removals add up in the same notice instead of hiding each other.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-workspace`: new requirement on showing the resources a removal couldn't release.

## Impact

- `desktopApp/src/main/kotlin/dev/taxilane/ui/worktree/ProjectWorktrees.kt`: hands the release to a new holder instead of discarding it.
- A new `ResourceReleases` holder in `desktopApp/src/main/kotlin/dev/taxilane/ui/worktree/`, its notice in `CleanupDialog.kt` and `WorktreeListPane.kt`, and one text in the string tables.
- `CleanupOptions` moves to a file of its own so `ProjectWorktrees.kt` stays under its length cap, which goes down.
- `docs/guide/desktop-app.md` and its Spanish translation mention the release and its notice.
- No change to `core`, the CLI or the cleanup dialog's flow.
