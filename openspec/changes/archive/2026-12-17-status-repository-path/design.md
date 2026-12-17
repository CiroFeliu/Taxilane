## Context

`TaxilaneCli.status` reads `workingDirectory` twice: `multirepoContext()` decides whether it's a multirepo folder, and `configFor(workingDirectory)` resolves the repository through `ResolveRepositoryUseCase` (`git rev-parse` run in that directory). Everything else (worktrees, bases, agents, origins, turns, devices, pools) follows from the resolved `ProjectConfig`, so the directory is the only input that ties the output to the process's working directory.

Other commands already take a target as an optional positional path resolved with `absolute()`: `trust [<path>]`, `provision [<path>]`, `env [<path>]`, `simulator … [<path>]`, `emulator … [<path>]`, `project … [<path>]`.

`TaxilaneCli.kt` is 3305 lines against a cap of 3307, so the change can't grow it.

## Goals / Non-Goals

**Goals:**
- One function reads the status of the repository (or multirepo folder) containing a directory, with no reference to the process's working directory, so #432 can call it once per repository in one process.

**Non-Goals:**
- `--all` and `--watch` (#432).
- A path argument for other commands, or a global `-C`.
- Speeding up the status read (#436 works on it in `core`).

## Decisions

**A positional path, not `-C <path>`.** `taxilane status [--json] [<path>]`, like `trust`, `provision`, `env`, `simulator` and `emulator`, and like the issue's own first example. Discarded: `-C <path>` as in Git. Git's `-C` is a global option that applies to every subcommand and goes before it; here it would be an option of `status` alone, the only command with it, and users would expect it to work on the others too. A positional path doesn't close that door: a global `-C` could be added later for every command without breaking this one.

**The path is checked before Git sees it.** A path that doesn't exist or isn't a folder fails with `no folder at <path>` and exit code 1, before running `git` in it: starting a process in a missing working directory fails with an I/O error that names neither the path nor the problem. A folder outside any repository keeps the existing error, `No Git repository found at <path>` (`WorktreeError.RepositoryNotFound`), so the message is the same as running `status` there. Relative paths go through the existing `absolute()`.

**A multirepo folder given as path behaves as running there.** `multirepoContext` and the "ignoring an unapproved declaration" note take the directory as a parameter instead of reading `workingDirectory`, so `status <multirepo folder>` prints its groups. Otherwise the issue's criterion ("the same as running inside `<path>`") would fail for multirepo folders.

**The status read moves to `StatusCommand.kt`.** The read behind `status` moves out of `TaxilaneCli.kt` into `RepositoryStatusReader`, with `read(directory)` for one repository and printing kept apart; the text lines of `status` and of the multirepo status move with it. `groupStatus` stays in `TaxilaneCli`, since it needs the group reads the other multirepo commands share. This keeps `TaxilaneCli.kt` under its cap (lowered to its new length) and gives #432 the per-repository read it needs. Discarded: adding a `directory` parameter to `status` in place, which doesn't fit under the cap and leaves the read tied to `TaxilaneCli`'s private state.

**The machine-wide reads and the concurrency limit can come from outside.** Agreed with the session working on #432 (`status --all`): besides `read(directory)`, the reader offers `readMachine()` (desktop turn, build turn, physical devices, Herdr and Herdr app folders) and `read(config, machineRead, permits)`, where `machineRead` is a `Deferred`, so reading N repositories reads the machine once and shares one semaphore, and the machine reads still overlap the Git reads, as they did before. Orca's origins and ports stay inside the per-repository read, since its ports depend on each repository's worktrees.

## Risks / Trade-offs

- [The move touches the same lines as #436, which works on the status read] → #436 changes `core`; this change only moves the CLI wrapper. If both touch the CLI body, the later one to merge resolves the conflict keeping `develop`'s read inside `StatusCommand.kt`.
- [A positional argument could later clash with a target syntax like `base [<task id | path | branch>]`] → `status` only accepts a path; anything else fails as a missing folder, which is clear.
- [Minor conflicts in `docs/guide/cli.md` with #434] → resolved when updating with `develop`.
