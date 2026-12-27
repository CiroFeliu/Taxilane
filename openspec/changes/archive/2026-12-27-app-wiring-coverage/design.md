# Design

## Context

See proposal.md for the motivation. Measured with Kover on macOS at 158dc8ff, with the end-to-end tests:

| Package | Lines uncovered | Branches uncovered | Where |
|---|---|---|---|
| `dev.taxilane` | 258 | 116 | `AppContainer` (193 and 75), `main` (41 and 40), `MachineUseCases` (7 lines), `SimulatorSetup` (6), `Startup` (4 and 1), `BuildToolUseCases` (4), `OrcaWiring` (2), `OrcaUseCases` (1) |
| `smoke` | 25 | 41 | `SmokeTestScenario` (10 and 38), `SmokeTestLaunch` (14 and 3), `SmokeTestReport` (1) |
| `ui/shell` | 22 | 22 | `LegacyLeftoversNotice` (11 and 6); the rest, 11 and 16 over 15 files |
| `ui/i18n` | 14 | 15 | the uninstall texts (14 and 10), five more branches |
| `infrastructure` | 14 | 2 | `TrayNotifier`, `AwtClipboardWriter`, `DesktopNotificationServices` |
| `diagnostics` | 6 | 10 | `DiagnosticsHooks`, `SecondaryWindowErrorHandler`, `UiFreezeWatchdog`, `DiagnosticsRedactor` |
| `ui/machine` | 4 | 7 | `MachineResourceModels` (4 and 4), three more branches |
| `ui` | 2 | 0 | `FilePicker` |
| `ui/worktree` | 0 | 13 | seven files |
| `ui/multirepo` | 0 | 4 | `NewChangeDialog`, `AddMultirepoDialog` |
| Whole desktop app outside composables | 345 of 14,187 (97.57%) | 230 of 8,610 (97.33%) | |

The roadmap's figures are out of date: the shell had 8 lines and 4 branches left, and now has 22 and 22, half of the lines in the legacy leftovers notice added since; the texts and the machine views had 14 and 15, and now have 18 and 22. `ui/worktree` and `ui/multirepo` had none and now have 17 branches.

Constraints:

- `AppContainer` builds its ports with `hostEnginePorts`, which runs real commands. Only the end-to-end tests create one, with an isolated home, but the commands they would run (`docker`, `xcrun`, `ps`) act on the real machine: stopping every Gradle daemon from such a test would stop the developer's.
- `AppContainer.kt` is at its length cap (985 lines) and `main.kt` is 8 lines under its own (453). Caps are never raised.
- Only `main.kt` and `AppContainer.kt` may use `infrastructure`, so code moved out of them receives what it needs.

## Goals / Non-Goals

**Goals:**

- Every line and branch the wiring can run without a window on screen or a real system dialog runs in a test that checks its result.
- No test of the wiring can reach the machine's real state.

**Non-Goals:**

- Splitting `AppContainer`, beyond what a test or its length cap needs. The roadmap has its own item for it.
- Removing the defaults of `WorktreeUseCases` and the `NONE` values of the other groups of use cases.
- Changing how the app looks or behaves, beyond fixing a defect the tests find.
- A per-package Kover rule: Kover 0.9's `verify` rules apply to the whole module.

## Decisions

### `AppContainer` over fake ports

`AppContainer` takes a second parameter, `DesktopSystem`: how to build the engine's ports from the host environment, the clipboard and the source of releases. Its default is the real one, so `main.kt`, the smoke test and the end-to-end tests call it as they do now.

The new tests build it with `fakeEnginePorts`, a `FakeClipboardWriter`, a fake `ReleaseSource` and a `SystemHostEnvironment` over a temporary home with no login shell. What `AppContainer` reads and writes itself (`settings.json`, the logs) lands in that home. One helper, `WiringWorld`, builds it for every test, so the isolation is written once.

- Discarded: covering it through the end-to-end tests. They would act on the real machine, as said above, and each one is an order of magnitude slower. They keep the journeys they already cover.
- Discarded: moving each group of callbacks to its own file over a `TaxilaneEngine`, as `OrcaWiring.kt` does. It works, but it is the split the roadmap plans separately, moves hundreds of lines while other sessions work on the app, and leaves what stays in `AppContainer` untested.

Each test runs a callback and checks what reached the fake or what came back: the daemon stopped, the simulator deleted, the repository's folder read. A test that only runs a line proves nothing about which use case it is connected to.

`AppContainer` now passes the host environment's system to the launchers of the folder and of Claude Desktop, which read the running one by default. It is the same value in production, and it lets the tests check macOS's commands on any machine.

### Room under the length cap

The parameter needs lines `AppContainer.kt` doesn't have. `readComposeStates` and `composeProjectNameOf` move to `ComposeWiring.kt` as a function over the engine, tested with `fakeEngine`. They are pure logic, 17 lines, and the roadmap's maintenance item already names them; the item drops that name. If the file ends more than 10 lines under its cap, the cap goes down.

### The start of the app

