# Proposal

## Why

Worktrees made with the Herdr app's own "New worktree" get none of the project's files, ports or environment, and the app's "Remove worktree" leaves their merged branches behind. Herdr TUI covers both through Taxilane's plugin (`taxilane hook herdr`), but the app only runs mods docked in a personal layout, so the mod planned in `herdr-app-runner` never ran. Taxilane also labels the app's checkouts as "Herdr" or "other location", so the app isn't a first-class runner yet.

## What Changes

- Taxilane's desktop app watches the Herdr app's worktrees folder (`worktrees.directory` in the app's `settings.json`, default `~/.herdr/worktrees`) while it runs and the Herdr app is installed:
  - a checkout that appears there, of a repository with a Taxilane project, is provisioned as `taxilane provision` does, skipping the post-creation commands of a repository that isn't approved, unless Taxilane already provisioned it (Herdr TUI's hook, `taxilane new`, `taxilane provision`);
  - a checkout that disappears, not removed by Taxilane, gets its branch deleted only when it is merged into the project's main branch, as `taxilane hook herdr` does for Herdr's `worktree.removed`;
  - what it saw is kept between runs, so checkouts made or removed while Taxilane was closed are handled at the next start, and the first start ever only records what's there.
- A new origin, **Herdr app**: a worktree inside the app's worktrees folder shows "Herdr app" in its row and detail, and `origin=herdr-app` in `taxilane status` (and `"herdr-app"` in `--json`). When the app and Herdr TUI share the folder, the origin follows the runner in use between the two.
- `taxilane open --herdr-app` in a multirepo folder reports `opened` (true unless the agent was only focused) for the multirepo agent, as `--herdr` does.
- Docs: the "Herdr app" section of `docs/agents.md` (+ `.es.md`) explains provisioning and branch deletion; the roadmap drops the item.

Out of scope: the Taxilane mod or a personal layout (discarded, see `design.md`), provisioning from the command line without the desktop app, worktrees on the app's remote machines, and a notification for checkouts outside the project's worktrees folder.

## Capabilities

### New Capabilities

### Modified Capabilities
- `herdr-app-integration`: provisioning the checkouts the app creates, deleting the merged branch of those it removes, and the multirepo agent's `opened` field.
- `worktree-overview`: the "Herdr app" origin.
- `command-line-tool`: `taxilane status` shows `origin=herdr-app`.

## Impact

- `core`: `WorktreeOrigin.HERDR_APP` and `classifyOrigin` taking the app's folder; a reader of the app's `settings.json`; a use case that compares the app's folder with what was seen and provisions or deletes branches; a marker in the worktree's Git admin folder written by every provisioning; a machine-state record of what the watcher saw and of the worktrees Taxilane removed.
- `cli`: `status` origin label, `MultirepoJson.kt` `opened` for Herdr app.
- `desktopApp`: a watch started with the app, the origin label in English and Spanish, the list and detail panes passing the app's folder.
- No new external dependency; no `herdr-app`/`hc` command is run by the watch.
