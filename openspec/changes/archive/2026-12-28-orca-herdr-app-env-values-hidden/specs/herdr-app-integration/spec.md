# Spec Delta

## ADDED Requirements

### Requirement: Errors of the Herdr app integration hide the environment's values
When opening a worktree in the Herdr app fails because the app's command fails or the agent doesn't start in time, Taxilane SHALL report the agent's command line with `<hidden>` in place of every variable's value, in its POSIX and PowerShell forms, and SHALL remove the values of four characters or more from the explanation of the failure. The values SHALL NOT reach the error's message, its technical details, the diagnostics log, the diagnostic report or the command line's output.

#### Scenario: The command times out
- **WHEN** the command that opens a space with `API_TOKEN=made-up-token-value-1234` doesn't answer in time
- **THEN** the error says the command didn't finish in time, shows `env 'API_TOKEN=<hidden>' claude` inside `--argv` and doesn't contain `made-up-token-value-1234`

#### Scenario: The app repeats the command in its answer
- **WHEN** the Herdr app answers the command that opens a tab with an error that quotes its `--argv`, with `DATABASE_URL=postgres://app:made-up-password@db.example.test:5432/app` escaped as JSON
- **THEN** the error's explanation shows `<hidden>` in place of the value and neither the error nor the diagnostic report contains any part of it

#### Scenario: Unexpected answer
- **WHEN** the Herdr app answers the command that opens a space without the new terminal
- **THEN** the error's command shows the variables' names with `<hidden>` instead of their values

#### Scenario: The agent doesn't start
- **WHEN** the agent started with `API_TOKEN=made-up-token-value-1234` reports nothing within the wait
- **THEN** the error names the terminal and the command `env 'API_TOKEN=<hidden>' claude`

#### Scenario: PowerShell
- **WHEN** the same failures happen on Windows with a value that contains a quote
- **THEN** the command shows `$env:API_TOKEN = '<hidden>'` and no part of the value, doubled quotes included

#### Scenario: Failure printed by the command line
- **WHEN** `taxilane open TASK-123 --herdr-app` fails because the app's command timed out
- **THEN** the message on standard error names the variables but none of their values

#### Scenario: Very short value
- **WHEN** a variable's value has fewer than four characters, such as `/` or `80`, and the Herdr app's explanation of the failure contains those characters
- **THEN** the explanation is kept as the app wrote it, and the command still shows the variable with `<hidden>`

#### Scenario: Worktree without environment
- **WHEN** opening a worktree that declares no environment fails
- **THEN** the error keeps the command and the app's explanation as they were
