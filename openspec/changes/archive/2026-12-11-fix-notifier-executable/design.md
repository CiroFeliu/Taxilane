# Design

## Context

See proposal.md - Why. The relevant pieces today:

- `buildNotifier` (`desktopApp/build.gradle.kts`) compiles and signs `Taxilane Notifications.app` into `build/app-resources/macos`. Compose's `prepareAppResources` and `createDistributable` copy those resources into `Taxilane.app/Contents/app/resources`, and the execute bits don't survive. A `doLast` on `createDistributable`/`createReleaseDistributable` already restores the bit of `**/resources/shogun`, the transition launcher, for the same reason. `packageReleaseDmg` packages that distributable, so the same `doLast` covers the release.
- `NotificationHelperLocator.locate` picks the first candidate helper that is a file; it doesn't look at the execute bit.
- `MacHelperNotifier.show` runs the helper through `runQuietly`, which drops a start failure, and ignores the `CommandResult`'s exit code.
- The command line posts through `HostNotificationSetup`, which builds `notificationPorts` with no diagnostics log. The desktop app builds them in `desktopNotificationServices`, and owns a `RotatingFileDiagnosticsLog` with a `Redactor` in `AppContainer`.
- `CheckInstallationUseCase` builds the report for `taxilane doctor` and for Help › Check Installation…; `InstallationReportText` renders it for the CLI and `EnglishInstallationTexts`/`SpanishInstallationTexts` for the app.

## Goals / Non-Goals

**Goals:**

- The installed helper is executable, and a bundled executable that loses its bit stops the build instead of reaching users.
- A broken helper is visible: in `taxilane doctor`, in Check Installation…, and in the diagnostics log.

**Non-Goals:**

- Showing helper failures to the user in the UI, or retrying a failed post.
- Detecting from `doctor` whether the user allowed notifications: that needs running the helper, and the check doesn't start programs other than to read versions.
- Cleaning `~/.taxilane/notifications/pending.json` (roadmap follow-up).

## Decisions

### Restore the bits by an explicit list, and check them by content

The `doLast` runs on `createDistributable`, `createReleaseDistributable` and their `…Impl` tasks. Compose 1.13 writes the app image in the `…Impl` jpackage task, which can run again while the wrapper stays up to date: with the step only on the wrapper, a local rebuild left the helper without its bit. It gives the execute bit to `**/resources/shogun` (as today) and to every file under `**/resources/**/Contents/MacOS/`, the executables of the app bundles Taxilane ships in its resources. After that it walks the resources and fails the task, naming the files, when a file starts with a Mach-O magic number (`FEEDFACE`, `FEEDFACF`, their byte-swapped forms, or `CAFEBABE` for universal binaries) or with `#!` and isn't executable. For Mach-O only the executable file type (`MH_EXECUTE`) counts, so a dylib or bundle doesn't need the bit, and a `CAFEBABE` file counts only when its second word is a small architecture count, which tells universal binaries from Java class files.

Why both: restoring by content alone would fix everything and leave nothing to check, so a new bundled executable would never be noticed by a person. Restoring by a list and checking by content makes the build fail the day someone adds an executable that isn't in the list, so they decide where it goes. This is the change's barrier, and the reason it lives in the build script rather than a unit test: the bits are lost by Compose's copy, which only the real task reproduces.

Alternatives: fixing the copy so it keeps the bits (Compose's `prepareAppResources` and the jpackage image are not ours to configure, and the `shogun` workaround shows the bits are lost after our `Sync` sets them); a unit test of a helper function in `buildSrc` (the project has no `buildSrc`, and a test of the function wouldn't catch the task skipping it).

### A second barrier on the installed app

`.github/smoke/smoke-macos.sh` runs `taxilane doctor --json` after the app installs the command, and expects the `notification-helper` check to be `passed`. That checks the artifact users get, from the dmg, after signing and notarization, which the build-time check can't see. It runs in the release candidate and release workflows on both Mac architectures. `doctor`'s exit code is ignored there: the smoke machine may warn or fail on checks unrelated to this one.

### The doctor check

