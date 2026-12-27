# Spec Delta

## ADDED Requirements

### Requirement: Say why opening in Orca showed no device
When opening a worktree in Orca shows none of its devices, because its simulator is booted and it also has a running emulator or holds a connected Android physical device, the command line and the desktop app SHALL say that its devices weren't shown and why. The text SHALL be true for either device, SHALL NOT claim that Orca's view is empty, since it may still show a device from before, and the app's SHALL be in the app's language.

#### Scenario: Opened with the simulator booted and a phone held
- **WHEN** the user runs `taxilane open TASK-123 --orca` for a worktree whose simulator is booted, whose emulator is stopped and which holds the connected Pixel 8
- **THEN** the worktree opens, no device is shown, and standard error says its devices weren't shown because its simulator is booted alongside a running emulator or a held physical device, and Orca would shut the simulator down

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open in Orca" in the desktop app on a worktree whose simulator is booted and whose emulator runs, or which holds the connected Pixel 8
- **THEN** the message that says the worktree opened also says, in the app's language, that its devices weren't shown and why

#### Scenario: Group opened from the desktop app
- **WHEN** the user picks "Open all in Orca" on a group where only `app` had its devices skipped
- **THEN** the notice says that the devices of `app` weren't shown and why, and doesn't name the other repositories

#### Scenario: New change that opens in Orca
- **WHEN** "New change" opens its worktrees in Orca and `app`, which already existed, had its devices skipped
- **THEN** the dialog says so next to `app`

#### Scenario: Opened without skipped devices
- **WHEN** the user opens in Orca a worktree with at most its simulator booted, or with no simulator booted
- **THEN** neither the command line nor the app mentions devices that weren't shown
