## Context

`DetectRunningAgentsUseCase.detect` returns an `AgentDetection` with the agents and the scan's failure. `invoke` only fails when the scan failed and nothing was reported, so its callers can't see a partial failure. `clean`, the watch and the groups use `detect`; `remove`, the `xcode` commands and the desktop app still use `invoke`.

The desktop app also detects agents on every periodic check, and each check replaces the agents it shows. A failed check before the cleanup already hides an agent, so checking the failure only at the moment of cleaning up isn't enough.

## Goals / Non-Goals

**Goals:**
- Nothing that deletes a worktree or its build folders takes a failed scan as "no agents".
- One wiring of the detection for the three modules, with a barrier.

**Non-Goals:**
- What the desktop app shows, and its notifications, during a failed scan.
- The desktop app's "Remove" of one worktree, which doesn't check agents at all: the user picks the worktree and confirms.
- Orca's board, which only labels worktrees.

## Decisions

**Same rule as `clean` for the failure.** Running out of time stops, because it is transient and trying again solves it. Any other failure (no `ps`, no `lsof`) is permanent on that machine, so stopping there would make `remove` need `--force` always; it goes on with a warning. Discarded: stopping on every failure, which #473 can be read as asking for. Its scenario is a timeout.

**`remove` offers `--force`.** It already is the way to remove a worktree with an agent. The message says that it also skips the check for uncommitted changes. `clean` no longer points to a plain `remove`, which now stops for the same reason.

**The use cases that delete build folders receive the `AgentDetection`.** `DeleteUnusedSwiftBuildsUseCase` and `TrimDerivedDataUseCase` took a set of paths, so each caller had to remember the failure. Now they fail with `RunningAgentsUnchecked` by themselves, and the CLI and the desktop app get it from the same place. They only fail when there is something to delete: folders found, or usage over the quota. Discarded: a check in each caller, which is what was forgotten.

**The whole trim stops, orphans included.** Discarded: releasing only the orphaned folders, which makes the result depend on a failure the user would have to read about to understand.

**The desktop app remembers the last scan that worked, per project.** A small class next to `ProjectWorktrees` keeps the agents of the last complete detection. While scans fail, the cleanup selection adds them to the ones reported now, so the confirmation dialog lists those worktrees as kept too. Discarded: passing the last detection to `detect`, as the watch does. The board detects many projects at once and each project alone, so there isn't one last detection to pass, and it would change what the app shows.

**A cleanup of several projects checks them all first.** If one scan runs out of time no project is cleaned up, so a multirepo group isn't left half removed. Discarded: checking each project right before its own removals.

**`RunningAgentsUnchecked` is a `WorktreeError` in a file of its own**, since `WorktreeError.kt` is at its length cap.

**Barrier.** An architecture rule allows constructing `DetectRunningAgentsUseCase` only in the engine. It starts without exceptions, because this change removes both cases, so it has no exception list. The signatures of the two use cases are the other half.

## Risks / Trade-offs

- [An agent that ended while scans fail keeps its worktree from being cleaned up in the app] → The notice says that agents couldn't be checked, and the next scan that works corrects it.
- [`remove` now also stops for agents only a runner reports] → It's what `clean` and the app's cleanup do, and `--force` overrides it.
- [`lsof` hangs on every run and `remove` always stops] → `--force` removes it, and the message says so.
