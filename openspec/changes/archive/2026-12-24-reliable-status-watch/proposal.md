## Why

`taxilane status --watch` and `status --all` can show a wrong state for a long time, or another repository's:

- A Git read that fails once, for example because `git worktree list` runs out of time on a loaded machine, is kept for up to a minute (#474).
- The age of the last read is measured with the system clock, so setting it back stops unstaged edits from showing until the clock catches up (#458).
- In a multirepo folder the watch fails, or prints a different document from `status --json`, although the spec says each line is that document (#475).
- A registered folder that lost its `.git` and is inside another repository shows that repository's worktrees, without an error (#456).

The four are in `develop` and not in 1.4.0.

## What Changes

- The watch only reuses a read in which everything Git was asked for worked.
- The watch measures the age of a read with a monotonic clock.
- In a multirepo folder the watch prints the groups document of `status --json`, under the same rules for reading again.
- Listing the worktrees of a folder that isn't a repository but is inside one fails instead of returning the outer repository's.
- Inside a repository of a multirepo, `status` no longer fails because another repository of it is missing.
- The help and the guide say what the watch does in a multirepo folder and after a failed read.

## Capabilities

### New Capabilities

### Modified Capabilities
- `command-line-tool`: what the watch reuses and prints in a multirepo folder, and the error of a registered folder inside another repository.
- `worktree-overview`: listing a project's worktrees never returns another repository's.
- `architecture-rules`: the command line doesn't measure time with the system clock.

## Impact

- `core`: `ListWorktreesUseCase`, `ResolveMainBranchUseCase`, `ResolveMultirepoUseCase`, `ReadGroupsUseCase` and `ResolveRecordedBasesUseCase`.
- `cli`: `StatusCommand.kt`, `StatusFeed.kt`, `StatusWatchCommand.kt`, and the group status moved from `TaxilaneCli.kt` to files of its own.
- The desktop app shows an error for such a folder instead of the outer repository's worktrees.
- `docs/guide` (`cli`, `multirepo`) and `docs/architecture` (`domain`, `overview`), in both languages.
- No change in the fields of the JSON documents.
