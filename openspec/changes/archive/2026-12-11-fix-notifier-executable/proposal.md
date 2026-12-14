# Proposal

## Why

The released macOS app shows no notification. In an app installed with the Homebrew cask, `Taxilane.app/Contents/app/resources/Taxilane Notifications.app/Contents/MacOS/taxilane-notifier` has mode `-rw-r--r--`, so starting it fails with "permission denied" (exit 126). With the execute bit restored by hand the helper asks for permission and posts, and its signature stays valid.

The packaging copies the app resources without their execute bits, and the step after `createDistributable` only gives the bit back to the transition `shogun` command. Nothing gives it back to the helper the `buildNotifier` task builds. `hotRun` uses `build/app-resources` directly, so development never shows the problem.

Nobody noticed because the notifier ignores both a helper that doesn't start and its exit code, `taxilane doctor` doesn't look at the helper, and no build or smoke test checks it.

## What Changes

- The macOS distributable gives the execute bit back to every executable it bundles in its resources, the helper included.
- The distributable task fails when a file in its resources is a Mach-O binary or a script (`#!`) without the execute bit, so a new bundled executable can't ship broken again.
- The macOS smoke test checks that `taxilane doctor` reports the installed helper as usable.
- `taxilane doctor` and Help › Check Installation… check, on macOS, that the notification helper is found and is executable. A missing helper is a warning; a helper that isn't executable fails, with the `chmod` that fixes it and reinstalling as the alternative.
- When the helper can't be started, or exits with a code other than 0, the failure is recorded in the diagnostics log (`~/.taxilane/logs/diagnostics.log`), from the desktop app and from the command line, with the meaning of the helper's codes (2 wrong arguments, 3 permission denied, 4 posting failed). The user still sees no error.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `installation-check`: new requirement to check the macOS notification helper.
- `agent-notifications`: the helper is bundled executable, and a failure to post is recorded in the diagnostics log instead of being silently dropped.
- `local-diagnostics`: the log also records failed notifications, from the desktop app and from the command line.

## Impact

- `desktopApp/build.gradle.kts`: the step after `createDistributable`/`createReleaseDistributable`.
- `.github/smoke/smoke-macos.sh`: one more expectation.
- `core`: `SystemNotifiers.kt` (`MacHelperNotifier`, `NotificationHelperLocator`), `NotificationPorts.kt`, `HostNotificationSetup.kt`, `InstallationCheck.kt`, `CheckInstallationUseCase.kt`, `InstallationReportText.kt`, `DiagnosticEntry.kt`, and their tests.
- `cli`: the wiring of `doctor`.
- `desktopApp`: the wiring of notifications and Check Installation…, and the English and Spanish texts of the new check.
- `docs/guide/cli.md`, `docs/guide/desktop-app.md` and their Spanish translations.
- Out of scope, as a roadmap follow-up: `~/.taxilane/notifications/pending.json` keeps entries for sessions whose record is gone, because the pending notifications are never cleaned when the session record is missing.
