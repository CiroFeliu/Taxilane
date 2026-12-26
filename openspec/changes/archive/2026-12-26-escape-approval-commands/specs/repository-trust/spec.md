## ADDED Requirements

### Requirement: What is shown for approval has its invisible characters escaped
Every text that asks to approve what a repository declares, or reviews it, in the command line and the desktop app, SHALL show each control or invisible character of it as its `\u` escape, line breaks included. In commands, the spaces other than U+0020 SHALL be escaped too.

#### Scenario: Bidirectional override in a command
- **WHEN** a repository declares a post-creation command with a U+202E and the user runs `taxilane trust`, or `taxilane new` asks for approval
- **THEN** the command is shown with `\u202e` in its place

#### Scenario: Line break in a command
- **WHEN** a declared command has a line break in one of its arguments
- **THEN** the command is shown in one line, with `\u000a` in its place

#### Scenario: Space that isn't one
- **WHEN** a declared command has a U+00A0 between two words
- **THEN** the command is shown with `\u00a0` in its place

#### Scenario: Commands of a pool
- **WHEN** the `acquire` or `release` command of a declared pool has a U+202E
- **THEN** the review shows it with `\u202e`

#### Scenario: Approval in the desktop app
- **WHEN** the app asks to approve that repository, or shows its configuration in the project settings
- **THEN** the commands are shown with the same escapes

### Requirement: Escaping what is shown changes no value
A command SHALL NOT be rejected for its control or invisible characters. The approval, the command that runs and the JSON output SHALL keep the exact values.

#### Scenario: Exact values
- **WHEN** the user approves a command with a U+202E, and runs `taxilane trust --json`
- **THEN** the JSON has the exact command, and a command with the text `\u202e` instead of the character isn't approved

### Requirement: A declaration that can't be read or is about to be saved is shown escaped
The error of a repository's declaration that can't be read, and the app's preview of the file before saving it, SHALL show their invisible characters as `\u` escapes. The preview SHALL keep the line breaks of the file.

#### Scenario: Declaration that can't be read
- **WHEN** a pool's command has an unclosed placeholder and a line break, and the user runs `taxilane trust`
- **THEN** the error shows the line break as `\u000a`, in one line

#### Scenario: Preview of the file
- **WHEN** a declared command has a U+202E and the user saves another change of the project settings
- **THEN** the preview shows the command with `\u202e`
