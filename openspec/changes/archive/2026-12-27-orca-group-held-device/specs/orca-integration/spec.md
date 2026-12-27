# Spec Delta

## ADDED Requirements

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
- **WHEN** `app`'s worktree holds the connected Pixel 8 and its simulator is booted
- **THEN** `app`'s worktree opens with neither device shown, the simulator stays booted, and its entry has `"devicesSkipped": true`

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open all in Orca" in the desktop app on that group
- **THEN** Orca shows the same devices as when the group is opened from the command line

#### Scenario: A member fails to open
- **WHEN** `api`'s worktree fails to open in Orca
- **THEN** its entry has `"physicalDevice": null`
