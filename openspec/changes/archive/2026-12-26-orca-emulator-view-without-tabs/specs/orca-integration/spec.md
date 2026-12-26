# Spec Delta

## ADDED Requirements

### Requirement: Don't claim a device is shown in a worktree without terminals in Orca
Orca only adds the emulator's tab to a worktree that already has a tab. So, when `taxilane emulator start`, `taxilane simulator start` or `taxilane device acquire` would show a device in a worktree that Orca lists without any terminal, Taxilane SHALL attach it all the same, SHALL say on standard error that it may not be shown and what to do, instead of saying that it's shown, and SHALL report `"orcaView": "no-terminals"` with `--json`. The exit code and standard output SHALL stay unchanged.

#### Scenario: Simulator
- **WHEN** the user runs `taxilane simulator start --json` in a worktree that Orca lists without any terminal
- **THEN** the simulator is attached to the worktree in Orca, standard error says it may not be in Orca's emulator view and to open a terminal there and run the command again, the JSON has `"orcaView": "no-terminals"`, and the command exits with code 0

#### Scenario: Emulator
- **WHEN** the user runs `taxilane emulator start --json` in a worktree that Orca lists without any terminal
- **THEN** standard error says the emulator may not be in Orca's emulator view, and the JSON has `"orcaView": "no-terminals"`

#### Scenario: Android physical device
- **WHEN** an agent runs `taxilane device acquire --android --json` in a worktree that Orca lists without any terminal
- **THEN** standard error says the device may not be in Orca's emulator view, and the JSON has `"orcaView": "no-terminals"`

#### Scenario: Run again with a terminal
- **WHEN** the user opens a terminal in that worktree in Orca and runs the start again
- **THEN** the device is shown in the worktree's emulator view and reported as `shown`

## MODIFIED Requirements

### Requirement: Show a started emulator in Orca's emulator view
When Taxilane starts a worktree's emulator, from the command line or the desktop app, and that worktree is open in a running Orca with at least one terminal, Taxilane SHALL show the emulator in the worktree's emulator view in Orca, with that emulator selected, unless the worktree's iOS simulator is running too. It SHALL do so whether the start launched the emulator or found it already running.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca lists with a terminal, and its emulator `emulator-5556` boots
- **THEN** the worktree's emulator view in Orca shows `emulator-5556` with live video

#### Scenario: Already running
- **WHEN** the worktree's emulator is already running and the user starts it again
- **THEN** Orca's emulator view shows it again, reusing the view it already had, without a second one

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's emulator from its detail or from the machine view's Android emulators, and Orca lists that worktree
- **THEN** the emulator is shown in that worktree's emulator view in Orca

#### Scenario: Another worktree is active in Orca
- **WHEN** the emulator starts while Orca shows a different worktree
- **THEN** the emulator is shown in its own worktree's view and Orca keeps showing the worktree it was showing

### Requirement: Report whether the emulator was shown in Orca
`taxilane emulator start` SHALL say on standard error, after the start, when the emulator was shown in Orca, when showing it was skipped because the worktree's simulator is running too, and when showing it failed, with Orca's message, and say nothing about Orca when the worktree isn't open in it. Its standard output SHALL stay unchanged. With `--json`, the start SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `no-terminals` or `failed`.

#### Scenario: Shown
- **WHEN** the start shows `emulator-5556` in Orca
- **THEN** standard error says it's shown in Orca's emulator view, and standard output is the same as without Orca

#### Scenario: Failed
- **WHEN** Orca's command to show the emulator fails with a message
- **THEN** standard error says the emulator couldn't be shown in Orca, with that message, and the command exits with code 0

#### Scenario: JSON
- **WHEN** the user runs `taxilane emulator start --json` and the worktree isn't open in Orca
- **THEN** the JSON has `"orcaView": "not-open"`

### Requirement: Report whether the simulator was shown in Orca
`taxilane simulator start` SHALL say on standard error, after the start, when the simulator was shown in Orca, when showing it was skipped because the worktree's emulator is running too, and when showing it failed, with Orca's message, and say nothing about Orca when the worktree isn't open in it. Its standard output SHALL stay unchanged. With `--json`, the start SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `no-terminals` or `failed`.

#### Scenario: Shown
- **WHEN** the start shows the simulator in Orca
- **THEN** standard error says its UDID is shown in Orca's emulator view, and standard output is the same as without Orca

#### Scenario: Failed
- **WHEN** Orca's command to show the simulator fails with a message
- **THEN** standard error says the simulator couldn't be shown in Orca, with that message, and the command exits with code 0

#### Scenario: JSON
- **WHEN** the user runs `taxilane simulator start --json` and the worktree isn't open in Orca
- **THEN** the JSON has `"orcaView": "not-open"`

