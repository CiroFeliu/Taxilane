# Spec Delta

## ADDED Requirements

### Requirement: Say why opening in Orca showed no device
When opening a worktree in Orca shows none of its devices, because its simulator is booted and it also has a running emulator or holds a connected Android physical device, the command line and the desktop app SHALL say that its devices weren't shown and why. The text SHALL be true for either device, SHALL NOT claim that Orca's view is empty, since it may still show a device from before, and the app's SHALL be in the app's language.

#### Scenario: Opened with the simulator booted and a phone held
- **WHEN** the user runs `taxilane open TASK-123 --orca` for a worktree whose simulator is booted, whose emulator is stopped and which holds the connected Pixel 8
- **THEN** the worktree opens, no device is shown, and standard error says its devices weren't shown because its simulator is booted alongside a running emulator or a held physical device, and Orca shows one device per worktree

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

### Requirement: Leave a held physical device in Orca's view when the simulator starts
When Taxilane starts the simulator of a worktree that holds a connected Android physical device, from the command line or the desktop app, it SHALL NOT show the simulator in Orca, as when the worktree's emulator is running.

#### Scenario: Phone held
- **WHEN** the user starts, from the command line or the desktop app, the simulator of a worktree that Orca lists and that holds the connected Pixel 8
- **THEN** the simulator boots and Orca's emulator view is left as it was

## MODIFIED Requirements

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

### Requirement: Show neither device when both run
Orca's emulator view shows one device per worktree, and some versions shut down the iOS simulator it was showing when another device is shown there. So, when a worktree's emulator and its simulator are both running, Taxilane SHALL NOT show either of them in Orca: not after starting one of them, and not when opening the worktree in Orca. The start and the open SHALL still succeed, and the command line SHALL say why nothing was shown.

#### Scenario: Emulator started while the simulator runs
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca lists and whose simulator is booted
- **THEN** the emulator starts, nothing is shown in Orca, the simulator stays booted, standard error says the emulator wasn't shown because the worktree's simulator is running too, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Simulator started while the emulator runs
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca lists and whose emulator is running
- **THEN** the simulator boots, nothing is shown in Orca, standard error says the simulator wasn't shown because the worktree's emulator is running too, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Opened with both running
- **WHEN** the user opens in Orca a worktree whose emulator and simulator are both running
- **THEN** the worktree opens, no device is shown in its emulator view, the command line says why, and `taxilane open TASK-123 --orca --json` has `"emulator": null`, `"simulator": null` and `"devicesSkipped": true`

#### Scenario: Only one device running
- **WHEN** a worktree whose repository declares both providers has only its simulator booted
- **THEN** the simulator is shown in Orca as if the repository declared only the simulator provider
