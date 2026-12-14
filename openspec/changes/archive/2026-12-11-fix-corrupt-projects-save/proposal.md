# Proposal

Issue: #392 (https://github.com/CiroFeliu/Taxilane/issues/392)

## Why

`JsonProjectRepository.save()` and `delete()` ignore the `LocalFileUnreadable` that `VersionedJsonFile.update` returns. When `projects.json` can't be read at save time, the update keeps the unreadable file aside and writes a new one holding only the saved project, and nobody is told.

In the desktop app this happens when the file is corrupted after the app loaded it, for example by an external edit. Choosing "Fetch from origin first" in one project then rewrites `projects.json` with only that project, shows no notice, and the other projects are gone on the next load. Their data survives only in the kept copy, which the user doesn't know about. This breaks the `project-catalog` requirement that an unreadable file is never replaced silently.

## What Changes

- `JsonProjectRepository.save()` and `delete()` throw a new typed error, `ProjectsFileReplaced`, when the update replaced an unreadable `projects.json`. The unreadable copy is still kept and the write still happens, so the error comes after it.
- The desktop app wraps the repository in `ReportingProjectRepository`, which treats that error as a completed write and keeps it for the shell. The shell shows it as a notice of its own: the projects file couldn't be read, a new one was written with only the latest change, and the previous file is kept as `projects.json.unreadable-<date>` to restore. Remembering the fetch option, removing a project, saving the project settings form and creating the tour all go through it, so none of them reports a failed save for a write that happened.
- The use cases and the CLI get the typed error as a `Result` failure, as for any other repository error.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `project-catalog`: the unreadable-file requirement states that a save or removal that replaces an unreadable projects file reports it, and gains a scenario for a file corrupted after the app loaded it.

## Impact

- `core`: `JsonProjectRepository`, the new `domain/model/ProjectsFileReplaced.kt`, and their tests.
- `desktopApp`: the new `ui/shell/ReportingProjectRepository.kt`, its wiring in `AppContainer.kt` and `ShellViewModelFactory.kt`, `ShellViewModel`, the English and Spanish error texts and `ErrorDescription`.
- `docs/architecture/infrastructure.md` and `ui.md`, with their Spanish translations.
- No change to `VersionedJsonFile` or the `ProjectRepository` port's signatures.
