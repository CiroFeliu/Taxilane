## Context

`DetectRunningAgentsUseCase` scans the processes (`ps`, then `lsof`), reads the runners, and merges both with Claude Code's session records, its session registry and its background shells. A failed scan is replaced with an empty one before merging, and the failure is only returned when the merged result is empty. Every step that depends on the Claude processes then works with none: `liveSessions` takes every record as stale and removes it from disk.

The failure is therefore visible to the caller only when no runner reports agents, and `RepositoryStatusReader.detectAgents` discards it even then. The watch prints a line when its JSON differs from the last one, so any difference in the agents is a line.

A failing `ps` usually fails twice: the background shells are listed with another `ps`, whose failure reads as "no shells" and turns "in background" into "done".

## Goals / Non-Goals

**Goals:**
- A caller that detects agents repeatedly can keep what the last good scan found, with one merge path.
- Callers that detect once keep their behaviour, apart from the records no longer being deleted.

**Non-Goals:**
- Retrying a failed scan, or changing its time limits.
- The desktop app's agents, notifications and cleanup, and the other one-shot commands (`status`, `remove`, `xcode trim`), when a scan fails while a runner reports agents. They can use the new result in a later change.
- A field in the JSON saying that the agents couldn't be read.
- A runner whose own read fails: its agents still come from the process scan, as today.

## Decisions

**The last good scan is merged again, not the last result.** `DetectRunningAgentsUseCase` gets `detect(searches, last)`, which returns an `AgentDetection`: the agents, the processes it used and the scan's failure, if any. When the scan fails it merges the processes of `last`, limited to the worktrees searched, with the fresh runner reads, records and registry. The same inputs give the same agents, so nothing is printed, and a change a runner reports still shows. Discarded: the watch keeping its previous agents map whenever a scan fails. It's a few lines less, but it freezes the runners' agents while scans fail, and for good on a machine without `lsof`, where the scan works until the first agent process appears.

**A listing that worked is used even when the folders can't be read.** When `ps` answers and `lsof` fails, the last known agents whose process is no longer listed are dropped, so an `lsof` that keeps failing doesn't show an ended agent forever.

**Unreadable session records only leave that worktree's agents without a state.** Failing the whole detection would freeze every watched project because of one folder.

**The caller holds the last detection.** The watch keeps it between checks and passes it in. The use case stays without that state: it's shared by the whole app, and commands that remove worktrees must not act on remembered processes without choosing to. Discarded: a cache inside the use case.

**`invoke` keeps its contract.** It calls `detect` without last known processes, and still fails only when the scan failed and nothing was reported, so the desktop app and the other commands don't change. Discarded: changing its return type everywhere, which spreads a fix needed before the next release over the app's capped files.

**Records are only removed after a scan that worked.** The removal is skipped when the scan failed, also with last known processes, since a session started after them would look stale.

**An unreadable list of background shells keeps the last known ones.** `ClaudeBackgroundShells` tells "couldn't list" from "none", and `detect` then uses the shells of the last known detection. They travel with the processes in the same value.

**`clean` stops only when the scan ran out of time.** That's the failure of a loaded machine, and running it again solves it, so it exits with code 1 before selecting anything, with or without `--yes`. Any other failure (no `ps`, a `ps` without the options used, no `lsof`) is permanent on that machine: stopping there would leave `clean` unusable, so it goes on with a warning, as it already did. Discarded: stopping on every failure, for that reason; stopping unless a new option is given, which adds an option for a rare case; and listing the worktrees as skipped, which needs a new kept reason in the multirepo selection that the desktop app would have to translate and never show.

**Barrier.** The regression tests in `core` and `cli` cover a failed scan between two that work, with and without a runner. No architecture test is added: discarding a failure with `getOrNull()` is legitimate in most of its uses, so a rule against it would need an exception list longer than what it catches.

## Risks / Trade-offs

- [Where the scan always fails, as on Windows, records of sessions that ended without their hook are no longer removed] → Before, every detection there removed the records of live sessions too. Readers check that the record's process is alive, so one only misleads if its process id is reused.
- [`lsof` hangs on every run, for example on a dead network mount, and `clean` always stops] → The message points to `taxilane remove`, which takes one worktree and goes on with a warning.
- [While scans keep failing, an agent that ended is still shown if `ps` is the one failing] → It's what the issue asks for, and the next scan that works corrects it. With one check every 5 seconds the delay is short unless `ps` stays broken.
- [A last known process id reused by another process] → Only its state could be wrong, and only until the next scan that works.
- [A repository that couldn't be read on the last good check has no last known processes] → Its agents appear with the next scan that works.
