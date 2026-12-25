# Proposal

## Why

A branch with unmerged work can read as merged, and be deleted by the cleanup, when `.git/info/attributes` assigns a merge driver that resolves conflicts by itself (#455). The merged check already ignores the repository's `.gitattributes`, `core.attributesFile` and `merge.default`, but Git offers no option to ignore `.git/info/attributes`. It happens with the built-in `merge=union` and with any configured driver, such as the usual `ours` driver whose command is `true`.

## What Changes

- The merged check merges as plain text whatever merge driver an attribute names: the built-in `union` and `binary` drivers and every driver in the user's Git configuration are replaced, for that command only, by Git's own text merge.
- A branch reads as not merged when the configured drivers can't be read or replaced, or the merge takes too long.
- The user's `.git/info/attributes` and Git configuration are never modified.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-cleanup`: a new requirement, that recognizing squash and rebase merges doesn't depend on the merge drivers set in `.git/info/attributes`.

## Impact

- Code: `MergedChanges.kt` in `core`, used by `ReadWorktreeStatusUseCase` and `DeleteMergedBranchUseCase`.
- Tests: `MergedChangesRealGitTest`, `MergedChangesTest` and the use case tests that name the merge command.
- Docs: `docs/architecture/domain.md` and its Spanish translation.
- One more short Git command (`git config`) per check, and one short process per file with a merge driver that both sides changed.
