## MODIFIED Requirements

### Requirement: Conflicts in the JSON output
Each entry of `files` in `taxilane overlap --json` SHALL also have `merge`, the answer of the file, and `pairs`, a list of `{"worktrees", "merge", "reason", "detail"}`. `merge` SHALL be `conflict`, `clean` or `unknown`; `worktrees` SHALL be the paths of the pair's two worktrees, and `reason` and `detail` SHALL be `null` unless the pair's `merge` is `unknown`. The other fields SHALL stay as they are.

#### Scenario: Conflict in JSON
- **WHEN** `feature/TASK-1` and `feature/TASK-2` change the same line of `core/Engine.kt` and the user runs `taxilane overlap --json`
- **THEN** the entry of `core/Engine.kt` has `merge` `conflict` and one pair with both paths, `merge` `conflict`, and `reason` and `detail` `null`

## ADDED Requirements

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
