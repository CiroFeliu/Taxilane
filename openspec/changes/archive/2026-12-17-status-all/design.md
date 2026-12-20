## Context

`taxilane status` reads one repository: it resolves the repository of the working directory, lists its worktrees and, in parallel, reads their Git status, the running agents, origins, bases, and machine-wide state (desktop turn, build turn, physical devices, custom pools). See proposal.md for why a client needs every project at once.

#433 (`feature/status-path`, not yet in `develop`) moves that body out of `TaxilaneCli.kt` into `StatusCommand.kt`, with a read that takes a directory and returns the data, separate from printing. This change builds on that read. #436 (`fix/status-slow`) speeds up the per-worktree status read in `core`; this change doesn't touch it.

The project catalog (`~/.taxilane/projects.json`) is read through `ProjectRepository.list()`, which `taxilane project list` already uses. `configFor` already prefers a registered project's `ProjectConfig` (main branch, worktrees root) over a bare one.

`TaxilaneCli.kt` is at its length cap, so the new command can only add a dispatch line there.

## Goals / Non-Goals

**Goals:**
- One process start reads every registered project, with output a `status --json` parser can read per repository.
- Machine-wide reads happen once per run (once per check with `--watch`), not once per project.
- `--watch` re-reads only what can have changed, so a client stops paying a full read every ten seconds.

**Non-Goals:**
- Filesystem watchers (FSEvents, inotify) for `--watch`: it polls cheap fingerprints, as the desktop app does.
- `--watch` in text, or picking up projects registered or removed while it runs (restart it).
- Making each repository's read faster (#436).
- Reading repositories that aren't registered, or a list of paths given on the command line.
- Multirepo groups: `--all` reports the catalog's projects, which are repositories; `status` run in a multirepo folder keeps printing its groups.

## Decisions

**`--all` and `--watch`, both in this change.** The issue offers either or both. `--all` removes the per-repository start-up cost (0.4 s of the 1 s per run the issue measured); `--watch` removes the rest for a client that polls, since it re-reads a repository only when something can have changed. Both share the per-repository read, the machine-wide reads and the JSON, so doing them together costs one design. Discarded: `--all` first and `--watch` as a follow-up, which Ciro chose against when approving the plan.

**One JSON document with a `projects` array.** Each element is the object `status --json` prints for that repository (`repository`, `mainBranch`, `worktrees`, built by the same `statusJson`), plus `name`, `id` and `error`. A client already parsing `status --json` iterates `projects` and reuses its parser. Discarded: one JSON line per project (NDJSON), which streams but is the only `--json` output in the CLI that isn't a single document, and a top-level array, which can't gain fields later.

**A broken project is an element with `error`, not a failed command.** A registered folder that was deleted or is no longer a repository is common (the catalog outlives repositories) and shouldn't hide the others. Its element keeps the registered path in `repository`, `mainBranch: null`, `worktrees: []` and the reason in `error`, so every element has the same fields. The folder is checked before running Git in it, as #433 does for a path, so the reason names the folder. Exit code 0 unless the catalog itself can't be read, which fails like every other command.

**Machine-wide reads once.** The desktop turn, build turn, physical devices, Herdr and Herdr app roots and Orca's origins and ports don't depend on the repository. The read from #433 is split so those are read once per run and passed to each project's read, instead of reading them N times. Custom pools and agents stay per project: pools are keyed by repository and agent detection takes the project's worktrees.

**Projects read concurrently under the existing cap of Git processes.** Projects are read in parallel, and every project's worktree status reads share one semaphore of `MAX_CONCURRENT_STATUS_READS`, so `--all` never runs more Git processes at once than `status` does on one repository. The per-project reads (`git worktree list`, the main branch and the recorded bases) take a permit of the same semaphore, so 30 projects don't start 30 listings at once. Discarded: one project at a time, which makes total time the sum of every project's slowest worktree; and one semaphore per project, which multiplies the Git processes by the number of projects. Output keeps the catalog's order.

