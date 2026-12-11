# Design

## Context

- `SyncHerdrAppWorktreesUseCase` (archived change `herdr-app-worktree-provisioning`) compares the Herdr app's worktrees folder with what it saw last time. A recorded checkout that is gone is "removed elsewhere" unless a record in `removedByTaxilane` matches it, and its merged branch is deleted.
- `recordTaxilaneRemoval` appends every removal Taxilane does, through `CloseHerdrAppSpacesUseCase.afterRemoving`, after the folder is gone; records older than a day are dropped on each record and each check.
- `sameDirectory` compares real paths, but falls back to the text for a path that doesn't exist, which is always the case for a removed worktree. The listing starts from `canonicalDirectory(root)`.
- `checkoutsIn` reads each repository folder with `files.listNames(folder).orEmpty()`.
- `HerdrAppWorktreeWatch.run` is a `while (true)` loop launched from a `LaunchedEffect` in `AppShell`, which refreshes the board's shown lists when something changed.

## Goals / Non-Goals

**Goals:**
- A branch the user kept when removing from Taxilane is never deleted by the watch, however long the desktop app stays closed, through a symlinked folder, or with an unreadable repository folder.
- Deleting merged branches of the app's removed checkouts happens only when the user turned it on.

**Non-Goals:**
- Provisioning the app's new checkouts (another change reworks it; this one doesn't touch that path).
- Herdr in the terminal: its plugin is already opt-in.

## Decisions

### Branch deletion is an explicit setting, off by default
`herdrAppDeletesMergedBranches` in `~/.taxilane/settings.json`, default `false`, read through a new `HerdrAppPreferenceRepository` port (`JsonHerdrAppPreferenceRepository` over `JsonSettingsFile`, `NONE` returning `false`) in `EnginePorts`. The use case asks `HerdrAppWorktreeActions.deletesMergedBranches()`, which `HerdrAppWorktreeGitActions` answers from a lambda the engine passes, so the use case keeps six constructor parameters. While it's off, gone checkouts are dropped from the state and removal records are still used up, so turning it on later never acts on old removals.

The desktop app shows a checkbox in Settings → Tools, after the default runner, only when the Herdr app is detected (`HerdrAppPreferences`, held by `ToolsPreferences` as `AndroidCliPreferences` is). The setting is read on each check, so a change applies on the next one without restarting.

Alternative rejected: keeping deletion on and only fixing the matching. The watch starts without the user doing anything, unlike Herdr in the terminal's plugin, and any future gap in the matching would delete a kept branch again. Off by default means the app's removals leave merged branches behind, as they did before 1.3.0.

### Removal records last until a check uses them
Records no longer expire. `recordTaxilaneRemoval` stores the canonical path and only records removals inside the folder the watch last saw (`state.folder`); with no folder yet, nothing is recorded, since the first check only takes a baseline. Each check keeps only the records that still match a recorded checkout that is still listed (or unknown, below): a record that matched a gone checkout is used up, and one that matches nothing (a pending checkout, a folder that moved) can never be used. This bounds the file by the removals of app checkouts done while the desktop app was closed.

Alternative rejected: a longer expiry (a week, a month). Any expiry reproduces the bug for a desktop app closed longer than it.

### Canonical paths for folders that no longer exist
`canonicalPath(path)` resolves the deepest existing ancestor to its real path and appends the rest, so a removed `<link>/repo/branch` and a listed `<real>/repo/branch` compare equal. Records are stored with it, and the use case compares both sides with it (case-insensitively where the file system is), and checks "inside the last folder" with it too. `sameDirectory` keeps its behaviour, because changing it would change every other caller's comparison of paths that don't exist.

### An unreadable repository folder is unknown
`checkoutsIn` returns the listed checkouts and the repository folders it couldn't list. A recorded checkout inside one of those is neither gone nor forgotten: it stays in the state, untouched, until the folder can be read again. An unreadable root folder already skips the whole check.

### The loop stays in `AppShell` (out of scope)
Moving the loop into `AppContainer` would need an application-wide scope with its own cancellation, a signal back to the board to refresh the shown lists (which live in the composable), and room in `AppContainer.kt`, which is two lines under its cap. The machine resources and the catalog watch run the same way from `AppShell`, so it isn't a regression of this release; it's left for a later change, together with surfacing the watch's failures beyond the diagnostics log.

### Code placement
The preference port and adapter live in new files; the checkbox in a new `HerdrAppViews.kt`. `AppContainer.kt` only gets the argument that builds `HerdrAppPreferences`. No `ArchitectureExceptions.kt` entry, no kover exclusion, no detekt change. The new `Settings` field has a default, like its neighbours, so it adds no generated deserializer branch.

## Risks / Trade-offs

- [The setting is off after upgrading] → 1.3.0 isn't released yet, so nobody relied on the deletion; the docs and the release notes say how to turn it on.
- [A check that runs between the folder's removal and the record] → Pre-existing, a window of milliseconds against a 15-second interval; with the setting off it deletes nothing.
- [A checkout whose repository folder stays unreadable stays in the state] → It's acted on once the folder can be read; nothing is deleted meanwhile.
