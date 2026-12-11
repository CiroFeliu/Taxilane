# Design

## Context

`VersionedJsonFile.update` returns the `LocalFileUnreadable` it met, after keeping the unreadable file as `<file>.unreadable-<timestamp>` and writing the transformed empty value. `JsonSettingsFile` records it for the shell's notice; `JsonProjectRepository` drops it. The `ProjectRepository` port already lets `list()` throw `LocalFileUnreadable`, and every use case that calls `save()`/`delete()` runs inside `runCatching`/`runSuspendCatching`.

The desktop paths that can write over a file that became unreadable after loading are the fetch option and project removal in the shell, the project settings form (it reads the other projects once, swallowing a read error) and the tour. The CLI's paths (`project add`, `project remove`) list the projects first, so they fail on the read before writing.

## Goals / Non-Goals

**Goals:**
- A save or removal that replaces an unreadable projects file reaches its caller as a typed error.
- The desktop app tells the user the file was replaced and where the previous one is, and no caller treats the completed write as a failed one.

**Non-Goals:**
- Refusing the write and leaving the corrupt file in place: the shared `VersionedJsonFile` behaviour (keep a copy, then write) stays as the `machine-data-files` capability defines it.
- Restoring the lost projects from the kept copy.
- `ShellViewModel.removeProject` rethrowing failures other than this one (a newer file, an I/O error): unchanged from before.

## Decisions

- **A new typed error, `ProjectsFileReplaced`, thrown after the write.** It is a `WorktreeError`, so the typed-throws rule holds and the use cases turn it into a `Result` failure. It differs from `LocalFileUnreadable` because the situation differs: the file now reads fine and holds only the latest change, so the startup notice ("no projects are shown, fix the file") would send the user to fix the wrong file. Discarded: rethrowing `LocalFileUnreadable` with the existing notice, which the code review showed gives wrong instructions; changing the port to return `Result`, which touches every fake of the port for the same outcome.
- **The desktop app absorbs the error in a decorator.** `ReportingProjectRepository` wraps the store in `AppContainer` before the engine is built from the ports, so the engine's use cases (multirepo registration among them) write through it too. It catches `ProjectsFileReplaced` from `save`/`delete`, keeps it until acknowledged and lets every other failure through. Callers see a completed write, which it is, so the settings form doesn't stay open and register the project twice on a second save, and the tour doesn't fail and then refuse a retry because its folder exists. Both were found by the code review of the first approach, which threw to every caller.
- **The shell reads it where it reloads the projects.** `loadProjects()` adds the kept problem after a successful read, the same place that clears the unreadable-file problem, so every path that writes and reloads (fetch option, removal, settings form, tour, catalog refresh) shows it without code of its own. It counts as a projects-file problem, so the recent projects aren't pruned against the replaced file while it is shown. Dismissing the notices acknowledges it in the decorator only when it was among the problems shown, so a replacement recorded by a background write after the last reload isn't lost.

## Risks / Trade-offs

- Once the notice is dismissed, the next reload prunes the recent projects and worktrees against the new file. Restoring the kept copy afterwards brings the projects back but not their place in the recents. Keeping a flag until the catalog changes again was discarded as more state for a rare case.
- A use case run from the CLI, which has no decorator, returns a failure although its project was written. Those paths read the file first in practice; if one doesn't, the message names the file and the kept copy, and a retry succeeds because the file is readable again.
