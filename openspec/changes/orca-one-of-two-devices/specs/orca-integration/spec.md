# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: Show neither device when both run`
- TO: `### Requirement: Show one device when a worktree has its simulator and another device`

## MODIFIED Requirements

### Requirement: Show one device when a worktree has its simulator and another device
Orca shows one device per worktree, and versions older than 1.4.305 shut down the simulator it replaces. When a worktree's simulator is booted beside a running emulator or a held Android physical device, Taxilane SHALL show one of them on Orca 1.4.305 or newer: the one just started or acquired, or, when opening, the physical device, else the emulator. On an older Orca, or when its version can't be read, it SHALL show neither, and the command line SHALL say why.

#### Scenario: Emulator started while the simulator runs
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca 1.4.305 lists with a terminal and whose simulator is booted
- **THEN** the emulator starts and is shown in Orca, the simulator stays booted, standard error says the emulator is shown, and `--json` reports `"orcaView": "shown"`

#### Scenario: Simulator started while the emulator runs
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca 1.4.305 lists with a terminal and whose emulator is running
- **THEN** the simulator boots and is shown in Orca, the emulator keeps running, and `--json` reports `"orcaView": "shown"`

#### Scenario: Simulator started while a phone is held
- **WHEN** the user starts, from the command line or the desktop app, the simulator of a worktree that Orca 1.4.305 lists with a terminal and that holds the connected Pixel 8
- **THEN** the simulator boots and is shown in Orca, and the Pixel 8 stays connected and held

#### Scenario: Opened with both running
- **WHEN** the user opens in Orca 1.4.305 a worktree whose emulator `emulator-5556` and simulator are both running
- **THEN** the worktree opens, its emulator view shows `emulator-5556`, the simulator stays booted, nothing is said about devices that weren't shown, and `taxilane open TASK-123 --orca --json` has `"emulator": "emulator-5556"`, `"simulator": null` and `"devicesSkipped": false`

#### Scenario: Opened with the simulator, the emulator and a phone
- **WHEN** the user opens in Orca 1.4.305 a worktree whose emulator and simulator are running and which holds the connected Pixel 8
- **THEN** its emulator view shows the Pixel 8, and the emulator and the simulator keep running

#### Scenario: Emulator started on an older Orca
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca 1.4.304 lists and whose simulator is booted
- **THEN** the emulator starts, nothing is shown in Orca, the simulator stays booted, standard error says the emulator wasn't shown because the worktree's simulator is running too and this Orca would shut it down, and that Orca 1.4.305 or newer shows it, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Simulator started on an older Orca
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca 1.4.304 lists and whose emulator is running
- **THEN** the simulator boots, nothing is shown in Orca, standard error says the simulator wasn't shown and why, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Opened on an older Orca
- **WHEN** the user opens in Orca 1.4.304 a worktree whose emulator and simulator are both running
- **THEN** the worktree opens, no device is shown in its emulator view, the command line says why, and `taxilane open TASK-123 --orca --json` has `"emulator": null`, `"simulator": null` and `"devicesSkipped": true`

#### Scenario: Version unknown
- **WHEN** Orca's status gives no version, or can't be read when the worktree opens, and the worktree's emulator and simulator are both running
- **THEN** neither device is shown, as on an older Orca

#### Scenario: Only one device running
- **WHEN** a worktree whose repository declares both providers has only its simulator booted
- **THEN** the simulator is shown in Orca as if the repository declared only the simulator provider, on any Orca version

### Requirement: Show a started emulator in Orca's emulator view
When Taxilane starts a worktree's emulator, from the command line or the desktop app, and that worktree is open in a running Orca with at least one terminal, Taxilane SHALL show the emulator in the worktree's emulator view in Orca, with that emulator selected, unless the worktree's iOS simulator is running too and the running Orca is older than 1.4.305. It SHALL do so whether the start launched the emulator or found it already running.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca lists with a terminal, and its emulator `emulator-5556` boots
- **THEN** the worktree's emulator view in Orca shows `emulator-5556` with live video

#### Scenario: Already running
- **WHEN** the worktree's emulator is already running and the user starts it again
- **THEN** Orca's emulator view shows it again, reusing the view it already had, without a second one

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's emulator from its detail or from the machine view's Android emulators, and Orca lists that worktree
- **THEN** the emulator is shown in that worktree's emulator view in Orca

