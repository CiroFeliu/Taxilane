# command-line-tool

## ADDED Requirements

### Requirement: Delete orphaned AVD copies when cleaning up from the command line
With `--yes`, `taxilane clean --delete-orphaned-avds` SHALL also delete the repository's orphaned AVD copies, and without `--yes` list them, also when no worktree qualifies for cleanup. Without the option no orphaned copy SHALL be listed or deleted. A copy that can't be deleted SHALL be reported on standard error without changing the exit code. In a multirepo folder the option SHALL delete nothing and say on standard error that it works inside a repository.

#### Scenario: Orphaned copies listed
- **WHEN** the user runs `taxilane clean --delete-orphaned-avds` and only an orphaned copy qualifies
- **THEN** it prints `would delete orphaned AVD <copy name>`, the hint repeats the option with `--yes` and mentions the orphaned AVDs, not worktrees, and nothing is deleted

#### Scenario: Orphaned copies deleted
- **WHEN** the user runs `taxilane clean --yes --delete-orphaned-avds` and an orphaned copy exists
- **THEN** it's deleted and the output says `deleted AVD <copy name>`

#### Scenario: Without the option
- **WHEN** the user runs `taxilane clean --yes` and an orphaned copy exists
- **THEN** it's kept

#### Scenario: Failed copy of a worktree removed in the same run
- **WHEN** `taxilane clean --yes --delete-orphaned-avds` removes a worktree whose copy can't be deleted
- **THEN** the failure is reported once and the copy isn't tried again as orphaned

#### Scenario: Multirepo folder
- **WHEN** the user runs `taxilane clean --yes --delete-orphaned-avds` in a multirepo folder
- **THEN** the groups are cleaned up as usual, no orphaned copy is deleted and standard error says to run it inside a repository

### Requirement: AVD copies and their emulators in the JSON result of cleanup
In a dry run, `taxilane clean --json` SHALL list the AVD copies it would delete, the orphaned ones apart when asked for them, and the emulators it would stop. With `--yes` it SHALL list the copies it deleted, orphaned ones included, and every emulator it stopped, including those stopped to delete a copy.

#### Scenario: Dry run with AVD copies
- **WHEN** the user runs `taxilane clean --json --delete-orphaned-avds` with a merged worktree that has a copy and a running emulator, and an orphaned copy
- **THEN** `providers` has the worktree's copy in `avdsToDelete`, the orphaned one in `orphanedAvdsToDelete`, the serial in `emulatorsToStop`, and empty `avdsDeleted` and `emulatorsStopped`

#### Scenario: Emulator stopped to delete a copy
- **WHEN** the user runs `taxilane clean --yes --json` and a removed worktree with a copy had its emulator running
- **THEN** its serial is in `emulatorsStopped` and the copy in `avdsDeleted`

## MODIFIED Requirements

### Requirement: Stop emulators when cleaning up from the command line
With `--yes`, `taxilane clean --stop-emulators` SHALL also stop the running emulators of the removed worktrees, and without `--yes` list them. Without the option only the emulators of removed worktrees that have an AVD copy SHALL be stopped, to delete the copy, and they SHALL be listed and reported too. Each stopped emulator SHALL be reported once. A failure to stop one SHALL be reported on standard error without changing the exit code.

#### Scenario: Emulator of a removed worktree
- **WHEN** the user runs `taxilane clean --yes --stop-emulators` and a removed worktree's emulator is running
- **THEN** it's stopped and the output says so once

#### Scenario: Without the option
- **WHEN** the user runs `taxilane clean --yes` and a removed worktree without an AVD copy has a running emulator
- **THEN** no emulator is stopped

#### Scenario: Without the option and with a copy
- **WHEN** the user runs `taxilane clean --yes` and a removed worktree with an AVD copy has its emulator running as `emulator-5556`
- **THEN** the output says `stopped emulator emulator-5556 to delete its AVD`

#### Scenario: Listed before stopping
- **WHEN** the user runs `taxilane clean` and a worktree that qualifies has an AVD copy and a running emulator
- **THEN** it prints `would stop emulator <serial>` and stops nothing
