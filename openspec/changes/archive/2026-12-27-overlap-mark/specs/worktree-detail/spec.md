# worktree-detail Specification Delta

## ADDED Requirements

### Requirement: Shared files in the Status section
When the selected worktree shares files with others, the detail's Status section SHALL list them after its properties, grouped by the other worktree, named by its branch or by its folder when detached. Each file SHALL say whether it would conflict with that worktree or that it can't be told, with the reason; a file that merges cleanly SHALL show only its path. Worktrees with a conflict SHALL go first, and in each one the conflicting files first, then by path.

#### Scenario: One worktree
- **WHEN** the selected `feature/TASK-1` shares `core/Engine.kt`, which would conflict, and `README.md`, which merges cleanly, with `feature/TASK-2`
- **THEN** the Status section lists `feature/TASK-2` with `core/Engine.kt`, marked as conflicting, and then `README.md`

#### Scenario: Same file, different answers
- **WHEN** `core/Engine.kt` conflicts with `feature/TASK-3` and merges cleanly with `feature/TASK-2`
- **THEN** `feature/TASK-3` is listed first with the file marked as conflicting, and `feature/TASK-2` lists it without a mark

#### Scenario: Merge driver
- **WHEN** the shared `CHANGELOG.md` has `merge=union`
- **THEN** the file says it can't be told because the merge driver `union` decides

#### Scenario: Nothing shared
- **WHEN** no other worktree changes the files of the selected one
- **THEN** the Status section is as before, without a line about shared files

### Requirement: Long lists of shared files
The Status section SHALL show at most ten files for each other worktree, followed by how many more there are and that `taxilane overlap` lists them all. While the section is collapsed, its summary SHALL include how many files are shared.

#### Scenario: Many files
- **WHEN** the selected worktree shares 14 files with `feature/TASK-2`
- **THEN** ten are shown, the conflicting ones first, followed by a line saying there are 4 more and naming `taxilane overlap`

#### Scenario: Collapsed section
- **WHEN** the Status section of a worktree with 4 uncommitted changes and 3 shared files is collapsed
- **THEN** its summary includes both figures

### Requirement: Overlaps that can't be read
When the overlaps of a project can't be read, or the selected worktree couldn't be compared, its Status section SHALL say so with the reason, and no error SHALL be shown elsewhere. A worktree whose folder is missing SHALL NOT show this line.

#### Scenario: Invalid declaration
- **WHEN** `.taxilane.json` has an invalid `overlap.ignore`
- **THEN** no row of the project has a mark, and the detail's Status section says that shared files couldn't be checked, naming the reason

#### Scenario: No base
- **WHEN** no base can be resolved for the selected worktree
- **THEN** its Status section says it couldn't be compared because it has no base
