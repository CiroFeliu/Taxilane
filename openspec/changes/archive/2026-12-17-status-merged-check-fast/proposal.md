# Proposal

## Why

`taxilane status` takes 38 to 57 seconds in a large iOS repository with 9 worktrees (#436), and anything that waits on it gives up. Measuring with Git's own traces shows the time goes to the check that recognizes squash and rebase merges: `git rev-list --cherry-pick` computes the patch of every commit the target gained since the branch forked, so its cost grows with the target's history and with the size of the files each commit touches. In a synthetic repository where each of 2,500 commits edits a 6 MB `project.pbxproj`, one call takes 13 s and a squash-merged worktree needs two of them (about 28 s, close to Git's 30 s read timeout), while Git's status of each worktree, the divergence counts, the ports and the agents together stay under 2 s.

## What Changes

- The check of whether a target already holds a branch's changes asks Git whether merging the branch into the target would change the target (`git merge-tree --write-tree`), instead of comparing the patch of every commit. Its cost no longer depends on how far behind the branch is.
- A branch whose whole change cancels out still doesn't read as merged, and a merge with conflicts reads as not merged.
- Side gain: a branch squash-merged together with other branches, or after resolving conflicts its own way, now reads as merged, since the target holds its changes even though no single commit matches them (part of a roadmap item).
- The merge ignores the repository's merge drivers (`merge=union` and the like), which could otherwise fold a branch's change away and make it read as merged.
- With a Git older than 2.40, which can't run that merge, the current patch comparison is kept.
- Known limit, accepted: a branch that was squash or rebase merged and whose lines the target edited again afterwards no longer reads as merged, so it isn't offered for cleanup and is removed by hand. The check never reads an unmerged branch as merged.
- The same check serves the worktree statuses (`taxilane status`, the desktop app's list, cleanup selection) and branch deletion, so all of them get faster.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-cleanup`: "Recognize squash and rebase merges" defines "the target holds its changes" as "merging the branch into the target wouldn't change the target", and states the case it no longer recognizes.

## Impact

- `core/src/main/kotlin/dev/taxilane/domain/usecase/MergedChanges.kt` (`holdsChangesOf`), used by `ReadWorktreeStatusUseCase` and `DeleteMergedBranchUseCase`; their signatures don't change.
- Tests: `MergedChangesTest`, `ReadWorktreeStatusUseCaseTest`, and a real-Git contract test of the merged cases.
- No change to the CLI's arguments or output, to `engine.readWorktreeStatus`, or to how many worktrees are read at once.
- Closes #436.
