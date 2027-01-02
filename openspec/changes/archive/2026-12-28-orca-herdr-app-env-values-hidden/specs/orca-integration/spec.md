# Spec Delta

## ADDED Requirements

### Requirement: Errors of the Orca integration hide the environment's values
When opening a worktree in Orca fails because Orca's command fails or the agent doesn't start in time, Taxilane SHALL report the agent's command line with `<hidden>` in place of every variable's value, in its POSIX and PowerShell forms, and SHALL remove the values from its explanation, with the whole path or name that holds one. The values SHALL NOT reach the error's message, its technical details, the diagnostics log, the diagnostic report or the command line's output.

#### Scenario: The command times out
- **WHEN** the command that creates the terminal with `API_TOKEN=made-up-token-value-1234` doesn't answer in time
- **THEN** the error says the command didn't finish in time, shows `--command env 'API_TOKEN=<hidden>' claude` and doesn't contain `made-up-token-value-1234`

#### Scenario: Orca repeats the command in its answer
- **WHEN** Orca exits with an error whose message quotes the command line with `DATABASE_URL=postgres://app:made-up-password@db.example.test:5432/app`
- **THEN** the error's explanation shows `<hidden>` in place of the value and neither the error nor the diagnostic report contains any part of it

#### Scenario: Unexpected answer
- **WHEN** Orca answers the command that creates the terminal without the terminal
- **THEN** the error's command shows the variables' names with `<hidden>` instead of their values

#### Scenario: The agent doesn't start
- **WHEN** the agent started with `API_TOKEN=made-up-token-value-1234` isn't detected within the wait
- **THEN** the error names the terminal and the command `env 'API_TOKEN=<hidden>' claude`

#### Scenario: PowerShell
- **WHEN** the same failures happen on Windows with a value that contains a quote
- **THEN** the command shows `$env:API_TOKEN = '<hidden>'` and no part of the value, doubled quotes included

#### Scenario: Failure printed by the command line
- **WHEN** `taxilane open TASK-123 --orca` fails because Orca's command timed out
- **THEN** the message on standard error names the variables but none of their values

#### Scenario: Very short value
- **WHEN** a variable's value is `/` or `80` and Orca's explanation of the failure names `/srv/app` and port `8080`
- **THEN** the explanation shows `<hidden>` in place of the whole path and the whole number

#### Scenario: Worktree without environment
- **WHEN** opening a worktree that declares no environment fails
- **THEN** the error keeps the command and Orca's explanation as they were
