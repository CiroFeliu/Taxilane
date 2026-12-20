# Design

## Context

`HostNotificationSetup.startInBackground` builds `<java.home>/bin/java -cp <java.class.path> dev.taxilane.cli.MainKt …`. What each installation has:

| Started as | `jpackage.app-path` | `<java.home>/bin/java` |
|---|---|---|
| macOS app, Linux `.deb` (`taxilane` links to the app's launcher) | the launcher | missing, jpackage strips it |
| Windows `taxilane.cmd`, Scoop shim (`runtime\bin\java.exe -cp …`) | unset | `java.exe`, copied back by the build |
| Windows `Taxilane.exe` with arguments | the launcher | `java.exe` |
| Gradle, tests | unset | the JDK's |

Reproduced on macOS with a `createDistributable` build, an isolated home and a stand-in `herdr`: `hook session-start` exits 1 with the error of #443, while the same background command run through the app's launcher exits 0 and reports to Herdr. Linux wasn't reproduced; it is deduced from the same jpackage behaviour, and the smoke test covers it.

The app's `main` already runs the command line when it gets arguments, so its launcher accepts every `taxilane` command.

## Goals / Non-Goals

**Goals:** one way to start background commands that holds for every installation, and whose failure never reaches the caller.

**Non-Goals:** noticing a background command that starts and fails later (they swallow their own failures by design); changing what the background commands do.

## Decisions

### The app's launcher when there is one, `java` otherwise

`jpackage.app-path` is set only when jpackage's launcher started the JVM, which is when a launcher exists to run again. JDK 21's launchers don't tell a nested start from a first one through the environment, and the Windows one lets child processes outlive it (`JOB_OBJECT_LIMIT_SILENT_BREAKAWAY_OK`).

Discarded: keeping `bin/java` in the macOS and Linux runtimes, as the Windows build does. It adds one more executable to sign and notarize, and leaves the command depending on the shape of the runtime.

### A launcher of its own

The start moves from `HostNotificationSetup` to `SelfCommandLauncher`, which implements `BackgroundCommandLauncher`; `HostNotificationSetup` delegates to it. It takes the app's launcher, the JVM's values and the diagnostics log as parameters, so tests cover every installation on any system.

### Failures stop in the launcher

It catches the `IOException` of the start and records a `BACKGROUND_TASK` entry with the first two arguments (`hook herdr-state`, `orca sync`), which name the command; the rest hold sessions and paths. Catching it there covers the three callers and any future one. Discarded: catching in each caller, which the next one would forget.

### The command line runs headless

`hook notify-pending` now runs as the app's own executable, and it draws the notification's badge with AWT, which on macOS registers the process as an app: a windowless Taxilane in the Dock that opening the app could activate instead of starting it. A process that draws the same way appears in `lsappinfo list`, and doesn't with `java.awt.headless=true`. `runTaxilane` sets that property first, for both entry points; the badge is the command line's only use of AWT. An architecture test keeps the property as its first statement. The packaged app's own notification wasn't tried, since it would post a real one on the developer's machine.

### The barrier is the packaged smoke test

Unit tests run on a JDK and can't see a missing `bin/java`. On macOS and Linux a shared script puts a stand-in `herdr` first on the `PATH` and waits for the pane's clear, which proves the background command ran to its end. Windows looks for `herdr.exe`, which a script can't stand in for, so there the check is the hook's result and the absence of a `BACKGROUND_TASK` entry. That is enough for the failure fixed here, and Windows never had it.

## Risks / Trade-offs

- [The smoke test only runs on release branches or by hand, so a pull request can bring the failure back] → It can't reach a release: publishing waits for it. It is started by hand on this branch before opening the pull request.
- [A broken installation adds an entry per hook] → The log is bounded to about 3 MB.
