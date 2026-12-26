# Spec Delta

## MODIFIED Requirements

### Requirement: Show the held physical device when opening a worktree in Orca
Opening a worktree in Orca SHALL show the connected Android physical device the worktree holds in its emulator view, in place of its running emulator, unless its simulator is booted. It SHALL NOT acquire a device, and failing to show it SHALL NOT fail the open. `taxilane open --orca --json` SHALL report it as `physicalDevice`, `null` when none was shown.

#### Scenario: Holds the Pixel 8
- **WHEN** the user opens in Orca a worktree that holds the connected Pixel 8 and whose emulator is stopped
- **THEN** Orca's emulator view shows the Pixel 8 and `--json` has `"physicalDevice"` with its serial

#### Scenario: Pixel 8 and emulator both running
- **WHEN** the worktree holds the connected Pixel 8 and its emulator runs
- **THEN** the Pixel 8 is shown, the emulator keeps running, and `--json` has `"emulator": null`

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open in Orca" in the desktop app on a worktree that holds the connected Pixel 8 and whose emulator runs
- **THEN** Orca's emulator view shows the Pixel 8, as when the worktree is opened from the command line

#### Scenario: Opened from the desktop app with the simulator booted
- **WHEN** the user picks "Open in Orca" in the desktop app on a worktree that holds the connected Pixel 8 and whose simulator is booted
- **THEN** the worktree opens, neither device is shown in Orca's emulator view and the simulator stays booted, as when the worktree is opened from the command line
