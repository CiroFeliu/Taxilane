# Spec Delta

## ADDED Requirements

### Requirement: Open in the Herdr app without taking the focus
`taxilane open <target> --no-focus`, when it opens in the Herdr app, SHALL open the worktree and start its agent as without the option, but the app SHALL keep the space, tab and keyboard focus it had. This SHALL hold for a worktree without a space, one with a space and no live agent, and with `--new`. When the app shows no space, the new one MAY be shown. Without `--no-focus` the command SHALL take the focus as before.

#### Scenario: Worktree without a space
- **WHEN** the app shows another space and an agent runs `taxilane open TASK-123 --herdr-app --no-focus`
- **THEN** a space for TASK-123 opens running the agent with the worktree's environment, the output says `opened` with its terminal, and the app still shows the other space

#### Scenario: Another session
- **WHEN** the worktree's space has a live agent and the user runs `taxilane open TASK-123 --herdr-app --new --no-focus`
- **THEN** the agent starts in a new tab of that space, and neither the space shown nor that space's selected tab changes

#### Scenario: Without the option
- **WHEN** the user runs `taxilane open TASK-123 --herdr-app`
- **THEN** the app shows the worktree's agent, as before

### Requirement: Report a live agent in the Herdr app left without the focus
When the worktree has a live agent in the Herdr app, `taxilane open --herdr-app --no-focus` without `--new` SHALL focus nothing, type nothing and create nothing. It SHALL report the terminal, the agent and the session name it would have focused, with the outcome `already-open` in `--json` and a line that says the agent is already running, and SHALL exit with code 0.

#### Scenario: Live agent
- **WHEN** terminal `t7` of the worktree runs a live agent and the user runs `taxilane open TASK-123 --herdr-app --no-focus --json`
- **THEN** the output has `"herdr_app": "already-open"` and `"terminal": "t7"`, and the app shows what it showed

## MODIFIED Requirements

### Requirement: Start the app before opening
When the Herdr app is installed but its window isn't running, opening a worktree in it SHALL start the app and wait up to 30 seconds for it to accept commands before opening the worktree. When it doesn't in time, the open SHALL fail with a message and change nothing. With `--no-focus` it SHALL NOT start the app, as its window would take the focus: the open SHALL fail with exit code 1 and an error that says the app is closed and to open it or leave `--no-focus` out, changing nothing.

#### Scenario: Window closed
- **WHEN** the app's window isn't running and the user opens a worktree in the Herdr app
- **THEN** Taxilane starts the app, waits until it accepts commands and then opens the worktree

#### Scenario: App doesn't start
- **WHEN** the app doesn't accept commands within 30 seconds
- **THEN** the open fails naming the Herdr app, and no worktree, space or terminal is changed

#### Scenario: Window closed without the focus
- **WHEN** the app's window isn't running and the user runs `taxilane open TASK-123 --herdr-app --no-focus`
- **THEN** the app isn't started, standard error says it's closed and what to do, and the command exits with code 1

### Requirement: Open from the command line
`taxilane open <target> --herdr-app`, or `taxilane open <target>` without a runner flag when Herdr app is the runner in use, SHALL open the worktree in the Herdr app exactly as the desktop app's "Open in Herdr app" does, print one line saying what happened, and with `--json` report `path`, `branch`, `herdr_app` (`opened`, `started-agent`, `focused` or `already-open`), `terminal`, `agent` and `session_name`. `--herdr`, `--orca` and `--herdr-app` SHALL be mutually exclusive.

#### Scenario: JSON output
- **WHEN** the user runs `taxilane open TASK-123 --herdr-app --json` on a worktree without a Herdr app space
- **THEN** the output reports `"herdr_app": "opened"` with the new terminal's address in `terminal`

#### Scenario: Two runner flags
- **WHEN** the user runs `taxilane open TASK-123 --herdr --herdr-app`
- **THEN** the command fails with a usage error (exit code 2) and opens nothing
