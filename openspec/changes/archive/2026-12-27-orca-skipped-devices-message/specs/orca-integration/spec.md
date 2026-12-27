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

## MODIFIED Requirements

### Requirement: Show a started simulator in Orca's emulator view
When Taxilane starts a worktree's iOS simulator, from the command line or the desktop app, and that worktree is open in a running Orca with at least one terminal, Taxilane SHALL show the simulator in the worktree's emulator view in Orca, with that simulator selected, unless the worktree's emulator is running or it holds a connected Android physical device. It SHALL do so whether the start booted the simulator or found it already booted. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the start nor changes the simulator.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca lists with a terminal, and its simulator boots
- **THEN** the worktree's emulator view in Orca shows that simulator with live video

#### Scenario: Already booted
- **WHEN** the worktree's simulator is already booted and the user starts it again
- **THEN** Orca's emulator view shows it again, without a second view

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's simulator from its detail or from the machine view's iOS simulators, and Orca lists that worktree
- **THEN** the simulator is shown in that worktree's emulator view in Orca

#### Scenario: Phone held
- **WHEN** the user starts, from the command line or the desktop app, the simulator of a worktree that Orca lists and that holds the connected Pixel 8
- **THEN** the simulator boots and Orca's emulator view is left as it was

#### Scenario: Orca closed
- **WHEN** the user starts a worktree's simulator while Orca is installed but not running
- **THEN** the simulator boots, Orca isn't started and no Orca command is run besides its status

#### Scenario: Orca rejects it
- **WHEN** Orca's command to show the simulator fails
- **THEN** the start still succeeds and the simulator stays booted

### Requirement: Report whether the simulator was shown in Orca
`taxilane simulator start` SHALL say on standard error, after the start, when the simulator was shown in Orca, when showing it was skipped because the worktree's emulator is running too or it holds a connected Android physical device, and when showing it failed, with Orca's message, and say nothing about Orca when the worktree isn't open in it. Its standard output SHALL stay unchanged. With `--json`, the start SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `no-terminals` or `failed`.

#### Scenario: Shown
- **WHEN** the start shows the simulator in Orca
- **THEN** standard error says its UDID is shown in Orca's emulator view, and standard output is the same as without Orca

#### Scenario: Failed
- **WHEN** Orca's command to show the simulator fails with a message
- **THEN** standard error says the simulator couldn't be shown in Orca, with that message, and the command exits with code 0

#### Scenario: JSON
- **WHEN** the user runs `taxilane simulator start --json` and the worktree isn't open in Orca
- **THEN** the JSON has `"orcaView": "not-open"`

#### Scenario: Phone held
- **WHEN** the user runs `taxilane simulator start --json` in a worktree that Orca lists and that holds the connected Pixel 8
- **THEN** standard error says the simulator wasn't shown because the worktree's emulator is running too or it holds a physical device, and the JSON has `"orcaView": "skipped"`
