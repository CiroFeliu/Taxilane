# emulator-provider

## ADDED Requirements

### Requirement: Record the owner of an AVD copy
The system SHALL record, inside the folder of each AVD copied for a worktree, the copy's name, the repository and the worktree it was made for. A copy without that record SHALL get it the next time its worktree's emulator starts with it, and failing to write it then SHALL NOT fail the start.

#### Scenario: New copy
- **WHEN** a worktree's emulator starts for the first time with `Pixel_8_API_35`
- **THEN** the copy's folder holds a record with the copy's name, the repository's path and the worktree's path

#### Scenario: Copy made by an earlier version
- **WHEN** a worktree whose copy has no record starts its emulator
- **THEN** the record is written, nothing is copied again and the copy's data is kept

#### Scenario: Record can't be written on an existing copy
- **WHEN** the record of an existing copy can't be written
- **THEN** the emulator starts with that copy

### Requirement: Find the AVD copies of worktrees that are gone
For a repository that declares the emulator provider, the system SHALL report as orphaned only the AVDs proven to be Taxilane's copy for a worktree of that repository whose folder doesn't exist and which Git no longer lists. The proof SHALL be the copy's name matching the worktree's path, taken from the copy's record or, without one, from a folder of the project's worktrees folders. Any other AVD SHALL NOT be reported as orphaned nor deleted as such.

#### Scenario: Worktree removed by another tool
- **WHEN** a worktree with a copy was removed with `git worktree remove`
- **THEN** its copy is reported as orphaned

#### Scenario: Copy without a record
- **WHEN** a copy has no record and its name matches the path of a folder that no longer exists in the project's worktrees folder
- **THEN** it's reported as orphaned

#### Scenario: Copy whose worktree can't be known
- **WHEN** a copy has no record and its name matches no path in the project's worktrees folders
- **THEN** it isn't reported as orphaned

#### Scenario: User's AVD
- **WHEN** the machine has an AVD the user created, even with `__taxilane_` in its name, or one duplicated from a worktree's copy
- **THEN** it isn't reported as orphaned

#### Scenario: Copy whose files are elsewhere
- **WHEN** a copy's `.ini` file points to a folder other than its own in the AVD folder
- **THEN** it isn't reported as orphaned

#### Scenario: Worktrees folder missing
- **WHEN** a copy has no record and the project's worktrees folder doesn't exist
- **THEN** it isn't reported as orphaned

#### Scenario: Worktrees folder shared by two projects
- **WHEN** a copy has no record and another registered project uses the same worktrees folder
- **THEN** it isn't reported as orphaned

#### Scenario: Copy of another repository
- **WHEN** a copy's record names another repository
- **THEN** it isn't reported as orphaned

#### Scenario: Worktree Git still lists
- **WHEN** a worktree's folder is missing, for example on a disk that isn't mounted, and Git still lists it
- **THEN** its copy isn't reported as orphaned

#### Scenario: Worktrees can't be listed
- **WHEN** Git can't list the repository's worktrees
- **THEN** no copy is reported as orphaned and the failure is reported

### Requirement: Delete orphaned AVD copies
When asked to delete the orphaned copies, the system SHALL look for them again and delete only those still orphaned, after stopping the emulator that runs one and waiting for it to exit. It SHALL only stop an emulator that reports running an orphaned copy. When a running emulator doesn't say which AVD it runs, or the Android SDK can't be found, it SHALL keep every orphaned copy and report why. A copy that can't be deleted SHALL be reported without stopping the rest.

#### Scenario: Orphaned copies deleted
- **WHEN** two orphaned copies are deleted and no emulator runs them
- **THEN** both copies' folders and `.ini` files are gone, and each is reported as deleted

#### Scenario: Orphaned copy in use
- **WHEN** an emulator runs an orphaned copy
- **THEN** that emulator is stopped, the copy is deleted once it has exited, and both are reported

#### Scenario: Other emulators
- **WHEN** an emulator runs an AVD of the user's while the orphaned copies are deleted
- **THEN** that emulator keeps running and its AVD is kept

#### Scenario: Emulator that doesn't answer
- **WHEN** a running emulator doesn't say which AVD it runs
- **THEN** no emulator is stopped, every orphaned copy is kept and the reason is reported

#### Scenario: Worktree moved with its emulator on
- **WHEN** an emulator reserved by a worktree Git lists still runs the copy made for that worktree's previous path
- **THEN** the emulator keeps running, the copy is kept and the reason is reported

#### Scenario: Deletion interrupted
- **WHEN** deleting an orphaned copy fails halfway
- **THEN** what is left is still reported as orphaned the next time

#### Scenario: Worktree created again meanwhile
- **WHEN** a copy was listed as orphaned and its worktree exists again when the deletion runs
- **THEN** the copy is kept

## MODIFIED Requirements

### Requirement: Delete a worktree's AVDs with the worktree
Removing a worktree, by `taxilane clean`, `taxilane remove` or the desktop app, SHALL stop the worktree's emulator when it is running and delete every AVD cloned for that worktree once its folder is removed, and report each deleted AVD and the emulator it stopped for that. A worktree whose folder couldn't be removed SHALL keep its AVDs. An AVD that can't be deleted SHALL be reported without failing the removal.

#### Scenario: Cleaned worktree loses its AVD
- **WHEN** `taxilane clean --yes` removes a worktree that has a clone of `Pixel_8_API_35`
- **THEN** the clone's folder and `.ini` are deleted and the output says `deleted AVD <clone name>`

#### Scenario: Running emulator stopped first
- **WHEN** a worktree with a clone is removed while its emulator is running
- **THEN** once the folder is removed, its emulator is asked to exit, the clone is deleted after the emulator has left `adb`'s device list, and the removal reports the emulator as stopped

#### Scenario: Emulator not running
- **WHEN** a worktree with a clone is removed and its emulator isn't running
- **THEN** the clone is deleted and no emulator is reported as stopped

#### Scenario: Emulator doesn't exit
- **WHEN** the removed worktree's emulator is still listed by `adb` 30 seconds after being asked to exit
- **THEN** its clones are kept and the removal reports that the emulator didn't exit

#### Scenario: Removal fails
- **WHEN** Git can't remove the worktree's folder
- **THEN** the worktree's clones are kept and its emulator keeps running

#### Scenario: Worktree folder already missing
- **WHEN** `taxilane clean --yes` prunes a worktree whose folder was deleted and which has a clone
- **THEN** the clone is deleted

#### Scenario: Dry run
- **WHEN** `taxilane clean` without `--yes` lists a worktree that has a clone
- **THEN** it prints `would delete AVD <clone name>` and deletes nothing

#### Scenario: Other worktrees keep theirs
- **WHEN** one of two worktrees with clones of `Pixel_8_API_35` is removed
- **THEN** only the removed worktree's clone is deleted
