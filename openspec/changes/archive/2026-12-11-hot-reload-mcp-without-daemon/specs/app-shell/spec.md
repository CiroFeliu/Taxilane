# Spec Delta

## MODIFIED Requirements

### Requirement: Choose the capacity profile in Preferences
The "Resources" section SHALL offer the profiles Automatic, Light, Balanced, One per worktree and Custom, and show the limits each one gives on this machine for emulators, iOS simulators (on macOS only) and Gradle daemons. Custom SHALL let the user set each limit to a positive number or to no limit. The choice SHALL be saved with the app's settings and used by the app and the `taxilane` command.

#### Scenario: Automatic shows its limits
- **WHEN** the user opens the "Resources" section on a 16 GB machine with 8 cores
- **THEN** Automatic is selected and says it gives 1 emulator, 1 iOS simulator and 3 Gradle daemons

#### Scenario: Custom limits
- **WHEN** the user chooses Custom and sets emulators to 3
- **THEN** the next emulator start from the app or from `taxilane emulator start` uses a limit of 3

#### Scenario: Invalid number
- **WHEN** the user types 0 or a non-number as a Custom limit
- **THEN** the field shows that it must be a positive number or no limit, and the previous value is kept