**The catalog's config is used as is.** Each project is read with its registered `ProjectConfig` (custom main branch, worktrees root), the same config `status` uses when run inside it, instead of resolving its folder through `git rev-parse` again.

**`--watch` polls fingerprints, not the filesystem.** Each check (every `--interval`, 5 s by default) reads every repository's Git metadata fingerprint with `ReadGitMetadataFingerprintUseCase` (modification stamps of `HEAD`, `index`, `packed-refs`, `FETCH_HEAD`, `refs`, `worktrees`: the same set the desktop app's auto-refresh watches), detects running agents once for every repository, and reads the machine-wide state. A repository's worktree list and statuses, the costly part, are re-read only when its fingerprint changed or a minute passed since its last full read; otherwise its last worktree statuses are reused with the fresh agents and machine state. An empty or unreadable fingerprint (a repository whose `.git` is a file, as with `--separate-git-dir`, or a folder that is gone) never counts as fresh, so those repositories are read on every check instead of waiting a minute. Discarded: native filesystem watchers, which differ per system, miss events on network filesystems and still can't see agent states, which no file announces; and re-reading everything every check, which is what the client does today.

**A line is printed only when the document changed.** The watch keeps, per repository, the last line it printed and compares the new compact JSON with it, so a check that finds nothing new prints nothing, whatever was re-read. The first check prints every repository. Discarded: printing a diff or an event (`worktreeAdded`…), which would be a second schema for clients to learn; the whole document per repository keeps the issue's criterion that existing parsers work.

**The minute-long full read catches what Git's metadata doesn't.** Editing a file without staging it changes no watched metadata, so `uncommittedChanges` would never update; a full re-read per repository every minute bounds that delay. Discarded: running `git status` on every worktree every check, which is the cost the watch exists to avoid.

**Ending the watch.** The loop runs until the coroutine is cancelled (SIGINT/SIGTERM through the JVM's shutdown, which ends with the interrupted exit code as every command does) or writing a line fails because the reader closed the pipe, which ends with exit code 0. A closed pipe can only be noticed by writing, so the watch notices it at the next line it has to print. Discarded: a heartbeat line, which every client would have to skip; and watching the parent process, which the native launcher sits between. Output is flushed after each line, since clients read it as a stream. Time and the interval are injected (a clock and a delay function), so tests run checks without waiting.

**The commands live in files of their own.** The parser gets `all`, `watch` and `interval` in `CliCommand.Status`; `TaxilaneCli` dispatches to `StatusAllCommand.kt` or `StatusWatchCommand.kt` with one line. The text lines reuse `status`'s line function from `StatusCommand.kt`.

## Risks / Trade-offs

- [#433 isn't merged yet and this change needs its per-directory read] → The two sessions coordinate: #433 exposes a read that takes a resolved `ProjectConfig`, injectable machine-wide reads and semaphore. This branch starts from #433's pushed branch, merges `develop` once #433 is in, and its pull request goes after #433's. If #433's read ends up with a different shape, this change adapts to it, not the other way round.
- [#436 changes the per-worktree read] → Its session plans to keep `engine.readWorktreeStatus`'s signature and the CLI's semaphore; it will say so before changing either.
- [#436 may change how worktree statuses are read or capped] → The shared semaphore wraps the per-worktree call this change gets from `StatusCommand.kt`; if #436 moves the cap into `core`, `--all` passes its own limit through that instead.
- [A slow or hung repository (network filesystem) delays the whole answer] → Same as `status` today for one repository; a per-project timeout is left out until a client reports it.
- [Text output for many projects is long] → It's meant for scripts and quick looks; clients use `--json`.
- [An unstaged edit shows up to a minute late in `--watch`] → Documented in the guide. A shorter full-read period can be an option later if a client needs it.
- [Stamps with coarse resolution (one second on some filesystems) can hide two changes within the same second] → The minute-long full read catches them.
- [A client that dies without killing the watch leaves it running until a status changes] → Documented: clients stop the process they started; the watch ends at its next line.
- [The watch holds a JVM running: memory while idle] → Measured by hand in the validation task and stated in the docs.
