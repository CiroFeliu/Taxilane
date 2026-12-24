# Spec Delta

## ADDED Requirements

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
