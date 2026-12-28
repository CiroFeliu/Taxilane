# worktree-overlap Specification

## Purpose
Tells which files several active worktrees of one repository change at once, each against its own base, so parallel changes find out before their pull requests collide.

## Requirements

### Requirement: Files a worktree changes
The system SHALL consider changed by a worktree every file that differs between the working tree and the commit where its branch left its base, which covers the branch's commits, staged and unstaged changes and deletions, plus every untracked file Git doesn't ignore. Both paths of a rename SHALL count. The base SHALL be the worktree's base as `taxilane status` resolves it: its recorded base, or the main branch when none is recorded, the recorded one no longer exists or the worktree is detached.

#### Scenario: Commits and uncommitted changes
- **WHEN** `feature/TASK-123` has a commit that changes `src/App.kt`, an unstaged edit to `README.md` and a new untracked file `src/New.kt`
- **THEN** its changed files are `README.md`, `src/App.kt` and `src/New.kt`

#### Scenario: Changes of the base are not the branch's
- **WHEN** `develop` changed `build.gradle.kts` after `feature/TASK-123` was created from it and the branch didn't touch that file
- **THEN** `build.gradle.kts` is not among the branch's changed files

#### Scenario: Ignored files
- **WHEN** a worktree has a `build/` folder ignored by Git
- **THEN** none of its files counts as changed

### Requirement: Files changed by more than one worktree
`taxilane overlap` SHALL list every file changed by two or more non-prunable worktrees of the repository containing the current directory, each file with the worktrees that change it: their path, branch (or none when detached) and the base each one was compared with. Files SHALL be sorted by path. Worktrees with different bases SHALL be reported together.

#### Scenario: Two worktrees on the same file
- **WHEN** the worktrees of `feature/TASK-1` and `feature/TASK-2`, both with base `develop`, change `core/Engine.kt`, and only `feature/TASK-1` changes `README.md`
- **THEN** the output lists `core/Engine.kt` with both worktrees and their base `develop`, and doesn't list `README.md`

#### Scenario: Different bases
- **WHEN** `feature/TASK-1` with base `develop` and `feature/TASK-3` with base `epic/redesign` both change `core/Engine.kt`
- **THEN** `core/Engine.kt` is listed with both worktrees, one shown with base `develop` and the other with base `epic/redesign`

#### Scenario: No overlap
- **WHEN** no file is changed by more than one worktree
- **THEN** the command prints `No file is changed by more than one worktree.` and exits with code 0

#### Scenario: Overlaps are not a failure
- **WHEN** some files are changed by more than one worktree
- **THEN** the command exits with code 0

### Requirement: Overlaps of one worktree
`taxilane overlap <target>` SHALL list only the overlapping files that the worktree of `<target>` (task id, path or branch, resolved as `taxilane base` does) changes. Without a target, inside a linked worktree, the target SHALL be that worktree; in the main checkout, every overlap of the repository SHALL be listed.

#### Scenario: Agent before its pull request
- **WHEN** an agent runs `taxilane overlap` inside the worktree of `feature/TASK-1`, which shares `core/Engine.kt` with `feature/TASK-2`, while `feature/TASK-2` and `feature/TASK-3` also share `docs/guide.md`
- **THEN** only `core/Engine.kt` is listed

#### Scenario: Scoped with nothing shared
- **WHEN** the user runs `taxilane overlap TASK-1` and no other worktree changes the files of `feature/TASK-1`
- **THEN** the command prints `No file of feature/TASK-1 is changed by another worktree.` and exits with code 0

#### Scenario: Main checkout
- **WHEN** the user runs `taxilane overlap` in the main checkout
- **THEN** every overlapping file of the repository is listed

#### Scenario: Unknown target
- **WHEN** the user runs `taxilane overlap TASK-999` and no worktree matches it
- **THEN** the error is printed on standard error and the command exits with code 1

### Requirement: Worktrees that can't be compared
A worktree SHALL be skipped, without failing the command, when it is prunable, when no base can be resolved for it, or when reading its changes fails. Each skipped worktree SHALL be reported on standard error with its reason, and in the JSON output. When the repository's recorded bases can't be read or resolved because Git fails, the command SHALL fail with the reason instead of comparing any worktree.

#### Scenario: No base
- **WHEN** the repository has no recorded base for a worktree and no main branch can be resolved
- **THEN** that worktree is reported as skipped because it has no base, and the others are still compared

