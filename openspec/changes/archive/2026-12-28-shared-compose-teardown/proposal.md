# Proposal

Issue: #558.

## Why

Removing a worktree takes down every Compose project named after it or recorded for it, without checking who else uses that project. Two repositories whose folders and worktrees have the same names share a project name, and a fixed `COMPOSE_PROJECT_NAME` in `env` makes every worktree of a repository share one project. In both cases `taxilane remove`, `taxilane clean --down-compose-projects`, Claude Code's `WorktreeRemove` hook and the desktop app's Remove can stop containers someone else is using, and with `--compose-volumes` delete their data.

## What Changes

- A removal keeps a Compose project that another existing worktree of the repository uses, or that another repository recorded, with its containers, networks, images and volumes.
- The command line says which projects it kept and why, in the text output and in the JSON of `remove` and `clean` (`composeProjectsKept`).
- The registry of project names remembers every worktree that uses a project, not only the last one that recorded it. The file's format doesn't change.
- A removed worktree's use of a kept project is forgotten, so the project is taken down when its last user is removed.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `docker-compose-provider`: a new requirement to keep a project that is still used elsewhere, and the registry requirement now holds several worktrees per project.
- `command-line-tool`: a new requirement to say which projects a removal kept.

## Impact

- `core`: `WorktreeComposeTeardown`, `ComposeProjectRegistry` and its JSON adapter and fake, `ComposeDownReport`.
- `cli`: the teardown's text and the JSON of `remove` and `clean`.
- Documentation in `docs/`, English and Spanish. No new dependencies.
