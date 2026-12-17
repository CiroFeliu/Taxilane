## MODIFIED Requirements

### Requirement: Recognize squash and rebase merges
A branch SHALL read as merged into its base or into the main branch when it is an ancestor of that target, or when the target already holds its changes: merging the branch into the target would leave the target's files unchanged, as after a squash or rebase merge. A branch whose changes the target doesn't hold SHALL NOT read as merged. The rule SHALL apply to the merged state, cleanup selection and branch deletion.

#### Scenario: Squash merge
- **WHEN** a worktree's branch was merged into `develop` with a squash commit and `develop` gained more commits since
- **THEN** the branch reads as merged into `develop`

#### Scenario: Rebase merge
- **WHEN** a worktree's branch was merged into `develop` by replaying its commits with new hashes
- **THEN** the branch reads as merged into `develop`

#### Scenario: Squash merge into the recorded base
- **WHEN** a worktree's branch was squash-merged into its recorded base `epic/redesign`
- **THEN** the branch reads as merged into `epic/redesign`

#### Scenario: Changes not in the target
- **WHEN** a branch has a commit whose changes no commit of `develop` or of its base holds
- **THEN** it doesn't read as merged

#### Scenario: Commits that cancel out
- **WHEN** a branch adds a file and removes it again, and `develop` has moved on
- **THEN** it doesn't read as merged

#### Scenario: Merge driver in the repository's attributes
- **WHEN** the repository's `.gitattributes` sets `merge=union` on a file, a branch deletes a line of it, and `develop` edited that line
- **THEN** the branch doesn't read as merged into `develop`

#### Scenario: Merged lines edited again in the target
- **WHEN** a branch was squash-merged into `develop` and a later commit of `develop` changed the same lines again
- **THEN** it doesn't read as merged, so it isn't offered for cleanup and its branch isn't deleted as merged

#### Scenario: Far behind a large target
- **WHEN** a squash-merged branch forked thousands of commits ago from a `develop` whose commits each edit a large file
- **THEN** its merged state is read in about the time of one merge of its own changes, not of one comparison per commit `develop` gained
