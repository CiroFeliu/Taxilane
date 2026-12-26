## ADDED Requirements

### Requirement: What is shown for approval has its invisible characters escaped
Every text that asks to approve what a repository declares, or reviews it, in the command line and the desktop app, SHALL show each control or invisible character of the declared commands, pools, variables and environment file as its `\u` escape, line breaks included. A command with such characters SHALL NOT be rejected for them. The approval, the command that runs and the JSON output SHALL keep the exact values.

#### Scenario: Bidirectional override in a command
- **WHEN** a repository declares a post-creation command with a U+202E and the user runs `taxilane trust`, or `taxilane new` asks for approval
- **THEN** the command is shown with `\u202e` in its place

#### Scenario: Line break in a command
- **WHEN** a declared command has a line break in one of its arguments
- **THEN** the command is shown in one line, with `\u000a` in its place

#### Scenario: Commands of a pool
- **WHEN** the `acquire` or `release` command of a declared pool has a U+202E
- **THEN** the review shows it with `\u202e`

#### Scenario: Approval in the desktop app
- **WHEN** the app asks to approve that repository, or shows its configuration in the project settings
- **THEN** the commands are shown with the same escapes

#### Scenario: Exact values
- **WHEN** the user approves a command with a U+202E, and runs `taxilane trust --json`
- **THEN** the JSON has the exact command, and a command with the text `\u202e` instead of the character isn't approved
