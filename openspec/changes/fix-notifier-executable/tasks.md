# Tasks

## 1. Packaging

- [ ] 1.1 Add the content check (Mach-O or `#!` without the execute bit fails, naming the files) to the `doLast` of `createDistributable`/`createReleaseDistributable` and see `./gradlew :desktopApp:createDistributable` fail on `taxilane-notifier`
- [ ] 1.2 Restore the execute bit of every file under `**/resources/**/Contents/MacOS/` next to `shogun`, and verify `createDistributable` passes and `ls -l` shows `taxilane-notifier` as `-rwxr-xr-x` in `build/compose/binaries/main/app/Taxilane.app/Contents/app/resources`, with `codesign --verify --deep --strict` still passing on the helper
- [ ] 1.3 Add to `.github/smoke/smoke-macos.sh` the `taxilane doctor --json` run and the expectation that the `notification-helper` check is `passed`, and verify the script with `bash -n`

## 2. Recording helper failures

- [ ] 2.1 Write failing tests in `SystemNotifiersTest` for a helper that can't be started and for exit codes 2, 3, 4 and an unknown code with its standard error, each recorded as `NOTIFICATION_FAILED`, and a successful post recording nothing
- [ ] 2.2 Add `DiagnosticKind.NOTIFICATION_FAILED` and make `MacHelperNotifier` record the failures through a `DiagnosticsLog`, and verify the tests of 2.1 pass
- [ ] 2.3 Pass the `DiagnosticsLog` through `notificationPorts`: the desktop app's own in `desktopNotificationServices`, and a redacted `RotatingFileDiagnosticsLog` on `~/.taxilane/logs` in `HostNotificationSetup`; verify with tests in `NotificationPortsTest`, `HostNotificationSetupTest` and `DesktopNotificationServicesTest`

## 3. The doctor check

- [ ] 3.1 Write failing tests for `NotificationHelperLocator.inspect` (off macOS, not found, found and executable, found and not executable) and for the new check's state in `CheckInstallationUseCaseTest`
- [ ] 3.2 Add `InstallationFinding.NotificationHelper`, `NotificationHelperLocator.inspect` and the `notificationHelper` parameter of `CheckInstallationUseCase`, and verify the tests of 3.1 pass
- [ ] 3.3 Render the check in `InstallationReportText` (summary and fix) and in the desktop app's English and Spanish installation texts, with tests in `InstallationReportTextTest` and `InstallationCheckUiTest`
- [ ] 3.4 Wire the check in `taxilane doctor` and in `AppContainer`'s Check Installation…, and verify a CLI test of `doctor --json` lists `notification-helper`
- [ ] 3.5 Document the check and the failed notifications in `docs/guide/cli.md`, `docs/guide/desktop-app.md` and their `.es.md` translations

## 4. Verification

- [ ] 4.1 Run `taxilane build run -- ./gradlew test koverVerify detekt detektBaselineCheck` and verify it passes
- [ ] 4.2 Run the built distributable's `taxilane doctor` against `build/compose/binaries/main/app/Taxilane.app` and verify the helper check passes
- [ ] 4.3 Add the `pending.json` cleanup follow-up to `docs/roadmap.md` and `docs/roadmap.es.md`

## Workflow follow-up

- `code-review high` on the uncommitted change, fixes, tests again.
- Archive the change, implementation commit and push.
- Ratchet against `origin/develop`, then the pull request against `develop`, assigned to CiroFeliu.
