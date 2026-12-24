# Design

## Context

- The mark is the file `taxilane-provisioned` in the worktree's Git admin folder. Until now it was an empty file, created before copying and deleted only when provisioning failed in the same process.
- The sync keeps a new checkout in `pending` and moves it to `checkouts` when the check ends. A check killed midway leaves it in `pending`, so the next one looks at it again; only the mark stopped it from being completed.
- `ProcessLiveness` already tells whether a process still runs from its id and start time, for the waiting queues.
- The removal is recorded before the folder goes, by any Taxilane process, in a store shared under a lock.

## Goals / Non-Goals

**Goals:** complete interrupted provisionings; never mistake a removal by Taxilane for one by the Herdr app, whatever the sync is doing.

**Non-Goals:**
- Retrying provisionings that failed: they are still reported once and not retried.
- Rolling back a creation that is cancelled. It isn't done today, since Git can't run in a cancelled coroutine; the worktree stays, without a mark.
- Two processes provisioning the same worktree at once by hand. The last one to start owns the mark.

## Decisions

**Same file, with content only while in progress.** An in-progress mark holds `{"pid", "startedAt"}`; a done mark is empty, exactly as before. So:
- Marks already on users' machines are empty and read as done. Some may come from an interrupted provisioning, but nothing tells them apart, and running post-creation commands again in worktrees in use is worse than leaving one incomplete. `taxilane provision` still completes those by hand.
- An older Taxilane reads any mark as provisioned, as it always did.
- Content that can't be read or parsed counts as done, for the same reason. Writes are atomic, so a half-written mark can't appear.

Discarded: a second file for the in-progress state, which leaves two files that can disagree; and a version field, which the empty old format doesn't have anyway.

**Done is written after the post-creation commands.** They are where `npm install` usually runs, so an interruption there must be completed. A command that *fails* still marks the worktree as done, as today, so the others don't run twice.

**The state is `NONE`, `IN_PROGRESS` or `DONE`, and the store resolves it.** The store asks `ProcessLiveness` and answers `NONE` for an owner that is gone, so no caller can forget to check. The scenario goes in `ProvisioningRecordStoreContract`, for the fake and the real store.

**One helper settles the mark** for creation and provisioning: done at the end or after a failed post-creation command, cleared after any other failure or a cancellation. A worktree already done keeps its mark whatever happens to a later provisioning. If the final mark can't be written the operation fails with the copy error and the worktree isn't rolled back, since everything in it is ready.

**An interrupted dependency install is run again, not deleted.** The Node, Python and CocoaPods providers skip a dependency folder that already exists, so resuming would accept a half-made `node_modules`, `.venv` or `Pods`. While creating one, Taxilane records it with its owner in `taxilane-folders-in-progress.json`, next to the mark. It stays recorded as interrupted when the owner dies, the step is cancelled or it throws, and a recorded folder doesn't count as present. The installer then runs over it, since every one of them repairs or replaces what it finds. Deleting the folder first was discarded: the user may have repaired it since, and without approval nothing would replace it. Only `Pods` is replaced, right before cloning an equal copy from the base. An interrupted `node_modules` isn't cloned again, because an install may also have left nested ones that only the installer repairs, and a clone never writes over a folder that exists. It is a separate file, since the mark doesn't exist while a worktree already done is provisioned again. Found by the code review.

**The final mark empties the file in place.** An empty file needs no disk space, so a disk the install filled doesn't turn a finished creation into an error.

**A checkout in progress elsewhere stays in `pending`.** Recording it would lose it if that process died later. The state is read again right before provisioning each checkout, since provisioning the ones before it can take minutes.

**Removals are recorded by folder.** `recordTaxilaneRemoval` accepts any path inside the watched folder. At the end of a check, a removal is dropped only if the check had read it at its start and the checkout is gone. One recorded meanwhile is kept for the next check, which is the one that will see the checkout gone. An entry that ends up matching nothing is dropped by the next check.

**The report goes through `EngineOptions.reportDiagnostic`.** The desktop app passes its diagnostics log, which already redacts, and the command line prints a warning. Discarded: the command line writing to the desktop's log, which would need the same redaction and two processes rotating one file. It is only reported when the Herdr app is installed and the worktree is inside its folder: every removal goes through this step, and elsewhere the warning would be false. `CloseHerdrAppSpacesUseCase` takes the callback without a default, so its cap of defaults doesn't grow.

**The barrier is an architecture rule, not detekt.** detekt's `IgnoredReturnValue` can check `kotlin.Result`, but it would need new baseline entries for the discards that already exist, and baselines never gain entries. The new rule scans `domain/usecase` for `runSuspendCatching` calls whose value nobody reads.

**Exceptions of the new rule.** The rule finds discards that existed before; each file is listed with its count in `DISCARDED_FAILURE_EXCEPTIONS`, which must match exactly and is part of the ratchet. All are best-effort steps whose failure changes nothing the user asked for:
- Cleaning up after another error that is reported or worked around: `TourUseCases`, `PrepareNodeDependenciesUseCase`, `PrepareCocoaPodsUseCase`, `PreparePythonEnvironmentUseCase`.
- Saving caches and memory that are computed again: `MeasureDerivedDataUseCase`, `OrcaWorktreeReader`, `OrcaWorktreeSync`, `DetectRunningAgentsUseCase`.
- The Compose registry, which only helps find leftovers: `ComposeProjectUseCases`, `ResolveWorktreeEnvironmentUseCase`.
- Releases that expire or are checked again by themselves, and refreshes: `PhysicalDeviceUseCases`, `DesktopTurnUseCases`, `AcquireWorktreeResourceUseCase`, `WorktreeSimulatorUseCases`.

## Risks / Trade-offs

- [The rule reads text, not types] → It has its own tests for each position a call can take. A value returned from a lambda counts as read, so some discards can escape it; it doesn't report false ones.
- [An older `taxilane` completes a worktree over an interrupted mark and doesn't mark it as done] → The sync provisions it once more. It needs two versions installed at once.
- [A removal that fails is still recorded] → As before, it only keeps a branch.
- An installer can outlive a Taxilane that is force-quit, so the next provisioning may run a second one in the same folder. Telling them apart needs the child's identity, which the command port doesn't expose. It is left out: it needs a force-quit and a retry within that install, and the folder can be installed again.
- After an interruption, a folder the user repaired by hand is installed once more by the next provisioning, since Taxilane can't tell it is complete.

## Migration Plan

None: old marks and the sync's state file are read as they are. Rolling back is safe, since older versions only look at whether the mark exists.
