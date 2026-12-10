## ADDED Requirements

### Requirement: Check the macOS notification helper
On macOS, the check SHALL look for Taxilane's notification helper where Taxilane looks for it when it posts a notification, and SHALL check that its executable can be run. A helper found and executable SHALL pass, naming where. A helper not found SHALL be a warning, with the fix to install the desktop app. A helper found but not executable SHALL fail, with the `chmod +x` command that fixes it and reinstalling as the alternative. On Linux and Windows the check SHALL NOT appear.

#### Scenario: Helper installed and executable
- **WHEN** the check runs on a Mac where `/Applications/Taxilane.app` has the helper with its execute bit
- **THEN** the notification helper check passes and names the helper's executable

#### Scenario: Helper without the execute bit
- **WHEN** the check runs on a Mac where the installed helper's executable has mode `-rw-r--r--`
- **THEN** the notification helper check fails, its fix gives `chmod +x` with the executable's path and says reinstalling Taxilane also fixes it, and `taxilane doctor` exits with 1

#### Scenario: App not installed
- **WHEN** the check runs on a Mac where no Taxilane app with the helper is found
- **THEN** the notification helper check is a warning saying macOS notifications won't be shown, with the fix to install the desktop app, and doesn't fail the check

#### Scenario: Not on macOS
- **WHEN** the check runs on Linux
- **THEN** no notification helper check is reported
