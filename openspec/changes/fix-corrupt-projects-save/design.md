# Design

## Context

`VersionedJsonFile.update` returns the `LocalFileUnreadable` it met, after keeping the unreadable file as `<file>.unreadable-<timestamp>` and writing the transformed empty value. `JsonSettingsFile` records it for the shell's notice; `JsonProjectRepository` drops it. The `ProjectRepository` port already lets `list()` throw `LocalFileUnreadable`, and every caller of `save()`/`delete()` in a use case runs inside `runCatching`/`runSuspendCatching`.

The shell's notice for the projects file already reads "Fix the file. If you add or remove a project, the unreadable file is first kept next to it.", so it fits a save over the file without new texts.

## Goals / Non-Goals

**Goals:**
- A save or removal over an unreadable projects file reaches its caller as the typed error.
- The desktop app shows its existing projects-file notice in that case.

**Non-Goals:**
- Refusing the write and leaving the corrupt file in place: the shared `VersionedJsonFile` behaviour (keep a copy, then write) stays as the `machine-data-files` capability defines it.
- Restoring the lost projects from the kept copy.
- The project settings form: its save already returns `Result` and shows the error in the form with the same texts; `ProjectConfigViewModel.kt` is at its length cap and needs no change.

## Decisions

- **Throw the typed error from the adapter, not change the port to return `Result`.** `list()` already throws `LocalFileUnreadable` through this port, the typed-throws architecture rule allows `WorktreeError`, and the use cases turn it into a `Result` failure. Changing `save`/`delete` to return `Result<Unit>` or the problem would touch every fake and test double of the port for the same outcome. Discarded for that cost.
- **Throw after the write.** The copy is kept and the new file is written before the error surfaces, so a caller that ignores the failure leaves the same state as before; the difference is that it is now told.
- **The shell adds the problem after reloading the projects.** `loadProjects()` clears a projects-file problem whenever the file reads fine, and after the save it does. The shell therefore reloads first and then adds the error, deduplicated by path like the settings problem. Removing a project prunes the recent projects that are no longer in the file before the notice is added; that is consistent with what the file now holds.
- **Fetch choice: the projects notice replaces "fetch choice not saved".** The choice was saved; what was lost is the other projects, which is what the notice says.

## Risks / Trade-offs

- A use case that saved over an unreadable file now returns a failure although its project was written. The error message names the file and the kept copy, which is the information the user needs; a retry succeeds because the file is readable again.