- New finding `InstallationFinding.NotificationHelper(executable: String?, runnable: Boolean)`, id `notification-helper`. `executable` is null when no helper was found.
- State: no helper → warning (notifications are optional, and a development run of the CLI has no app); found and not executable → failed (the installation is broken, and `doctor` exits with 1); found and executable → passed.
- `CheckInstallationUseCase` takes `notificationHelper: suspend () -> InstallationFinding.NotificationHelper?`, a required parameter (the ratchet doesn't let a use case's default count grow). Null means "not on macOS" and adds no check. It goes right after the agent tools.
- The function is built in `core` infrastructure, next to the locator: `NotificationHelperLocator.inspect(os, resourcesDirectory, javaHome, userHome, isFile, isExecutable)`. It returns null off macOS and otherwise uses `locate` to find the same helper the notifier would use, so the check and the notifier agree. The CLI and the app pass `File::isFile` and `File::canExecute`.
- Fix texts: failed → `chmod +x "<executable>"`, or reinstall Taxilane (`brew reinstall --cask taxilane` when installed with Homebrew, otherwise the dmg); warning → install the desktop app in /Applications or ~/Applications to get notifications from the command line.

### Recording helper failures

- `MacHelperNotifier` takes a `DiagnosticsLog` and a clock (`now: () -> Instant`). A start failure (the executor's `CommandExecutionException`, which also covers the 30-second timeout) records "Notification helper couldn't be started: <reason>" with the cause's stack trace. The cause is used rather than the exception itself because the exception's message holds the whole command line, with the notification's title and body, which name branches and projects the command line's redactor doesn't know. A non-zero exit records "Notification helper exited with <code>: <meaning>", where the meaning is "wrong arguments" (2), "notification permission denied" (3), "posting failed" (4), and otherwise the helper's trimmed standard error.
- A failure whose message equals the log's last entry, also of this kind, isn't recorded again. A user who denied the permission would otherwise add an entry for every notification, from the app and from every hook, and push the errors and freezes the diagnostic report exists for out of its last 50 entries. The check reads the log back (`recent(1)`), because the command line is a new process each time and can't remember the last failure in memory; it only runs after a failure. A timeout (`CommandExecutionException.TimedOut`) is recorded as "didn't finish within 30s" rather than as a start failure.
- Only `CommandExecutionException` is caught: it is what the executor throws for a program that can't start or doesn't finish, and another exception is a bug that shouldn't be hidden (the old `runQuietly` swallowed everything).
- New `DiagnosticKind.NOTIFICATION_FAILED`, so these entries are told apart from errors shown to the user. Older Taxilane versions reading a log with this kind skip the line, as `decode` already does for unknown kinds.
- `notificationPorts` takes the `DiagnosticsLog`. The desktop app passes its own. The command line (`HostNotificationSetup`) builds a `RotatingFileDiagnosticsLog` on `~/.taxilane/logs` with a `Redactor` for the home folder and user name; it has no project or branch list at hand, and the messages carry neither.
- `Redactor` moves from `domain/usecase` to `domain/model`: `infrastructure` may not depend on use cases, and `Redactor` is pure text logic like the splitters already in `domain/model`. The alternative, building the log in the CLI's composition root and passing it in, needed a seventh constructor parameter in `HostNotificationSetup`, a new detekt `LongParameterList` finding.
- `desktopNotificationServices` and `desktopAgentNotifications` take the log and drop their `files` parameter, which they now derive from `environment.home` as `AppContainer` already did; that keeps them at five parameters, under detekt's `LongParameterList`.
- `NotifySendNotifier` keeps dropping failures: Linux is out of this change's scope, and `notify-send` failing is already covered by "the mechanism isn't available".

## Risks / Trade-offs

- [The command line writes to the diagnostics log while the desktop app also writes to it, and rotation only locks within one process] → Each writer appends whole lines and rotation is rare (1 MB, and repeated failures aren't recorded again); a line lost when two processes rotate at the same moment is acceptable for a diagnostics log. A file lock is left for when the log gets more writers.
- [A Mach-O or `#!` file that is meant to be data, not executable] → None exists today; if one appears, the build names it and the list or the check is adjusted deliberately.
- [The build-script check isn't covered by Kover] → The smoke test checks the same outcome on the installed app, and the check was seen failing before the fix (task 1.1).
- [Warning on every development run of `doctor` on a Mac without the app installed] → It is accurate (that CLI can't notify) and doesn't fail `doctor`.
