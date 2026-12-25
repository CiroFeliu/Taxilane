# agent-device-integration Specification

## Purpose

Lets agents drive apps with agent-device in parallel worktrees, each on the device Taxilane gave its worktree, without starting or stopping devices outside Taxilane's pools.

## Requirements

### Requirement: Detect agent-device
The system SHALL consider agent-device installed when an executable named `agent-device` is found in a folder of the `PATH` Taxilane uses to find tools. It SHALL NOT run `agent-device`.

#### Scenario: On the PATH
- **WHEN** a folder of the `PATH` has an `agent-device` executable
- **THEN** agent-device counts as installed and no `agent-device` command is run

#### Scenario: Not on the PATH
- **WHEN** no folder of the `PATH` has an `agent-device` executable
- **THEN** agent-device counts as not installed

### Requirement: Guide rule for agent-device
In a repository that declares the emulator or the iOS simulator provider, when agent-device is installed, the `resources` topic SHALL tell agents to start the worktree's device with Taxilane first and to pass its serial or UDID to `agent-device open` and to every command run without an open session. It SHALL say that an empty selector counts as none, and name only the platforms the repository declares.

#### Scenario: Both providers
- **WHEN** the repository declares both providers, agent-device is installed and the user runs `taxilane guide resources`
- **THEN** the rule names `taxilane emulator start` with `--platform android --serial "$ANDROID_SERIAL"`, and `taxilane simulator start` with `--platform ios --udid "$IOS_SIMULATOR_UDID"`
- **THEN** it says to keep `--platform` in later commands and in `agent-device close`

#### Scenario: Only the emulator provider
- **WHEN** the repository declares the emulator provider and not the iOS simulator one, and agent-device is installed
- **THEN** the rule names `--serial "$ANDROID_SERIAL"` and mentions neither `--udid` nor `taxilane simulator start`

#### Scenario: Only the iOS simulator provider
- **WHEN** the repository declares the iOS simulator provider and not the emulator one, and agent-device is installed
- **THEN** the rule names `--udid "$IOS_SIMULATOR_UDID"` and mentions neither `--serial` nor `taxilane emulator start`

#### Scenario: Not installed
- **WHEN** the repository declares the emulator provider and agent-device isn't installed
- **THEN** neither `taxilane guide resources` nor the session context mentions `agent-device`

#### Scenario: No device provider
- **WHEN** the repository declares neither provider and agent-device is installed
- **THEN** neither `taxilane guide resources` nor the session context mentions `agent-device`

#### Scenario: Every rule
- **WHEN** the user runs `taxilane guide resources --plain`
- **THEN** the rule is printed with its condition

### Requirement: The device's variable is never passed empty
The agent-device rule SHALL say that the variable can be empty in the command that starts the device or in a shell opened before it, and that `taxilane env` prints its value. The devices line of the session context SHALL say never to pass it empty.

#### Scenario: Shell opened before the device
- **WHEN** an agent started the worktree's device and its shell doesn't have the variable
- **THEN** the rule tells it to read the value from `taxilane env`

### Requirement: agent-device through its MCP tools
The agent-device rule SHALL tell agents that use its MCP tools to pass the variable's value, not its name, in the `serial` or `udid` field.

#### Scenario: MCP tools
- **WHEN** an agent reads the agent-device rule
- **THEN** it says to pass the value in the `serial` or `udid` field of the MCP tools

### Requirement: agent-device on a physical device
The agent-device rule SHALL tell agents working on a physical device taken with `taxilane device acquire` to pass `TAXILANE_ANDROID_DEVICE_SERIAL` or `TAXILANE_IOS_DEVICE_UDID` instead, for the platforms the repository declares. The session context SHALL NOT mention it.

#### Scenario: Guide
- **WHEN** the repository declares the emulator provider, agent-device is installed and the user runs `taxilane guide resources`
- **THEN** the agent-device rule names `taxilane device acquire` and `TAXILANE_ANDROID_DEVICE_SERIAL`

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree of that repository
- **THEN** the context names neither `taxilane device acquire` nor `TAXILANE_ANDROID_DEVICE_SERIAL`

### Requirement: agent-device doesn't start or stop devices
The agent-device rule and the devices line of the session context SHALL tell agents never to run `agent-device boot`, `agent-device shutdown` or `agent-device close --shutdown`. The rule SHALL say that a plain `agent-device close` leaves running a device that was already on.

#### Scenario: Guide
- **WHEN** an agent reads the agent-device rule
- **THEN** it forbids the three commands and allows a plain `agent-device close`

#### Scenario: Session context
- **WHEN** a session starts in a repository that declares the emulator provider and agent-device is installed
- **THEN** the devices line says never to run the three commands

### Requirement: The rule takes precedence over agent-device's skills
The agent-device rule SHALL state that, for devices, Taxilane's rules take precedence over agent-device's own skills.

#### Scenario: Skill installed
- **WHEN** an agent has the `agent-device` skill, which starts with `agent-device open <app>` without a device, and reads the rule
- **THEN** the rule says Taxilane's rules win for devices
