# Spec Delta

## ADDED Requirements

### Requirement: Each status in Settings is shown when it's read
Settings SHALL show the hooks' status as soon as it is read, without waiting for the command-line tool's. Until the tool's status is first read, the section SHALL say that the tool is being checked, and "Install" and "Update" for the hooks SHALL be disabled.

#### Scenario: Tool status answers slowly
- **WHEN** the hooks are missing and the tool's status hasn't answered yet
- **THEN** Settings shows the hooks as missing with "Install" disabled, says that the command-line tool is being checked, and doesn't ask to install the tool

#### Scenario: Tool status arrives
- **WHEN** the tool's status answers that the tool is available after the hooks were shown as missing
- **THEN** the section shows the tool as available and "Install" becomes enabled

#### Scenario: Removing while the tool is being checked
- **WHEN** the hooks are installed and the tool's status hasn't answered yet
- **THEN** "Remove" is enabled

#### Scenario: Reading again
- **WHEN** Settings is opened again after both statuses were read
- **THEN** the last statuses read stay shown until the new ones arrive

#### Scenario: Tool status can't be read
- **WHEN** reading the tool's status fails, for example because PowerShell times out
- **THEN** Settings stays open with the hooks' status, shows the error with an action to try again, and keeps the tool's last status if there was one

## MODIFIED Requirements

### Requirement: Suggest the hooks once
When the worktree view shows a Claude agent without a known state and the user settings lack the agent state hooks, the app SHALL show a prominent notice suggesting to install them, with a primary "Install" action and "Dismiss". When the command-line tool is missing, the notice SHALL name it as a prerequisite and its action SHALL install the tool first. The notice SHALL NOT be shown until the tool's status is read. Dismissing it SHALL be remembered across restarts.

#### Scenario: Dismissed
- **WHEN** the user dismisses the notice and restarts the app
- **THEN** the notice isn't shown again, and Settings still offers the installation

#### Scenario: Notice with the tool missing
- **WHEN** the notice is shown and the command-line tool is missing
- **THEN** it says the hooks need the command-line tool and its primary action installs the tool before the hooks

#### Scenario: Notice while the tool is being checked
- **WHEN** the hooks are missing and the tool's status hasn't answered yet
- **THEN** the notice isn't shown until it answers
