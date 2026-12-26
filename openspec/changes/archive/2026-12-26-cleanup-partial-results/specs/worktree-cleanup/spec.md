## ADDED Requirements

### Requirement: Report what was removed after a failure
A removal, a pruning or a branch check that fails or runs out of time during a cleanup SHALL be reported for its worktree or branch only, together with everything that was removed, and the steps that follow the removals SHALL still run for the removed worktrees. A branch that couldn't be checked or deleted SHALL be kept and reported with the reason, never as a branch that isn't merged.

#### Scenario: A branch can't be checked
- **WHEN** three merged worktrees are cleaned up with their branches and checking the second branch runs out of time
- **THEN** the three worktrees are reported as removed, the first and third branches are deleted, and the second one is reported as kept with the reason

#### Scenario: Resources of the removed worktrees after a branch failure
- **WHEN** the check of a branch runs out of time and the options to stop daemons and emulators, delete simulators and take down Compose projects are on
- **THEN** they still run for every removed worktree

#### Scenario: A removal runs out of time
- **WHEN** the first worktree is removed and removing the second one runs out of time
- **THEN** the first is reported as removed, the second as failed with the reason, and the others are still removed

#### Scenario: Pruning runs out of time
- **WHEN** a worktree is removed and pruning the records of the missing ones runs out of time
- **THEN** the first is reported as removed and each missing one as failed

### Requirement: Judge a group again on confirming
When the user confirms the cleanup of a multirepo group, the desktop app SHALL judge the whole group again with the status of its worktrees and the agents read right before removing. When one of them can no longer be cleaned up, nothing of the group SHALL be removed, and the app SHALL say so with its repository and the reason. A worktree that stops qualifying while the others are being removed SHALL be kept, and the app SHALL say so in the same way.

#### Scenario: An agent starts in a group after the confirmation opens
- **WHEN** the confirmation to clean up a group with `api` and `web` is open, an agent starts in `api` and the user confirms
- **THEN** neither worktree is removed, and the app says that nothing was removed because the agent is running in `api`'s worktree

#### Scenario: A worktree of the group changes after the confirmation opens
- **WHEN** the confirmation is open, a file of `api`'s worktree is edited and the user confirms
- **THEN** neither worktree is removed, and the app says that nothing was removed because `api`'s worktree has uncommitted changes

#### Scenario: A worktree of the group is already gone
- **WHEN** the confirmation is open, `api`'s worktree is removed from a terminal and the app reloads it, and the user confirms
- **THEN** `web`'s worktree is removed

#### Scenario: An agent starts while the group is being removed
- **WHEN** `api`'s worktree has been removed and an agent starts in `web`'s before its turn
- **THEN** `web`'s worktree is kept, and the app says that part of the group was kept because the agent is running in `web`

#### Scenario: Cleanup of several projects that isn't a group
- **WHEN** the user confirms "Clean up" for a view with several projects and an agent started meanwhile in one of the worktrees
- **THEN** only that worktree is kept and the others are removed
