# Spec Delta

## ADDED Requirements

### Requirement: Check Taxilane's Herdr plugin
When Herdr is found, the check SHALL report the state of Taxilane's Herdr plugin right after Herdr's own check, with the same states as `taxilane hooks status`: an installed or disabled plugin passes, a broken one is a warning, and a missing one is not found. When Herdr can't list its plugins, the check SHALL warn with Herdr's message. Without Herdr, no plugin check SHALL be reported.

#### Scenario: Broken plugin
- **WHEN** the plugin is linked to a deleted folder, Herdr lists it with the warning `manifest unavailable: No such file or directory (os error 2)`, and the user runs `taxilane doctor`
- **THEN** a warning says the Herdr plugin is broken, with Herdr's warning and the folder, its fix names `taxilane hooks install --herdr`, no Herdr command that changes plugins runs, and the exit code is 0 if nothing else failed

#### Scenario: Missing plugin
- **WHEN** Herdr is installed without Taxilane's plugin
- **THEN** the plugin is reported as not found, with the fix to install it, and the check doesn't fail because of it

#### Scenario: Working plugin
- **WHEN** Herdr lists the plugin enabled and without warnings
- **THEN** the plugin's check passes with no fix

#### Scenario: Disabled by the user
- **WHEN** Herdr lists the plugin disabled and without warnings
- **THEN** the check passes, saying the plugin is disabled in Herdr, with no fix

#### Scenario: Herdr can't list its plugins
- **WHEN** `herdr plugin list` fails
- **THEN** the check warns that the plugin couldn't be checked, with Herdr's message, and every other check is still reported

#### Scenario: Herdr not installed
- **WHEN** Herdr isn't found
- **THEN** Herdr is reported as not found and there is no check for its plugin

#### Scenario: JSON
- **WHEN** `taxilane doctor --json` runs with Herdr installed
- **THEN** `checks` has an entry with the id `herdr-plugin` right after `herdr`

#### Scenario: In the desktop app
- **WHEN** the plugin is broken and the user opens Help › Check Installation… with Spanish selected
- **THEN** the window shows the plugin's warning and its fix in Spanish

### Requirement: The Herdr plugin's check gives its fix and applies none
The fix for a broken or missing Herdr plugin SHALL be to run `taxilane hooks install --herdr` or to use the desktop app's Preferences › Claude Code. The fix when Herdr can't list its plugins SHALL be to make `herdr plugin list` work. The check SHALL NOT install, remove or enable the plugin.

#### Scenario: Fix for a missing plugin
- **WHEN** the plugin is missing and the user runs `taxilane doctor`
- **THEN** the fix under it names `taxilane hooks install --herdr`

#### Scenario: Only reads
- **WHEN** the check finds the plugin broken, missing or disabled
- **THEN** the only Herdr command about plugins it ran is the one that lists them

## MODIFIED Requirements

### Requirement: Run the installation check without changing anything
The system SHALL offer an installation check, as `taxilane doctor` in the CLI and as "Check Installation…" in the desktop app's Help menu, that runs every check in this specification in the order listed. It SHALL NOT write, create or delete any file, install anything, start a daemon, or start any program other than to read a version, to list what exists (virtual devices, simulator runtimes, worktrees, Herdr's plugins) or to ask whether a daemon is running (`docker info`).

#### Scenario: Nothing changes
- **WHEN** the installation check runs on a machine where the hooks are outdated and a project's local file is missing
- **THEN** both are reported and no settings file, project, worktree or local file is modified

#### Scenario: Missing multirepo folder isn't forgotten
- **WHEN** a known multirepo's folder no longer has its declaration
- **THEN** the check reports it and the multirepo stays in Taxilane's list of known multirepos

#### Scenario: Docker isn't started
- **WHEN** a project declares `docker-compose` and Docker's daemon isn't running
- **THEN** the check reports it and Docker's daemon is still not running afterwards
