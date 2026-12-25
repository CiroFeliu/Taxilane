# Spec Delta

## MODIFIED Requirements

### Requirement: Check the taxilane command
The check SHALL look for the `taxilane` command. It SHALL pass when it is found in a folder of the `PATH`, fail when it isn't found (fix: install it from Settings or the installation guide), fail when the app's launcher is incomplete or its target is gone, saying which of the two (fix: install it again from Settings), and warn when it was found outside the `PATH` (fix: add its folder to the `PATH`, or restart the terminal on Windows when the folder was just added).

#### Scenario: Not on the PATH
- **WHEN** `taxilane` exists in `~/.local/bin` and that folder isn't on the `PATH`
- **THEN** the check warns, naming the folder, with the fix to add it to the `PATH`

#### Scenario: Broken launcher
- **WHEN** the app's launcher link for `taxilane` points to an app that was deleted
- **THEN** the check fails with the fix to install the command again from Settings

#### Scenario: Windows launcher without its shell script
- **WHEN** the app's `taxilane.cmd` is in place without the `taxilane` shell script
- **THEN** the check fails with the fix to install the command again from Settings

### Requirement: Check Claude Code's hooks
The check SHALL read Taxilane's hooks in Claude Code's user settings (`CLAUDE_CONFIG_DIR` or `~/.claude`). It SHALL pass when they are installed and the `taxilane` they call is usable, fail when they are installed but `taxilane` is missing, a launcher whose app is gone or an incomplete launcher, saying which (fix: the `taxilane` command's fix), warn when they are outdated or missing (fix: `taxilane hooks install`), and fail when the settings file can't be parsed (fix: correct the file).

#### Scenario: Hooks call a missing launcher
- **WHEN** the hooks are installed and `taxilane` isn't found
- **THEN** the hooks check fails, saying the hooks call a `taxilane` that doesn't exist

#### Scenario: Hooks not installed
- **WHEN** the user settings have no Taxilane hooks
- **THEN** the hooks check warns with the fix `taxilane hooks install`

#### Scenario: Invalid settings
- **WHEN** the user settings file isn't valid JSON
- **THEN** the hooks check fails, naming the file and the parse error

#### Scenario: Hooks with an incomplete launcher
- **WHEN** the hooks are installed on Windows and the app's `taxilane.cmd` is there without its shell script
- **THEN** the hooks check fails, saying that the `taxilane` they run is incomplete and not that its launcher no longer exists, in `taxilane doctor` and in the app's window, in each of its languages
