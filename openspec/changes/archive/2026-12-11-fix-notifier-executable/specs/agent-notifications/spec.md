## ADDED Requirements

### Requirement: A helper that fails is recorded
When the macOS helper is found but can't be started, or exits with a code other than 0, the system SHALL show no error to the user and SHALL record the failure in the diagnostics log, whether the desktop app or the command line posted the notification.

#### Scenario: Helper can't be started
- **WHEN** a notification is posted on macOS and starting the helper fails with "permission denied"
- **THEN** no error is shown and the diagnostics log gets an entry saying the notification helper couldn't be started, with the reason

#### Scenario: Notifications not allowed
- **WHEN** a notification is posted on macOS and the helper exits with 3 because the user didn't allow notifications
- **THEN** no error is shown and the diagnostics log gets an entry saying the helper exited with 3, notification permission denied

### Requirement: The bundled helper is executable
The macOS app SHALL bundle the notification helper with its execute bit set, as every other executable it bundles in its resources. Building the macOS app SHALL fail when a file in its resources is a Mach-O binary or a script starting with `#!` and doesn't have the execute bit, naming the files.

#### Scenario: Built app
- **WHEN** the macOS app is built for release
- **THEN** `Taxilane Notifications.app/Contents/MacOS/taxilane-notifier` in its resources is executable by everyone

#### Scenario: A bundled executable loses its bit
- **WHEN** a Mach-O binary in the app's resources is left without the execute bit
- **THEN** building the macOS app fails and names that file

#### Scenario: Installed app
- **WHEN** the release smoke test installs the macOS app and runs `taxilane doctor --json`
- **THEN** the notification helper check has passed
