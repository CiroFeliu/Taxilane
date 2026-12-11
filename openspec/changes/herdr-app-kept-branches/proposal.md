# Proposal

## Why

The desktop app watches the Herdr app's worktrees folder as soon as the app is installed, and a checkout that disappears without a matching record of a removal by Taxilane gets its merged branch deleted. That match fails in three cases, so a branch the user chose to keep can be deleted:

- removal records expire after a day, and the watch only runs while the desktop app is open: removing an app checkout with `taxilane worktree remove` while keeping its branch, then opening the desktop app more than a day later, deletes the branch;
- the record of a removed folder is compared as text, while the listed checkouts come from the folder's real path, so a worktrees folder reached through a symlink never matches;
- a repository folder inside the worktrees folder that can't be listed reads as empty, so all its checkouts look removed.

No commits are lost (only merged branches are deleted), but the branch the user kept is. Deleting branches the user didn't remove through Taxilane is also a behaviour nobody turned on: Herdr in the terminal needs its plugin installed by hand, while the Herdr app's watch starts on its own.

## What Changes

- A removal by Taxilane is recorded with its canonical path and kept until a check of the app's folder uses it; only removals inside the folder the watch last saw are recorded, so the file doesn't grow for users who never open the desktop app.
- Records and checkouts are compared by canonical path, also when the folder no longer exists.
- A repository folder that can't be listed counts as unknown: its checkouts are neither treated as removed nor forgotten.
- A new setting, **Delete merged branches of worktrees removed in the Herdr app** (Settings → Tools, shown when the Herdr app is installed, saved as `herdrAppDeletesMergedBranches` in `~/.taxilane/settings.json`), off by default. While it's off, a checkout the app removes is only forgotten; provisioning the app's new checkouts doesn't change.
- Docs: the "Herdr app" section of `docs/agents.md` (+ `.es.md`) explains the setting.

Out of scope: moving the watch's loop out of `AppShell` into `AppContainer` (see `design.md`), and provisioning, which another change is reworking.

## Capabilities

### New Capabilities

### Modified Capabilities
- `herdr-app-integration`: deleting the merged branch of worktrees the app removes is opt-in, and removals by Taxilane are matched without expiry, by canonical path, and never through an unreadable folder.

## Impact

- `core`: `SyncHerdrAppWorktreesUseCase`, `recordTaxilaneRemoval`, a `canonicalPath` helper, a `HerdrAppPreferenceRepository` port with its settings adapter, `HerdrAppWorktreeActions.deletesMergedBranches`.
- `desktopApp`: a checkbox in Settings → Tools and its English and Spanish texts.
- No change to `taxilane hook herdr` (Herdr in the terminal) nor to the CLI's commands.
