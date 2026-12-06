# Design

## Context

`TaxilaneCli` builds the project settings path with `ClaudeCodeHooks.projectSettingsPath(engine.resolveRepository(workingDirectory))` in `hooksSettingsPath` (install/uninstall), `hooksStatus` and `sessionStartHookInstalled` (guide status warning). `ResolveRepositoryUseCase` returns the main worktree (it follows `--git-common-dir`), which is right for finding the project's config but wrong for a file that lives in each working tree. The CLI already has `worktreeTopLevel(directory)`, which runs `git rev-parse --show-toplevel` and throws `WorktreeError.RepositoryNotFound` outside a working tree.

## Goals / Non-Goals

**Goals:**
- Status, install and uninstall with `--project` act on the settings file of the working tree the command runs in.

**Non-Goals:**
- The guide block's `--project` target (`AGENTS.md`) and the legacy leftovers detection/migration, which also resolve the main checkout. The legacy code is being changed in #362; the guide target is a separate follow-up if wanted.
- `ClaudeCodeHooks.projectSettingsPath` itself, which only joins a path.

## Decisions

- **Use `worktreeTopLevel` instead of `resolveRepository` for the project settings path.** It is the working tree Claude Code reads, it handles subfolders, and it is already used by other per-worktree commands. Alternative discarded: a new core use case for the top level; the CLI helper already exists and nothing outside the CLI needs it.
- **Keep the failure modes.** `hooks status` and the guide warning swallow the failure (`runCatching`) and omit the project scope outside a repository, as they did with `getOrNull()`; `--project` throws `RepositoryNotFound`, as `getOrThrow()` did. Bare repositories had no project scope before (`BareRepositoryNotSupported`) and still have none (`--show-toplevel` fails there).

## Risks / Trade-offs

- A user who installed project hooks in the main checkout and runs `hooks status` from a worktree whose `.claude/settings.json` isn't tracked now sees `missing`. That is the truth for sessions in that worktree.
