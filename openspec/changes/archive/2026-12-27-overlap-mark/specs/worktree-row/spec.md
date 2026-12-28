# worktree-row Specification Delta

## ADDED Requirements

### Requirement: Overlap mark
When another worktree of the repository changes some of the files a worktree changes, its row SHALL show a mark at the end of the Git cell's first line, at the same position in every row, without moving any cell. The mark SHALL have one icon in the secondary text color when files are shared, and a different icon in the warning color when at least one of them would conflict with another worktree. Only the pairs that include the row's worktree SHALL count.

#### Scenario: Shared without conflict
- **WHEN** `feature/TASK-1` and `feature/TASK-2` change distant lines of `core/Engine.kt`
- **THEN** both rows show the shared files mark in the secondary text color

#### Scenario: Conflict
- **WHEN** they change the same line of `core/Engine.kt` differently
- **THEN** both rows show the conflict mark in the warning color, with an icon other than the shared files one

#### Scenario: Conflict between two others
- **WHEN** three worktrees change `core/Engine.kt`, and only `feature/TASK-2` and `feature/TASK-3` conflict in it
- **THEN** the row of `feature/TASK-1` shows the shared files mark, and the other two the conflict mark

#### Scenario: Nothing shared
- **WHEN** no other worktree changes the files of `feature/TASK-1`
- **THEN** its Git cell has no mark and keeps its width

#### Scenario: Narrow list
- **WHEN** the list is narrow and the worktree has 1234 uncommitted changes
- **THEN** the mark is whole and the changes count is truncated if it doesn't fit

### Requirement: What the overlap mark says
The mark's tooltip and accessible name SHALL say how many files are shared and with which worktree, or with how many when they are several, and, when there are any, how many would conflict and for how many it can't be told. Files for which it can't be told SHALL NOT turn the mark into the conflict one.

#### Scenario: One other worktree
- **WHEN** `feature/TASK-1` shares three files with `feature/TASK-2` and one would conflict
- **THEN** the tooltip says that 3 files are also changed in `feature/TASK-2` and that 1 would conflict, or its translation

#### Scenario: Several worktrees
- **WHEN** `feature/TASK-1` shares two files with `feature/TASK-2` and `feature/TASK-3`, and none conflicts
- **THEN** the tooltip says that 2 files are also changed in 2 other worktrees

#### Scenario: Git too old
- **WHEN** the installed Git is 2.34.1 and two worktrees share a file
- **THEN** both rows show the shared files mark, and its tooltip says it can't tell whether 1 would conflict
