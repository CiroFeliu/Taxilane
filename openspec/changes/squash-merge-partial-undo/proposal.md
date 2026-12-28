# Proposal

## Why

A branch that was squash-merged and then undoes part of its own change still reads as merged, so `taxilane clean --yes --delete-branches` and the app's cleanup can delete a branch whose last commit is nowhere else (#557). The check merges the branch into the target from their fork point: a line the branch put back to its original value looks untouched there, and the target's version wins. The bug is in 1.5.0.

## What Changes

- A branch no longer reads as merged from its files when the target holds a state the branch has since moved away from: after a squash merge, a later commit that undoes part of the change, in another file or in other lines of the same file, keeps the branch as unmerged.
- The cases recognized today keep reading as merged: squash and rebase merges, a target that moved on (also in files the branch touched), several branches squashed together, and a branch that merged its target before being squash-merged.
- A branch that changed some lines and put them back, when the target later changed those same lines on its own, now reads as unmerged. Its files can't tell that case from the bug, and the doubt keeps the branch. A recorded merged pull request still recognizes it.
- With a Git from 2.40 to 2.44, a squash-merged branch reads as unmerged when the target later changed a file the branch touched, because that Git can't run the new check.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-cleanup`: a new requirement beside "Recognize squash and rebase merges", for a branch that moved away from what the target holds.

## Impact

- `core`: `MergedChanges.kt` (`holdsChangesOf`) and a new file beside it with the new check. `ReadWorktreeStatusUseCase` and `DeleteMergedBranchUseCase.kt` don't change: both already go through `holdsChangesOf`.
- Tests: `MergedChangesRealGitTest` (the barrier the issue asks for) and `MergedChangesTest`.
- Docs: "Squash and rebase merges" in `docs/architecture/domain.md`, and the notes on squash merges in the CLI and desktop app guides, in both languages.
- No change to the CLI's output, stored data or settings.

## Non-goals

- Recognizing more merges than today.
- Changing the pull request evidence (`isMergedByPullRequest`) or the patch comparison used with a Git older than 2.40, which already reads this case as unmerged.
