# Design

## Context

`AvdFolders` names a worktree's copy `<base>__taxilane_<folder>_<hash>`, where the hash is the first 8 hexadecimal digits of the SHA-256 of the worktree's path. A hash can't be turned back into a path, so the name alone doesn't say which worktree or repository a copy belongs to. A copy that matches no known worktree may belong to a project Taxilane doesn't have registered, or to one on another disk.

`WorktreeAvdRemoval` runs around the folder removal: it finds the copies and the emulator's serial before, and stops the emulator and deletes the copies after. It returns `AvdDeletion(deleted, failures)`, which `CleanupReport` flattens into `deletedAvds` and `avdFailures`.

Orphaned simulators (`DeleteSimulatorsUseCase.orphans`) are the ones named by Taxilane whose id no worktree has recorded. That rule isn't enough here: an AVD copy has no record outside its name.

## Goals / Non-Goals

**Goals:** the four gaps in the proposal, and never deleting an AVD that isn't certainly a copy made by Taxilane for a worktree that is gone.

**Non-Goals:** refreshing a copy; finding the copies of repositories other than the current one; a machine view of AVD copies; orphaned copies in the cleanup of a multirepo group.

## Decisions

### The copy carries its owner

`clone` writes `taxilane.ini` inside the copy's folder, before the copy's own `.ini`, with the copy's name, the repository's path and the worktree's path. `cloneAvd` takes the repository's path for that. When the copy already exists without the file, the next start writes it; if that fails, the start goes on and the copy stays without a record, which only means it won't be found as orphaned that way.

Discarded: a registry in `~/.taxilane`. It can be lost or get out of step with the AVD folder, and adds a machine file while the roadmap is reducing them. The record inside the folder is copied and deleted with it. Because it holds the copy's name, an AVD the user duplicates from a copy in Android Studio doesn't match it and is never touched.

### What proves a copy is orphaned

All of these must hold, and any doubt keeps the copy:

1. The name has the marker and ends in the key computed from the owner's worktree path. The hash ties the name to that exact path.
2. The owner is known, in one of two ways:
   - its record names this copy and this repository; or
   - it has no record, the AVD its name starts with still exists, and rebuilding the path as `<worktrees folder>/<folder name in the key>` gives the same hash. This covers the copies already on users' machines. The folders tried are the project's worktrees folder and `.claude/worktrees` in the repository, as configured and with links resolved, and only if they exist, so an unmounted disk proves nothing, and no other registered project uses them. The existing base tells a copy from an AVD the user duplicated from it as `Copy_of_…`.
3. Its `.ini`, when there is one, points to the copy's own folder in the AVD folder.
4. The worktree's folder doesn't exist, and Git doesn't list that path among the repository's worktrees, not even as missing or locked. Both paths are compared with links resolved from their nearest existing folder, since the worktree's own is missing.

If Git's list can't be read, nothing is orphaned and the failure is reported. A copy without a record whose folder name was shortened or had characters replaced can't be rebuilt, so it is kept.

Discarded: treating as orphaned every marked copy that no registered project claims, as simulators do. It would delete the copies of an unregistered repository.

Deleting a copy removes its record last, so a deletion that fails halfway can be retried.

`AvdFolders` answers 1 to 3 (`ownedAvds(repositoryPath, worktreeFolders)`, returning each name with its worktree path). The new `DeleteOrphanedAvdsUseCase` answers 4 through `FileManager` and the worktree list, and only for repositories that declare the emulator provider. It has no constructor defaults.

### Checked again when deleting

The cleanup looks for orphans again after the removals, as it does for simulators, and deletes only those. The app also leaves out any copy its dialog didn't list. Copies of worktrees removed in the same run are left out: the removal has already handled them and reported any failure.

### An emulator running an orphaned copy

The worktree's port record went away with it, so the serial can't be resolved. A worktree removed by hand with its emulator still on is a likely case, so the use case asks each attached emulator which AVD it runs, with `adb -s <serial> emu avd name` (new port method `runningAvd`). An emulator running an orphaned copy is stopped, waiting for it to exit as a removal does, and then the copy is deleted. The wait moves out of `WorktreeAvdRemoval` into a class both share.

If an attached emulator doesn't answer, or the SDK can't be found, no orphaned copy is deleted and the reason is reported, because one of them could be in use. Only an emulator that has just named an orphaned copy is ever stopped, and not when its serial is reserved by a worktree Git lists: that worktree was moved with its emulator on and still uses the copy, so it is kept and reported.

