# Spec Delta

## ADDED Requirements

### Requirement: A failed Herdr command hides the environment's values
When a Herdr command that passes a worktree's environment fails, Taxilane SHALL report it with every variable shown as its name followed by `=<hidden>` and SHALL remove the variables' values from the explanation of the failure, whatever the values look like and whatever the kind of failure. A path or a name in the explanation that holds a value SHALL be hidden whole. The values SHALL NOT reach the error's message, its technical details, the diagnostics log, the diagnostic report or the command line's output.

#### Scenario: The command can't start
- **WHEN** the system refuses to start the command that splits a pane with `DATABASE_URL=postgres://app:made-up-password@db.example.test:5432/app`
- **THEN** the error's command shows `--env DATABASE_URL=<hidden>` and neither the error nor the diagnostic report contains any part of the value

#### Scenario: The command times out
- **WHEN** the command that creates a tab with `API_TOKEN=made-up-token-value-1234` doesn't answer in time
- **THEN** the error says the command didn't finish in time, shows `--env API_TOKEN=<hidden>` and doesn't contain `made-up-token-value-1234`

#### Scenario: Herdr repeats a value in its answer
- **WHEN** Herdr exits with an error whose message quotes `API_TOKEN=made-up-token-value-1234`
- **THEN** the error's explanation shows `API_TOKEN=<hidden>` in its place

#### Scenario: Unexpected answer
- **WHEN** Herdr answers the command that splits a pane without the new pane's id
- **THEN** the error's command shows the variables' names with `<hidden>` instead of their values

#### Scenario: A value is part of a path or a name Herdr mentions
- **WHEN** Herdr exits with an error whose message is `Couldn't read /srv/private/config: no workspace for main-repo` and the environment holds a variable whose value is `/` and another whose value is `-`
- **THEN** the error's explanation is `Couldn't read <hidden>: no workspace for <hidden>`, without any piece of the path or of the name

#### Scenario: Another option's value reads like the environment option
- **WHEN** the command that creates a workspace labelled `--env` fails
- **THEN** the error's command shows `--label --env` and the argument after it unchanged

#### Scenario: Failure printed by the command line
- **WHEN** `taxilane open TASK-123 --herdr` fails because Herdr's command timed out
- **THEN** the message on standard error names the variables but none of their values

#### Scenario: Command without environment
- **WHEN** a Herdr command that passes no environment fails
- **THEN** the error keeps the command and Herdr's explanation as they were
