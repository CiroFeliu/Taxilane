# Spec Delta

## ADDED Requirements

### Requirement: Resolve a task id to a worktree
A task id given as the target of `open`, `base`, `overlap` or `remove` SHALL resolve to the linked worktree at that task id's folder in the project's worktrees folder. When there is none, or the repository has no worktrees folder, it SHALL resolve to the one linked worktree whose folder is named as `taxilane new` names a task id's folder, wherever it is. The main worktree SHALL never match by its folder name.

#### Scenario: Repository that isn't a project
- **WHEN** the repository isn't a project of the app, the user ran `taxilane new TASK-123 --worktrees-root ~/projects/worktrees`, and then runs `taxilane open TASK-123`
- **THEN** the command acts on `~/projects/worktrees/TASK-123`

#### Scenario: Worktree made by another tool
- **WHEN** a linked worktree was made by `claude --worktree TASK-123` at `~/projects/main-repo/.claude/worktrees/TASK-123` and the user runs `taxilane base TASK-123`
- **THEN** the command acts on that worktree, whether or not the repository is a project of the app

#### Scenario: Worktree in the worktrees folder wins
- **WHEN** the project's worktrees folder holds `TASK-123` and another linked worktree elsewhere is also named `TASK-123`
- **THEN** the task id resolves to the one in the worktrees folder

#### Scenario: Several folders with the task id's name
- **WHEN** no worktree sits at the task id's folder in the worktrees folder and two linked worktrees elsewhere are named `TASK-123`
- **THEN** the command fails with exit code 1 and lists both paths

#### Scenario: Stale entry with the task id's name
- **WHEN** a live linked worktree and a prunable entry whose folder no longer exists are both named `TASK-123`, outside the worktrees folder
- **THEN** the task id resolves to the live worktree

#### Scenario: No folder with the task id's name
- **WHEN** no linked worktree's folder is named after the task id and no branch or path matches it
- **THEN** the command fails with exit code 1 saying the worktree wasn't found
