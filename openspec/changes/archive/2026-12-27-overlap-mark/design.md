# Design

## Context

`ReadWorktreeOverlapUseCase` returns the files shared by the worktrees of a repository, with a forecast per pair. Only the CLI uses it. The desktop app checks the Git metadata of the shown projects every 3 s (Balanced, focused) and re-reads statuses when it changes; edits that aren't staged are noticed when the window regains focus.

Measured with the installed CLI on an Apple Silicon Mac, in a scratch clone of this repository with nine worktrees. The figures include starting the JVM; `taxilane base`, which does almost nothing else, takes 0.7 s of CPU.

| Case | Elapsed | CPU |
|---|---|---|
| Nothing shared | 1.0 to 1.4 s | 4.1 to 4.4 s |
| One pair shares one file | 1.6 to 1.8 s | 5.1 s |
| Eight worktrees share five files (140 pairs) | 2.1 to 2.5 s | 9.6 to 10.4 s |

So a read costs seconds of CPU. Doing it on every check would keep several cores busy.

Also observed: `git diff --name-only <commit>` rewrites the worktree's `index` when a file's date changed but not its content, and `GIT_OPTIONAL_LOCKS=0` doesn't prevent it. With `-c diff.autoRefreshIndex=false` the index is kept. The app watches `index`, so each read could cause the next one. It also contradicts "The check changes nothing" in `worktree-overlap`.

## Goals / Non-Goals

**Goals**

- See in the list which worktrees collide, and in the detail with whom and in what.
- No cost while nothing changes, and a limited one while things do.

**Non-Goals**

- Instant marks. They are as fresh as the count of uncommitted changes, plus the interval.
- Changing what counts as an overlap: the app and `taxilane overlap` give the same answer.

## Decisions

### When it is read

`ProjectWorktrees.readStatuses`, the single point every status re-read goes through, marks the project's overlaps as stale. At the start of each check, `WorktreeBoard` hands the shown, idle projects to `OverlapReads`, which picks among those that are stale and whose wait has passed. At the start, because a project whose metadata just changed is busy reloading by the end of the check, and one that changes all the time would never be read.

- The wait is `max(cadence.summaries, min(10 × last read, 10 min))`, counted from the end of the read. The cap is for a machine that sleeps during a read, whose time asleep would count as reading. The first term reuses an interval that already follows the profile and the battery. The second one keeps a huge repository from reading back to back.
- The stale flag is cleared before reading, so a change that arrives meanwhile causes another read.
- "Reload" also clears the wait.

Discarded: reading on every check (cost above); a fixed timer (spends CPU with nothing changed); reading only when a worktree is selected (the list would have no mark, which is the point).

### Where it runs

`OverlapReads` starts at most one read per check, in the board's scope, of the due project that has waited longest, and none while one is running. A queue would go on after the window is minimized. The check doesn't wait for it. The use case runs under `withContext(ioDispatcher)`, because it reads `.taxilane.json` and groups the files outside the executor's own dispatcher. Only the final assignment touches Compose state.

A read keeps Git processes running in the worktrees' folders and a temporary repository on disk. So removing and cleaning up cancel it and wait for it first (on Windows a folder in use can't be deleted), and `WorkEndedOnExit` does the same from a JVM shutdown hook, for three seconds at most.

### Which files changed

`git diff --name-only` with `diff.autoRefreshIndex=false` also lists files whose date changed and whose content didn't. `--numstat` compares the content and leaves them out, and still lists binary files and mode changes.

### Shared or conflicting

The mark distinguishes them. Sharing a file is common and usually harmless; a conflict is what deserves attention. With a single mark, frequent harmless overlaps would teach the user to ignore it. The forecast adds under a second of CPU for one pair, and nothing when no file is shared.

"Can't tell" keeps the shared mark and is explained in the tooltip: a third icon would ask for attention without saying what to do.

### Data

`WorktreeOverlap.sharedByWorktree()` in `core` returns, for each path, a list of `SharedWithWorktree(other, files)`, each file with its `MergeForecast` for that pair. It is pure and carries the ordering the detail needs. The row's figures derive from it, counting distinct files; a file counts as conflicting if it conflicts with any other worktree.

`ProjectOverlaps`, one per `ProjectWorktrees`, holds the stale flag, the times and a state: not read, read (shared files and skipped worktrees) or failed. A failed read drops the marks: an outdated mark that can't be refreshed would be a wrong answer.

### Where it is shown

- **Row**: end of the Git cell's first line, which only holds the changes count. A sixth cell would take width from the name in every row for something most rows don't have. The state badge says what the agent or the branch is doing, which an overlap doesn't change.
- **Detail**: inside Status, after its properties, as Environment does with the ports seen by Orca. The inspector's rule asks new information to go into an existing section.
- **Grouped by the other worktree**, not by file as the CLI does: the forecast is per pair, so each file has one answer in each group, and the user sees whom to coordinate with.

### File length caps

New code goes in its own files: `OverlapReads.kt`, `ProjectOverlaps.kt`, `OverlapMark.kt`, `inspector/SharedFiles.kt` and `OverlapStrings`, which `Strings` exposes as `overlapTexts` so its own declaration doesn't change in the detekt baseline. The capped files only get the hooks:

- `AppContainer.kt` is at its cap. `ProvisioningUseCases` moves to a file of its own, in the same package, to make room for `readOverlap`, and the cap is lowered. It's a small move because another change is working in that file.
- `WorktreeBoard.kt` is at its cap. `folderName` and `Worktree.displayName` move to `WorktreeNames.kt`, and the cap is lowered if it applies.
- `ProjectWorktrees.kt` no longer had room for its five lines after merging the base, which had grown it close to its cap. `ProvisioningState` moves to a file of its own and the cap is lowered.
- `WorktreeListPane.kt` has room for its one line.

### Barriers

- The real Git test touches a tracked file and checks that the index keeps its content and date. It fails today.
- `OverlapReads` tests use a fake clock and count reads: idle project, continuous changes, a slow read, several projects, reload.

## Risks / Trade-offs

- [The mark can be up to an interval old] → It's documented in the guide, and "Reload" reads it again.
- [A branch merged by squashing still counts as changing its files, so it can mark others until it's cleaned up] → The CLI does the same today. Detecting squash merges is a separate change; the mark follows whatever the use case answers.
- [`-c diff.autoRefreshIndex=false` changes the command the fakes expect] → The tests that match it are updated in the same change.
- [Other sessions are editing `AppContainer`, the board and the row's agent states] → One-line hooks. Conflicts are resolved keeping the base's caps.

## Migration Plan

Nothing is stored. Reverting the change removes it.

## Open Questions

None.
