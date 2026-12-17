## Why

A tool that shows every project on the machine has to start `taxilane status --json` once per registered repository, and each start costs about 0.4 s of CPU before any work. With 7 projects polled every ten seconds that is around half a core; with 30 it is more than a whole one.

Issue: #432

## What Changes

- `taxilane status --all` reads every project registered in the catalog in one process and prints, per project, its name, repository and the same worktree lines as `taxilane status`.
- `taxilane status --all --json` prints one JSON document with a `projects` array; each element has the project's `name`, `id` and the exact fields of `status --json` (`repository`, `mainBranch`, `worktrees`), so a parser of `status --json` reads each element unchanged.
- A registered project whose repository can't be read (folder gone, not a Git repository) doesn't fail the command: it appears with an `error` and the others are still read. The exit code is 0 as long as the catalog itself is readable.
- `--all` works from any directory, also outside a Git repository, and with no projects registered it prints nothing (text says so) and `{"projects":[]}`.
- `--all` together with a path (#433) is a usage error with exit code 2.
- `taxilane help status`, `docs/guide/cli.md` and its Spanish translation document `--all` and its JSON.
- `taxilane status --watch --json [--all | <path>]` keeps running and prints one JSON line per repository: first every repository's current status, then a new line for a repository whenever its document changes. Without `--all` each line is the `status --json` document; with `--all` each line is one element of `status --all --json`. It checks every `--interval <seconds>` (5 by default), re-reads a repository's worktree statuses only when its Git metadata changed or once a minute, and re-reads running agents and the machine-wide state on every check.
- `--watch` without `--json` is a usage error with exit code 2. The watch ends with exit code 0 when it's interrupted or its standard output is closed.

## Capabilities

### New Capabilities

### Modified Capabilities
- `command-line-tool`: `taxilane status` gains `--all` to report every registered project in one process, as text or JSON, and `--watch` to keep running and print a JSON line when a repository's status changes.

## Impact

- `cli`: the `status` parser and `CliCommand.Status` (`all`, `watch` and `interval`), a command that lists the catalog and calls the per-directory status read introduced by #433 once per project, sharing the machine-wide reads, a JSON builder that wraps `statusJson` per project, and a watch loop that reuses the desktop app's Git metadata fingerprint (`ReadGitMetadataFingerprintUseCase`, already in `core`) to decide what to re-read.
- `docs/guide/cli.md`, `docs/guide/cli.es.md`, `CliHelp.kt`.
- Depends on #433 (`feature/status-path`) being in `develop` first; no change in `core` or the desktop app.
