# Proposal

## Why

The desktop app's Kover coverage depends on the system that measures it. On the same commit, macOS misses 397 lines and 395 branches of `desktopApp`, and Linux (a headless `eclipse-temurin:21-jdk` container) misses 447 lines and 431 branches, so `koverVerify` fails on Linux (96.75% of lines against the 97% floor, 94.80% of branches against 95%). `core` and `cli` already match line by line.

The gap blocks moving the `Quality` workflow (SonarQube Cloud) from a macOS runner to a Linux one, and it breaks the rule in `AGENTS.md`: code that depends on the operating system takes it as a parameter, so tests cover every system's path on any machine.

## What Changes

- The menu bar is built as a pure model (`appMenus`) that takes the system as a parameter, and the composable only renders it. Its tests no longer need a display.
- The macOS app-menu handlers are tested through the `AppDesktop` port with fakes and without real AWT events, which can't be built without a display.
- The shortcut modifier (`isShortcutModifier`) and the palette's shortcut labels (`platformShortcutLabel`) take the system as a parameter, and the palette's secondary-action label reuses the latter.
- `AppContainer` takes its OS-gated decisions from small tested functions: whether a provider counts (`declaresSupportedProvider`, for the iOS simulator and the headless desktop app) and the power source (`hostPowerSource`, from the host environment's system instead of `isMacOs`).
- `withSimulatorStorage` is tested with and without simulator storage support.
- No behaviour of the app changes.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `test-coverage`: new requirement: the desktop app's coverage doesn't depend on the system that measures it, except for the adapters that need a display.

## Impact

- `desktopApp`: `ui/shell/AppMenuBar.kt`, new `ui/shell/AppMenus.kt`, `ui/shell/MacAppMenu.kt`, `ui/Platform.kt`, `ui/palette/PaletteIndex.kt`, `ui/palette/CommandPalette.kt`, `ui/components/KeyboardShortcuts.kt`, `main.kt`, `AppContainer.kt`, new `HostCapabilities.kt`, and their tests.
- Out of scope: the workflows (`quality.yml`, `test-suite.yml`, `tests.yml`) and `cli/build.gradle.kts`. Moving `Quality` to Linux is a follow-up change.