#### Scenario: Started from the desktop app while the simulator runs
- **WHEN** the user starts from the desktop app the emulator of a worktree that Orca 1.4.305 lists with a terminal and whose simulator is booted
- **THEN** the emulator is shown in Orca and the simulator stays booted

#### Scenario: Another worktree is active in Orca
- **WHEN** the emulator starts while Orca shows a different worktree
- **THEN** the emulator is shown in its own worktree's view and Orca keeps showing the worktree it was showing

### Requirement: Show the running emulator when opening a worktree in Orca
Opening a worktree in Orca, from the command line, the desktop app or a group, SHALL show the worktree's running emulator or booted simulator in its emulator view, when its repository declares that device's provider, after the agent's terminal is started or focused and without taking the focus from it. When both run it SHALL show the emulator, or neither when the running Orca is older than 1.4.305. It SHALL NOT start a stopped device, and failing to show one SHALL NOT fail the open.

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

### Requirement: Leave a held physical device in Orca's view when the simulator starts
When the running Orca is older than 1.4.305 and Taxilane starts the simulator of a worktree that holds a connected Android physical device, from the command line or the desktop app, it SHALL NOT show the simulator in Orca, as when the worktree's emulator is running.

#### Scenario: Phone held
- **WHEN** the user starts, from the command line or the desktop app, the simulator of a worktree that Orca 1.4.304 lists and that holds the connected Pixel 8
- **THEN** the simulator boots and Orca's emulator view is left as it was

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

#### Scenario: Phone held on an older Orca
- **WHEN** the user runs `taxilane simulator start --json` in a worktree that Orca 1.4.304 lists and that holds the connected Pixel 8
- **THEN** standard error says the simulator wasn't shown because the worktree's emulator is running too or it holds a physical device, and that Orca 1.4.305 or newer shows it, and the JSON has `"orcaView": "skipped"`

#### Scenario: Phone held
- **WHEN** the user runs `taxilane simulator start --json` in a worktree that Orca 1.4.305 lists with a terminal and that holds the connected Pixel 8
- **THEN** standard error says the simulator is shown in Orca's emulator view, and the JSON has `"orcaView": "shown"`

### Requirement: Show an acquired Android physical device in Orca's emulator view
When a worktree acquires an Android physical device that is connected, and the worktree is open in a running Orca with at least one terminal, Taxilane SHALL show that device in the worktree's emulator view in Orca, with it selected, unless the worktree's iOS simulator is booted and the running Orca is older than 1.4.305. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the acquisition nor changes the device.

#### Scenario: Worktree open in Orca
- **WHEN** an agent runs `taxilane device acquire --android` in a worktree that Orca lists with a terminal, and gets the Pixel 8
- **THEN** the worktree's emulator view in Orca shows the Pixel 8 with live video

#### Scenario: Simulator booted
- **WHEN** the worktree's simulator is booted, Orca 1.4.305 lists the worktree with a terminal and it acquires the Pixel 8
- **THEN** the Pixel 8 is shown in Orca, the simulator stays booted, and `--json` reports `"orcaView": "shown"`

#### Scenario: Simulator booted on an older Orca
- **WHEN** the worktree's simulator is booted, Orca 1.4.304 lists the worktree and it acquires the Pixel 8
- **THEN** nothing is shown in Orca, the simulator stays booted, standard error says the Pixel 8 wasn't shown because the worktree's simulator is booted and this Orca would shut it down, and that Orca 1.4.305 or newer shows it, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Orca closed
- **WHEN** the worktree acquires the Pixel 8 while Orca isn't running
- **THEN** the acquisition succeeds and no Orca command runs besides its status

### Requirement: Show the held physical device when opening a worktree in Orca
Opening a worktree in Orca SHALL show the connected Android physical device the worktree holds in its emulator view, in place of its running emulator and of its booted simulator, unless its simulator is booted and the running Orca is older than 1.4.305. It SHALL NOT acquire a device, and failing to show it SHALL NOT fail the open. `taxilane open --orca --json` SHALL report it as `physicalDevice`, `null` when none was shown.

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
- **WHEN** the user opens in Orca 1.4.305, from the desktop app or the command line, a worktree that holds the connected Pixel 8 and whose simulator is booted
- **THEN** Orca's emulator view shows the Pixel 8, the simulator stays booted, and `--json` has `"physicalDevice"` with its serial, `"simulator": null` and `"devicesSkipped": false`

