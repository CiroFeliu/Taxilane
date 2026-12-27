# Tasks

## 1. The container over fakes

- [x] 1.1 Move `readComposeStates` and `composeProjectNameOf` to `ComposeWiring.kt` with unit tests over `fakeEngine`; verify the tests pass and `AppContainer.kt` is under its length cap
- [x] 1.2 Add `DesktopSystem` to `AppContainer` (engine ports, clipboard, source of releases) with the real ones by default, and the test helper that builds it over fakes and a temporary home; verify with a test that the container's settings and logs land in that home and that the end-to-end tests still pass
- [x] 1.3 Remove the defaults of `MachineUseCases` and give its tests a fixture; verify the module compiles and the machine views' tests pass

## 2. `AppContainer`'s wiring

- [x] 2.1 Cover the machine views' use cases (daemons, derived data, Compose, pools, emulators, simulators, Swift builds); verify with `./gradlew :desktopApp:koverXmlReport` that their lines and branches run
- [x] 2.2 Cover the worktrees' use cases, including a repository whose configuration can't be read, and a device shown in Orca when it starts; verify the same way
- [x] 2.3 Cover the multirepo setup, the workspace's project and `forgetMultirepo`, with temporary folders; verify the same way
- [x] 2.4 Cover the simulator setup, the installation check, the installed runners, the Orca sync, the tour's callbacks and the repository's inspection; verify the same way
- [x] 2.5 Cover `OrcaWiring` and the `NONE` values of `SimulatorSetup`, `OrcaUseCases`, `MavenUseCases` and `ComposeUseCases`; verify that `dev.taxilane` has nothing missed outside `main.kt` and `Startup.kt`

## 3. The start of the app and the smoke test

- [x] 3.1 Move the start's decision to `StartActions.kt` and cover each way of starting and exiting; verify the tests pass and `./gradlew :cli:run --args="status"` still works
- [x] 3.2 Move `runTrayAction` to `ui/tray` and `isFormerOpenShortcut` to `WindowShortcuts.kt`, with unit tests; verify with the coverage report
- [x] 3.3 Give `requestAppForeground`, `setDockIcon` and `installDiagnostics` their parameters and tests; verify with the coverage report
- [x] 3.4 Cover the failures of `SmokeTestScenario` with unit tests and `runSmokeTest` with an end-to-end test; verify that `smoke` has no missed lines or branches
- [x] 3.5 Start the app hidden with `taxilane headless start` and check that its window and its preferences open; verify with a capture and the list of windows (`AppMenuBarTest` covers the menu bar)

## 4. The shell, the adapters and the diagnostics

- [x] 4.1 Cover `ui/shell`: the legacy leftovers notice, the update notice over a fake source of releases, the default values and the single branches; verify it has nothing missed but the windows' content and the browser
- [x] 4.2 Cover `infrastructure`, `diagnostics` and `FilePicker`; verify they have nothing missed but the calls listed in design.md

## 5. What later features left uncovered

- [x] 5.1 Bring in `origin/develop` and measure again; verify the list in design.md matches the report
- [x] 5.2 Cover `ui/i18n` (the uninstall texts in both languages and the single branches) and `ui/machine`; verify with the coverage report
- [x] 5.3 Cover the branches of `ui/worktree` and `ui/multirepo` with tests only; verify with the coverage report, or list in design.md what an open session's file keeps

## 6. Floors, docs and checks

- [x] 6.1 Raise the desktop floors to the measured whole percentages, lower the length caps that allow it, and record in design.md the figures, the rewrites and what is left; verify with `./gradlew koverVerify`
- [x] 6.2 Remove the completed item from `docs/roadmap.md` and `docs/roadmap.es.md`, and `readComposeStates` from the maintenance item; verify with `mkdocs build`
- [x] 6.3 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, through the build turn; verify they pass

## Workflow follow-up

- Review the change with `code-review high`, archive it, bring in `origin/develop`, measure the floors again and open the pull request against `develop`, assigned to CiroFeliu.
