# Proposal

## Why

When a branch has a recorded base and Git can't resolve it in time, the desktop app's status read ends before reading any status: new worktrees stay loading and known ones keep their old status, with no error in the view (issue #514). When the records themselves can't be read, the app hides the failure and compares every worktree with the main branch, as if nothing had happened.

## What Changes

- The desktop app shows as unavailable, with the reason, the worktrees whose base can't be read. They are read again on the next refresh.
- The reason appears in the tooltip of the row's Git cell and in the detail's Status section, for any status that can't be read. A command that ran out of time is no longer described as one that isn't installed.
- `taxilane clean` in a repository skips those worktrees with the reason. Until now it fell back to the main branch when the records couldn't be read, and failed as a whole when a base couldn't be resolved.
- `taxilane overlap` and `taxilane orca sync` fail with the reason when the records can't be read. They already failed when a base couldn't be resolved.
- `taxilane status`, and `taxilane clean` in a multirepo folder, don't change: they still fall back to the main branch.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-base-branch`: what happens when the recorded bases can't be read or resolved.
- `worktree-status`: a base that can't be read makes the status unavailable instead of leaving it loading.
- `worktree-row`: the Git cell's tooltip gives the reason.
- `worktree-detail`: the Status section gives the reason.
- `worktree-overlap`: the command fails when the recorded bases can't be read.
- `orca-integration`: `taxilane orca sync` updates nothing when the recorded bases can't be read.
- `error-presentation`: a command that ran out of time is described as such.

## Impact

- `core`: `ResolveRecordedBasesUseCase` returns a `Result`; `ReadWorktreeOverlapUseCase`.
- `cli`: `clean`, `orca sync`, and the two readers of `status`.
- `desktopApp`: `ProjectWorktrees`, `WorktreeBoard`, the row and inspector models, and the error texts.
- Docs: `docs/architecture/domain.md`, `docs/architecture/ui.md`, `docs/guide/cli.md` and their Spanish translations.
- No new dependency, and no change to stored data or to the JSON output.
