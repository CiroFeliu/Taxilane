# Spec Delta

## MODIFIED Requirements

### Requirement: Check the taxilane command
The check SHALL look for the `taxilane` command. It SHALL pass when it is found in a folder of the `PATH`, fail when it isn't found (fix: install it from Settings or the installation guide), fail when the app's launcher is incomplete or its target is gone (fix: install it again from Settings), and warn when it was found outside the `PATH` (fix: add its folder to the `PATH`, or restart the terminal on Windows when the folder was just added).

#### Scenario: Not on the PATH
- **WHEN** `taxilane` exists in `~/.local/bin` and that folder isn't on the `PATH`
- **THEN** the check warns, naming the folder, with the fix to add it to the `PATH`

#### Scenario: Broken launcher
- **WHEN** the app's launcher link for `taxilane` points to an app that was deleted
- **THEN** the check fails with the fix to install the command again from Settings

#### Scenario: Windows launcher without its shell script
- **WHEN** the app's `taxilane.cmd` is in place without the `taxilane` shell script
- **THEN** the check fails with the fix to install the command again from Settings
