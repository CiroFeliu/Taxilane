# worktree-cleanup

## ADDED Requirements

### Requirement: Delete orphaned AVD copies when cleaning up
When the repository declares the emulator provider and has orphaned AVD copies, the cleanup dialog SHALL offer an option, checked by default, to also delete them, listing them. Deleting runs after the removals, and a copy that can't be deleted SHALL NOT turn the cleanup into a failure. The cleanup of a multirepo group SHALL leave them out.

#### Scenario: Option shown
- **WHEN** the repository has two orphaned AVD copies and the user activates "Clean up"
- **THEN** the dialog shows a checked option to delete the orphaned AVD copies, with both listed

#### Scenario: No orphaned copies
- **WHEN** the repository has no orphaned AVD copies
- **THEN** the dialog doesn't show the option

#### Scenario: Cleanup without candidates but with orphans
- **WHEN** no worktree qualifies for cleanup but orphaned AVD copies exist
- **THEN** "Clean up" is enabled and the dialog offers to delete them

#### Scenario: Copies deleted
- **WHEN** the user confirms with the option checked
- **THEN** the orphaned copies are deleted and the report counts them among the deleted AVDs

#### Scenario: Option unchecked
- **WHEN** the user unchecks the option and confirms
- **THEN** the orphaned copies are kept

### Requirement: Show the AVD copies that couldn't be deleted
After a cleanup or the removal of a worktree, the desktop app SHALL show the AVD copies it couldn't delete, or couldn't look up, with the reason, until the user dismisses the notice. The worktree SHALL still be reported as removed.

#### Scenario: Cleanup leaves a copy
- **WHEN** a cleanup removes a worktree and its AVD copy can't be deleted
- **THEN** the cleanup's notice names the copy and says what to do, and the worktree counts as removed

#### Scenario: Removal leaves a copy
- **WHEN** the user removes one worktree and its emulator doesn't exit in time
- **THEN** a notice says that the emulator didn't exit and its AVD copies were kept, and the worktree disappears from the list

### Requirement: Count the emulators stopped to delete their AVD copies
The desktop app's cleanup report SHALL count every emulator it stopped, including those stopped to delete an AVD copy when the option to stop emulators is unchecked, each one once.

#### Scenario: Option unchecked
- **WHEN** the user cleans up a worktree with an AVD copy and a running emulator, with "also stop their emulators" unchecked
- **THEN** the report says that one emulator was stopped and one AVD deleted
