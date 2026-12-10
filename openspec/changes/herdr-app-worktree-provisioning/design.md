# Design

## Context

- Herdr TUI provisions through its plugin: `worktree.created`/`worktree.removed` run `taxilane hook herdr`, which calls the CLI's `provisionWorktreeAt` and `deleteMergedBranchOfRemovedWorktree` (`TaxilaneCli.kt`).
- The Herdr app has no event for "worktree created" outside mods, and mods only run docked in a personal layout (`herdr-app-runner`'s design, "The Taxilane mod is left out").
- The app's "New worktree" puts checkouts at `<worktrees.directory>/<repo>/<branch>` (slashes become dashes); the setting lives in `$HERDR_APP_HOME/settings.json` (default `~/.config/herdr-app`), default `~/.herdr/worktrees`, and the app doesn't read the TUI's `config.toml`. By default both write to the same folder.
- The desktop app only refreshes the worktree lists of the projects shown, so the list refresh can't be the trigger.
- `classifyOrigin` (`core/.../usecase/WorktreeOverview.kt`) already takes Herdr's folder and Orca's origins; `ProjectWorktrees` holds `herdrWorktreesRoot` for the panes.

## Goals / Non-Goals

**Goals:**
- Same outcome as Herdr TUI's hook for the app's checkouts: provisioned on creation, merged branch deleted on removal, without the user installing anything in the app.
- Never provision twice, never delete a branch the user kept when removing from Taxilane.

**Non-Goals:**
- Provisioning without Taxilane's desktop app running (the CLI has no long-lived process).
- Remote machines' checkouts; a notification for checkouts outside the project's worktrees folder (the TUI hook shows one through Herdr; the app offers no equivalent command).

## Decisions

### The desktop app watches the folder; no personal layout
A `HerdrAppWorktreeWatch` in the desktop app runs a core use case, `SyncHerdrAppWorktreesUseCase`, on the unfocused check cadence (15 s balanced, 60 s light) whatever window is shown, only when the Herdr app is detected. Each run lists `<folder>/*/*` directories with a `.git` file (two directory listings through `FileManager`), so it costs no Git or `herdr-app` call when nothing changed.

Alternative rejected: documenting a personal layout (`layout.clone`) with the Taxilane mod. It needs the user to clone a layout, install a mod and keep both in step with Herdr's updates; a layout reset silently stops provisioning, which is the failure that dropped the mod. Watching from Taxilane needs nothing in the app; its cost is that it only works while Taxilane's desktop app runs, which the persisted state below softens.

Alternative rejected: reacting in `ProjectWorktrees.refresh`. It only runs for shown projects and on focus.

### What was seen is persisted
`~/.taxilane/herdr-app-worktrees.json`, a `VersionedJsonFile` (the versioned machine file every new `~/.taxilane` file uses), keeps `{folder, checkouts: [{path, branch, repository}], removedByTaxilane: [{path, at}]}`. Each run compares the listing with `checkouts`:
- No file yet, or the app's folder changed: record the listing, act on nothing (first start must not re-provision old checkouts nor run their post-creation commands again).
- New path: resolve its repository (`git rev-parse --path-format=absolute --git-common-dir`), find the project whose base repository matches, provision unless marked (next decision), then record it. A path whose repository has no project is recorded and left alone.
- Gone path: unless it is in `removedByTaxilane`, delete its recorded branch with `DeleteMergedBranchUseCase.outcome`; drop it from `checkouts`.

A checkout is only acted on after two consecutive runs saw it, so a checkout `git worktree add` is still writing, or one Herdr TUI's hook is provisioning, isn't touched mid-way.

### A provisioning marker in the worktree's Git admin folder
The shared provisioning step (`WorktreeCreation.kt`, used by `taxilane new`, `taxilane provision`, every hook and the desktop app) writes `taxilane-provisioned` in the worktree's Git admin folder (`.git/worktrees/<name>/`), next to the existing provisioning record, before copying. The watch skips marked checkouts. This covers Herdr TUI checkouts in the shared default folder without telling the two Herdrs apart, and the marker disappears with the worktree. The legacy-name logic of `NioProvisioningRecordStore` isn't needed: the file is new.

### Removals by Taxilane are recorded
The removal engine's final step (`WorktreeFolderRemoval.kt`, shared by the desktop app, `taxilane remove`, `taxilane clean` and Claude Code's removal) appends the removed path to `removedByTaxilane` when it is inside the Herdr app's folder; the watch prunes entries older than a day. Alternative rejected: an in-memory list in the desktop app, which misses removals by the CLI in another process.

### Origin "Herdr app"
`WorktreeOrigin.HERDR_APP` goes after `HERDR`. `classifyOrigin` gains `herdrAppWorktreesRoot` and `preferHerdrApp: Boolean`: inside both folders → `HERDR_APP` when `preferHerdrApp`, else `HERDR`; inside only the app's → `HERDR_APP`. Callers pass `preferHerdrApp = runnerInUse == HERDR_APP`. Labels: "Herdr app"/"App de Herdr" in the panes, `herdr-app` in `taxilane status` and its JSON. A `HerdrAppConfigSource` port with a `HerdrAppSettingsFile` adapter reads the folder, as `HerdrConfigSource`/`HerdrConfigFile` do for the TUI.

### `opened` for the multirepo agent
`multirepoAgentOpenJson` emits `opened` for `HERDR` and `HERDR_APP`: both runners' outcomes are opened, started-agent or focused, and `opened` means "not only focused" for both. Orca keeps omitting it.

### Code placement and caps
The use case, its state store and the config reader live in new files. `TaxilaneCli.kt`, `AppContainer.kt` and `ProjectWorktrees.kt` are at their length caps, so each gets at most dispatch lines and code is moved out of them in this change if they no longer fit. No `ArchitectureExceptions.kt` entry and no kover exclusion is planned.

## Risks / Trade-offs

- [Only while the desktop app runs] → The persisted state handles what happened while it was closed at the next start; `taxilane provision` and the detail's "Provision" stay available.
- [A checkout made by the app before the first start is never provisioned automatically] → Intentional, to avoid re-running post-creation commands on old checkouts; the detail's Provisioning section shows what's missing.
- [A user's own `git worktree remove` of an app checkout counts as the app removing it] → Same outcome as Herdr TUI's removal: only a merged branch is deleted, which is the main branch's content already.
- [The marker is written before provisioning finishes] → A failed provisioning isn't retried by the watch; the failure goes to the diagnostics log and the detail shows the drift.
- [Both Herdrs sharing the folder makes the origin depend on the runner in use] → The folder can't tell them apart; the runner in use is the best guess and Settings changes it.
