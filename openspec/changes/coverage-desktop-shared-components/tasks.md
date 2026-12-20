# Tasks

## 1. Shared components

- [ ] 1.1 Delete `SectionCard.kt` and its use in `TitlesUiTest`; verify the module compiles and `TitlesUiTest` passes
- [ ] 1.2 Cover `TaxilaneMenu` (keyboard movement with no actionable entry, Escape with nothing open, submenu activation, position at the window's right and bottom edges) in `TaxilaneMenuUiTest`; verify with `./gradlew :desktopApp:koverXmlReport` that the file has no missed lines or branches
- [ ] 1.3 Cover `KeyboardShortcuts`, `ActionBar`, `ErrorNotice` and `SurfaceStates` with UI tests; verify the same way
- [ ] 1.4 Cover `MarkdownText`, `ShownErrorLog`, `PlatformHelpers`, `TaxilaneDialog`, `PropertyList`, `DataRow`, `StatusChip`, `Selector` and `Interactive`; verify that `ui/components` has no missed lines or branches, or only what design.md lists as left

## 2. Worktrees

- [ ] 2.1 Cover `WorktreeListPane` (scroll to a selection under the header or out of view, the notice of every kind of failure, the row's selection and copy callbacks, keys with modifiers); verify the same way
- [ ] 2.2 Cover `WorktreeActionBar` and `WorktreeActions` (labels with and without a shortcut or an agent, opening in progress, copying the path, the default runner's preferences); verify the same way
- [ ] 2.3 Cover `WorktreeBoard`, `ProjectWorktrees`, `RunnerWorktreeState` and `ActiveChangeRow` with unit tests; verify the same way
- [ ] 2.4 Cover `CleanupDialog`, `ViewHeaderRow` and the inspector's `ResourcesSection` with UI tests; verify that `ui/worktree` and `ui/worktree/inspector` have no missed lines or branches, or only what design.md lists as left

## 3. Unreachable branches

- [ ] 3.1 Rewrite any branch no input reaches in an equivalent form, within the length caps, and record it in design.md; verify the existing tests and the architecture tests pass

## 4. Floors and docs

- [ ] 4.1 Raise the desktop floors in `desktopApp/build.gradle.kts` to the measured whole percentages and record the figures and what is left in design.md
- [ ] 4.2 Update the roadmap item in `docs/roadmap.md` and `docs/roadmap.es.md`: the new floors, the shared components and the worktrees as covered, and the packages left before the app's wiring
- [ ] 4.3 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet test against `origin/develop`, and verify they pass

## Workflow follow-up

- Review the change with `code-review high`, archive it, bring in `origin/develop`, re-measure the floors and open the pull request against `develop`, assigned to CiroFeliu.
