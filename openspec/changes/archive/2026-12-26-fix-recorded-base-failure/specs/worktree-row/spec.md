# Spec Delta

## MODIFIED Requirements

### Requirement: Git cell while loading or unreadable
While a worktree's status is loading, the Git cell SHALL show a loading indicator; when the status can't be read, a muted dash with the reason in its tooltip.

#### Scenario: Loading
- **WHEN** a worktree's status hasn't been read yet
- **THEN** the Git cell shows a loading indicator

#### Scenario: Unreadable
- **WHEN** a worktree's status can't be read
- **THEN** the Git cell shows a muted dash, and hovering it says the status is unavailable and why, for example that Git didn't answer in time

#### Scenario: Folder deleted
- **WHEN** a worktree's status can't be read because its folder no longer exists
- **THEN** hovering the dash says that the folder no longer exists, not that Git couldn't start