#### Scenario: Simulator booted on an older Orca
- **WHEN** the user picks "Open in Orca" in the desktop app, with Orca 1.4.304, on a worktree that holds the connected Pixel 8 and whose simulator is booted
- **THEN** the worktree opens, neither device is shown in Orca's emulator view and the simulator stays booted, as when the worktree is opened from the command line

### Requirement: Show each member's held physical device when opening a group in Orca
Opening a multirepo group in Orca, from the command line or the desktop app, SHALL show in each member's worktree the connected Android physical device that worktree holds, as opening that worktree alone does. `taxilane open <id> --orca --json` in the multirepo folder SHALL report it as `physicalDevice` in the member's entry, `null` when none was shown.

#### Scenario: One member holds a phone
- **WHEN** the user opens in Orca a group with `app` and `api`, and only `app`'s worktree holds the connected Pixel 8
- **THEN** Orca's emulator view of `app`'s worktree shows the Pixel 8, and `api`'s shows no device

#### Scenario: Reported as JSON
- **WHEN** the user opens that group with `taxilane open TASK-123 --orca --json`
- **THEN** `app`'s entry has `"physicalDevice"` with the Pixel 8's serial and `api`'s has `"physicalDevice": null`

#### Scenario: Phone and emulator
- **WHEN** `app`'s worktree holds the connected Pixel 8 and its emulator runs
- **THEN** the Pixel 8 is shown, the emulator keeps running, and `app`'s entry has `"emulator": null`

#### Scenario: Phone and booted simulator
- **WHEN** `app`'s worktree holds the connected Pixel 8, its simulator is booted and the running Orca is 1.4.305
- **THEN** the Pixel 8 is shown in `app`'s worktree, the simulator stays booted, and its entry has `"physicalDevice"` with the Pixel 8's serial and `"devicesSkipped": false`

#### Scenario: Phone and booted simulator on an older Orca
- **WHEN** `app`'s worktree holds the connected Pixel 8, its simulator is booted and the running Orca is 1.4.304
- **THEN** `app`'s worktree opens with neither device shown, the simulator stays booted, and its entry has `"devicesSkipped": true`

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open all in Orca" in the desktop app on that group
- **THEN** Orca shows the same devices as when the group is opened from the command line

#### Scenario: A member fails to open
- **WHEN** `api`'s worktree fails to open in Orca
- **THEN** its entry has `"physicalDevice": null`

### Requirement: Say why opening in Orca showed no device
When opening a worktree in Orca shows none of its devices, because the running Orca is older than 1.4.305 and its simulator is booted beside a running emulator or a held Android physical device, the command line and the desktop app SHALL say that its devices weren't shown, why, and that Orca 1.4.305 or newer shows one of them. The text SHALL be true for either device, SHALL NOT claim that Orca's view is empty, and the app's SHALL be in the app's language.

#### Scenario: Opened with the simulator booted and a phone held
- **WHEN** the user runs `taxilane open TASK-123 --orca`, with Orca 1.4.304, for a worktree whose simulator is booted, whose emulator is stopped and which holds the connected Pixel 8
- **THEN** the worktree opens, no device is shown, and standard error says its devices weren't shown because its simulator is booted alongside a running emulator or a held physical device, that an Orca older than 1.4.305 would shut the simulator down to show another device, and that Orca 1.4.305 or newer shows one of them

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open in Orca" in the desktop app, with Orca 1.4.304, on a worktree whose simulator is booted and whose emulator runs, or which holds the connected Pixel 8
- **THEN** the message that says the worktree opened also says, in the app's language, that its devices weren't shown and why

#### Scenario: Group opened from the desktop app
- **WHEN** the user picks "Open all in Orca" on a group where only `app` had its devices skipped
- **THEN** the notice says that the devices of `app` weren't shown and why, and doesn't name the other repositories

#### Scenario: New change that opens in Orca
- **WHEN** "New change" opens its worktrees in Orca and `app`, which already existed, had its devices skipped
- **THEN** the dialog says so next to `app`

#### Scenario: Opened without skipped devices
- **WHEN** the user opens in Orca a worktree with at most its simulator booted, or with no simulator booted, or with two devices on Orca 1.4.305 or newer
- **THEN** neither the command line nor the app mentions devices that weren't shown
