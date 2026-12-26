# Proposal

Issues: #513 and #517

## Why

Two cleanups can stop halfway. When Git fails or runs out of time after some worktrees are gone, the whole result is replaced by an error: nobody learns what was removed, the Compose projects aren't taken down and the daemons, emulators and simulators of those worktrees stay alive (#513). And when an agent starts in one repository of a multirepo group while its confirmation is open, the app removes the other repositories' worktrees and leaves the group split (#517).

## What Changes

- A cleanup, or the removal of one worktree, always reports what it removed. A Git command that fails or runs out of time afterwards counts only for its branch or its worktree, and the steps that follow still run.
- A branch that couldn't be checked or deleted is reported as kept with the reason. Today a cleanup says it isn't merged, even when Git refused to delete it.
- On confirming the cleanup of a group, the app judges the whole group again with the status and the agents it has just read. If one worktree must be kept, nothing is removed and a notice names its repository and the reason.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-cleanup`: what a cleanup reports after a failure, and the second check of a group.
- `worktree-workspace`: a branch that can't be checked when removing one worktree.
- `command-line-tool`: the reason of each kept branch in `taxilane clean`.

## Impact

- `core`: `CleanUpWorktreesUseCase`, `RemoveWorktreeUseCase` and the type of `CleanupReport.keptBranches`.
- `cli`: the text of a kept branch in `taxilane clean`. The JSON and the exit codes don't change.
- `desktopApp`: `CleanupAgents.kt`, the notices of `CleanupDialog.kt` and `WorktreeListPane.kt`, two lines moved out of `ProjectWorktrees.kt` and one added to read a group's statuses, and two new texts in both languages.

## Non-goals

- Undoing removals when a later one fails.
- A removal that fails halfway through a group: the other worktrees are still removed, as in `taxilane clean --yes`.
- Listing the kept branches in the JSON of `taxilane clean`.
- #514, #515, #521 and #522.
