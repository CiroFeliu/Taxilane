## ADDED Requirements

### Requirement: Show the resources a removal couldn't release
After removing a worktree, the desktop app SHALL release its resources (its running emulator and simulator, and its idle Gradle daemons) without delaying the removal. When releasing reports failures, the app SHALL show a warning notice in the worktree's project naming the worktree and each failure, until the user dismisses it. The failures of several removals SHALL add up in the notice.

#### Scenario: Emulator can't be stopped
- **WHEN** the user deletes a worktree from the desktop app and its running emulator can't be stopped
- **THEN** the worktree is removed and a notice says the resources of that worktree couldn't be released, with the failure, until dismissed

#### Scenario: Everything released
- **WHEN** the user deletes a worktree from the desktop app and its resources are released without failures
- **THEN** the worktree is removed and no release notice is shown

#### Scenario: Two removals with failures
- **WHEN** the user deletes two worktrees one after the other and releasing fails for both
- **THEN** the notice lists the failures of both worktrees
