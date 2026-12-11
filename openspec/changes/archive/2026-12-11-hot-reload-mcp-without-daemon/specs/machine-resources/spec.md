# Spec Delta

## MODIFIED Requirements

### Requirement: Gradle and Kotlin daemons counted apart
The Gradle daemons view SHALL count Gradle daemons and Kotlin compile daemons apart in its summary, next to the memory of all of them, and the pool's usage SHALL be their sum, since the pool counts both kinds.

#### Scenario: Both kinds running
- **WHEN** five Gradle daemons and two Kotlin compile daemons run, using 4.5 GB together
- **THEN** the view's summary reads 5 Gradle daemons, 2 Kotlin, and 4.5 GB, and the pool's usage reads 7 in use

#### Scenario: Only Gradle daemons
- **WHEN** three Gradle daemons run and no Kotlin compile daemon
- **THEN** the view's summary reads 3 Gradle daemons and their memory, without mentioning Kotlin

### Requirement: Over the limit while builds run
When the Gradle daemon pool is over its limit and none of its daemons can be stopped, the Gradle daemons view SHALL mark it as over the limit because builds are running, in the informational color instead of the warning one, and SHALL say how many daemons are running a build, how many are held by a task that never ends, how many have an unknown state, and that idle ones are stopped automatically while the pool is over the limit.

#### Scenario: Over the limit with builds running
- **WHEN** the Gradle limit is 3 and four busy daemons and one of unknown state run
- **THEN** the Gradle daemons view shows 5 of 3 in use, marked "Over the limit: builds running" in the informational color, and says 4 are running a build, 1 has an unknown state, and idle ones are stopped automatically while over the limit

#### Scenario: Over the limit with held daemons
- **WHEN** the Gradle limit is 3, one daemon is busy and three are held by `hotMcpServer` with their sessions open
- **THEN** the view shows 4 of 3 in use, marked "Over the limit: builds running", and says 1 is running a build and 3 are held by a task that never ends

### Requirement: Gradle daemon state column only when known
The Gradle daemons view SHALL leave out the state of its rows when no listed daemon has a known state (busy, held or idle), and SHALL show it for every row otherwise.

#### Scenario: Every state unknown
- **WHEN** the view lists four daemons and the state of all of them is unknown
- **THEN** no row shows a state

#### Scenario: One state known
- **WHEN** the view lists four daemons, one idle and three of unknown state
- **THEN** every row shows its state, the three unknown ones saying "state unknown"

#### Scenario: Held daemon
- **WHEN** the view lists a daemon held by `hotMcpServer`
- **THEN** its row's state reads "held" ("retenido" in Spanish)

### Requirement: Why "Stop idle daemons" is disabled
When "Stop idle daemons" is disabled because no daemon can be stopped, the Gradle daemons view SHALL say why next to it, counting the daemons that are busy, those held by a task that never ends and those whose state is unknown.

#### Scenario: All busy
- **WHEN** the view lists 9 Gradle daemons and all of them are busy
- **THEN** "Stop idle daemons" is disabled and the view says "All 9 are busy, none is idle"

#### Scenario: Busy and unknown
- **WHEN** the view lists 2 busy Gradle daemons and 3 whose state is unknown
- **THEN** "Stop idle daemons" is disabled and the view says 2 are busy and the state of 3 is unknown, none is idle

#### Scenario: All unknown
- **WHEN** the view lists 4 Gradle daemons and the state of all of them is unknown
- **THEN** "Stop idle daemons" is disabled and the view says the state of all 4 is unknown, none can be stopped safely

#### Scenario: Busy and held
- **WHEN** the view lists 1 busy Gradle daemon and 4 held by a task that never ends, with their sessions open
- **THEN** "Stop idle daemons" is disabled and the view says 1 is busy and 4 are held by a task that never ends, none is idle

### Requirement: Build that holds a busy daemon
The Gradle daemons view SHALL show, under the row of each daemon that has a holding build, a line with the tasks its client asked for, how long ago the build started and the agent session that launched it, as identified by the Gradle provider for `taxilane gradle`. It SHALL leave out the start and the session when they aren't known, and SHALL say that the daemon is running a build when the tasks aren't known. Daemons without a holding build SHALL show no such line.

#### Scenario: Build launched by an agent session
- **WHEN** a busy daemon runs `:app:assembleDebug`, started three minutes ago by a client that descends from the Claude session `1a2b3c4d-0000` of a saved worktree
- **THEN** under its row the view reads that it is building `:app:assembleDebug`, started 3 minutes ago, in the agent session `claude 1a2b3c4d`

#### Scenario: Client not traceable to a session
- **WHEN** a busy daemon runs `test`, started a minute ago from a terminal that isn't an agent session
- **THEN** the line names the task `test` and when it started, and no session

#### Scenario: Client not found
- **WHEN** a busy daemon's build started two minutes ago but its client can't be found
- **THEN** the line says it is running a build, started 2 minutes ago

#### Scenario: Idle daemon
- **WHEN** a daemon is idle
- **THEN** no build line is shown under its row

## ADDED Requirements

### Requirement: Held daemon whose session ended
The line under a held daemon's row SHALL say that its session ended when the Gradle provider treats it so, and that it will be stopped by the next trim.

#### Scenario: Held daemon of an ended session
- **WHEN** a daemon is held by `hotMcpServer` and its client lost the process that started it
- **THEN** its line names `hotMcpServer` and says its session ended and the next trim stops it
