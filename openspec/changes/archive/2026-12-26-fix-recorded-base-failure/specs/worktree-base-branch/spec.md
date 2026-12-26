# Spec Delta

## ADDED Requirements

### Requirement: Recorded bases that can't be read
When a repository's recorded bases can't be read or resolved because Git fails or runs out of time, `taxilane status`, and `taxilane clean` in a multirepo folder, SHALL use the main branch instead. The desktop app SHALL show the status of every worktree on a branch as unavailable, `taxilane clean` in a repository SHALL skip those worktrees, and `taxilane overlap` and `taxilane orca sync` SHALL fail, each with the reason.

#### Scenario: Base that runs out of time in the desktop app
- **WHEN** `feature/TASK-123` has recorded base `epic/redesign` and Git runs out of time resolving it
- **THEN** the worktrees on a branch show their status as unavailable with that reason, and none is compared with the main branch

#### Scenario: Cleaning up
- **WHEN** the recorded bases can't be read and the user runs `taxilane clean` in the repository
- **THEN** each worktree on a branch that it would have checked is listed as skipped with the reason, and worktrees whose folder is missing are still offered

#### Scenario: Confirming a cleanup in the desktop app
- **WHEN** the user confirms the cleanup of a group and the recorded bases of one of its repositories couldn't be read
- **THEN** the group is kept because the status of that repository's worktree is unavailable

#### Scenario: Detached worktree
- **WHEN** the recorded bases can't be read and a worktree has a detached HEAD
- **THEN** the desktop app and `taxilane clean` still compare it with the main branch

## MODIFIED Requirements

### Requirement: A worktree's base is its recorded base or the main branch
The system SHALL compare each worktree's branch with its base: the branch's recorded base, resolved as `origin/<base>` when that exists and as the local branch otherwise, or the main branch when the branch has no record or its recorded base exists neither on `origin` nor locally. The recorded bases of a repository SHALL be read with one Git command per status read.

#### Scenario: Recorded base on the remote
- **WHEN** `feature/TASK-123` has recorded base `epic/redesign` and `origin/epic/redesign` exists
- **THEN** the worktree is compared with `origin/epic/redesign`

#### Scenario: Recorded base only local
- **WHEN** `feature/TASK-123` has recorded base `epic/redesign`, which exists locally but not on `origin`
- **THEN** the worktree is compared with the local `epic/redesign`

#### Scenario: Recorded base deleted
- **WHEN** `epic/redesign` was merged into `develop` and deleted locally and on `origin`
- **THEN** `feature/TASK-123` is compared with the main branch

#### Scenario: No recorded base
- **WHEN** the worktree was created by Herdr or with `git worktree add` and its branch has no record
- **THEN** it is compared with the main branch, as before

#### Scenario: Recorded bases can't be read
- **WHEN** reading the repository's recorded bases fails and the user runs `taxilane status`
- **THEN** every worktree is compared with the main branch, the status is still shown and the exit code is 0
