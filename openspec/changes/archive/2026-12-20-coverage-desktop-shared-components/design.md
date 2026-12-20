# Design

## Context

`ui/components` holds the pieces every view shares. `ui/worktree` was covered by `coverage-desktop-worktrees` except for 41 branches and 3 lines in composables' lambdas, left for this change; later changes (the Herdr app as a runner, among others) added a few more.

Kover excludes functions annotated `@Composable`, but the lambdas inside them are compiled into separate methods without the annotation, so it counts them. Most of what is uncovered here is the missing side of an `if`, a `?.let` or a `takeIf` inside those lambdas.

Measured on macOS on `develop` at 3100d95c, with the end-to-end tests:

| File | Lines uncovered | Branches uncovered |
|---|---|---|
| `components/TaxilaneMenu.kt` | 4 of 89 | 9 of 36 |
| `components/SectionCard.kt` | 9 of 19 | 8 of 10 |
| `components/KeyboardShortcuts.kt` | 1 of 13 | 8 of 18 |
| `components/ActionBar.kt` | 0 of 15 | 5 of 12 |
| `components/ErrorNotice.kt` | 1 of 27 | 4 of 16 |
| `components/SurfaceStates.kt` | 0 of 23 | 4 of 16 |
| `components/MarkdownText.kt` | 1 of 62 | 2 of 34 |
| `components/ShownErrorLog.kt` | 0 of 11 | 2 of 14 |
| `components/PlatformHelpers.kt` | 1 of 2 | 0 |
| `TaxilaneDialog`, `PropertyList`, `DataRow`, `StatusChip`, `Selector`, `Interactive` | 0 | 6 |
| `ui/components` | 17 of 596 | 48 of 246 |
| `worktree/WorktreeListPane.kt` | 2 of 265 | 22 of 150 |
| `worktree/WorktreeActionBar.kt` | 0 of 15 | 6 of 18 |
| `worktree/WorktreeActions.kt` | 0 of 4 | 6 of 8 |
| `worktree/WorktreeBoard.kt` | 0 of 675 | 4 of 666 |
| `worktree/inspector/ResourcesSection.kt` | 0 of 109 | 4 of 84 |
| `worktree/RunnerWorktreeState.kt` | 0 of 30 | 3 of 22 |
| `worktree/CleanupDialog.kt` | 1 of 81 | 3 of 36 |
| `worktree/ViewHeaderRow.kt` | 0 of 48 | 2 of 18 |
| `worktree/ActiveChangeRow.kt` | 0 of 36 | 1 of 12 |
| `worktree/ProjectWorktrees.kt` | 0 of 730 | 1 of 563 |
| `ui/worktree` and `ui/worktree/inspector` | 3 of 3,052 | 52 of 2,310 |
| `actions/ActionPresentation.kt` | 18 of 44 | 15 of 56 |
| `actions/ActionSurfaces.kt` | 0 of 64 | 15 of 64 |
| `actions/ViewActionCatalog.kt` | 1 of 142 | 11 of 88 |
| `palette/CommandPalette.kt` | 0 of 78 | 8 of 40 |
| `palette/PaletteMatcher.kt` | 2 of 69 | 4 of 85 |
| `palette/PaletteItem.kt`, `palette/PaletteIndex.kt` | 0 | 2 |
| `FilePicker.kt` | 11 of 29 | 12 of 26 |
| `WindowActivity.kt` | 1 of 10 | 2 of 10 |
| `Platform.kt` | 0 of 2 | 2 of 6 |
| `theme/Elevation.kt` | 0 of 14 | 3 of 6 |
| `ui/actions`, `ui/palette`, `ui/theme` and the root of `ui` | 33 of 1,040 | 74 of 464 |
| whole desktop app outside composables | 399 of 13,981 (97.15%) | 384 of 8,434 (95.45%) |

## Goals / Non-Goals

**Goals:**

- 100% of the lines and branches of `ui/components`, `ui/worktree`, `ui/worktree/inspector`, `ui/actions`, `ui/palette`, `ui/theme` and the root of `ui`, or as close as tests can reach, with what is left listed here.
- Raise the desktop branch floor to the whole percentage measured after this change.

**Non-Goals:**