`main` decides between the command line, the packaged smoke test and the window, and ends the process in three places. The decision moves to `StartActions`, which receives the four things it can do (run the command line, run the smoke test, prepare the user's folder, open the window) and how to exit. `main` keeps one call that passes the real ones.

`runSmokeTest` receives how to create the container, and an end-to-end test runs it whole in the isolated home. The scenario's failures are covered by its existing unit test, with fakes.

### What `main.kt` does around the window

- `runTrayAction` moves to `ui/tray`, next to the menu's model, and is tested with a real `ShellViewModel` and board from the existing fixtures.
- `isFormerOpenShortcut` moves to `ui/shell/WindowShortcuts.kt`, next to the window's other shortcuts.
- `requestAppForeground` uses `AppDesktop`, the port the shell already has over `java.awt.Desktop`. `setDockIcon` receives a function that sets the icon, `null` where the system has no Dock.
- `installDiagnostics` moves to `diagnostics` and receives how to post to the interface thread. Its test restores the process's previous handler.

The body of `openWindow` stays: it is one composable, which Kover excludes.

### `MachineUseCases` without defaults

Eleven of its use cases have a default, and only tests rely on them: `AppContainer` is the only production caller and passes them all. Tests of those defaults would cover code no user reaches, and the defaults hide a missing connection, the mistake `required-engine-ports` removed from the engine. The class loses them and the tests get a fixture, `MachineUseCasesFixture`, with the same values. It is a class with a property per use case because detekt doesn't allow a function with that many parameters.

`SimulatorSetup.NONE` and the `NONE` of the other groups stay, since production code uses them as a default, and get a test each, as the earlier changes did.

### Adapters over AWT

`AwtClipboardWriter` and `AwtTrayBalloon` receive the clipboard and the way to add an icon to the tray, so tests neither overwrite the clipboard nor show a notification. Tests that need a display skip themselves on a headless machine, like the existing ones, and the adapters' uncovered lines there still meet the floors.

### Branches no input reaches

As in the earlier changes, they are rewritten in an equivalent form, with the tests of both sides running:

- Chained safe calls and `orEmpty()` on values that are never `null` became one check or a default: `ToolsPreferences.herdrAppInstalled`, the name of a worktree's Compose project, the Java home and the user's name read from the system, the stack of a frozen interface thread, the folder of a new multirepo and the reason a group is kept.
- `AppContainer` looks an editor's launcher up by its id in a map, instead of searching a list that always has it.
- `UninstallState.confirm` checked in its `finally` whether it was exiting; it now takes the lock back after an error or a failed item.
- `AppShell` checked the update notice before a composable that already returns without one. What the machine view and the project's settings do when they finish moved to `ShellActions.kt` as functions that return the callback.

`SmokeTestScenario` changes a little more, only in what it reports:

- A command whose state can't be read after installing it fails its step with the error. It passed before, because the state kept the value read before installing.
- The checks of the hooks and the tour that could never be reached on their own are merged with the ones that are, whose message now includes the error.
- The project's form is saved once: a new form never has changes to the repository's file to confirm, and if it had, the step fails and says so.

### Files other sessions are changing

`WorktreeSuccessMessage.kt`, `NewChangeDialog.kt`, the text tables and the worktrees' rows only get tests here, written last and after bringing in `develop`. If one of their branches needs a rewrite and its session is still open, it is left and listed below. Other sessions have since started editing `ClaudeHooksState.kt`, `ClaudeHooksViews.kt`, `CleanupIssues.kt`, `CleanupDialog.kt` and `WorktreeBoard.kt`, so the same applies to them. The roadmap keeps an item for those rewrites.

### What is left

25 lines and 17 branches of the desktop app outside its composables.

- Starting the real app (10 lines of `main.kt`): the arguments `main` passes to `StartActions`, the function that opens the window and its constants.
- Calls that show something on the real screen or act on the system (14 lines, 1 branch): the content lambdas of the preferences, installation check and about windows, the start-up error dialog, the system's browser and the one `AppContainer` opens for an update, FileKit's folder dialog, bringing the app to the front and the Dock's icon.
- One line of the installation check's wiring in `AppContainer`, a lookup its check only makes for a declared provider.
- Branches in files other sessions are editing (11): `ClaudeHooksState`, `ClaudeHooksViews`, `CleanupIssues`, `CleanupDialog`, `WorktreeBoard`, and the texts of a running build and of an agent that didn't start in Herdr, in both languages.
- Branches the compiler generates or no input reaches (5): one each in `AppContainer`, `ComposeWiring`, `Sidebar`, `ErrorDescription` and `AgentSessionLineModel`.

### Floors at 99, not a count of missed lines

Measured on macOS after the change, with the end-to-end tests: 25 of 14,195 lines (99.82%) and 17 of 8,554 branches (99.80%) uncovered. The floors go from 97 to 99, the highest whole percentage below it. `core` uses a maximum of missed branches instead, which is tighter. It isn't used here: the end-to-end tests reach some paths depending on timing, and a headless machine misses the adapters that need a display, both allowed by the `test-coverage` spec, so an exact count would fail at random.

The floors are the barrier against losing this coverage.

## Risks / Trade-offs

- [A test of the wiring reaches the real machine] → Every new one builds `AppContainer` through the helper, over fakes and a temporary home. The one that runs the smoke test is an end-to-end test, in the isolated home, and only does what the existing ones already do.
- [Tests that repeat the wiring line by line and break with every change] → They check the effect on a fake, not which method was called, and are grouped by what the user does.
- [Moving code out of `main.kt` changes how the app starts] → The packaged smoke test runs the real start on every system in CI, and the app is started hidden with `taxilane headless start` before the pull request.
- [Parallel changes move the figures or the length caps] → `develop` is brought in before the last group and before the pull request, and the floors are measured again.
- [The 1% under the floors is about 140 lines of room] → Accepted, for the reason given above. The quality dashboard shows the exact figure.
