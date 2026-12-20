# Spec Delta

## ADDED Requirements

### Requirement: Background commands start from every installation
A command that leaves work to a background `taxilane` command SHALL start it with the same installation it runs from, whether that is the packaged app, the Windows `taxilane.cmd` or a JDK, without needing a Java installed on the machine.

#### Scenario: Packaged app on macOS or Linux
- **WHEN** Claude Code's `SessionStart` hook runs the packaged app's `taxilane` inside a Herdr pane, on a machine without Java
- **THEN** the background command runs and clears what Taxilane reported to that pane

#### Scenario: Windows command
- **WHEN** a hook runs through the installed `taxilane.cmd`
- **THEN** its background command runs with the app's bundled `java.exe`

#### Scenario: Development build
- **WHEN** `taxilane` runs from Gradle on a JDK
- **THEN** its background command runs with that JDK's `java`

### Requirement: A background command that can't start doesn't fail its caller
When a background command can't be started, the command that asked for it SHALL go on as if it had started, with the same output and exit code.

#### Scenario: Session start
- **WHEN** Claude Code's `SessionStart` hook runs inside a Herdr pane in a registered project's worktree and the background command can't be started
- **THEN** the hook delivers the worktree's environment, prints the workflow rules and exits with code 0

### Requirement: Commands never show as an app
A `taxilane` command, in the foreground or in the background, SHALL NOT register as a running app with the desktop.

#### Scenario: Notification drawn while the app is closed
- **WHEN** on macOS the desktop app is closed and a background command draws the badge of a notification
- **THEN** no Taxilane icon appears in the Dock, and opening Taxilane starts the app
