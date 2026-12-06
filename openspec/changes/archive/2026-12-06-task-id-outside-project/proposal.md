# Proposal

Issue: #361 (https://github.com/CiroFeliu/Taxilane/issues/361)

## Why

A task id only resolves to a worktree when the repository is a project of the app with a worktrees folder. In a repository that isn't registered, `taxilane open`, `base`, `overlap` and `remove` with a task id fail with "worktree not found" right after `taxilane new TASK-123 --worktrees-root <dir>` created the worktree, because that folder is stored nowhere. Worktrees made by other tools (`claude --worktree`, Taxilane's own Claude Code hook in an unregistered repository) can't be reached by their task id either.

## What Changes

- A task id also resolves to the one linked worktree whose folder is named after it (the task id normalized as `taxilane new` names folders), wherever that folder is, when no worktree sits at the expected path in the project's worktrees folder.
- This works with or without a registered project, so the worktree `new --worktrees-root` created and those made by other tools resolve by their task id.
- When several linked worktrees have that folder name, the command fails listing them, as it already does for an ambiguous branch.
- The main worktree is never matched by its folder name.

## Capabilities

### New Capabilities

### Modified Capabilities
- `command-line-tool`: adds a requirement on how a task id given to `open`, `base`, `overlap` and `remove` resolves to a worktree, covering repositories that aren't projects of the app and worktrees made by other tools.

## Impact

- `core`: `ResolveWorktreeTarget.kt` (task-id lookup) and its test.
- `cli`: no code change expected; the commands already share the resolver. An end-to-end test covers `new --worktrees-root` followed by a command with the task id in an unregistered repository.
- Docs: `docs/architecture/domain.md` (and `.es.md`) sentence on the target errors, if it needs the new matching rule.
- No stored data, no new configuration.
