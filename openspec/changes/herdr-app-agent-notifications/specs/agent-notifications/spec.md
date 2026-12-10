## MODIFIED Requirements

### Requirement: Never double the runner's own notification
The system SHALL NOT notify for an agent running in Herdr when Herdr delivers its own desktop notifications, nor for an agent Orca reports when Orca's notifications are on for that state, nor for an agent running in the Herdr desktop app while the app's window is running with its alerts on. When Orca's notification settings can't be read, Orca SHALL be taken as notifying with its defaults. When the Herdr app's settings can't be read, its alerts SHALL be taken as on.

#### Scenario: Herdr notifies by itself
- **WHEN** Herdr's configuration sets `[ui.toast] delivery = "system"` and Claude becomes blocked in a Herdr pane
- **THEN** Taxilane shows no notification for it

#### Scenario: Herdr shows only in-app toasts
- **WHEN** Herdr's configuration sets `[ui.toast] delivery = "herdr"` and Claude becomes blocked in a Herdr pane
- **THEN** Taxilane shows the notification

#### Scenario: Orca notifies when agents finish but not when they wait
- **WHEN** Orca's notifications are on with task completion on and needing input off, and an agent Orca reports becomes blocked
- **THEN** Taxilane shows the notification, and it would show none if that agent became done instead

#### Scenario: Orca's settings unreadable
- **WHEN** Orca's settings can't be read and an agent Orca reports becomes blocked
- **THEN** Taxilane shows no notification for it

#### Scenario: Herdr app window open with alerts on
- **WHEN** the Herdr app's window is running, its settings don't set `sounds.enabled` to `false`, and an agent in one of its terminals becomes blocked
- **THEN** Taxilane shows no notification for it

#### Scenario: Herdr app window closed
- **WHEN** the Herdr app's window isn't running, its core keeps an agent alive, and that agent becomes blocked
- **THEN** Taxilane shows the notification

#### Scenario: Herdr app alerts off
- **WHEN** the Herdr app's window is running, its settings set `sounds.enabled` to `false`, and an agent in one of its terminals becomes blocked
- **THEN** Taxilane shows the notification

#### Scenario: Herdr app from the command line
- **WHEN** Taxilane's desktop app and the Herdr app's window are both closed, and a Claude session running in a Herdr app terminal goes from working to blocked and stays blocked
- **THEN** the command line shows the notification, and it shows none when the Herdr app's window is running with its alerts on
