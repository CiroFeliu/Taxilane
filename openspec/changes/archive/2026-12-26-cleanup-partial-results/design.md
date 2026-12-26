# Design

## Context

See proposal.md for the motivation. Both defects were found by reading the code; the first task of each block reproduces them with a test.

`CleanUpWorktreesUseCase` catches only `WorktreeError` around each removal. A command that can't start or runs out of time throws `CommandExecutionException`, which isn't one, so it leaves the loop and the outer `runSuspendCatching` drops the report. The same happens with `git worktree prune` and with every Git command behind `deleteBranchIfContained`. In `RemoveWorktreeUseCase` only the branch step can throw after the folder is gone. Closing runners, deleting AVDs and taking Compose down already return their failures.

In the app, `List<ProjectWorktrees>.cleanUp` scans every repository first, but each `ProjectWorktrees` then applies its own scan and filters its own candidates.

The branch `feature/agent-session-rows` (#493) is changing `ProjectWorktrees.kt`, `WorktreeBoard.kt`, `WorktreeListPane.kt` and `ui/i18n`.

## Decisions

### The branch step returns a result, never throws

A function next to `deleteBranchIfContained` runs a branch deletion and turns any failure except a cancellation into `BranchDeletion.KeptFailed` with its message. Both use cases call it, the forced deletion included.

Discarded: catching inside `deleteBranchIfContained`. `DeleteMergedBranchUseCase` also uses it, and there a failure is the whole result: the Herdr app's sync records it as such.

### Removals and pruning that can't finish are failures of their worktree

The issue names only the branches, but a second `git worktree remove` or the `prune` running out of time loses the report in the same way. A `CommandExecutionException` there becomes a `CleanupFailure` of that worktree, carried by the existing `WorktreeError.GitCommandFailed` with its cause, whose message the app shows. Other unexpected exceptions before anything is removed still fail the cleanup.

Discarded: a new `WorktreeError`. It would need its own texts, and `GitCommandFailed` already shows the command and its output.

### A kept branch carries its outcome

`CleanupReport.keptBranches` becomes a list of branch and `BranchDeletion`, instead of names. The command line prints it with `keptReason()`, as `taxilane remove` does, so "(not merged)" becomes "(not merged into its base or the main branch)". The app uses the texts it already has for a single removal.

Discarded: a second list for the branches that couldn't be checked. Every reader would have to join both to know which branches were deleted.

### The group is judged where every repository is known

`List<ProjectWorktrees>.cleanUp` records and applies the scans of all the repositories first. These are the two lines `ProjectWorktrees.cleanUp` starts with today, moved. When the cleanup is of a group (`only` is set), every worktree of it still listed must be among its repository's `cleanupCandidates`; otherwise nothing is removed. That is the condition that enables "Clean up group", and it also covers uncommitted changes, a lock and the last known agents after a failed scan. A worktree that is no longer listed doesn't count, since it is already gone.

The status of the group's worktrees is read again before the agents, because editing a file doesn't change the Git metadata the app watches. Each repository is judged once more when its turn comes: removing the first one can take minutes, and an agent that starts meanwhile in another keeps its worktree. The group is then split, which is said, since removing a worktree in use is worse.

Discarded: calling `WorktreeBoard.groupCleanupBlocker` again. It would add code to a file at its length cap that another branch is changing, and it ignores the last known agents when the scan fails.

### The reason is a notice of the repository that blocks

`CleanupAgents` keeps the `KeptGroup` found on confirming, with the repository's folder name because every worktree of a group can have the same one, and the list shows it next to the notice of unchecked agents, reusing the texts that explain why a group can't be cleaned up. Two new texts say that nothing was removed because a group is cleaned up whole, or that part of it was kept. It can be dismissed, and the next cleanup clears it.

Discarded: closing the dialog without a word. The menu would explain it, but only to someone who opens it again.

### Barriers

- A test named "a failure after removing still returns what was removed" for both use cases, where every Git command after the first removal runs out of time.
- A test of the board where the agent appears after the dialog opens, and the same with uncommitted changes.

A rule for every use case isn't possible: whether a step comes after something irreversible can't be read from the code's structure.

## Risks / Trade-offs

- [Several branches running out of time one after another make the cleanup slow] → Each has the limit it has today, and the dialog shows progress.
- [Conflicts with #493 in `WorktreeListPane.kt`, whose list items move to another file there] → The change is one condition and one block; whichever branch comes second repeats it in the new file. The new text goes far from the ones that branch adds.
- [A script that reads "(not merged)" from `taxilane clean`] → The stable output is `--json`, which doesn't change.