#### Scenario: Git read fails
- **WHEN** `git merge-base` fails for a worktree whose branch has no history in common with its base
- **THEN** that worktree is reported as skipped with the Git error, and the others are still compared

#### Scenario: Recorded bases can't be read
- **WHEN** reading the repository's recorded bases fails
- **THEN** the command prints the reason on standard error, reports no overlap and exits with code 1

### Requirement: Files whose overlaps the repository expects
`taxilane overlap` SHALL leave out the files matched by the patterns of `overlap.ignore` in the repository's `.taxilane.json`, and `--all` SHALL include them. Nothing SHALL be left out when the field isn't declared.

#### Scenario: Roadmap declared
- **WHEN** `.taxilane.json` declares `"overlap": { "ignore": ["docs/roadmap*.md"] }` and two worktrees change `docs/roadmap.md` and `docs/roadmap.es.md`
- **THEN** neither file is listed

#### Scenario: Show them anyway
- **WHEN** the same repository is checked with `taxilane overlap --all`
- **THEN** `docs/roadmap.md` and `docs/roadmap.es.md` are listed

#### Scenario: Invalid declaration
- **WHEN** `.taxilane.json` has `overlap.ignore` set to something other than a list of strings
- **THEN** the command fails with an error that names `.taxilane.json` and exits with code 1

### Requirement: Overlaps as JSON
`taxilane overlap --json` SHALL print `{"repository", "worktree", "files", "skipped"}`: `worktree` is the target worktree's path or `null` when every overlap is listed; each entry of `files` is `{"path", "worktrees": [{"path", "branch", "base"}]}`, with `branch` `null` for a detached worktree; each entry of `skipped` is `{"path", "branch", "reason"}`.

#### Scenario: Overlap in JSON
- **WHEN** `feature/TASK-1` and `feature/TASK-2`, both with base `develop`, change `core/Engine.kt`, and the user runs `taxilane overlap --json` in the main checkout
- **THEN** `worktree` is `null` and `files` has one entry with `path` `core/Engine.kt` and two worktrees, each with `base` `develop`

#### Scenario: Nothing to report in JSON
- **WHEN** no file is changed by more than one worktree
- **THEN** `files` and `skipped` are empty lists and the exit code is 0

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
Each entry of `files` in `taxilane overlap --json` SHALL also have `merge`, the answer of the file, and `pairs`, a list of `{"worktrees", "merge", "reason", "detail"}`. `merge` SHALL be `conflict`, `clean` or `unknown`; `worktrees` SHALL be the paths of the pair's two worktrees, and `reason` and `detail` SHALL be `null` unless the pair's `merge` is `unknown`. The other fields SHALL stay as they are.

#### Scenario: Conflict in JSON
- **WHEN** `feature/TASK-1` and `feature/TASK-2` change the same line of `core/Engine.kt` and the user runs `taxilane overlap --json`
- **THEN** the entry of `core/Engine.kt` has `merge` `conflict` and one pair with both paths, `merge` `conflict`, and `reason` and `detail` `null`

### Requirement: Why it can't be told, in the JSON output
When a pair's `merge` is `unknown`, its `reason` SHALL be one of these labels, which don't change between versions: `git-too-old`, with the minimum version of Git in `detail`; `merge-driver`, with the driver's name; `moved-or-deleted`, with `detail` `null`; or `check-failed`, with the error.

#### Scenario: Older Git in JSON
- **WHEN** the installed Git is 2.34.1, two worktrees share `core/Engine.kt` and the user runs `taxilane overlap --json`
- **THEN** its pair has `merge` `unknown`, `reason` `git-too-old` and `detail` `2.38`

#### Scenario: Git's version can't be read
- **WHEN** `git --version` fails or prints something that isn't a version, and two worktrees share `core/Engine.kt`
- **THEN** its pair has `merge` `unknown`, `reason` `check-failed` and what went wrong in `detail`, never `git-too-old`

#### Scenario: Merge driver in JSON
- **WHEN** `CHANGELOG.md` has `merge=union`, two worktrees add different lines to it and the user runs `taxilane overlap --json`
- **THEN** its pair has `merge` `unknown`, `reason` `merge-driver` and `detail` `union`

#### Scenario: Failure in JSON
- **WHEN** two worktrees that share a file have no commit in common and the user runs `taxilane overlap --json`
- **THEN** its pair has `merge` `unknown`, `reason` `check-failed` and Git's message in `detail`

#### Scenario: Text output
- **WHEN** the same worktrees are checked with `taxilane overlap`
- **THEN** the reason is told in a sentence, as "When it can't be told" describes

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
