## MODIFIED Requirements

### Requirement: Guide rule for the Android CLI
In a repository that declares the emulator provider, when the Android CLI is installed, the `resources` topic SHALL tell agents to start the emulator with `taxilane emulator start`, pass `--device "$ANDROID_SERIAL"` to `android run`, `install`, `layout`, `screen` and `input`, and never use `android emulator start` or `stop`. The session context's devices line SHALL say to pass `--device "$ANDROID_SERIAL"` to `android` and never to start emulators with `android emulator`.

#### Scenario: Repository with the emulator provider and the CLI installed
- **WHEN** a session starts in a worktree of a repository that declares the emulator provider and `android` is on the `PATH`
- **THEN** the devices line tells the agent to pass `--device "$ANDROID_SERIAL"` to `android` after `taxilane emulator start`, and never to start emulators with `android emulator`
- **THEN** `taxilane guide resources` names `android run`, `install`, `layout`, `screen` and `input`

#### Scenario: CLI not installed
- **WHEN** the repository declares the emulator provider and `android` isn't on the `PATH`
- **THEN** `taxilane guide` prints the rule after the applicable ones, marked with its condition, and the session context doesn't mention `android`

#### Scenario: Repository without the emulator provider
- **WHEN** the repository doesn't declare the emulator provider and `android` is installed
- **THEN** the rule isn't among the applicable rules and the session context doesn't mention `android`

### Requirement: The rule keeps metrics off unless allowed
While the metrics setting is off, the Android CLI rule and the session context's devices line SHALL tell agents to pass `--no-metrics` to every `android` command. While it is on, neither SHALL mention metrics.

#### Scenario: Metrics off
- **WHEN** the session context includes the Android CLI part of the devices line and metrics are off
- **THEN** the line tells the agent to pass `--no-metrics` to `android`

#### Scenario: Metrics on
- **WHEN** the person turned metrics on
- **THEN** neither the rule nor the devices line says anything about `--no-metrics`
