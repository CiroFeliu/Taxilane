# Spec Delta

## ADDED Requirements

### Requirement: Keep a Compose project that is still used elsewhere
When removing a worktree takes its Compose projects down, the system SHALL keep a project and all its resources when another existing worktree of the repository has it recorded or is named after it, or when another repository has it recorded, and SHALL report each kept project Docker knows with the reason. It SHALL forget the removed worktree's use of a kept project. When the worktrees can't be listed, every other recorded worktree SHALL count as existing.

#### Scenario: Same project name in two repositories
- **WHEN** `~/work/api` and `~/personal/api` both have a worktree `TASK-1`, the second recorded `api-task-1`, and the worktree of the first is removed
- **THEN** `api-task-1` isn't taken down, none of its resources is removed, also when volumes were asked for, and the result says another repository uses the same name

#### Scenario: Fixed project name
- **WHEN** `env` sets `COMPOSE_PROJECT_NAME=shared-stack`, the worktrees `TASK-1` and `TASK-2` both recorded it, and `TASK-1` is removed
- **THEN** `shared-stack` isn't taken down and the result says another worktree still uses it

#### Scenario: Last user removed
- **WHEN** `TASK-2` is removed afterwards
- **THEN** `shared-stack` is taken down

#### Scenario: Recorded worktree that no longer exists
- **WHEN** the only other worktree that recorded the project is no longer a worktree of the repository
- **THEN** the project is taken down

#### Scenario: Started from another worktree
- **WHEN** only the removed worktree has `shared-stack` recorded and Docker says its compose files are inside another existing worktree
- **THEN** the project isn't taken down

#### Scenario: Other repository that no longer exists
- **WHEN** the project name is recorded only by a repository whose folder is gone
- **THEN** the project is taken down

#### Scenario: Project Docker doesn't know
- **WHEN** a kept project was never started and has no resource
- **THEN** it isn't reported as kept

## MODIFIED Requirements

### Requirement: Remember the project names given to worktrees
The system SHALL record, per repository, each worktree's Compose project name with the worktree's path whenever it resolves that worktree's environment with reservation or starts or builds its services, in a file under the user's Taxilane folder, once for each worktree that uses a project. A project's entries SHALL be dropped only once no Docker resource of it is left and its worktree no longer exists, or, for one worktree, when it is removed while the project is kept for another user.

#### Scenario: Recorded on creation
- **WHEN** a worktree `TASK-123` of `main-repo` is created in a repository that declares the provider
- **THEN** the registry holds `main-repo-task-123` for that worktree's path

#### Scenario: Several worktrees with one project
- **WHEN** the worktrees `TASK-1` and `TASK-2` both resolve their environment with `COMPOSE_PROJECT_NAME=shared-stack`
- **THEN** the registry holds `shared-stack` for both paths

#### Scenario: Dropped after removal
- **WHEN** worktree `TASK-9` was removed and every resource of `main-repo-task-9` has been removed
- **THEN** the registry no longer holds `main-repo-task-9`

#### Scenario: Unreadable registry
- **WHEN** the registry file is missing or can't be parsed
- **THEN** it is treated as empty, the operation goes on, and the next write replaces it with valid content
