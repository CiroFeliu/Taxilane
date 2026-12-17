## Context

`taxilane status` reads one repository: it resolves the repository of the working directory, lists its worktrees and, in parallel, reads their Git status, the running agents, origins, bases, and machine-wide state (desktop turn, build turn, physical devices, custom pools). See proposal.md for why a client needs every project at once.

#433 (`feature/status-path`, not yet in `develop`) moves that body out of `TaxilaneCli.kt` into `StatusCommand.kt`, with a read that takes a directory and returns the data, separate from printing. This change builds on that read. #436 (`fix/status-slow`) speeds up the per-worktree status read in `core`; this change doesn't touch it.

The project catalog (`~/.taxilane/projects.json`) is read through `ProjectRepository.list()`, which `taxilane project list` already uses. `configFor` already prefers a registered project's `ProjectConfig` (main branch, worktrees root) over a bare one.

`TaxilaneCli.kt` is at its length cap, so the new command can only add a dispatch line there.

## Goals / Non-Goals

**Goals:**
- One process start reads every registered project, with output a `status --json` parser can read per repository.
- Machine-wide reads happen once per run, not once per project.

**Non-Goals:**
- `--watch`: a long-running process that prints a line when a status changes (follow-up in the roadmap).
- Making each repository's read faster (#436).
- Reading repositories that aren't registered, or a list of paths given on the command line.
- Multirepo groups: `--all` reports the catalog's projects, which are repositories; `status` run in a multirepo folder keeps printing its groups.

## Decisions

**`--all` now, `--watch` later.** The issue offers either or both. `--all` meets every acceptance criterion and removes the per-repository start-up cost (0.4 s of the 1 s per run the issue measured), with a small change on top of #433. `--watch` needs a long-lived process: watching every repository's Git metadata, polling agent states that no file change announces (Herdr, Orca, Claude Code hooks), a line protocol for changes, and handling the client going away. The desktop app's auto-refresh does this inside the window, not in `core`, so it would be a separate, larger change. Discarded: both in this change, which doubles its size and risk before knowing whether `--all` plus #436 is already cheap enough for a client polling every ten seconds. The roadmap gets a `--watch` bullet to revisit with that measurement.

**One JSON document with a `projects` array.** Each element is the object `status --json` prints for that repository (`repository`, `mainBranch`, `worktrees`, built by the same `statusJson`), plus `name`, `id` and `error`. A client already parsing `status --json` iterates `projects` and reuses its parser. Discarded: one JSON line per project (NDJSON), which streams but is the only `--json` output in the CLI that isn't a single document, and a top-level array, which can't gain fields later.

**A broken project is an element with `error`, not a failed command.** A registered folder that was deleted or is no longer a repository is common (the catalog outlives repositories) and shouldn't hide the others. Its element keeps the registered path in `repository`, `mainBranch: null`, `worktrees: []` and the reason in `error`, so every element has the same fields. The folder is checked before running Git in it, as #433 does for a path, so the reason names the folder. Exit code 0 unless the catalog itself can't be read, which fails like every other command.

**Machine-wide reads once.** The desktop turn, build turn, physical devices, Herdr and Herdr app roots and Orca's origins and ports don't depend on the repository. The read from #433 is split so those are read once per run and passed to each project's read, instead of reading them N times. Custom pools and agents stay per project: pools are keyed by repository and agent detection takes the project's worktrees.

**Projects read concurrently under the existing cap of Git processes.** Projects are read in parallel, and every project's worktree status reads share one semaphore of `MAX_CONCURRENT_STATUS_READS`, so `--all` never runs more Git processes at once than `status` does on one repository. Discarded: one project at a time, which makes total time the sum of every project's slowest worktree; and one semaphore per project, which multiplies the Git processes by the number of projects. Output keeps the catalog's order.

**The catalog's config is used as is.** Each project is read with its registered `ProjectConfig` (custom main branch, worktrees root), the same config `status` uses when run inside it, instead of resolving its folder through `git rev-parse` again.

**The command lives in `StatusAllCommand.kt`.** The parser gets an `--all` flag in `CliCommand.Status`; `TaxilaneCli` dispatches to the new file when it's set, adding one line. The text lines reuse `status`'s line function from `StatusCommand.kt`.

## Risks / Trade-offs

- [#433 isn't merged yet and this change needs its per-directory read] → Implementation starts after #433 lands in `develop`; this branch merges `develop` first. If #433's read ends up with a different shape, the split of machine-wide reads adapts to it, not the other way round.
- [#436 may change how worktree statuses are read or capped] → The shared semaphore wraps the per-worktree call this change gets from `StatusCommand.kt`; if #436 moves the cap into `core`, `--all` passes its own limit through that instead.
- [A slow or hung repository (network filesystem) delays the whole answer] → Same as `status` today for one repository; a per-project timeout is left out until a client reports it.
- [Text output for many projects is long] → It's meant for scripts and quick looks; clients use `--json`.
