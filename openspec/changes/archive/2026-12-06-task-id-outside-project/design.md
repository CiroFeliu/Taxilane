# Design

## Context

`findWorktreeTarget` (`core/.../usecase/ResolveWorktreeTarget.kt`) tries, in order, a path, a branch name, and a task id. The task-id step builds the expected folder with `config.worktreePathFor(normalizeTaskId(target))` and returns null when `config.worktreesRoot` is blank, which is always the case for a repository that isn't a project (`configFor` in `TaxilaneCli` builds a config with an empty worktrees folder). `taxilane new --worktrees-root` only overrides the folder for that one run. Every CLI command taking a target (`open`, `base`, `overlap`, `remove`, Orca board commands) goes through this function.

## Goals / Non-Goals

**Goals:**
- Resolve a task id in an unregistered repository and to worktrees made by other tools, with no stored state.

**Non-Goals:**
- Remembering `--worktrees-root` for later commands (`new` still needs it each time in an unregistered repository).
- Changing `status`'s `origin=other` label for those worktrees.
- Case-insensitive matching of folder names.

## Decisions

- **Match by folder name instead of remembering `--worktrees-root`.** After the exact lookup in the worktrees folder, the resolver falls back to the linked worktrees whose last path segment equals the task id's folder name (`normalizeTaskId(target).replace("/", "-")`, the same name `worktreePathFor` gives). Git already lists every worktree, so the folder name is enough and covers worktrees made by `claude --worktree`, by Taxilane's Claude Code hook (`.claude/worktrees/<name>`) and by any other tool. Alternative discarded: storing the folder per repository in `~/.taxilane` when `new --worktrees-root` runs; it adds a machine data file and a way to go stale, and still wouldn't find worktrees made by other tools.
- **Exact folder first, then the name.** A registered project keeps its current behaviour; the fallback only runs when nothing sits at the expected path, so a same-named worktree elsewhere can't shadow or make ambiguous the one Taxilane made.
- **Ambiguity is an error.** Several matches by name raise `AmbiguousWorktreeTarget` with their paths, reusing the existing `unique` helper; no guessing.
- **Live worktrees before prunable ones.** Among the worktrees named after the task id, those whose folder still exists are tried first; a prunable entry is only a match when no live worktree has the name, so a stale entry left by a deleted Claude worktree doesn't make a live one ambiguous.
- **One folder-naming rule.** `worktreeFolderName` in `ProjectConfig.kt` names a task id's folder for both `worktreePathFor` and the resolver, so `new` and the lookup can't drift apart.
- **`remove` uses the same fallback.** The issue asks for every target command, `remove` included, to reach worktrees made by other tools; `remove` still refuses a worktree with changes, a locked one or one with a running agent unless `--force` is given, and the user guide names the fallback.
- **Path segments split on both separators** so a Windows path (`C:\...\TASK-123`) yields the same name.

## Risks / Trade-offs

- [A task id equal to some unrelated worktree's folder name now resolves to it] → It still has to be the only linked worktree with that name, and path and branch matches keep priority; the command names the path it acted on.
- [`remove TASK-1 --force` after Taxilane's own worktree is gone can now remove a same-named worktree made by another tool, where it used to fail with "not found"] → Accepted: the issue asks for it; without `--force` changes, locks and running agents still stop it.
- [Case differences on case-insensitive file systems don't match] → Same as today's exact lookup; out of scope.
