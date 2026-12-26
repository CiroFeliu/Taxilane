# Spec Delta

## MODIFIED Requirements

### Requirement: The list doesn't wait for the statuses
The worktree list SHALL appear without waiting for the statuses, each row SHALL show that its status is loading until it is read for the first time, and a worktree whose status can't be read SHALL show that it is unavailable without affecting the other rows. When statuses are read again, each row SHALL keep showing its previous status until the new one is read.

#### Scenario: First load
- **WHEN** the worktree view loads a project's worktrees for the first time
- **THEN** the worktrees are listed as soon as the list is read, and each row shows a loading state until its status is read

#### Scenario: Reload
- **WHEN** the list of a project whose statuses were already read is reloaded
- **THEN** each row keeps its previous status, without a loading state, until its new status is read, and "Active" doesn't move it out of its group meanwhile

#### Scenario: One status unreadable
- **WHEN** reading a worktree's status fails, for example because its folder no longer exists
- **THEN** that row shows that its status is unavailable, and the other rows show their statuses

#### Scenario: Base unreadable on the first load
- **WHEN** the worktree view loads a project for the first time and Git runs out of time resolving a recorded base
- **THEN** the affected rows show that their status is unavailable instead of staying in the loading state

#### Scenario: Base unreadable on a reload
- **WHEN** a project whose statuses were already read is reloaded and its recorded bases can't be read
- **THEN** the affected rows show that their status is unavailable instead of the previous one, and show their status again once a later refresh can read the bases

#### Scenario: Older read of the bases that fails late
- **WHEN** a read of the recorded bases runs out of time after a newer one of the same project has answered
- **THEN** the rows keep the statuses compared with what the newer read answered
