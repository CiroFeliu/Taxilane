# Design

## Context

Kover's `report.xml` for `desktopApp` differs between macOS and a headless Linux machine on the same commit (`9566dcf0`): macOS misses 397 lines and 395 branches, Linux 447 lines and 431 branches, and Linux fails `koverVerify` (96.75% of lines, 94.80% of branches). The differences come from two causes:

- **The real system decides a path.** `isMacOs` in `PaletteIndex.platformShortcutLabel`, the palette's secondary-action label, `KeyboardShortcuts.onNewItemShortcut`, the default of `keyShortcut` and the power source in `AppContainer`; `AppleSimulators.isSupported()` and `AppWindows.isSupported` in `AppContainer`'s provider checks, which the end-to-end tests run; and `MachineSimulatorStorage.isSupported` in `withSimulatorStorage`.
- **A test needs a display.** `AppMenuBarTest` renders a real `ComposeWindow` and skips itself when headless, so the menu bar's logic (36 lines) is only covered on macOS. `AppDesktopTest` builds real `AboutEvent`/`QuitEvent`/`AppReopenedEvent`, whose constructors call `Desktop.getDesktop()` and throw `HeadlessException`, so the app-menu handlers are only covered on macOS.

## Goals / Non-Goals

**Goals:**
- `desktopApp`'s report is the same on macOS and on headless Linux, except for code that can't run without a display.
- Linux meets the desktop app's floors.
- No behaviour of the app changes.

**Non-Goals:**
- Moving the `Quality` workflow to Linux, or touching any workflow: that's the follow-up change on `fix/quality-off-macos`.
- Covering `AwtAppDesktop` (`ui/shell/AppDesktop.kt`) on Linux. It only forwards to AWT's `Desktop`, which a headless JVM can't create (`Desktop.getDesktop()` throws). Its 6 lines and the `supported = true` branch of `systemDesktop` stay covered only where there is a display. Running the Linux job under a virtual display (`xvfb-run`) would cover them; that's a workflow decision for the follow-up change.

## Decisions

- **The menu bar is a pure model plus a renderer.** `appMenus(strings, commands, worktree, mac)` returns `List<AppMenu>` (`AppMenuEntry.Item` with label, action, `KeyShortcut` and enabled state, or `AppMenuEntry.Separator`); `AppMenuBar(menus)` only renders it, with the entries drawn by a named composable so a single lambda line is left to count. The handlers are grouped in `AppMenuCommands` and the worktree menu in `WorktreeMenu`, which also removes the composable's long parameter list and cyclomatic complexity from detekt's baseline. `AppMenusTest` covers the logic headless; `AppMenuBarTest` keeps one display test that checks the rendering. Alternative discarded: keeping the composable and passing `mac` from tests, which still needs a display.
- **App-menu handlers are invoked with `null` events.** The handlers ignore their event, and Java SAM conversions don't null-check it, so the test calls them without building AWT events. The reopen listener becomes a SAM lambda (`AppReopenedListener { onReopen() }`), which also fixes the `ObjectLiteralToLambda` baseline entry. The test of the default `systemDesktop()` no longer assumes a desktop: without one, nothing is installed, and the line runs on every machine.
- **One helper for the shortcut modifier.** `isShortcutModifier(meta, ctrl, mac = isMacOs)` replaces the three `if (isMacOs) event.isMetaPressed else event.isCtrlPressed` (palette, new-item shortcut, former open shortcut in `main.kt`). `platformShortcutLabel` gains `mac = isMacOs`, and the palette's secondary label becomes `platformShortcutLabel("↵", shift = false)`, which gives the same `⌘↵`/`Ctrl+↵`.
- **`AppContainer` delegates its OS-gated decisions.** `HostCapabilities.kt` holds `declaresSupportedProvider(supported, provisioning, repositoryPath, provider)` (used for the iOS simulator and the headless desktop app, with property references so no lambda is left in `AppContainer`) and `hostPowerSource(os, macPowerSource)`. The power source now follows `hostEnvironment.os` instead of `isMacOs`; both read `os.name`. `PmsetPowerSource` is still built in `AppContainer`, since infrastructure is only wired in the composition roots; building it on other systems only stores the executor.
- **Barrier: an architecture test.** `SystemBranches` fails when a line of the desktop app's production code reads `isMacOs` other than as a parameter default (`mac: Boolean = isMacOs`), a call argument, its declaration or an import, so `if (isMacOs)`, `isMacOs &&`, `takeIf { isMacOs }` or `val mac = isMacOs` all fail. Each exception is a file with its count of such lines, so a new one in a listed file still fails. Two composables are listed in `SYSTEM_BRANCH_EXCEPTIONS` with one line each, because coverage doesn't count composables and their branch only picks a label or an icon tint: `ui/shell/PreferencesWindow.kt` (menu bar or tray label) and `ui/tray/TrayIcons.kt` (`rememberTrayIconPainter`). Checking the reports on Linux in CI would be a stronger barrier; it comes with the follow-up change that moves `Quality` to Linux.

## Measurements

`./gradlew :desktopApp:koverXmlReport :desktopApp:koverVerify` on macOS and in a headless `eclipse-temurin:21-jdk` container (arm64), compared line by line:

| | macOS lines missed | Linux lines missed | macOS branches missed | Linux branches missed |
|---|---|---|---|---|
| Before (`9566dcf0`) | 397 (97.12%) | 447 (96.75%) | 395 (95.23%) | 431 (94.80%) |
| After | 397 (97.12%) | 403 (97.08%) | 381 (95.40%) | 381 (95.40%) |

After the change, the reports differ in:

- `ui/shell/AppDesktop.kt` lines 19, 20, 22–25 and the `supported = true` branch of line 29: `AwtAppDesktop`, which needs a display.
- `ui/shell/AppMenuBar.kt` line 12: the menu bar's rendering lambda, which needs a window.
- `AppContainer.kt` line 509 (`machineUseCases`): the branches after the `listDaemons` coroutine gets the real Gradle daemon listing back. The line is covered on both systems; the listing returns before the end-to-end test ends in the container and not on the Mac, the same in two runs on each. No code here picks a path by system: what differs is how long the real process listing takes on each machine, and core's tests cover that use case's paths on every system.
- `diagnostics/UiFreezeWatchdog.kt` lines 39 and 45, in one of three macOS runs only: whether the watchdog thread sees `running` turn false inside its probe loop depends on when the test stops it, on any system.

No floor is raised: macOS lines stay at 97.12% and branches move from 95.23% to 95.40%, without passing a whole percentage.

## Risks / Trade-offs

- The architecture test reads text line by line, so an argument that is itself a branch (`f(isMacOs)` where `f` picks a path without taking the system as a parameter) passes it. Acceptable: the rule aims at the habit, and the follow-up Linux job will catch what it misses.
- `AppMenuBar` keys each menu by its title, so inserting the Worktree menu doesn't make Compose reuse the View and Help menus for other ones. Found by the code review.
