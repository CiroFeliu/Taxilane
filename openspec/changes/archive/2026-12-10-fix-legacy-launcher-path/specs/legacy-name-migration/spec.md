# Spec Delta

## ADDED Requirements

### Requirement: Replacing the launcher keeps a working command
On macOS and Linux, when a `shogun` link ShogunAi created is in a folder on the shell's `PATH`, the migration SHALL replace the links only if the new `taxilane` command is in a folder on that `PATH` too, and otherwise leave them untouched and report the launcher step as failed, naming the folder where `taxilane` is. Folders only assumed to be on the `PATH` SHALL NOT count.

#### Scenario: No writable folder on the PATH
- **WHEN** the `shogun` link ShogunAi created is in `/usr/local/bin`, no writable folder is on the `PATH`, and the user runs `taxilane migrate --yes`
- **THEN** the `shogun` link still points to ShogunAi, `taxilane` is linked in `~/.local/bin`, and the report lists the launcher as failed with a reason that names `~/.local/bin` and the `PATH`

#### Scenario: Install folder only assumed to be on the PATH
- **WHEN** the shell's `PATH` is `/usr/bin:/usr/local/bin`, the `shogun` link ShogunAi created is in `/usr/local/bin`, which isn't writable, and the user runs `taxilane migrate --yes`
- **THEN** the `shogun` link still points to ShogunAi and the report lists the launcher as failed, naming `~/.local/bin`

#### Scenario: Old link that never was on the PATH
- **WHEN** the `shogun` link ShogunAi created is in `~/.local/bin`, which isn't on the `PATH`, and the user runs `taxilane migrate --yes`
- **THEN** the link is replaced as usual and the report lists the launcher as done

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
