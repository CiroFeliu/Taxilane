# Spec Delta

## ADDED Requirements

### Requirement: Open in Orca without taking the focus
`taxilane open <target> --no-focus`, when it opens in Orca, SHALL open the worktree and start its agent as without the option, but Orca SHALL keep showing the workspace and tab it showed and its window SHALL NOT be raised. This SHALL hold for a worktree without a live agent and with `--new`. Without `--no-focus` the command SHALL take the focus as before.

#### Scenario: Worktree without an agent
- **WHEN** Orca shows another worktree and an agent runs `taxilane open TASK-123 --orca --no-focus`
- **THEN** a background terminal of TASK-123 runs the agent with the worktree's environment, the output says `opened` with its terminal, and Orca still shows the other worktree

#### Scenario: Another session
- **WHEN** a terminal of the worktree runs a live agent and the user runs `taxilane open TASK-123 --orca --new --no-focus`
- **THEN** the agent starts in a new background terminal and the tab shown doesn't change

#### Scenario: Without the option
- **WHEN** the user runs `taxilane open TASK-123 --orca`
- **THEN** Orca comes to the front with the agent's terminal, as before

### Requirement: Report a live agent in Orca left without the focus
When one of the worktree's Orca terminals runs a live agent, `taxilane open --orca --no-focus` without `--new` SHALL switch to no terminal, type nothing, create nothing and not raise Orca's window. It SHALL report the terminal, the agent and the session name it would have focused, with the outcome `already-open` in `--json` and a line that says the agent is already running, and SHALL exit with code 0.

#### Scenario: Live agent
- **WHEN** terminal `term_1` of the worktree runs a live agent and the user runs `taxilane open TASK-123 --orca --no-focus --json`
- **THEN** the output has `"orca": "already-open"` and `"terminal": "term_1"`, and Orca shows what it showed

### Requirement: Attach the worktree's device without taking the focus
With `--no-focus`, when opening in Orca starts an agent, it SHALL attach the device it would show in the worktree's emulator view, and report it, without bringing the emulator's tab to the front. When it only reports a live agent it SHALL attach no device.

#### Scenario: Emulator running
- **WHEN** the worktree has no live agent, its emulator `emulator-5556` is running and the user runs `taxilane open TASK-123 --orca --no-focus --json`
- **THEN** the worktree has a background tab in Orca with `emulator-5556`, even if it had no tabs before, the JSON has `"emulator": "emulator-5556"`, and the tab shown doesn't change

#### Scenario: Live agent
- **WHEN** the worktree has a live agent and its emulator running, and the user runs `taxilane open TASK-123 --orca --no-focus --json`
- **THEN** the output has `"orca": "already-open"` and `"emulator": null`, and the device Orca shows for the worktree doesn't change

## MODIFIED Requirements

### Requirement: Start Orca when it isn't running
When Orca is installed but its desktop app isn't running, opening a worktree in Orca SHALL start Orca and wait up to 30 seconds for it to accept commands before opening the worktree. With `--no-focus` it SHALL NOT start Orca, as its window would take the focus: the open SHALL fail with exit code 1 and an error that says Orca is closed and to open it or leave `--no-focus` out, changing nothing.

#### Scenario: Orca closed
- **WHEN** the user opens a worktree in Orca while Orca is closed
- **THEN** Orca starts, and the worktree opens in it with its agent

#### Scenario: Orca doesn't come up
- **WHEN** Orca still doesn't accept commands 30 seconds after being started
- **THEN** the open fails with an error saying Orca didn't start

#### Scenario: Orca closed without the focus
- **WHEN** Orca is closed and the user runs `taxilane open TASK-123 --orca --no-focus`
- **THEN** Orca isn't started, standard error says it's closed and what to do, and the command exits with code 1

### Requirement: Open a worktree in Orca from the command line
`taxilane open <target> --orca`, or `taxilane open <target>` without a runner flag when Orca is the runner in use, SHALL open the worktree in Orca exactly as the desktop app's "Open in Orca" does. It SHALL report on standard error, with exit code 1, that Orca isn't installed, that it didn't start, that its command failed, or that the agent didn't start. `--json` SHALL report whether the agent was started in a new terminal or a live one was focused, or left without the focus by `--no-focus`.

#### Scenario: Worktree with an environment
- **WHEN** the user runs `taxilane open TASK-123 --orca` and the repository declares `env`
- **THEN** the terminal's shell has every variable `taxilane env` prints for that worktree, and the agent command runs with them

#### Scenario: Orca in use without a flag
- **WHEN** Orca is the runner in use and the user runs `taxilane open TASK-123`
- **THEN** the worktree opens in Orca as with `taxilane open TASK-123 --orca`

#### Scenario: Orca not installed
- **WHEN** the `orca` command can't be found
- **THEN** the error says Orca isn't installed, names onorca.dev, and the command exits with code 1

#### Scenario: Both targets given
- **WHEN** the user passes both `--herdr` and `--orca`
- **THEN** the command fails with a usage error and opens nothing
