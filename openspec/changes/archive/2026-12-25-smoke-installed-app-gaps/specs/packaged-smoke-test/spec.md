# Spec Delta

## ADDED Requirements

### Requirement: The installed app opens its window
When the packaged app is started with `TAXILANE_SMOKE_TEST_WINDOW` set to a file path, it SHALL start as it does for a user, open its main window, write its version to that file once the window is showing and drawn, and quit. The smoke test SHALL start the installed app this way on every operating system and fail unless the file has the installer's version within 180 seconds, the process ends and the diagnostics log has no error.

#### Scenario: Window drawn
- **WHEN** the installed app is started with `TAXILANE_SMOKE_TEST_WINDOW=<file>` and its window opens
- **THEN** `<file>` holds the app's version and the process exits with status 0

#### Scenario: Window that never opens
- **WHEN** the installed app fails or hangs before drawing its window
- **THEN** that operating system's job fails and uploads the app's log

### Requirement: The installation check passes on the installed app
On every operating system, the smoke test SHALL run `taxilane doctor --json` with the installed command after the hooks are installed, and fail naming every check whose state is `failed`. Tools the runner doesn't have SHALL NOT fail it.

#### Scenario: A failed check
- **WHEN** `taxilane doctor --json` reports a check as `failed`
- **THEN** that operating system's job fails, naming the check

#### Scenario: Claude Code isn't on the runner
- **WHEN** the check of Claude Code reads `not_found` and no other check failed
- **THEN** the job goes on

### Requirement: The installed hooks run as Claude Code runs them
On every operating system, the smoke test SHALL read the commands of the `SessionStart`, `Notification` and `Stop` hooks from Claude Code's settings file and run them as inside a Herdr pane, with a stand-in `herdr`. It SHALL fail unless each one exits with code 0 and the stand-in records the pane's clear, then "needs you", then "done".

#### Scenario: Agent states reach Herdr
- **WHEN** the installed hooks receive a permission notification and then the end of a turn
- **THEN** the stand-in `herdr` has recorded the pane's "needs you" and "done" states, each within 30 seconds

#### Scenario: A hook whose command doesn't run
- **WHEN** a command written in the settings file can't run on that machine
- **THEN** that operating system's job fails, naming the hook

### Requirement: Uninstalling leaves nothing from an installer
After installing from the `.dmg`, the `.msi` or the `.deb`, the smoke test SHALL run `taxilane uninstall --yes` with the installed command and fail unless the hooks, the agents' guides, the Gradle init script, the command the app installed and `~/.taxilane` are gone, and on Windows the folder on the user's `PATH` too.

#### Scenario: Everything removed
- **WHEN** `taxilane uninstall --yes` runs after every item was installed
- **THEN** it exits with code 0, none of the items remain, and running it again finds nothing to remove

### Requirement: Workflow scripts are checked statically
The test suite SHALL run `shellcheck` on every shell script in `.github/` and fail on any finding. The Homebrew Cask job SHALL trust its local tap whenever Homebrew has the `trust` command.

#### Scenario: A finding in a script
- **WHEN** a pull request adds a script with a `shellcheck` finding
- **THEN** the `Static analysis` job fails, naming the file and the line
