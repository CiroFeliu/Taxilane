# Spec Delta

## ADDED Requirements

### Requirement: Replacing the launcher keeps a working command
On macOS and Linux, the migration SHALL replace the `shogun` links ShogunAi created only when the new `taxilane` command is in a folder on the `PATH`. Otherwise it SHALL leave them untouched and report the launcher step as failed, naming the folder where `taxilane` is and asking to add it to the `PATH` and migrate again.

#### Scenario: No writable folder on the PATH
- **WHEN** the `shogun` link ShogunAi created is in `/usr/local/bin`, no writable folder is on the `PATH`, and the user runs `taxilane migrate --yes`
- **THEN** the `shogun` link still points to ShogunAi, `taxilane` is linked in `~/.local/bin`, and the report lists the launcher as failed with a reason that names `~/.local/bin` and the `PATH`

#### Scenario: Writable folder on the PATH
- **WHEN** the `shogun` link ShogunAi created is in `/usr/local/bin`, which is writable and on the `PATH`, and the user runs `taxilane migrate --yes`
- **THEN** `/usr/local/bin` has a `taxilane` link to the app and a `shogun` transition command, and the report lists the launcher as done

### Requirement: The migration says when a restart is needed
When replacing the launcher on Windows leaves the new folder outside the `PATH` the running process sees, the migration SHALL say that the terminal and Claude Code must be restarted: `taxilane migrate` prints it, `taxilane migrate --json` sets `restartNeeded` to `true`, and the desktop app's leftovers notice shows it. Otherwise `restartNeeded` SHALL be `false` and nothing is said.

#### Scenario: ShogunAi's PATH entry on Windows
- **WHEN** the user `PATH` has ShogunAi's folder and the user runs `taxilane migrate --yes --json`
- **THEN** the user `PATH` has Taxilane's folder instead, and the output has `restartNeeded: true`

#### Scenario: Nothing to restart
- **WHEN** the migration doesn't replace a launcher
- **THEN** `taxilane migrate --json` has `restartNeeded: false` and the text output has no restart line
