# Design

## Context

See proposal.md for the motivation. `ResolveRecordedBasesUseCase` returns a plain map and has two ways of failing: `git config --get-regexp` failing is hidden as an empty map, and `git rev-parse` failing or running out of time is thrown. `ProjectWorktrees` calls it inside `scope.launch` in `readStatuses` and `loadStatusOf`, so the exception ends the coroutine before any status is read.

A worktree counts as merged when it is merged into its base or into the main branch. Falling back to the main branch therefore never makes a worktree look merged when it isn't: it misses the ones merged only into their base, and shows ahead and behind counts against the wrong branch.

`ProjectWorktrees.kt` and `WorktreeBoard.kt` are exactly at their length caps.

## Goals / Non-Goals

**Goals:**
- Every caller has to decide what to do when the bases can't be read.
- The app never shows figures against a branch that isn't the worktree's base without saying so.

**Non-Goals:**
- A failure to resolve the main branch, which is still read as "there is no main branch".
- `taxilane status` and the multirepo folder's `status` and `clean`. They fall back to the main branch, mark the read as incomplete so `--watch` repeats it, and by the fact above never offer an unmerged worktree for removal.
- Retrying on its own: an unavailable status is read again on the next refresh, as today.

## Decisions

### Resolving the bases returns a `Result`

`invoke()` and `resolve()` return `Result<Map<String, MainBranch>>`, built with `runSuspendCatching` so a cancellation still propagates. A record that names a branch that no longer exists isn't a failure: it is left out and the main branch is used.

Discarded: catching the exception only in the app, which leaves the next caller free to forget it.

### One helper picks a worktree's base

`Result<Map<String, MainBranch>>.baseFor(branch, mainBranch)` returns the main branch for a detached worktree, the recorded base or the main branch when the bases were read, and the failure otherwise. The app and `clean` use it, so neither writes the fallback by hand.

### The app shows the affected worktrees as unavailable

`ProjectWorktrees` keeps the `Result`, so confirming a cleanup, which reads the statuses again without resolving the bases, can't fall back to the main branch either. An unavailable status replaces an older loaded one, as any failed read already does, so the app doesn't offer the worktree for cleanup nor sync it to Orca.

Discarded: comparing with the main branch and showing a notice. The counts and "merged" would look valid in the row.

Discarded: a result per base. It would limit the failure to the branches of one base, but the usual cause is a slow machine, which affects them all, and every caller would handle two levels of failure.

### `Unavailable` carries its reason

`WorktreeStatusState.Unavailable` becomes a data class with the `Throwable`. The row's tooltip and the Status section show "Status unavailable" followed by the summary `describe` gives for the error. `CommandExecutionException.TimedOut` gets its own text, because the general one says the program couldn't be started and suggests installing it.

`WorktreeStatusState` moves to its own file, which makes the room `ProjectWorktrees.kt` needs under its cap.

### A missing folder has its own reason

Git can't start in a folder that no longer exists, so the general text would blame Git. `ReadWorktreeStatusUseCase` checks the folder when a command couldn't run and fails with `WorktreeFolderMissing`.

Discarded: relying on what Git lists as prunable, because the folder can be deleted after the list was read.

### The newest read of the bases wins

Refreshing the statuses doesn't start a new list, so two reads of the bases can overlap, and one that runs out of time ends last. `RecordedBases` numbers the reads and keeps the answer of the newest one. An older read still reads the statuses, with that answer, so no row is left without one.

Discarded: cancelling the older read, which on a slow machine with frequent changes could leave the rows without any answer.

### What each command does

- `clean` skips each affected worktree through its existing `skipped … (status unavailable: <reason>)`. Worktrees whose folder is missing are still offered.
- `overlap` and `orca sync` fail as a whole. They already did when a base couldn't be resolved, and one answer for both failures is easier to explain. A partial overlap would read as "no conflicts".

### The barrier

The `Result` in the signature: a caller can't reach the map without handling the failure. App tests with a base that runs out of time cover the load, the reload, the creation of a worktree and the confirmation of a cleanup.

## Risks / Trade-offs

- [One base that can't be resolved makes every worktree of that repository with a branch unavailable, also those without a record] → The reason is shown and the next refresh reads them again.
- [`clean`, `overlap` and `orca sync` stop tolerating a broken Git config] → They say why, and nothing is removed or updated by mistake.
- [A failure while reading a new worktree's base is kept for the whole project until the next refresh, so a cleanup confirmed meanwhile keeps its worktrees] → It errs on the side of not removing.
