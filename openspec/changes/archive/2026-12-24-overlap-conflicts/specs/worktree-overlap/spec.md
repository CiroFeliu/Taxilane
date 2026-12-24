# worktree-overlap Specification Delta

## ADDED Requirements

### Requirement: Whether shared files would conflict
For every file it lists, `taxilane overlap` SHALL tell, for each pair of worktrees that change it, whether merging what the two worktrees hold would conflict in that file: it would conflict, it merges cleanly, or it can't tell, with the reason. What a worktree holds SHALL include its commits, its staged and unstaged changes and its untracked files Git doesn't ignore. The exit code SHALL be 0 whatever the answer.

#### Scenario: Same lines
- **WHEN** `feature/TASK-1` and `feature/TASK-2` commit different changes to the same line of `core/Engine.kt`
- **THEN** `core/Engine.kt` is listed as conflicting between `feature/TASK-1` and `feature/TASK-2`, and the exit code is 0

#### Scenario: Distant lines
- **WHEN** they change distant lines of `core/Engine.kt`
- **THEN** `core/Engine.kt` is listed as merging cleanly

#### Scenario: Uncommitted changes
- **WHEN** `feature/TASK-1` has an uncommitted edit of a line `feature/TASK-2` changed in a commit, and both have an untracked `src/New.kt` with different content
- **THEN** both files are listed as conflicting

### Requirement: Files several pairs share
With a target, `taxilane overlap` SHALL tell only the pairs that include it. The answer of a file as a whole SHALL be that it conflicts when any of its pairs conflicts, otherwise that it can't tell when any pair can't, otherwise that it merges cleanly.

#### Scenario: Three worktrees
- **WHEN** three worktrees change `core/Engine.kt` and only two of them change the same line
- **THEN** only that pair is told as conflicting

#### Scenario: Inside a worktree
- **WHEN** the command runs in the worktree of `feature/TASK-1`, and `core/Engine.kt` is also changed by `feature/TASK-2` and `feature/TASK-3`, which conflict with each other but not with `feature/TASK-1`
- **THEN** `core/Engine.kt` is listed as merging cleanly

### Requirement: When it can't be told
`taxilane overlap` SHALL say it can't tell, with the reason, and still list the file, when Git is older than 2.38, when either side moved or deleted the file and the merge conflicts in a file the pair doesn't share, and when reading a worktree or merging the pair fails.

#### Scenario: Older Git
- **WHEN** the installed Git is 2.34.1 and two worktrees share `core/Engine.kt`
- **THEN** `core/Engine.kt` is listed, the output says it can't tell because it needs Git 2.38 or later, and the exit code is 0

#### Scenario: Renamed on one side
- **WHEN** `feature/TASK-1` renames `a.kt` to `b.kt` and changes a line that `feature/TASK-2` changes differently in `a.kt`
- **THEN** the output says it can't tell for `a.kt` because one of the worktrees moved or deleted it

#### Scenario: Renamed and deleted
- **WHEN** `feature/TASK-1` renames `a.kt` to `b.kt` and `feature/TASK-2` deletes `a.kt`
- **THEN** the output says it can't tell for `a.kt` because one of the worktrees moved or deleted it

#### Scenario: Unrelated histories
- **WHEN** two worktrees that share a file have no commit in common
- **THEN** the output says it can't tell, with Git's message

### Requirement: Files with a merge attribute
`taxilane overlap` SHALL NOT run any merge driver. When both worktrees hold a file and changed it differently since their common commit, it SHALL say it can't tell if a driver other than Git's own text or binary ones applies to it, by its `merge` attribute or by `merge.default`, and that it conflicts if the attribute is unset or `binary`.

#### Scenario: Merge driver
- **WHEN** `.gitattributes` or `.git/info/attributes` sets `merge=union` for `CHANGELOG.md` and two worktrees add different lines to it
- **THEN** the output says it can't tell because the driver `union` decides

#### Scenario: Files Git doesn't merge
- **WHEN** `.gitattributes` sets `-merge` for `package-lock.json` and two worktrees change distant lines of it
- **THEN** it is listed as conflicting

### Requirement: When a merge attribute doesn't matter
The `merge` attribute SHALL NOT change the answer when only one worktree changed the file since their common commit, when both hold the same content or when one deleted it and the merge conflicts in it. When one of them moved or deleted a file with such an attribute and the merge doesn't conflict in it, `taxilane overlap` SHALL say it can't tell.

#### Scenario: Stacked worktrees
- **WHEN** `feature/TASK-2` was created from `feature/TASK-1`, and changes again a file with `-merge` that `feature/TASK-1` had changed
- **THEN** the file is listed as merging cleanly

#### Scenario: Same content
- **WHEN** both worktrees leave `CHANGELOG.md`, which has `merge=union`, with the same content
- **THEN** it is listed as merging cleanly

### Requirement: The check changes nothing
Telling whether files would conflict SHALL NOT change any worktree's files or index, nor any ref, object or configuration of the repository, SHALL NOT run the repository's hooks, and SHALL leave no temporary file behind when it ends or fails.

#### Scenario: Repository untouched
- **WHEN** `taxilane overlap` runs with two worktrees that share a file with uncommitted changes, in a repository with a `post-index-change` hook
- **THEN** every file under the repository's Git folder and in both worktrees is as it was, and the hook didn't run

### Requirement: Conflicts in the JSON output
Each entry of `files` in `taxilane overlap --json` SHALL also have `merge`, the answer of the file, and `pairs`, a list of `{"worktrees", "merge", "reason"}`. `merge` SHALL be `conflict`, `clean` or `unknown`; `worktrees` SHALL be the paths of the pair's two worktrees, and `reason` SHALL be `null` unless the pair's `merge` is `unknown`. The other fields SHALL stay as they are.

#### Scenario: Conflict in JSON
- **WHEN** `feature/TASK-1` and `feature/TASK-2` change the same line of `core/Engine.kt` and the user runs `taxilane overlap --json`
- **THEN** the entry of `core/Engine.kt` has `merge` `conflict` and one pair with both paths, `merge` `conflict` and `reason` `null`
