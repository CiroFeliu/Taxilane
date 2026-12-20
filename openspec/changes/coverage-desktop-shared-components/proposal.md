# Proposal

## Why

The roadmap's "Reliability on any machine" asks for the desktop app's coverage outside its composables to reach 100%, one package per change. The next one is the shared components (`ui/components`): the menus, dialogs, notices, fields, rows, chips and shortcuts every view is built from, where 17 lines and 48 branches run in no test. The worktrees' change also left branches of its list, rows and action bars for this one; with what has been added since, `ui/worktree` and its inspector now have 3 lines and 52 branches uncovered. A regression in any of them reaches every view unnoticed.

## What Changes

- Compose UI tests and unit tests cover the paths of `ui/components` no test reaches today: the menu's keyboard and position near the window's edges, the error notice's fix and retry actions, the Enter and new item shortcuts, the split button's busy and disabled states, the empty and error states, and the single branches of the other components.
- Tests cover what is left of `ui/worktree` and `ui/worktree/inspector`: the list's scroll and notices, the row's callbacks, the action bar's labels, the worktree actions, the board's notifications, the runners' marks, the cleanup dialog and the device rows.
- `SectionCard` is deleted: no production code uses it, only a test.
- Branches no input reaches are rewritten in an equivalent form instead of being excluded, and listed with their reason in design.md.
- The desktop branch floor in `desktopApp/build.gradle.kts` goes from 95 to the whole percentage measured after this change (96 expected). The line floor is expected to stay at 97.
- The roadmap item names what is left after this change, including the small packages its plan didn't name.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

None: the tests check the behavior the existing specs already require. If they find a defect, its fix and the requirement it breaks are added to this change's specs before it is fixed.

## Impact

- Tests: new and extended tests under `desktopApp/src/test/kotlin/dev/taxilane/ui/components/` and `.../ui/worktree/`.
- Production code: only in `ui/components`, `ui/worktree` and `ui/worktree/inspector`: the deletion of `SectionCard`, equivalent rewrites, small seams where a path can't be reached otherwise, and fixes for defects the tests find, if any.
- Build: `desktopApp/build.gradle.kts` (branch floor).
- Docs: `docs/roadmap.md` and `docs/roadmap.es.md`.
- Parallel work: the changes for #439, #443, #446, #447 and the Herdr plugin in `taxilane doctor` are open. This change stays out of their files, and re-measures the floors when bringing in `develop`.
