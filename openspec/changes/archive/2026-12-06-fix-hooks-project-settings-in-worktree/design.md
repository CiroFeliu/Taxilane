# Design

## Context

`TaxilaneCli` builds the project settings path with `ClaudeCodeHooks.projectSettingsPath(engine.resolveRepository(workingDirectory))` in `hooksSettingsPath` (install/uninstall), `hooksStatus` and `sessionStartHookInstalled` (guide status warning). `ResolveRepositoryUseCase` returns the main worktree (it follows `--git-common-dir`), which is right for finding the project's config but wrong for a file that lives in each working tree. The CLI already has `worktreeTopLevel(directory)`, which runs `git rev-parse --show-toplevel` and throws `WorktreeError.RepositoryNotFound` outside a working tree.

## Goals / Non-Goals

**Goals:**
- Status, install and uninstall with `--project` act on the settings file of the working tree the command runs in.

**Non-Goals:**
- The legacy leftovers detection/migration, which also resolves the main checkout's settings. That code is being changed in #362, which should resolve the same working tree top level.
- `ClaudeCodeHooks.projectSettingsPath` itself, which only joins a path.

## Decisions

- **Use `worktreeTopLevel` instead of `resolveRepository` for the project settings path.** It is the working tree Claude Code reads, it handles subfolders, and it is already used by other per-worktree commands. Alternative discarded: a new core use case for the top level; the CLI helper already exists and nothing outside the CLI needs it.
- **Move the guide's project `AGENTS.md` to the working tree too.** The "rules twice" warning compares the project hook with the project `AGENTS.md`; with the hook per working tree and the `AGENTS.md` from the main checkout, a worktree on another branch would get a false warning or miss a real one. `AGENTS.md`, like `.claude/settings.json`, is a tracked file Claude Code reads from the working tree the session runs in. Alternative discarded: keep the guide on the main checkout and check the hook there too, which would bring back the same bug for the warning.
- **Keep the failure modes.** `hooks status` and the guide warning swallow the failure (`runCatching`) and omit the project scope outside a repository, as they did with `getOrNull()`; `--project` throws `RepositoryNotFound`, as `getOrThrow()` did. In a bare repository's own folder, or inside a `.git` folder, `--show-toplevel` fails, so there is still no project scope; `--project` now reports `RepositoryNotFound` there instead of `BareRepositoryNotSupported`, which is accepted since neither place has a working tree to write to. A linked worktree of a bare repository is a working tree with its own `.claude/settings.json`, so it now gets a project scope, where `resolveRepository` used to refuse it.

## Risks / Trade-offs

- A user who installed project hooks in the main checkout and runs `hooks status` from a worktree whose `.claude/settings.json` isn't tracked now sees `missing`. That is the truth for sessions in that worktree.