- The app's wiring (`dev.taxilane`, `smoke`, `diagnostics`, `infrastructure`) and what is left of `ui/shell`: the last change of the series.
- `ui/i18n` (14 lines, 13 branches) and `ui/machine` (0, 2), fully covered when their change was done and lowered by later ones. This change only records them in the roadmap.
- Changing how any component looks or behaves, beyond fixing a defect the tests find.
- Files the parallel changes own (the Claude Code hooks panel, the packaged app's launch, `status --watch`, `taxilane doctor`).

## Decisions

### Each component rendered alone, the list through its screen

A shared component is tested with a Compose UI test that renders only it, in the existing `*UiTest` class of that component, and asserts on what is shown or on the recorded call. Reaching the same branches through the views that use it would tie the test to a view and leave the component's contract implicit.

The worktree list, its rows and its action bar keep the approach of `coverage-desktop-worktrees`: `WorktreeScreen` over a real board from `WorktreeTestFixtures.kt`. Models and functions that don't need rendering (`removalRunnerNotices`, `trayWorktrees`, `changeRowMenu`, `ShownErrorLog`) get plain unit tests.

### The packages the roadmap didn't name

`ui/actions`, `ui/palette`, `ui/theme` and the root of `ui` belonged to no change of the series. Leaving them for a change of their own was considered; they are covered here because the worktrees' action bars and menus are built from `ui/actions`, and it leaves the app's wiring as the only change left.

`SwingFolderPicker` and FileKit's dialog open a real window, so their logic takes the dialog as a parameter and only the call that shows it can stay uncovered.

### `SectionCard` is deleted

No production code calls it; only `TitlesUiTest` does. Testing its collapsible mode would cover code no user can reach. The alternative, keeping it with tests, only makes the figure go up.

### Branches no input reaches

As in the earlier coverage changes, a branch the compiler generates but no input reaches is not excluded: the code is rewritten in an equivalent form whose branches all run, with the tests of both sides running.

Deleted, because no production code used them:

- `ActionSpec.toMenuItem`, `ActionIcon.MORE`, `OpenMenus.isAnyOpen` and the `icon` parameter of `StatusChip`.

Rewritten, with the same behavior:

- The primary action of `WorktreeCatalog`, `ViewCatalog` and `GroupCatalog` is no longer nullable: opening the folder, creating a worktree or a change, and opening all in Herdr always exist. Their callers (`WorktreeActionBar`, `ViewHeaderRow`, `ChangeGroupHeaderView`, `ActiveChangeRow`, the menus) drop the branch for a missing one. The other actions every catalog always has are read with `action(id)` instead of a nullable search.
- `withDefaultRunner` only receives runner actions, so it no longer splits them from others nor falls back to a label for an unknown runner.
- `TaxilaneMenu`'s `activate` reads the action from `MenuEntry.Activatable`, which only items and submenus implement, instead of an `else` for separators and titles; and it ignores an index that isn't actionable, which is what a disabled item activated by a screen reader reaches.
- `CommandPalette` no longer wraps `requestFocus` in `runCatching`: in the current Compose version it doesn't throw without a node, it only does nothing.
- `focusRing` and the header's text filter no longer check that the focus state changed, since `onFocusChanged` only reports changes.
- Chains of `?.let { … } ?: …` with a default that also covers a null result became an `if` or a `when` (`DataRow`, `Selector`, `WorktreeActionBar`, `PaletteEntry.key`, `Modifier.elevation`, the recents of `WorktreeBoard`), and the border of an elevated surface is built once, in `ElevationLevel.stroke`.
- `isMacOs` and the app's icon no longer handle a missing `os.name` property or a missing packaged resource.
- The body of some lambdas moved to its own line: when it shares the line with the composable that remembers it, Kover counts the composable's own jumps.

Left, on purpose:

- The line of `FilePicker.kt` that calls FileKit's dialog, and the default argument of `SwingFolderPicker` that shows Swing's: they open a real window.
- One branch of `CleanupDialog`, the zero for an orphaned derived data folder without a size: `DerivedDataFolder.sizeBytes` is nullable, but the cleanup always asks for the orphans to be measured.

### Length caps

`WorktreeBoard.kt` stays at its cap (1,275 lines), `ProjectWorktrees.kt` at 1,313 of 1,320 and `WorktreeListPane.kt` at 823 of 828. No cap is raised, and none of them dropped enough to lower it.

### Floors

Measured on macOS after the change, with the end-to-end tests: 348 of 13,942 (97.50% covered) lines and 211 of 8,311 (97.46% covered) branches uncovered in the whole desktop app outside its composables; in the packages of this change, 1 line and 1 branch. The branch floor goes from 95 to 97 and the line floor stays at 97. They are measured again after bringing in `develop`.

### No extra barrier

The branch floor is the barrier against losing this coverage. A per-package rule isn't possible: Kover 0.9's `verify` rules apply to the whole module.

## Risks / Trade-offs

- [UI tests of popups, focus and scrolling can be flaky] → Wait with `waitUntil` on a state, never sleep, pass the clock where the component already takes it, and don't depend on animations.
- [A test that only executes a lambda without asserting anything] → Every test asserts on state, on a recorded call or on the text shown.
- [Copying to the clipboard in a test would overwrite the user's] → Tests provide a recording `Clipboard` through `LocalClipboard`.
- [Rewriting code for coverage] → Only equivalent rewrites, with the tests of both sides running, and listed here.
- [Parallel changes move the figures or touch the roadmap] → The floors are re-measured and the roadmap lines merged when bringing in `develop`.
