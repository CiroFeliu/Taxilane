# Spec Delta

## ADDED Requirements

### Requirement: Suggest repairing the command the installed hooks run
When the worktree view shows a Claude agent without a known state, the hooks are installed and the command-line tool the app installed is broken, the app SHALL show the notice that suggests the hooks with the action that repairs the tool, unless the user dismissed that notice.

#### Scenario: Updated on Windows from a version without the shell script
- **WHEN** the hooks and the app's `taxilane.cmd` are installed without the `taxilane` shell script and a Claude agent has no known state
- **THEN** the notice offers to repair the tool, without an "Install" action for the hooks

#### Scenario: Repaired
- **WHEN** the user repairs the tool from the notice
- **THEN** the notice goes away
