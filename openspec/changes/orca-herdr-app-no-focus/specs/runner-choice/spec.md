# Spec Delta

## ADDED Requirements

### Requirement: Open without the focus in every runner
`taxilane open --no-focus` SHALL be accepted whichever runner it opens in, whether the runner comes from its flag or is the runner in use, for a worktree, a group and the multirepo's agent.

#### Scenario: Runner in use
- **WHEN** Orca is the runner in use and running, and the user runs `taxilane open TASK-123 --no-focus`
- **THEN** the worktree opens in Orca as with `taxilane open TASK-123 --orca --no-focus`

#### Scenario: Herdr app by flag
- **WHEN** the Herdr app's window is open and the user runs `taxilane open TASK-123 --herdr-app --no-focus`
- **THEN** the worktree opens in the Herdr app in the background and the command exits with code 0

## REMOVED Requirements

### Requirement: Refuse to open without focus where it isn't supported
**Reason**: Orca and the Herdr app can open in the background, so `--no-focus` works in the three runners.
**Migration**: None. Commands that exited with code 2 now open the worktree without taking the focus.
