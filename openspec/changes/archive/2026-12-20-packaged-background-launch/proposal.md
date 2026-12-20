# Proposal

## Why

With Taxilane installed as an app on macOS, starting or resuming a Claude Code session inside Herdr reports a failed `SessionStart` hook (#443): the session gets neither its worktree's environment nor the workflow rules. Taxilane starts its background commands with `<java.home>/bin/java`, and the runtime jpackage bundles has no `bin` folder. The same start serves the agent notifications sent while the app is closed and the sync of Orca's board, so both are broken in the packaged app too. The tests run on a JDK, which has `bin/java`, so nothing caught it.

## What Changes

- In the packaged app, a background command starts through the app's own executable. `bin/java` is used when `taxilane` runs on a JVM directly: from a JDK in development, and through the `java.exe` the Windows `taxilane.cmd` runs.
- A background command that can't start no longer fails the command that asked for it. `hook session-start` still delivers the environment and the rules, and the failure goes to the diagnostics log.
- Commands run without a screen, so a notification drawn in the background doesn't show Taxilane in the Dock.
- The packaged smoke test runs the `SessionStart` hook with the installed command and checks its background command ran.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `command-line-tool`: background commands start from every installation, one that can't start doesn't fail its caller, and commands never show as an app.
- `local-diagnostics`: a background command that can't start is recorded.
- `packaged-smoke-test`: the installed command's background commands are checked on every operating system.

## Impact

- `core`: `HostNotificationSetup` and a new launcher next to it. The callers (`HerdrStateHook`, `AgentNotificationHook`, `OrcaBoardCommands`) don't change.
- `cli`: `Main.kt` runs headless.
- `.github/smoke/`: the macOS, Linux and Windows scripts, and a new shared check.
- Docs: `docs/architecture/notifications.md` and `docs/process/release.md`, with their Spanish translations.
- Closes #443.
