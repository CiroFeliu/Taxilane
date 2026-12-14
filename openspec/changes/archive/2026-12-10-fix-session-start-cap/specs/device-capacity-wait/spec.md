## MODIFIED Requirements

### Requirement: Tell agents how to wait
The workflow rules for the emulator and the simulator, shown in the session context's devices line and by `taxilane guide resources`, SHALL say that when the pool is full the agent can retry the start with `--wait`, run in the background or with a long enough shell timeout, because the wait can last up to the wait bound.

#### Scenario: Hint for the simulator
- **WHEN** a session starts in a worktree of a repository with the iOS simulator provider
- **THEN** the devices line names `taxilane simulator start` and says to use `--wait` in the background when the pool is full

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide resources` in a repository with the emulator provider
- **THEN** the output mentions `taxilane emulator start --wait` for a full pool
