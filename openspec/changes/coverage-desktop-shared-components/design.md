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
| whole desktop app outside composables | 399 of 13,981 (97.15%) | 384 of 8,434 (95.45%) |

## Goals / Non-Goals

**Goals:**

- 100% of the lines and branches of `ui/components`, `ui/worktree` and `ui/worktree/inspector`, or as close as tests can reach, with what is left listed here.
- Raise the desktop branch floor to the whole percentage measured after this change.

**Non-Goals:**

- The app's wiring (`dev.taxilane`, `smoke`, `diagnostics`, `infrastructure`) and what is left of `ui/shell`: the last change of the series.
- `ui/actions` (19 lines, 41 branches), `ui/palette` (2, 14), `ui` (`FilePicker`, `WindowActivity`, `Platform`: 12, 16), `ui/theme` (0, 3), `ui/i18n` (14, 13) and `ui/machine` (0, 2). The roadmap's plan named none of the first four, and the last two were fully covered when their change was done. This change only records them in the roadmap.
- Changing how any component looks or behaves, beyond fixing a defect the tests find.
- Files the parallel changes own (the Claude Code hooks panel, the packaged app's launch, `status --watch`, `taxilane doctor`).

## Decisions

### Each component rendered alone, the list through its screen

A shared component is tested with a Compose UI test that renders only it, in the existing `*UiTest` class of that component, and asserts on what is shown or on the recorded call. Reaching the same branches through the views that use it would tie the test to a view and leave the component's contract implicit.

The worktree list, its rows and its action bar keep the approach of `coverage-desktop-worktrees`: `WorktreeScreen` over a real board from `WorktreeTestFixtures.kt`. Models and functions that don't need rendering (`removalRunnerNotices`, `trayWorktrees`, `changeRowMenu`, `ShownErrorLog`) get plain unit tests.

### `SectionCard` is deleted

No production code calls it; only `TitlesUiTest` does. Testing its collapsible mode would cover code no user can reach. The alternative, keeping it with tests, only makes the figure go up.

### Branches no input reaches

As in the earlier coverage changes, a branch the compiler generates but no input reaches is not excluded: the code is rewritten in an equivalent form whose branches all run, with the tests of both sides running. Candidates seen while planning, to be confirmed with the report:

- The `else` of `TaxilaneMenu`'s `activate`, since only actionable entries can be clicked or focused.
- The chained `?.let { … } ?: …` in `DataRow.cellModifier` and `WorktreeActionBar.withShortcut`, and the `agents.orEmpty()[…].orEmpty()` default in `openInHerdrApp`.
- The `when` over the sealed `MarkdownSpan` and over `ErrorFix`, whose default the compiler generates.
- The `emulator?.state ?: …` and `simulator?.state ?: …` chains of the device rows.

Each rewrite is listed here as it is made.

### Length caps

`WorktreeBoard.kt` is at its cap (1,275 lines), and `ProjectWorktrees.kt` (1,313 of 1,320) and `WorktreeListPane.kt` (821 of 828) are close. Rewrites there keep or reduce the length; if one needs room, code moves to its own file in the same change. No cap is raised.

### Floors

Covering everything in scope leaves about 379 uncovered lines of 13,962 (97.3%) and 284 uncovered branches of about 8,424 (96.6%), so the branch floor is expected to go from 95 to 96 and the line floor to stay at 97. The floors are set from the measured figures, not from this estimate, and measured again after bringing in `develop`.

### No extra barrier

The branch floor is the barrier against losing this coverage. A per-package rule isn't possible: Kover 0.9's `verify` rules apply to the whole module.

## Risks / Trade-offs

- [UI tests of popups, focus and scrolling can be flaky] → Wait with `waitUntil` on a state, never sleep, pass the clock where the component already takes it, and don't depend on animations.
- [A test that only executes a lambda without asserting anything] → Every test asserts on state, on a recorded call or on the text shown.
- [Copying to the clipboard in a test would overwrite the user's] → Tests provide a recording `Clipboard` through `LocalClipboard`.
- [Rewriting code for coverage] → Only equivalent rewrites, with the tests of both sides running, and listed here.
- [Parallel changes move the figures or touch the roadmap] → The floors are re-measured and the roadmap lines merged when bringing in `develop`.
