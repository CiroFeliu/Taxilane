# Spec Delta

## MODIFIED Requirements

### Requirement: The session context fits twelve lines in any context
The workflow rules the session-start context carries SHALL fit at most twelve lines in any context, the precedence line and the guide pointer included. The emulator, `android` CLI, agent-device, iOS simulator and Flutter device rules SHALL be one devices line, and the node, python and Flutter `pub get` rules one dependencies line, each with only the parts that apply to the repository's providers. `taxilane guide resources` SHALL keep those rules in full.

#### Scenario: Every provider
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the emulator, ios-simulator, flutter, node, python, docker-compose and desktop-app providers and custom pools, and Google's `android` CLI and agent-device are installed
- **THEN** the workflow rules fit at most eleven lines, with one devices line and one dependencies line

#### Scenario: Devices line
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the emulator provider
- **THEN** one line says to run `taxilane emulator start` before every use of the emulator, with `--wait` in the background when the pool is full, never to run `adb kill-server` nor pass `-s`, `-e` or `-d` to `adb`, and to see `taxilane guide resources`

#### Scenario: Devices line with agent-device
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the emulator and ios-simulator providers, and agent-device is installed
- **THEN** the devices line says to pass `--platform android --serial "$ANDROID_SERIAL"` or `--platform ios --udid "$IOS_SIMULATOR_UDID"` to `agent-device open`, never empty

#### Scenario: Devices line with agent-device on one platform
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the ios-simulator provider and not the emulator provider, and agent-device is installed
- **THEN** the devices line says to pass `--udid "$IOS_SIMULATOR_UDID"` to `agent-device open` and doesn't mention `--serial`

#### Scenario: Only the declared devices
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the ios-simulator provider and not the emulator provider
- **THEN** the devices line names `taxilane simulator start` and `-destination "id=$IOS_SIMULATOR_UDID"`, and doesn't mention the emulator, `adb` or `android`

#### Scenario: Dependencies line
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the node and python providers, with `pnpm-lock.yaml` and `uv.lock`
- **THEN** one line says to run `pnpm install` after `package.json` or `pnpm-lock.yaml` change and `uv sync` after `pyproject.toml` or `uv.lock` change, and never to link or copy `node_modules` or `.venv` from another worktree

#### Scenario: Backend without dependencies
- **WHEN** a Claude Code session starts in a worktree of a repository that declares only the docker-compose provider
- **THEN** the context has neither a devices line nor a dependencies line

#### Scenario: Guide unchanged
- **WHEN** the user runs `taxilane guide resources` in a repository that declares the emulator provider
- **THEN** the output still includes the full emulator rule, with `adb start-server` and the `-s`, `-e` and `-d` flags