### Requirement: Show the running emulator when opening a worktree in Orca
Opening a worktree in Orca, from the command line, the desktop app or a group, SHALL show the worktree's running emulator or booted simulator in its emulator view, when its repository declares that device's provider, after the agent's terminal is started or focused and without taking the focus from it. When both run it SHALL show neither. It SHALL NOT start a stopped device, and failing to show one SHALL NOT fail the open.

#### Scenario: Emulator running
- **WHEN** the user opens in Orca a worktree whose emulator `emulator-5556` is running
- **THEN** Orca's emulator view of the worktree shows `emulator-5556`, and the agent's terminal is the one in front

#### Scenario: Simulator booted
- **WHEN** the user opens in Orca a worktree whose simulator is booted
- **THEN** Orca's emulator view of the worktree shows that simulator, and the agent's terminal is the one in front

#### Scenario: Emulator stopped
- **WHEN** the worktree's emulator and simulator aren't running or were never acquired
- **THEN** the worktree opens as before and no device is started or shown

#### Scenario: Reported by the command line
- **WHEN** `taxilane open TASK-123 --orca --json` shows `emulator-5556`
- **THEN** the JSON has `"emulator": "emulator-5556"`, `"simulator": null` and `"devicesSkipped": false`; `emulator` or `simulator` is `null` when that device wasn't shown

#### Scenario: Worktree without tabs
- **WHEN** the user runs `taxilane open TASK-123 --orca` for a worktree that has no tabs in Orca and whose simulator is booted
- **THEN** the worktree has the agent's terminal in front and a tab with that simulator

#### Scenario: Live agent
- **WHEN** the user opens in Orca a worktree with a live agent and its emulator running
- **THEN** the agent's terminal is focused, and the emulator is then shown in the worktree's emulator view without coming to the front

### Requirement: Show a started simulator in Orca's emulator view
When Taxilane starts a worktree's iOS simulator, from the command line or the desktop app, and that worktree is open in a running Orca with at least one terminal, Taxilane SHALL show the simulator in the worktree's emulator view in Orca, with that simulator selected. It SHALL do so whether the start booted the simulator or found it already booted. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the start nor changes the simulator.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca lists with a terminal, and its simulator boots
- **THEN** the worktree's emulator view in Orca shows that simulator with live video

#### Scenario: Already booted
- **WHEN** the worktree's simulator is already booted and the user starts it again
- **THEN** Orca's emulator view shows it again, without a second view

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's simulator from its detail or from the machine view's iOS simulators, and Orca lists that worktree
- **THEN** the simulator is shown in that worktree's emulator view in Orca

#### Scenario: Orca closed
- **WHEN** the user starts a worktree's simulator while Orca is installed but not running
- **THEN** the simulator boots, Orca isn't started and no Orca command is run besides its status

#### Scenario: Orca rejects it
- **WHEN** Orca's command to show the simulator fails
- **THEN** the start still succeeds and the simulator stays booted

### Requirement: Show an acquired Android physical device in Orca's emulator view
When a worktree acquires an Android physical device that is connected, and the worktree is open in a running Orca with at least one terminal, Taxilane SHALL show that device in the worktree's emulator view in Orca, with it selected, unless the worktree's iOS simulator is booted. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the acquisition nor changes the device.

#### Scenario: Worktree open in Orca
- **WHEN** an agent runs `taxilane device acquire --android` in a worktree that Orca lists with a terminal, and gets the Pixel 8
- **THEN** the worktree's emulator view in Orca shows the Pixel 8 with live video

#### Scenario: Simulator booted
- **WHEN** the worktree's simulator is booted and it acquires the Pixel 8
- **THEN** nothing is shown in Orca and the simulator stays booted

#### Scenario: Orca closed
- **WHEN** the worktree acquires the Pixel 8 while Orca isn't running
- **THEN** the acquisition succeeds and no Orca command runs besides its status

### Requirement: Report whether the physical device was shown in Orca
`taxilane device acquire` SHALL say on standard error when the device was shown in Orca, when it was skipped because the worktree's simulator is booted, when it isn't shown because Orca can't show an iOS physical device, and when showing it failed, with Orca's message. Its standard output SHALL stay unchanged. With `--json`, it SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `unsupported`, `no-terminals` or `failed`.

#### Scenario: iOS device
- **WHEN** a worktree open in Orca acquires an iPhone
- **THEN** standard error says Orca can't show a physical iPhone, and `--json` reports `"orcaView": "unsupported"`

#### Scenario: Failed
- **WHEN** Orca's command to show the Pixel 8 fails with a message
- **THEN** standard error says the device couldn't be shown in Orca, with that message, and the command exits with code 0
