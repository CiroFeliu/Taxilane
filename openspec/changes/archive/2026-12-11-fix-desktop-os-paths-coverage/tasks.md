# Tasks

## 1. Baseline

- [x] 1.1 Produce `desktopApp`'s Kover report on macOS and in a headless Linux container on `9566dcf0` and list the differing lines.

## 2. Menu bar and app menu

- [x] 2.1 Build the menu bar as a model (`appMenus`, `AppMenuCommands`, `WorktreeMenu`) in `ui/shell/AppMenus.kt`; reduce `AppMenuBar` to rendering it; update `main.kt`. Verify: `AppMenusTest` passes headless.
- [x] 2.2 Keep one display test in `AppMenuBarTest` for the rendering.
- [x] 2.3 Make the reopen listener a SAM lambda and test the app-menu handlers with `null` events and without assuming a desktop. Remove the stale detekt baseline entries.

## 3. Shortcuts and container

- [x] 3.1 Add `isShortcutModifier` and the `mac` parameter of `platformShortcutLabel`; use them in the palette, `KeyboardShortcuts` and `main.kt`; test both systems.
- [x] 3.2 Add `HostCapabilities.kt` (`declaresSupportedProvider`, `hostPowerSource`) and use it in `AppContainer`; test it with fakes.
- [x] 3.3 Test `withSimulatorStorage` with and without simulator storage support.

## 4. Barrier, docs and validation

- [x] 4.1 Add the `SystemBranches` architecture rule with its exceptions and tests; document it in `docs/architecture/overview.md` and `overview.es.md`.
- [x] 4.2 Compare the reports again on macOS and Linux; record the figures in this design.
- [x] 4.3 Merge `origin/develop`, run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`. Verify: all pass.
