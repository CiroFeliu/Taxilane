# Spec Delta

## ADDED Requirements

### Requirement: An updated Windows install is repaired
On Windows, the smoke test SHALL leave the installed command and hooks as version 1.4.1 left them, with that version's `taxilane.cmd` and without the shell script, and the notice that suggests installing the hooks dismissed, then start the installed app again. It SHALL fail unless the app reads the command as incomplete, suggests repairing it, repairs it and the hooks then run in Git Bash. The report of the smoke-test mode SHALL say whether the app suggested the repair when it started.

#### Scenario: Update from 1.4.1
- **WHEN** the installed app starts with the `taxilane.cmd` and the hooks of 1.4.1
- **THEN** the report shows the command read as incomplete, the repair suggested and the command usable afterwards, and the hooks installed in the settings run in Git Bash

#### Scenario: The repair isn't suggested
- **WHEN** the app reads the command as incomplete and doesn't suggest repairing it
- **THEN** the Windows job fails, naming the missing suggestion