### An option for orphans, none for the worktree's own copies

Deleting the copies of the worktrees being removed stays unconditional. Orphans need an option, like orphaned simulators and DerivedData, because they aren't part of what `clean` lists by default. The maintainer chose `--prune-avds`; `--delete-avds` would suggest that without it no copy is deleted.

In a multirepo folder the option does nothing and says so on standard error, since the group plan has no place to list the orphans first. The app's group cleanup leaves orphans out too, as with simulators.

### Saying that an emulator was stopped

`AvdDeletion` gains `stoppedEmulators`, filled only when the emulator was running and has exited. `WorktreeAvdRemoval` reads its state before stopping it, because `stopSerials` reports every serial as stopped even if it wasn't running.

The CLI prints `stopped emulator <serial> to delete its AVD` once: serials already reported aren't repeated by `--stop-emulators` or by the resource release of `remove`. `emulatorsStopped` holds the union, and so does the app's count. The plan prints `would stop emulator <serial>` for a candidate that has a copy and a running emulator, with or without the option.

The spec said that no emulator is stopped without `--stop-emulators`, which stopped being true when copies were added. The delta corrects it.

### JSON

The plan adds `avdsToDelete`, `orphanedAvdsToDelete` and `emulatorsToStop` to `providers`. The existing lists mean "done" and stay empty in a dry run, as documented. With `--yes` the new ones are empty, and `avdsDeleted` includes the orphans, as `simulatorsDeleted` does.

A copy lookup that fails while planning is now reported on standard error instead of being taken as "no copies".

### One field in `CleanupReport`

`deletedAvds` and `avdFailures` become `avds: Map<String, AvdDeletion>`, by worktree path. The model vocabulary rule forbids new fields named after a platform. This replaces two exceptions (`CleanupReport.deletedAvds`, `CleanupReport.avdFailures`) with one (`CleanupReport.avds`), so the list shrinks, and `stoppedEmulators` needs no field of its own.

### Desktop app

`CleanupReport.hasIssues()` counts the copies that couldn't be deleted, and `CleanupIssues` adds a line for each with the existing descriptions of `AvdFailure` and `EmulatorDidNotExit`. A single removal builds the same report, so both paths share one notice.

The dialog's option sits after "also stop their emulators", with the orphans listed below it. Finding orphans follows the simulators' path: loaded with the project, and enough on their own to enable "Clean up".

### File length caps

`TaxilaneCli.kt`, `CommandJson.kt`, `AppContainer.kt`, `ProjectWorktrees.kt` and `WorktreeBoard.kt` are at their caps. The copies' part of `clean` goes to a new `CleanupAvds.kt` in `cli`; `CleanJson` and `cleanJson` move from `CommandJson.kt` to `CleanJson.kt`; the app's orphan state goes to `OrphanedAvds.kt`; `EmulatorUseCases` moves from `AppContainer.kt` to its own file; and the board's cleanup options become a holder in `CleanupOptions.kt`. Caps are lowered where a file ends more than 10 lines under.

### Barrier

`FakeAndroidSdk` stands for `LocalAndroidSdk` and has no contract battery. A new `AvdCopiesContract` runs the same scenarios on both (copy, record, list, ownership, delete), the real one on a temporary AVD folder with a fake command executor. The fake's copy names take the real key.

## Risks / Trade-offs

- [An AVD of the user's is deleted] → The four conditions, checked again right before deleting, with tests for each near miss: an AVD with the marker in its name, a duplicate of a copy, another repository's copy, a worktree on an unmounted disk, one that Git lists as missing.
- [A worktree moved to another path loses its old copy] → The key depends on the path, so once its emulator is closed that worktree never uses that copy again and makes a new one. The plan lists it before deleting.
- [The repository was moved, so the recorded path no longer matches] → Its orphaned copies are kept. Deleting them by hand remains possible.
- [An emulator that adb doesn't list runs an orphaned copy] → Its files are deleted under it. Only the copy of a worktree that is gone is affected.
- [`emu avd name` output differs between emulator versions] → The parser takes the first line that isn't empty or `OK`; anything unexpected counts as "didn't answer" and keeps the copies. The real output is checked read-only, on an emulator the maintainer has running.
- [Overlap with parallel changes in `TaxilaneCli.kt`] → Only the `clean` and `remove` blocks are touched; most code lives in new files.

## Migration Plan

Nothing to migrate. Copies without a record are recognised by their path or get the record on their next start.

## Open Questions

None.
