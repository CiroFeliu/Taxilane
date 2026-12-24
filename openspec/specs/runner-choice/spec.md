# runner-choice Specification

## Purpose
Lets the person choose Herdr or Orca as the default runner once, and makes the desktop app's default open actions, `taxilane open` without a runner flag, the workflow guide and the session-start context follow it, through one port for opening agents in either runner.

## Requirements

### Requirement: Choose the default runner in Settings
The Tools section of Settings SHALL offer a "Default runner" choice between the installed runners, Herdr, Orca and Herdr app, saved in `~/.taxilane/settings.json` so the desktop app and the `taxilane` command share it. When no runner is installed, the section SHALL say so instead of offering a choice.

#### Scenario: Choose Orca
- **WHEN** Herdr and Orca are installed and the user picks Orca as the runner
- **THEN** `~/.taxilane/settings.json` records Orca, and the app and `taxilane` use Orca as the runner in use from then on

#### Scenario: Choose Herdr app
- **WHEN** Herdr and Herdr app are installed and the user picks Herdr app as the runner
- **THEN** `~/.taxilane/settings.json` records Herdr app, and the app and `taxilane` use Herdr app as the runner in use from then on

#### Scenario: Only one runner installed
- **WHEN** only Orca is installed
- **THEN** the choice lists Orca only, selected

#### Scenario: No runner installed
- **WHEN** none of Herdr, Orca and Herdr app is installed
- **THEN** the "Default runner" choice says no runner was found

### Requirement: Resolve the runner in use
The runner in use SHALL be the chosen runner when it's installed; otherwise the first installed of Herdr, Orca and Herdr app, in that order; otherwise the chosen runner, or Herdr when none was chosen. A missing or unreadable choice SHALL count as no choice.

#### Scenario: Nothing chosen, Herdr installed
- **WHEN** no runner was chosen and Herdr and Orca are installed
- **THEN** the runner in use is Herdr

#### Scenario: Nothing chosen, only Orca installed
- **WHEN** no runner was chosen and only Orca is installed
- **THEN** the runner in use is Orca

#### Scenario: Nothing chosen, only Herdr app installed
- **WHEN** no runner was chosen and only Herdr app is installed
- **THEN** the runner in use is Herdr app

#### Scenario: Chosen runner uninstalled
- **WHEN** Orca was chosen and later uninstalled while Herdr is installed
- **THEN** the runner in use is Herdr, and the choice stays recorded for when Orca is installed again

#### Scenario: Settings from an older version
- **WHEN** `~/.taxilane/settings.json` records Herdr or Orca, written before Herdr app existed
- **THEN** the choice is read as before

### Requirement: The app's runner actions follow the runner in use
The worktree's detail, its row's context menu, a group's header and the multirepo agent's menu SHALL list the action of the runner in use first, followed by the other installed runners' actions in the order Herdr, Orca, Herdr app, and all of them SHALL stay available.

#### Scenario: Orca in use
- **WHEN** the runner in use is Orca and the user opens a worktree's context menu
- **THEN** "Open in Orca" comes before "Open in Herdr"

#### Scenario: Herdr in use
- **WHEN** the runner in use is Herdr
- **THEN** the detail, the context menu, the group header and the multirepo agent's menu keep today's order, Herdr first

#### Scenario: Herdr app in use
- **WHEN** the runner in use is Herdr app and Herdr and Orca are installed
- **THEN** the context menu lists "Open in Herdr app", "Open in Herdr" and "Open in Orca", in that order

### Requirement: Opening behaves the same whichever path reaches it
Opening a worktree, a group's worktrees or the multirepo agent in a runner SHALL give the same result, messages, exit codes and JSON output whether it's reached from the command line, the desktop app's buttons, the Worktree menu, the shortcut, the tour or "New change".

#### Scenario: Same JSON as before
- **WHEN** the user runs `taxilane open TASK-123 --orca --json`
- **THEN** the output has the same keys and values it had before the runner choice (`path`, `branch`, `orca`, `terminal`, `agent`, `session_name`)

#### Scenario: Same Herdr outcome
- **WHEN** the user runs `taxilane open TASK-123 --herdr --json` on a worktree without a workspace
- **THEN** the output reports `"herdr": "opened"` with its `pane_id`, as before

### Requirement: Refuse to open without focus where it isn't supported
`taxilane open --no-focus` SHALL be refused with a usage error (exit code 2) when it would open in Orca or in the Herdr app, whether the runner comes from its flag or is the runner in use. The error SHALL name that runner and say that `--no-focus` works with Herdr. Nothing SHALL be opened or started, for a worktree, a group or the multirepo's agent.

#### Scenario: Orca by flag
- **WHEN** the user runs `taxilane open TASK-123 --orca --no-focus`
- **THEN** the command exits with code 2 saying Orca doesn't support `--no-focus`, and Orca isn't started

#### Scenario: Herdr app in use
- **WHEN** the Herdr app is the runner in use and the user runs `taxilane open TASK-123 --no-focus`
- **THEN** the command exits with code 2 naming the Herdr app, and opens nothing

#### Scenario: Multirepo folder
- **WHEN** the user runs `taxilane open TASK-123 --orca --no-focus` in a multirepo folder
- **THEN** the command exits with code 2 and opens none of the group's worktrees
