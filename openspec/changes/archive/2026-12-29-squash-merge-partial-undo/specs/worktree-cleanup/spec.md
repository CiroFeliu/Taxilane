# Spec Delta

## ADDED Requirements

### Requirement: Keep a branch that moved away from what the target holds
A target SHALL NOT count as holding a branch's changes (see "Recognize squash and rebase merges") when it holds an earlier state of lines the branch changed again afterwards, as after undoing part of a squash-merged change, or when that can't be ruled out. A squash-merged branch with no such lines SHALL still read as merged when the target changed its files since.

#### Scenario: Part of a squash-merged change undone
- **WHEN** a branch that changed `a.txt` and `b.txt` was squash-merged into `develop`, and a later commit of the branch puts `a.txt` back as it was
- **THEN** the branch doesn't read as merged into `develop`, its worktree isn't offered for cleanup and its branch isn't deleted as merged

#### Scenario: Some lines of a squash-merged change undone
- **WHEN** a branch that changed two lines of a file was squash-merged into `develop`, and a later commit of the branch puts one of the two lines back as it was
- **THEN** the branch doesn't read as merged into `develop`

#### Scenario: Squash merge of a branch with drafts
- **WHEN** a branch changed a line in one commit and changed it again in the next, was squash-merged into `develop`, and `develop` changed other lines of that file since
- **THEN** the branch reads as merged into `develop`

#### Scenario: Squash merge of a branch that merged its target
- **WHEN** a branch merged `develop` into itself, was then squash-merged into `develop`, and `develop` changed again a line it had already changed before that merge
- **THEN** the branch reads as merged into `develop`

#### Scenario: Lines put back that the target changed on its own
- **WHEN** a branch changed a line and put it back, was squash-merged into `develop`, a later commit of `develop` changed that line, and no merged pull request is recorded for the branch
- **THEN** it doesn't read as merged

#### Scenario: The states can't be compared
- **WHEN** Git can't list the branch's commits or run one of the merges the comparison needs, or one exceeds its timeout
- **THEN** the branch doesn't read as merged, and the rest of the worktree's status is still shown
