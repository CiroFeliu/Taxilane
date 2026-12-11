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
A `HerdrAppWorktreeWatch` in the desktop app, started by `AppShell`, runs a core use case, `SyncHerdrAppWorktreesUseCase` (`engine.syncHerdrAppWorktrees`), on the unfocused check cadence (15 s balanced, 60 s light) whatever window is shown; the use case does nothing unless the Herdr app is installed. When something was provisioned or a branch deleted, the shown lists are refreshed. Failures and kept branches go to the diagnostics log under a new `DiagnosticKind.BACKGROUND_TASK`. Each run lists `<folder>/*/*` directories with a `.git` file (two directory listings through `FileManager`), so it costs no Git or `herdr-app` call when nothing changed.

Alternative rejected: documenting a personal layout (`layout.clone`) with the Taxilane mod. It needs the user to clone a layout, install a mod and keep both in step with Herdr's updates; a layout reset silently stops provisioning, which is the failure that dropped the mod. Watching from Taxilane needs nothing in the app; its cost is that it only works while Taxilane's desktop app runs, which the persisted state below softens.

Alternative rejected: reacting in `ProjectWorktrees.refresh`. It only runs for shown projects and on focus.

### What was seen is persisted
`~/.taxilane/herdr-app-worktrees.json`, a `VersionedJsonFile` (the versioned machine file every new `~/.taxilane` file uses), keeps `{folder, checkouts: [{path, branch, repository}], removedByTaxilane: [{path, at}]}`. Each run compares the listing with `checkouts`:
- No file yet, or the app's folder changed: record the listing, act on nothing (first start must not re-provision old checkouts nor run their post-creation commands again).
- New path: resolve its branch (`git symbolic-ref --short -q HEAD`) and repository (`ResolveRepositoryUseCase`), find the project whose base repository matches, provision with `RepositoryApproval.SKIP` unless marked (next decision), then record it. A failed provisioning is recorded too, so it isn't retried. A path whose repository has no project is recorded and left alone.
- Gone path: unless it is in `removedByTaxilane`, delete its recorded branch with `DeleteMergedBranchUseCase.outcome` when the branch still exists (`git show-ref --verify`); drop it from `checkouts`.

The Git and project reads live behind a `HerdrAppWorktreeActions` port, implemented by `HerdrAppWorktreeGitActions`, so the use case keeps six constructor parameters and is tested with a fake.

A checkout is only acted on after two consecutive runs saw it, so a checkout `git worktree add` is still writing, or one Herdr TUI's hook is provisioning, isn't touched mid-way.

### A provisioning marker in the worktree's Git admin folder
The shared provisioning step (`applyProvisionedFiles` in `WorktreeCreation.kt`, used by `taxilane new`, `taxilane provision`, every hook and the desktop app) writes `taxilane-provisioned` in the worktree's Git admin folder (`.git/worktrees/<name>/`), next to the existing provisioning record, before copying, through two new `ProvisioningRecordStore` methods with no-op defaults (`markProvisioned`, `isProvisioned`). A marker that can't be written doesn't stop provisioning. The watch skips marked checkouts. This covers Herdr TUI checkouts in the shared default folder without telling the two Herdrs apart, and the marker disappears with the worktree. The legacy-name logic of `NioProvisioningRecordStore` isn't needed: the file is new.

