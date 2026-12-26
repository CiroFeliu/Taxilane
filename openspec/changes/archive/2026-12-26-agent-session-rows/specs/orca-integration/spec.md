# Spec Delta

## ADDED Requirements

### Requirement: Reading Orca's terminal titles doesn't slow the list
The desktop app SHALL read the titles of a worktree's Orca terminals at most once per check, and only for worktrees where several agents run and Orca reports one. After a failed read it SHALL keep the titles it knew and wait at least 30 seconds before trying again. The command line SHALL NOT read them.

#### Scenario: Several sessions in Orca
- **WHEN** Orca reports two Claude agents in one worktree and one in another
- **THEN** the app reads the terminals of the first worktree only

#### Scenario: Terminals can't be read
- **WHEN** reading them fails
- **THEN** the sessions are shown with their states, without a name that could be another session's

### Requirement: Focus one Orca terminal
Focusing a session that runs in Orca from its line SHALL show the terminal Orca reports that session in and bring Orca's window forward, without starting an agent or typing anything. When that terminal no longer exists, it SHALL fail saying so and SHALL NOT show another one.

#### Scenario: Second terminal
- **WHEN** Orca reports agents in two terminals of a worktree and the user focuses the second one's session
- **THEN** Orca switches to the second terminal

#### Scenario: Closed terminal
- **WHEN** the session's terminal was closed after the last check
- **THEN** the worktree shows an error saying the session's terminal is no longer open in Orca
