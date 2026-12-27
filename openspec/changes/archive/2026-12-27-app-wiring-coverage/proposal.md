# Proposal

## Why

The roadmap's "Reliability on any machine" asks for the desktop app's coverage outside its composables to reach 100%, one package per change, and only the app's wiring is left. It is the least tested part of the app: 258 of the 345 uncovered lines and 116 of the 230 uncovered branches are in `dev.taxilane`, most of them in `AppContainer`, which connects every view to the engine. A callback connected to the wrong use case compiles, and today nobody notices until a user presses the button.

Earlier changes of the series left a few lines for this one, and later features left others uncovered in packages that had reached 100%. This change closes both, so the series ends here.

## What Changes

- Tests run `AppContainer`'s wiring over the engine's fakes: the machine views' actions, the worktrees' use cases, the multirepo setup, the simulator setup, the installation check and the runners.
- `AppContainer` takes the engine's ports, the clipboard and the source of releases as a parameter whose default is the real ones, so no test reaches the machine's daemons, simulators, clipboard or network.
- The app's start (command line, packaged smoke test or window), the menu bar icon's actions, the old open shortcut, and bringing the app to the front and setting its Dock icon move out of `main.kt` into functions with tests.
- The packaged smoke test's scenario and launch are covered, including the failures it reports.
- What other packages have uncovered is covered: the shell, the texts, the machine views, the worktrees, the multirepos, the diagnostics, the notifications and the folder picker.
- `MachineUseCases` loses its defaults, which only tests use: forgetting to connect one stops compiling.
- Branches no input reaches are rewritten in an equivalent form instead of being excluded, and listed with their reason in design.md.
- The desktop floors in `desktopApp/build.gradle.kts` go from 97 to the whole percentages measured after this change (99 expected for both).
- The roadmap loses the item this change completes.

The app looks and behaves the same.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

None: the tests check behavior the existing specs already require, and `test-coverage` already says the floors go up with the coverage. If the tests find a defect, its fix and the requirement it breaks are added to this change's specs before it is fixed.

## Impact

- Tests: new and extended tests under `desktopApp/src/test/kotlin/dev/taxilane/`.
- Production code: `AppContainer.kt`, `main.kt`, `MachineUseCases.kt`, `Startup.kt` and `smoke/`; small seams in `ui/shell`, `infrastructure` and `diagnostics`; equivalent rewrites elsewhere.
- Build: `desktopApp/build.gradle.kts` (floors), and the length caps of `AppContainer.kt` and `main.kt` in `ArchitectureExceptions.kt`, which can only go down.
- Docs: `docs/roadmap.md` and `docs/roadmap.es.md`.
- Parallel work: `orca-skipped-devices` is changing `ui/multirepo/NewChangeDialog.kt`, `ui/worktree/WorktreeSuccessMessage.kt` and the text tables, and `overlap-mark` will change the worktrees' rows and inspector. This change only adds tests for those files, and does it last, after bringing in `develop`.
