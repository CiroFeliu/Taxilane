# Proposal

Issue: #392 (https://github.com/CiroFeliu/Taxilane/issues/392)

## Why

`JsonProjectRepository.save()` and `delete()` ignore the `LocalFileUnreadable` that `VersionedJsonFile.update` returns. When `projects.json` can't be read at save time, the update keeps the unreadable file aside and writes a new one holding only the saved project, and nobody is told.

In the desktop app this happens when the file is corrupted after the app loaded it, for example by an external edit. Choosing "Fetch from origin first" in one project then rewrites `projects.json` with only that project, shows no notice, and the other projects are gone on the next load. Their data survives only in the kept copy, which the user doesn't know about. This breaks the `project-catalog` requirement that an unreadable file is never replaced silently.

## What Changes

- `JsonProjectRepository.save()` and `delete()` throw the typed `WorktreeError.LocalFileUnreadable` that the update returns, after the write, as `list()` already does for a read. The unreadable copy is still kept and the write still happens.
- The desktop shell shows its existing notice for an unreadable projects file when remembering the fetch option or removing a project hits that error, instead of reporting a failed fetch choice or crashing.
- Use cases that save or delete a project (adding, unregistering, the tour, configuring a multirepo) already return `Result`, so they now fail with that typed error and the CLI reports it.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `project-catalog`: the unreadable-file requirement gains a scenario for a projects file corrupted after the app loaded it, and states that a save or removal over it reports the problem.

## Impact

- `core/src/main/kotlin/dev/taxilane/infrastructure/JsonProjectRepository.kt` and `JsonProjectRepositoryTest`.
- `desktopApp/src/main/kotlin/dev/taxilane/ui/shell/ShellViewModel.kt` and `ShellViewModelStatesTest`.
- No change to `VersionedJsonFile`, the `ProjectRepository` port's signatures or the notice's texts.
