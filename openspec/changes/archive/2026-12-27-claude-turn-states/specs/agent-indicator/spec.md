# Spec Delta

## ADDED Requirements

### Requirement: The tooltip says when Claude waits for a subagent
For a Claude agent in background with no command running in the background, the indicator's tooltip SHALL say that Claude Code is waiting for a background subagent, instead of saying that the state comes from its background processes.

#### Scenario: Waiting only for a subagent
- **WHEN** Claude is in background with a subagent running and no command in the background
- **THEN** the tooltip lists "Claude · in background" without a command line, and says that Claude Code is waiting for a background subagent

#### Scenario: Waiting for a subagent and a command
- **WHEN** Claude is in background with a subagent and `./gradlew test` running
- **THEN** the tooltip lists `./gradlew test` and says the state comes from Claude Code's background processes

## MODIFIED Requirements

### Requirement: One vocabulary for the agent's state
An agent's state SHALL be shown with one of six words, whatever tool reported it: "working", "needs you" (the agent is blocked or waiting for the user), "done", "in background" (a Claude Code agent whose turn ended while commands or a subagent it launched in the background are still running), "idle", and "running" when the agent's process is found but its state isn't known. A label specific to a source SHALL NOT be shown.

#### Scenario: Blocked in Herdr
- **WHEN** Herdr reports Claude as blocked
- **THEN** the agent is shown as "Claude · needs you"

#### Scenario: Waiting in Orca
- **WHEN** Orca reports Codex as waiting
- **THEN** the agent is shown as "Codex · needs you"

#### Scenario: State unknown
- **WHEN** Claude runs in a worktree without Herdr, Orca or Claude Code hooks reporting its state
- **THEN** the agent is shown as "Claude · running"

#### Scenario: Build left in the background
- **WHEN** Claude Code's hooks report Claude as done in a worktree while a `./gradlew test` it launched in the background is still running
- **THEN** the agent is shown as "Claude · in background"

#### Scenario: Background overrides Herdr's done
- **WHEN** Herdr reports Claude as done and the Claude process in that worktree still has a command running in the background
- **THEN** the agent is shown as "Claude · in background"

#### Scenario: Background command ends
- **WHEN** the last command Claude launched in the background ends and Claude stays done
- **THEN** the agent is shown as "Claude · done"

#### Scenario: Long-lived background server
- **WHEN** Claude ends its turn while a development server it launched in the background keeps running for hours
- **THEN** the agent is shown as "Claude · in background" for as long as the server runs

#### Scenario: Other children don't count
- **WHEN** Claude is done and its only child processes are MCP servers and `caffeinate`
- **THEN** the agent is shown as "Claude · done"

#### Scenario: Subagent left in the background
- **WHEN** Claude ends its turn while a subagent it launched in the background is still running, with no command in the background
- **THEN** the agent is shown as "Claude · in background"

#### Scenario: Subagent reports back
- **WHEN** the subagent finishes, Claude starts a turn with its report and ends it with nothing left running
- **THEN** the agent is shown as "Claude · working" during that turn and as "Claude · done" after it
