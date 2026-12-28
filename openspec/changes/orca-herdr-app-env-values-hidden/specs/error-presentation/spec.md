# Spec Delta

## MODIFIED Requirements

### Requirement: Technical details stay available
An error caused by a failed command SHALL keep its command, exit code and the tool's output, unchanged, behind a collapsed "Technical details" section with an action that copies them. The only exception is the values of environment variables passed to the command, which SHALL be shown as `<hidden>` (see `herdr-integration`, `orca-integration` and `herdr-app-integration`).

#### Scenario: Expand the details
- **WHEN** an error caused by a failed `git` command is shown and the user expands "Technical details"
- **THEN** the command, its exit code and Git's output are shown exactly as Git produced them

#### Scenario: Copy the details
- **WHEN** the user activates the copy action in "Technical details"
- **THEN** the command, exit code and output are copied to the clipboard as plain text

#### Scenario: Command that carries environment values
- **WHEN** an error caused by a failed Herdr command that passed `PORT=20001` is shown and the user expands or copies "Technical details"
- **THEN** the command shows `--env PORT=<hidden>` and the rest of it unchanged

#### Scenario: Agent command line that carries environment values
- **WHEN** an error of the Orca or Herdr app integration whose agent was started with `PORT=20001` is shown and the user expands or copies "Technical details"
- **THEN** the command line shows `env 'PORT=<hidden>'` before the agent's command and the rest of it unchanged
