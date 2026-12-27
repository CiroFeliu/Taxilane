# worktree-overlap Specification Delta

## ADDED Requirements

### Requirement: Comparing leaves the index alone
Finding the files each worktree changes SHALL NOT rewrite any worktree's Git index, even when a tracked file's date changed and its content didn't.

#### Scenario: File touched without changing it
- **WHEN** a tracked file of `feature/TASK-1` gets a new modification date with the same content and `taxilane overlap` runs
- **THEN** the index file of that worktree has the same content and modification date as before
