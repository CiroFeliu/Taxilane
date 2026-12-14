# Design

## Context

`applyProvisionedFiles` (`WorktreeCreation.kt`) is the provisioning step shared by `taxilane new`, `taxilane provision`, every hook and the desktop app. The `herdr-app-worktree-provisioning` change made it write the `taxilane-provisioned` marker first and ignore a marker that can't be written. That change listed "the marker is written before provisioning finishes" as an accepted risk. Creation rolls the worktree back on a copy failure, so the early marker disappears with it. `ProvisionWorktreeUseCase` has no rollback, so a hook or `taxilane provision` that fails partway leaves a marked worktree with missing files. `SyncHerdrAppWorktreesUseCase` then skips that worktree.

## Goals / Non-Goals

**Goals:**
- A worktree is marked only once its files are in place.
- A marker that can't be written is reported, not ignored.
- A store that forgets the marker methods doesn't compile, and the fake can't drift from the real store.

**Non-Goals:**
- Retrying the watch's own failed provisioning. The `Provisioning fails` scenario still says it isn't retried automatically, and the user chose to keep it.

## Decisions

### Mark first, clear on failure
`applyProvisionedFiles` keeps writing the marker before it copies anything, but no longer ignores a failure: it becomes `WorktreeError.SecretCopyFailed`, like a record that can't be written, and creation rolls back as it already does for the record. `ProvisionWorktreeUseCase` clears the marker (`clearProvisioned`) when applying the files, settling the approval or preparing the environment fails or is cancelled, but only when the worktree wasn't marked before the run. A failed re-provisioning keeps the marker that an earlier, complete provisioning left, so the watch doesn't run its post-creation commands again. A marker that can't be cleared is attached to the error as a suppressed exception. The post-creation commands run after that. A failure there keeps the marker, so the watch doesn't run them a second time, which keeps the `Already provisioned by Taxilane` scenario.
Alternative rejected: write the marker only after the files are in place, as first planned. The code review showed it opens a window. While a hook copies files, prepares the environment (pods, Node packages) or runs its commands, the watch sees an unmarked checkout and provisions it at the same time, running the post-creation commands twice. Writing the marker after the environment is prepared would also leave a worktree whose ports or `envFile` failed marked.
Alternative rejected: keep ignoring a marker that can't be written. The watch would then provision that worktree again and repeat its post-creation commands, which is the failure the marker exists to prevent. The real store fails only when the worktree's `.git` file doesn't lead to a Git admin folder. Such a worktree needs `git worktree repair`, and provisioning it now fails instead of half-working.
`NioProvisioningRecordStore.markProvisioned` now treats an existing marker as success (`FileAlreadyExistsException`). Two provisionings of the same worktree can't fail each other on the marker, which mattered less while the failure was ignored.

### No default bodies in the port
`markProvisioned` and `isProvisioned` lose their default bodies in `ProvisioningRecordStore`. `NONE` implements them explicitly. The barrier is the compiler: a new store must decide what the marker means.

### A shared contract battery
`ProvisioningRecordStoreContract` in `core/src/test/kotlin/dev/taxilane/contract/` runs against `NioProvisioningRecordStore` (a temp folder with a linked worktree's `.git` file) and against `FakeProvisioningRecordStore`. The scenarios: round trip, an empty record clears it, marking is idempotent and per worktree, clearing unmarks only that worktree, the marker survives an empty record, and a folder without a Git admin folder can't be marked and can't hold a non-empty record. The fake learns which folders have no admin folder (`withoutAdminFolder`) instead of accepting any path. Its records and marked set become private, read through `read` and `isProvisioned`, and seeding a record for a folder without an admin folder is refused. The marker tests that only repeated the contract leave `NioProvisioningRecordStoreTest`.

### File length
The marker line in `WorktreeCreation.kt` only loses its `runSuspendCatching`, so the file stays at its cap of 400 lines. The clearing lives in `ProvisionWorktreeUseCase.kt`.

## Risks / Trade-offs

- [A marker that can't be cleared for a reason other than an I/O error replaces the provisioning error] → The real store only throws `IOException`.
- [A marker that can't be written is reported as `SecretCopyFailed` ("Couldn't copy the local files")] → Its cause names the missing Git admin folder. A dedicated error would need new texts in the CLI and the desktop app for a case that only a broken worktree reaches, which is too much for a fix in a release branch.
- [A provisioning that fails after the watch already checked the checkout still leaves it unprovisioned] → The watch looks at a checkout once, two checks after it appears. A hook still running at that point (a long `pod install`) keeps the marker, and clearing it afterwards comes too late. Covering it means the watch keeping marked checkouts pending, which belongs to a follow-up in `SyncHerdrAppWorktreesUseCase` and not to this release fix. The worktree's Provisioning section shows what's missing.
- [Two provisionings of the same unmarked worktree at once: the one that fails can clear the marker the other is about to finish] → Narrow window. The worst case is the watch provisioning that worktree once more.
- [`taxilane new` keeps a marked worktree when saving the approval fails] → Already the case before this change; creation doesn't roll back on that step.
- [The watch still doesn't retry its own failed provisioning] → Intentional, as the `Provisioning fails` scenario says.
