## ADDED Requirements

### Requirement: Texts escape the commands a repository declares
In the CLI and the desktop app, no text that shows what a repository declares SHALL include its post-creation commands or its pools' commands without escaping its invisible characters.

#### Scenario: Command in a text
- **WHEN** a source of the CLI or the app puts a declared command in a text as it is
- **THEN** the tests fail naming that file and line

#### Scenario: Escaped command
- **WHEN** the same text shows the command escaped
- **THEN** the tests pass
