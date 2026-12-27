# worktree-overlap Specification Delta

## ADDED Requirements

### Requirement: Comparing leaves the index alone
Finding the files each worktree changes SHALL NOT rewrite any worktree's Git index, even when a tracked file's date changed and its content didn't. Such a file SHALL NOT count as changed.

#### Scenario: File touched without changing it
- **WHEN** a tracked file of `feature/TASK-1` gets a new modification date with the same content and `taxilane overlap` runs
- **THEN** the index file of that worktree has the same content and modification date as before

#### Scenario: Same file touched in two worktrees
- **WHEN** `app.txt` gets a new modification date with the same content in `feature/TASK-1` and in `feature/TASK-2`
- **THEN** `app.txt` isn't listed as shared

### Requirement: A worktree whose commands fail doesn't hide the others
When Git can't start in a worktree, for example because its folder was deleted, or doesn't answer in time, that worktree SHALL be skipped with the reason and the others SHALL still be compared.

#### Scenario: Folder deleted by hand
- **WHEN** the folder of `feature/TASK-3` was deleted and it isn't marked as prunable yet, and `feature/TASK-1` and `feature/TASK-2` change `core/Engine.kt`
- **THEN** `core/Engine.kt` is listed with both, and `feature/TASK-3` is reported as skipped
