# Spec Delta

## ADDED Requirements

### Requirement: Say which Compose projects a removal kept
When `taxilane remove` or `taxilane clean --yes --down-compose-projects` keeps a Compose project because another worktree or another repository uses it, the output SHALL have a line `kept Compose project <name>:` followed by the reason, and the JSON's `providers` SHALL have `composeProjectsKept` with the name and the reason (`another-worktree` or `another-repository`) of each. `taxilane hook worktree-remove` SHALL keep such a project too. The exit code SHALL NOT change.

#### Scenario: Project shared with another repository
- **WHEN** the user runs `taxilane remove TASK-1 --compose-volumes` and another repository recorded the worktree's project name
- **THEN** the worktree is removed, the project and its volumes are kept, the output says `kept Compose project <name>: another repository uses the same name` and the command exits with code 0

#### Scenario: Project shared with another worktree
- **WHEN** the repository fixes its project name and the user removes one of the two worktrees that use it
- **THEN** the output says `kept Compose project <name>: another worktree still uses it`

#### Scenario: Kept projects in JSON
- **WHEN** the user runs `taxilane remove TASK-1 --json` and its project is kept for another worktree
- **THEN** `composeProjectsDown` is empty and `composeProjectsKept` has `{ "name": "<name>", "reason": "another-worktree" }`

#### Scenario: Removed by Claude Code's hook
- **WHEN** the hook runs for a worktree whose project another worktree still uses
- **THEN** the worktree is removed, the project isn't taken down and the command exits with code 0

#### Scenario: Clean
- **WHEN** the user runs `taxilane clean --yes --down-compose-projects` and a removed worktree's project is used by a worktree that stays
- **THEN** the project is kept and the output says so
