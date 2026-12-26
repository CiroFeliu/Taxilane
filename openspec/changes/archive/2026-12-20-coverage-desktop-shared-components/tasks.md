# Tasks

## 1. Shared components

- [x] 1.1 Delete `SectionCard.kt` and its use in `TitlesUiTest`; verify the module compiles and `TitlesUiTest` passes
- [x] 1.2 Cover `TaxilaneMenu` (keyboard movement with no actionable entry, Escape with nothing open, submenu activation, position at the window's right and bottom edges) in `TaxilaneMenuUiTest`; verify with `./gradlew :desktopApp:koverXmlReport` that the file has no missed lines or branches
- [x] 1.3 Cover `KeyboardShortcuts`, `ActionBar`, `ErrorNotice` and `SurfaceStates` with UI tests; verify the same way
- [x] 1.4 Cover `MarkdownText`, `ShownErrorLog`, `PlatformHelpers`, `TaxilaneDialog`, `PropertyList`, `DataRow`, `StatusChip`, `Selector` and `Interactive`; verify that `ui/components` has no missed lines or branches, or only what design.md lists as left

## 2. Worktrees

- [x] 2.1 Cover `WorktreeListPane` (scroll to a selection under the header or out of view, the notice of every kind of failure, the row's selection and copy callbacks, keys with modifiers); verify the same way
- [x] 2.2 Cover `WorktreeActionBar` and `WorktreeActions` (labels with and without a shortcut or an agent, opening in progress, copying the path, the default runner's preferences); verify the same way
- [x] 2.3 Cover `WorktreeBoard`, `ProjectWorktrees`, `RunnerWorktreeState` and `ActiveChangeRow` with unit tests; verify the same way
- [x] 2.4 Cover `CleanupDialog`, `ViewHeaderRow` and the inspector's `ResourcesSection` with UI tests; verify that `ui/worktree` and `ui/worktree/inspector` have no missed lines or branches, or only what design.md lists as left

## 3. Actions, palette, theme and the root of `ui`

- [x] 3.1 Cover `ActionPresentation`, `ActionSurfaces` and `ViewActionCatalog` with unit tests; verify the same way
- [x] 3.2 Cover `CommandPalette`, `PaletteItem`, `PaletteIndex` and `PaletteMatcher`; verify the same way
- [x] 3.3 Cover `Elevation`, `FilePicker`, `WindowActivity` and `Platform`; verify the same way

## 4. Unreachable branches

- [x] 4.1 Rewrite any branch no input reaches in an equivalent form, within the length caps, and record it in design.md; verify the existing tests and the architecture tests pass

## 5. Floors and docs

- [x] 5.1 Raise the desktop floors in `desktopApp/build.gradle.kts` to the measured whole percentages and record the figures and what is left in design.md
- [x] 5.2 Update the roadmap item in `docs/roadmap.md` and `docs/roadmap.es.md`: the new floors, the packages covered here, and the app's wiring as the only one left
- [x] 5.3 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet test against `origin/develop`, and verify they pass

## Workflow follow-up

- Review the change with `code-review high`, archive it, bring in `origin/develop`, re-measure the floors and open the pull request against `develop`, assigned to CiroFeliu.

## Handoff note

- Done: tests, coverage rules, detekt and the ratchet pass, and `code-review high` had no important findings.
- Left, in order: bring in `develop`, whose cap of users of the legacy file manager fake went down meanwhile, re-measure the floors, run the checks again and open the pull request against `develop`.
- Nothing is left out of the plan. What stays uncovered, and why, is in design.md.
