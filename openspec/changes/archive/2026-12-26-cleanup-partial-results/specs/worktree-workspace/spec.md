## MODIFIED Requirements

### Requirement: Branch deletion is a separate step of removal
When the user chose to delete the local branch, the system SHALL delete it after the worktree is removed, as a step with its own result. The branch SHALL be deleted only if it is contained in the project's main branch at that moment; otherwise it SHALL be kept. A kept branch SHALL NOT make the removal fail. A branch whose check or deletion fails or runs out of time SHALL be kept, with that reason.

#### Scenario: Merged branch
- **WHEN** the user removes a worktree choosing to delete its branch and the branch is contained in the main branch
- **THEN** the worktree and the branch are deleted and the dialog closes

#### Scenario: Squash or rebase merged branch
- **WHEN** the user removes a worktree choosing to delete its branch and the branch isn't contained in the main branch, for example because its pull request was squash merged
- **THEN** the worktree is removed and disappears from the list, the branch is kept, and the app says the worktree was removed and the branch was kept because it isn't merged into the main branch

#### Scenario: Branch deletion fails
- **WHEN** the worktree is removed and Git then refuses to delete the merged branch
- **THEN** the worktree is reported as removed and the branch as kept, with Git's reason

#### Scenario: The branch can't be checked
- **WHEN** the worktree is removed and checking whether its branch is merged runs out of time
- **THEN** the worktree is reported as removed, its resources are released, and the branch is reported as kept with the reason

#### Scenario: A forced deletion runs out of time
- **WHEN** the user forces the deletion of the branch from the command line and Git runs out of time after the worktree is removed
- **THEN** the worktree is reported as removed and the branch as kept with the reason
