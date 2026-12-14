## MODIFIED Requirements

### Requirement: Tell the agent to start the emulator before using it
The `SessionStart` context for a repository that declares the provider SHALL state, in its devices line, that the agent must run `taxilane emulator start` before every use of the device, because the device may have been released to another worktree since the session began, and that when the pool is full it can be retried with `--wait`, run in the background. `taxilane guide resources` SHALL add that the command prints the serial to use.

#### Scenario: Hint after a session starts
- **WHEN** a session starts in a worktree of a repository with the provider
- **THEN** the context says to run `taxilane emulator start` before every use of the emulator, that it may have been released, and to use `--wait` in the background when the pool is full

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide resources` in a repository with the provider
- **THEN** the output says to run `taxilane emulator start` before installing the app or running instrumented tests and that it prints the `ANDROID_SERIAL` to use

#### Scenario: Start after a release
- **WHEN** an agent's device was released and another worktree took its port, and the agent runs `taxilane emulator start`
- **THEN** the worktree acquires a device again and the output names the serial to use
