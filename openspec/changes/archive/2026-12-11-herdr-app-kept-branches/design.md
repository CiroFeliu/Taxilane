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

### Removal records last until a check uses them, and are written before the removal
Records no longer expire. `recordTaxilaneRemoval` stores the canonical path, once, and only for a checkout the watch tracks (`state.checkouts`), the only ones a record can protect, so the file never holds more records than tracked checkouts, whether or not the desktop app is opened again. Each check keeps only the records that match a tracked checkout that is still listed (or unknown, below): a record that matched a gone checkout is used up.

The removal engine now records before running `git worktree remove` (`CloseHerdrAppSpacesUseCase.beforeRemoving`), so a check that runs between the folder going and the record being written can't see the checkout gone without a record. A removal that fails leaves a record behind while its checkout stays, which can only keep a branch, never delete one. (`code-review high` finding.)

Alternative rejected: a longer expiry (a week, a month). Any expiry reproduces the bug for a desktop app closed longer than it.

### Canonical paths for folders that no longer exist
`canonicalPath(path)` resolves the deepest existing ancestor to its real path and appends the rest, so a removed `<link>/repo/branch` and a listed `<real>/repo/branch` compare equal. Records are stored with it, and the use case compares both sides through `canonicalKey` (lower-cased where the file system ignores case), each path resolved once per check. A path Java can't resolve falls back to its text, so a check never fails halfway after deleting branches. `sameDirectory` keeps its behaviour, because changing it would change every other caller's comparison of paths that don't exist.

### An unreadable repository folder is unknown
`checkoutsIn` returns the listed checkouts and the repository folders it couldn't list. A recorded checkout inside one of those is neither gone nor forgotten: it stays in the state, untouched, until the folder can be read again. An unreadable root folder already skips the whole check.

### The loop stays in `AppShell` (out of scope)
Moving the loop into `AppContainer` would need an application-wide scope with its own cancellation, a signal back to the board to refresh the shown lists (which live in the composable), and room in `AppContainer.kt`, which is two lines under its cap. The machine resources and the catalog watch run the same way from `AppShell`, so it isn't a regression of this release; it's left for a later change, together with surfacing the watch's failures beyond the diagnostics log.

### Code placement
The preference port and adapter live in new files; the checkbox in a new `HerdrAppViews.kt`. `AppContainer.kt` only gets the argument that builds `HerdrAppPreferences`. No `ArchitectureExceptions.kt` entry, no kover exclusion, no detekt change. The new `Settings` field has a default, like its neighbours, so it adds no generated deserializer branch.

## Risks / Trade-offs

- [The setting is off after upgrading] → 1.3.0 isn't released yet, so nobody relied on the deletion; the docs and the release notes say how to turn it on.
- [A record that can't be written (unreadable or newer state file)] → Not reported, as before; with the setting on, that removal's merged branch can be deleted. Left for the change that surfaces the watch's failures.
- [A worktree recreated at the same path before a check] → The old record protects the new checkout, so its merged branch is kept: the safe direction.
- [The first check skips checkouts of a repository folder it can't read] → They're provisioned as new once readable. Provisioning is out of scope here.
- [`canonicalPath` reads the real file system, not `FileManager`] → `SameDirectory.kt` already does so for `sameDirectory`; moving path resolution behind the port is a separate refactor.
- [A checkout whose repository folder stays unreadable stays in the state] → It's acted on once the folder can be read; nothing is deleted meanwhile.
