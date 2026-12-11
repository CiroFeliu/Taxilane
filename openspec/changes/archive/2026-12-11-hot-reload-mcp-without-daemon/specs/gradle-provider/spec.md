# Spec Delta

## MODIFIED Requirements

### Requirement: Know whether a Gradle daemon is busy
The system SHALL report each Gradle daemon as busy, held, idle (with the time it became idle) or unknown, from the most recent state the daemon recorded. A daemon whose state can't be read SHALL be reported as unknown. A daemon that is busy with a build whose requested tasks include a task that never ends SHALL be reported as held instead of busy.

#### Scenario: Idle daemon
- **WHEN** a daemon's last recorded state change is becoming idle at 12:57
- **THEN** it's reported as idle since 12:57

#### Scenario: Busy daemon
- **WHEN** a daemon's last recorded state change is becoming busy
- **THEN** it's reported as busy

#### Scenario: State unreadable
- **WHEN** a daemon's state record is missing or can't be read
- **THEN** it's reported as unknown

#### Scenario: Held by the Hot Reload MCP server
- **WHEN** a daemon is busy with a build whose client asked for `-q :desktopApp:hotMcpServer`
- **THEN** it's reported as held

### Requirement: Attribute a Gradle daemon to a worktree
The system SHALL tie each Gradle daemon to the directory of the last build it received, and, for a given repository, report it as belonging to one of its worktrees, to a worktree folder that no longer exists, or to another project. A Kotlin daemon SHALL be attributed to the worktrees of the Gradle daemons connected to it when those connections can be read, and to none otherwise.

#### Scenario: Build in a worktree
- **WHEN** a daemon's last build ran in `<worktrees>/task-123`, a worktree of the repository
- **THEN** the daemon is shown as belonging to that worktree

#### Scenario: Build in a nested worktree
- **WHEN** a daemon's last build ran in `<repository>/.claude/worktrees/task`, nested in the main worktree's folder
- **THEN** the daemon belongs to the nested worktree, not to the main one

#### Scenario: Worktree removed
- **WHEN** a daemon's last build ran in a folder that is no longer a worktree of the repository and no longer exists
- **THEN** the daemon is shown as belonging to a removed worktree

#### Scenario: Another project
- **WHEN** a daemon's last build ran outside every worktree of the repository and that folder still exists
- **THEN** the daemon is shown as belonging to another project

#### Scenario: Kotlin daemon used by two worktrees
- **WHEN** a Kotlin daemon is connected to the Gradle daemons of worktrees `task-1` and `task-2`
- **THEN** it's shown as belonging to `task-1` and `task-2`

#### Scenario: Kotlin daemon connections unreadable
- **WHEN** the connections of a Kotlin daemon can't be inspected on this machine
- **THEN** it's shown without an owner and listing the daemons succeeds

### Requirement: Stop idle daemons
The system SHALL stop a Gradle daemon only if it is idle when the stop is requested, checking its state again just before stopping it. It SHALL stop a Kotlin daemon only while no Gradle daemon is busy or unknown; held daemons SHALL NOT count as running builds. A daemon that can't be stopped SHALL be reported with the reason, without stopping the rest.

#### Scenario: Idle Gradle daemon
- **WHEN** the user stops an idle Gradle daemon
- **THEN** its process ends and it disappears from the list

#### Scenario: Busy Gradle daemon
- **WHEN** the user asks to stop a Gradle daemon that is busy or unknown
- **THEN** it isn't stopped and the result says it's busy or its state is unknown

#### Scenario: Became busy in the meantime
- **WHEN** a daemon was idle when listed but is busy when the stop runs
- **THEN** it isn't stopped and the result says it's busy

#### Scenario: Kotlin daemon while a build runs
- **WHEN** the user asks to stop a Kotlin daemon while a Gradle daemon is busy
- **THEN** the Kotlin daemon isn't stopped and the result says a build is running

#### Scenario: Kotlin daemon while only held daemons run
- **WHEN** the user asks to stop a Kotlin daemon while the only non-idle Gradle daemons are held
- **THEN** the Kotlin daemon is stopped

#### Scenario: Held Gradle daemon
- **WHEN** the user asks to stop a held Gradle daemon whose session is still running
- **THEN** it isn't stopped and the result says it's held by a task that never ends

#### Scenario: Stop all idle
- **WHEN** the user stops all idle daemons and one Gradle daemon is busy
- **THEN** every idle Gradle daemon is stopped, the busy one is kept, the Kotlin daemons are kept because a build is running, and the result lists what was stopped and what was kept

## ADDED Requirements

### Requirement: Never-ending tasks
The system SHALL treat as never-ending the Compose Hot Reload tasks `hotMcpServer` and `hotRun` and their per-target variants (such as `hotMcpServerJvm` or `hotRunDesktop`), named with or without a project path. The asynchronous variants (`hotRunAsync`, `hotRunJvmAsync`) end once the app is launched and SHALL be treated as ordinary builds.

#### Scenario: Asynchronous launch
- **WHEN** a busy daemon's client asked for `:desktopApp:hotRunAsync`
- **THEN** the daemon is reported as busy

#### Scenario: Task with a project path and a target
- **WHEN** a busy daemon's client asked for `:apps:desktop:hotRunJvm`
- **THEN** the daemon is reported as held

#### Scenario: Ordinary build
- **WHEN** a busy daemon's client asked for `test koverVerify`
- **THEN** the daemon is reported as busy

#### Scenario: Client unknown
- **WHEN** a daemon is busy and the client of its build can't be found
- **THEN** the daemon is reported as busy

### Requirement: Release a held daemon whose session ended
When a held daemon's client has lost the process that started it (it was handed to the system's init process), the system SHALL treat its session as ended. Stopping that daemon, from a trim or from an explicit stop, SHALL end its client so the daemon leaves the never-ending task, and SHALL then stop the daemon as an idle one. A held daemon whose client still has its parent SHALL never be stopped.

#### Scenario: Agent closed, client left behind
- **WHEN** a daemon is held by `hotMcpServer` and the agent session that started its client has exited, leaving the client to the init process
- **THEN** `taxilane pool trim` ends the client and stops the daemon, and the report says it was held by a session that ended

#### Scenario: Session still open
- **WHEN** a daemon is held by `hotMcpServer` and the agent that started it is still running
- **THEN** no trim stops it

#### Scenario: Started from a terminal
- **WHEN** a daemon is held by `hotRun` started from a terminal shell that is still open
- **THEN** no trim stops it
