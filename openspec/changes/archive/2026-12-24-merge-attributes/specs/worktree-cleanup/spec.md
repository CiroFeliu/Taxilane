## ADDED Requirements

### Requirement: Check merges whatever the merge drivers
Whether a branch reads as merged SHALL NOT depend on the merge drivers that Git's attributes, `.git/info/attributes` included, name for a file. When their effect can't be ruled out, the branch SHALL read as not merged. The check SHALL NOT modify the user's attributes or Git configuration.

#### Scenario: Merge driver in the local attributes file
- **WHEN** `.git/info/attributes` sets `merge=union`, or a driver from the Git configuration that always succeeds, on a file, a branch deletes a line of it, and `develop` edited that line
- **THEN** the branch doesn't read as merged into `develop`, from any worktree of the repository

#### Scenario: Squash merge of a file with a merge driver
- **WHEN** `.git/info/attributes` sets a merge driver on a file, a branch that edits it was squash-merged into `develop`, and `develop` edited other lines of it since
- **THEN** the branch reads as merged into `develop`

#### Scenario: Merge drivers that can't be read
- **WHEN** Git fails to list the configured merge drivers
- **THEN** the branch doesn't read as merged

#### Scenario: Binary file with several fork points
- **WHEN** `.git/info/attributes` sets a merge driver on a binary file, a branch and `develop` merged each other, and each kept a different version of the file
- **THEN** the branch doesn't read as merged into `develop`

#### Scenario: Merge that takes too long
- **WHEN** the merge of the check exceeds its timeout
- **THEN** the branch doesn't read as merged, and the rest of the worktree's status is still shown

#### Scenario: Temporary files
- **WHEN** the check merges a file with a merge driver
- **THEN** its temporary files are never created in the working tree