### Removals by Taxilane are recorded
Once the folder is gone, the removal engine (`WorktreeFolderRemoval.remove`, shared by the desktop app, `taxilane remove`, `taxilane clean` and Claude Code's removal) appends the path to `removedByTaxilane`, through `CloseHerdrAppSpacesUseCase.afterRemoving`, so a removal that fails is never recorded; which already reaches every removal path; its new `recordRemoval` constructor parameter has no default, so the use case defaults count doesn't grow. Recording every removal, not only those inside the app's folder, keeps the removal free of the app's settings; entries older than a day are dropped on each record and each check, and an entry is used up when the watch sees its checkout gone. A record that can't be written doesn't stop the removal. Alternative rejected: an in-memory list in the desktop app, which misses removals by the CLI in another process.

### Origin "Herdr app"
`WorktreeOrigin.HERDR_APP` goes after `HERDR`. `classifyOrigin` gains `herdrApp: HerdrAppFolder?` (`worktreesRoot`, `inUse`): inside both folders → `HERDR_APP` when `inUse`, else `HERDR`; inside only the app's → `HERDR_APP`. `taxilane status` passes `inUse = runnerInUse() == HERDR_APP`; the desktop app reads the folder with the list (`HerdrAppUseCases.folder`, held by `HerdrAppRemovals.folder`) with `inUse` from `ToolsPreferences.defaultRunner`. Labels: "Herdr app"/"App de Herdr" in the panes, `herdr-app` in `taxilane status` and its JSON. A `HerdrAppConfigSource` port with a `HerdrAppSettingsFile` adapter reads the folder, as `HerdrConfigSource`/`HerdrConfigFile` do for the TUI.

### `opened` for the multirepo agent
`multirepoAgentOpenJson` emits `opened` for `HERDR` and `HERDR_APP`: both runners' outcomes are opened, started-agent or focused, and `opened` means "not only focused" for both. Orca keeps omitting it.

### Code placement and caps
The use case, its state store, the config reader and the desktop wiring (`HerdrAppWiring.kt`) live in new files. To make room in the capped files: the provisioning labels moved from `TaxilaneCli.kt` to `ProvisionText.kt`, `OrcaUseCases` from `AppContainer.kt` to `OrcaUseCases.kt`, and the two pending-removal runner getters from `ProjectWorktrees.kt` to extension properties in `RunnerWorktreeState.kt`; `TaxilaneCli.kt` and `AppContainer.kt` have their caps lowered to their new lengths. No `ArchitectureExceptions.kt` entry and no kover exclusion. `HerdrAppWorktrees` and its two nested classes are `@Serializable` without default values, so they add no generated deserializer branch to `core`'s maximum.

## Review hardening

The watch must never act on a state it read only in part, so `code-review high` led to these rules:

- A root folder that can't be listed (an unmounted volume, missing permissions) skips the whole check instead of reading as "every checkout is gone".
- The root is resolved to its real path before listing, so the paths match the ones Git and Taxilane's removals record when the folder goes through a symlink.
- A checkout whose admin folder still holds Git's `locked` file with `initializing` waits for the next check, because `git worktree add` writes the `.git` file before the tracked files.
- A failure on one checkout (describing it, reading its marker, checking its branch) is reported for that checkout and the rest of the check still runs and saves its state; a checkout that couldn't be described stays pending and is tried again.
- A `settings.json` that exists but can't be parsed gives no folder, so the check is skipped instead of resetting the baseline to the default folder and back.
- The app's folder is only read, by the CLI and the desktop app, when the Herdr app is installed.
- The desktop log gets each message once until it changes or clears, so a lasting failure doesn't flood the diagnostics.

## Handoff note

- Planning and implementation are committed on `feature/herdr-app-worktree-provisioning`, base `develop`; `test koverVerify detekt detektBaselineCheck` and the ratchet pass after the `code-review high` fixes, and the change is archived with its specs synced and the roadmap updated.
- Pending for the maintainer: create and remove a worktree with the Herdr app's "New worktree" and "Remove worktree" while the desktop app runs, which needs writes in the real app.

## Risks / Trade-offs

- [Only while the desktop app runs] → The persisted state handles what happened while it was closed at the next start; `taxilane provision` and the detail's "Provision" stay available.
- [A checkout made by the app before the first start is never provisioned automatically] → Intentional, to avoid re-running post-creation commands on old checkouts; the detail's Provisioning section shows what's missing.
- [A user's own `git worktree remove` of an app checkout counts as the app removing it] → Same outcome as Herdr TUI's removal: only a merged branch is deleted, which is the main branch's content already.
- [The marker is written before provisioning finishes] → A failed provisioning isn't retried by the watch; the failure goes to the diagnostics log and the detail shows the drift.
- [Both Herdrs sharing the folder makes the origin depend on the runner in use] → The folder can't tell them apart; the runner in use is the best guess and Settings changes it.
