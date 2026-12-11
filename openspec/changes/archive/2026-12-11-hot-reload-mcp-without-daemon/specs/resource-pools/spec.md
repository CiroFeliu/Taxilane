# Spec Delta

## MODIFIED Requirements

### Requirement: Capacity profiles
The limits SHALL follow one capacity profile: Automatic (the default), Light (1 emulator, 1 simulator, 3 Gradle daemons, 1 build at once), Balanced (2, 2, 5 and 2), One per worktree (no limit) or Custom (a limit per kind and a number of builds at once, each a positive number or no limit). Changing the profile SHALL apply to the next acquisition without stopping anything already running.

#### Scenario: Default profile
- **WHEN** the app settings have never stored a profile
- **THEN** the Automatic profile is used

#### Scenario: Custom limits
- **WHEN** the user chooses Custom with 3 emulators, no limit for simulators, 2 Gradle daemons and 2 builds at once
- **THEN** those are the limits of each pool and the machine has 2 build slots

#### Scenario: Lowering a limit
- **WHEN** three emulators are running and the user switches to Light
- **THEN** none is stopped, and the next emulator acquisition finds the pool full

### Requirement: Automatic limits from the machine
The Automatic profile SHALL derive each limit from the machine's physical memory and processor cores: devices (emulators, and simulators separately) one per 8 GB above the first 8 GB, at most one per 4 cores, between 1 and 4; Gradle daemons one per 8 GB plus one for the Kotlin daemon, between 3 and 9. When memory or cores can't be read, it SHALL use the Light limits.

#### Scenario: 16 GB laptop
- **WHEN** the machine has 16 GB and 8 cores
- **THEN** the Automatic limits are 1 emulator, 1 simulator and 3 Gradle daemons

#### Scenario: 32 GB workstation
- **WHEN** the machine has 32 GB and 12 cores
- **THEN** the Automatic limits are 3 emulators, 3 simulators and 5 Gradle daemons

#### Scenario: Machine information unavailable
- **WHEN** the machine's memory can't be read
- **THEN** the Light limits are used

### Requirement: One pool per resource kind
The system SHALL keep one pool per resource kind on the machine: Android emulators, iOS simulators and Gradle daemons, shared by every repository and worktree. A worktree holds an emulator while it has a console port reserved, a simulator while it has one recorded, and a Gradle daemon is held by the worktree of its last build. Kotlin compile daemons SHALL count in the Gradle daemon pool, each as one daemon.

#### Scenario: Shared across repositories
- **WHEN** a worktree of `main-repo` and a worktree of `api` each hold an emulator
- **THEN** the emulator pool counts two emulators in use

#### Scenario: Kotlin daemons
- **WHEN** three Gradle daemons and two Kotlin daemons are running
- **THEN** the Gradle daemon pool counts five

### Requirement: Keep Gradle daemons within their limit
When more daemons are counted in the Gradle daemon pool than its limit, the system SHALL stop, until the count is within the limit or nothing stoppable is left and following the existing stop rules: first held daemons whose session ended, then idle Kotlin daemons while no build is running, then idle Gradle daemons, longest idle first. Busy daemons, held daemons whose session is open and daemons of unknown state SHALL never be stopped to honour the limit.

#### Scenario: Over the limit
- **WHEN** the limit is 2 and four Gradle daemons run, two idle since 10:00 and 11:00 and two busy
- **THEN** both idle daemons are stopped and the busy ones keep running

#### Scenario: Only busy daemons
- **WHEN** the limit is 2 and three busy daemons run
- **THEN** nothing is stopped and the pool reports 3 of 2 in use

#### Scenario: Held daemon of an ended session
- **WHEN** the limit is 2 and three Gradle daemons run: one busy, one idle since 10:00 and one held by `hotMcpServer` whose session ended
- **THEN** the held one is stopped and the idle and busy ones keep running

#### Scenario: Idle Kotlin daemon with only held daemons
- **WHEN** the limit is 2 and two held Gradle daemons with open sessions and one idle Kotlin daemon run
- **THEN** the Kotlin daemon is stopped and the pool reports 2 of 2 in use

#### Scenario: Kotlin daemon during a build
- **WHEN** the limit is 2, one Gradle daemon is busy, one is idle and one Kotlin daemon runs
- **THEN** the idle Gradle daemon is stopped and the Kotlin daemon keeps running

## ADDED Requirements

### Requirement: Every trim releases held daemons of ended sessions
A trim SHALL stop every held daemon whose session ended even when the pool is within its limit or has none, since nothing else would release it.

#### Scenario: Ended session within the limit
- **WHEN** the limit is 5, or there is no limit, and two Gradle daemons run: one idle and one held by `hotMcpServer` whose session ended
- **THEN** a trim stops the held daemon and its client, and keeps the idle one

### Requirement: Custom Gradle limit keeps its room for builds
A Custom Gradle daemon limit stored before Kotlin daemons counted in the pool SHALL be raised by one, once, the first time the settings are read after the update, so the same number of Gradle daemons fits as before. A limit of no limit SHALL stay so, and a limit stored after the update SHALL never be raised.

#### Scenario: Custom limit from before the update
- **WHEN** the stored Custom profile has 4 Gradle daemons and was saved before the update
- **THEN** after the update the Gradle daemon limit is 5, and reading the settings again keeps 5

#### Scenario: Custom limit saved after the update
- **WHEN** the user sets the Custom Gradle limit to 4 after the update
- **THEN** the limit is 4

#### Scenario: No limit
- **WHEN** the stored Custom profile has no limit for Gradle daemons
- **THEN** it still has no limit after the update

### Requirement: Memory of the Gradle daemon pool
The Gradle daemon pool's usage SHALL include the resident memory of every daemon it counts, Kotlin daemons included, and `taxilane pool status` SHALL show that total next to the pool's usage and each counted daemon with its kind and state, held ones as held.

#### Scenario: Pool status
- **WHEN** three Gradle daemons (one held, one busy, one idle) and one Kotlin daemon use 3.3 GB together, and the limit is 6
- **THEN** `taxilane pool status` reads `gradle daemons 4/6` with 3.3 GB, and lists the daemons as held, busy, idle and the Kotlin one as Kotlin, idle
