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
- **WHEN** only the removed worktree has `shared-stack` recorded and Docker says its compose files exist inside another existing worktree and none inside the removed one
- **THEN** the project isn't taken down, the registry holds it for that other worktree and it isn't listed as left behind by a removed worktree

#### Scenario: Compose file in the removed worktree
- **WHEN** Docker says one compose file of the project is inside the removed worktree and another inside the main checkout
- **THEN** the project is taken down

#### Scenario: Compose file that no longer exists
- **WHEN** Docker says the project's compose file is at a path that no longer exists, inside the main checkout
- **THEN** the file doesn't count and the project is taken down

#### Scenario: Started elsewhere and the worktrees can't be listed
- **WHEN** only the removed worktree has `shared-stack` recorded, the worktrees can't be listed and Docker says its compose files exist outside the removed worktree
- **THEN** the project isn't taken down and it stays recorded for the removed worktree, so it is listed later as left behind

#### Scenario: Worktree whose folder was deleted
- **WHEN** the only other worktree that recorded the project is one Git lists as prunable, and its folder is gone while the folder that held it is still there
- **THEN** the project is taken down

#### Scenario: Worktree on a volume that isn't mounted
- **WHEN** the other worktree that recorded the project is listed as prunable and the folder that held it is missing too
- **THEN** the project is kept

#### Scenario: Compose file linked into a worktree
- **WHEN** the compose file Docker reports is a link inside another existing worktree to a file in the main checkout
- **THEN** the project counts as started from that worktree, not from the main checkout

#### Scenario: Compose file that can't be reached
- **WHEN** Docker says the project's compose file is inside another existing worktree and permissions hide whether the file exists
- **THEN** the file counts and the project is kept

#### Scenario: Registry that can be read but not written
- **WHEN** another repository recorded the project name and the registry file can't be locked or written
- **THEN** the project is kept

#### Scenario: Other repository that no longer exists
- **WHEN** the project name is recorded only by a repository whose folder is gone while the folder that held it is still there
- **THEN** the project is taken down

#### Scenario: Other repository that can't be reached
- **WHEN** the project name is recorded by a repository whose folder can't be read, or whose parent folder is missing too, as on a volume that isn't mounted
- **THEN** the project is kept

#### Scenario: Project Docker doesn't know
- **WHEN** a kept project was never started and has no resource
- **THEN** it isn't reported as kept

### Requirement: Keep the registry true to who uses a Compose project
When a removal keeps or takes down a Compose project, the registry SHALL record a project kept because another worktree started it for that worktree instead of the removed one, and SHALL stop recording a project taken down with no resource left. Two repositories that remove the last worktree of a shared project at the same time SHALL NOT both keep it.

#### Scenario: Kept for the worktree that started it
- **WHEN** only the removed worktree has `shared-stack` recorded and the project is kept because another existing worktree started it
- **THEN** the registry holds `shared-stack` for that other worktree and no longer for the removed one

#### Scenario: Two repositories remove their last worktree at once
- **WHEN** two repositories that recorded the same project name each remove their last worktree at the same time
- **THEN** the first to release its entry keeps the project and the other takes it down

#### Scenario: Taken down with nothing left
- **WHEN** a project is taken down and none of its resources is left
- **THEN** the registry no longer holds it for the repository, and another repository that uses the same name later doesn't keep its own because of it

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
