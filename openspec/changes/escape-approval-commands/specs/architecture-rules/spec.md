## ADDED Requirements

### Requirement: Texts escape the commands a repository declares
In the CLI and the desktop app, no text SHALL include a post-creation command or a pool's command that a repository declares without escaping its invisible characters.

#### Scenario: Command in a text
- **WHEN** a source of the CLI or the app puts a declared command in a text as it is
- **THEN** the tests fail naming that file and line

#### Scenario: Escaped command
- **WHEN** the same text shows the command escaped
- **THEN** the tests pass
