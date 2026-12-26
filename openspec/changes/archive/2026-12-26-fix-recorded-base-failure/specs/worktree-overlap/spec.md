# Spec Delta

## MODIFIED Requirements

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
