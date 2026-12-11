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

### Mark after the record is written
`records.markProvisioned` moves to just after `records.write`, inside the same failure handling. Any exception becomes `WorktreeError.SecretCopyFailed`, like a record that can't be written. Creation rolls back as it already does for the record. The post-creation commands run after this step. A failure there leaves the worktree marked, so the watch doesn't run them a second time. That keeps the `Already provisioned by Taxilane` scenario.
Alternative rejected: write the marker after the post-creation commands. A failing command would leave the worktree unmarked, and the watch would run the commands that already ran again.
Alternative rejected: keep ignoring a marker that can't be written. The watch would then provision that worktree again and repeat its post-creation commands, which is the failure the marker exists to prevent. The real store only fails when the worktree has no Git admin folder, and in that case it can't write the record either.

### No default bodies in the port
`markProvisioned` and `isProvisioned` lose their default bodies in `ProvisioningRecordStore`. `NONE` implements them explicitly. The barrier is the compiler: a new store must decide what the marker means.

### A shared contract battery
`ProvisioningRecordStoreContract` in `core/src/test/kotlin/dev/taxilane/contract/` runs against `NioProvisioningRecordStore` (a temp folder with a linked worktree's `.git` file) and against `FakeProvisioningRecordStore`. The scenarios: round trip, an empty record clears it, marking is idempotent and per worktree, the marker survives an empty record, and a folder without a Git admin folder can't be marked and can't hold a non-empty record. The fake learns which folders have no admin folder (`withoutAdminFolder`) instead of accepting any path. Its marked set becomes private, read through `isProvisioned`. The marker tests that only repeated the contract leave `NioProvisioningRecordStoreTest`.

### File length
The moved line replaces the old one, so `WorktreeCreation.kt` stays at its cap of 400 lines.

## Risks / Trade-offs

- [A marker failure after the files were copied now fails `taxilane provision`] → The files stay in place and the error says the provisioning didn't finish. Running it again is safe, because the step is idempotent.
