# Spec Delta

## MODIFIED Requirements

### Requirement: Suggest repairing the command the installed hooks run
When Taxilane's hooks are in the user settings, current or outdated, and the command-line tool the app installed is broken or incomplete with no other the hooks can run, the app SHALL show a notice saying that the hooks can't run, with the action that repairs the tool and "Dismiss", in place of the one that suggests installing the hooks. It SHALL NOT depend on the agents detected, on their state, nor on the user having dismissed that other notice.

#### Scenario: Updated on Windows from a version without the shell script
- **WHEN** the hooks and the app's `taxilane.cmd` are installed without the `taxilane` shell script and the app starts with no agent detected
- **THEN** the notice offers to repair the tool, without an "Install" action for the hooks

#### Scenario: Agent with a known state
- **WHEN** the installed hooks can't run and Herdr reports the state of every Claude agent
- **THEN** the notice offers to repair the tool

#### Scenario: Installation notice dismissed earlier
- **WHEN** the user once dismissed the notice that suggests installing the hooks, installed them later, and the tool is now incomplete
- **THEN** the notice offers to repair the tool

#### Scenario: Outdated hooks
- **WHEN** the settings have hooks from an earlier version of Taxilane and the tool is incomplete
- **THEN** the notice offers to repair the tool

#### Scenario: No hooks
- **WHEN** the tool is broken and the user settings have none of Taxilane's hooks
- **THEN** the repair notice isn't shown

#### Scenario: Another command on the PATH
- **WHEN** the app's command is incomplete and the hooks find another `taxilane` they can run on the `PATH`
- **THEN** the repair notice isn't shown, and Settings still offers the repair

#### Scenario: Repaired
- **WHEN** the user repairs the tool from the notice
- **THEN** the notice goes away

## ADDED Requirements

### Requirement: Dismiss the repair suggestion on its own
Dismissing the notice that suggests repairing the tool SHALL be remembered across restarts until the tool no longer needs repair, and SHALL NOT dismiss the notice that suggests installing the hooks.

#### Scenario: Dismissed
- **WHEN** the user dismisses the repair notice and restarts the app with the tool still incomplete
- **THEN** the notice isn't shown, and Settings still offers the repair

#### Scenario: Broken again after a repair
- **WHEN** the user dismissed the repair notice, the tool was repaired later and a new failure breaks it
- **THEN** the notice offers to repair it again
