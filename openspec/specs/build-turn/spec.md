# build-turn Specification

## Purpose
Bounds how many heavy builds run at the same time on the machine: builds take one of a limited number of build slots shared by every repository and worktree, the others wait in line, and a slot frees itself when its build ends or dies.

## Requirements

### Requirement: Build slots shared by the machine
The machine SHALL have a number of build slots shared by every repository and worktree on any platform. Running builds SHALL hold them, each recorded with its worktree, its command, its size, when it started and the process that runs it, outside every working tree, so it never appears in `git status`.

#### Scenario: Held across repositories
- **WHEN** the machine has one build slot, `api` · `TASK-1` runs a build and `main-repo` · `TASK-2` asks for a slot
- **THEN** `TASK-2` doesn't get one while `TASK-1`'s build runs

#### Scenario: Working tree stays clean
- **WHEN** a worktree runs a build through the build turn
- **THEN** `git status` in that worktree shows no new file

### Requirement: Run a build in its turn
`taxilane build run [--wait-timeout <minutes>] -- <command> [<arguments>]` SHALL take a build slot for the worktree containing the current directory, run the command in the current directory with the terminal's input, output and environment, give the slot back when the command ends, and exit with the command's exit code.

#### Scenario: Slot free
- **WHEN** a slot is free and an agent in `TASK-1` runs `taxilane build run -- ./gradlew test`
- **THEN** `./gradlew test` runs at once with its output on the terminal, and the slot is free again when it ends

#### Scenario: Failing build
- **WHEN** the wrapped command exits with code 3
- **THEN** `taxilane build run` exits with code 3 and the slot is free

#### Scenario: Two builds of one worktree
- **WHEN** the machine has two slots and `TASK-1` runs two builds at the same time
- **THEN** each build holds its own slot

### Requirement: Invalid build invocations
`taxilane build run` SHALL fail with a usage error and exit code 2 when no command follows `--`, when `--` is missing or when `--wait-timeout` isn't a positive whole number. Outside a Git repository it SHALL say it needs a worktree and exit with code 1 without running the command. When the command can't be started it SHALL say so, give the slot back and exit with code 127.

#### Scenario: No command
- **WHEN** the user runs `taxilane build run --`
- **THEN** the command fails with a usage error and exits with code 2

#### Scenario: Outside a repository
- **WHEN** the user runs `taxilane build run -- ./gradlew test` outside a Git repository
- **THEN** the command says it needs a worktree, exits with code 1 and `./gradlew` doesn't run

#### Scenario: Unknown executable
- **WHEN** the user runs `taxilane build run -- does-not-exist`
- **THEN** the command says it couldn't start `does-not-exist`, exits with code 127 and no slot stays taken

### Requirement: Wait for a build slot
When the free slots don't have room for its build, `taxilane build run` SHALL wait in line and run the command as soon as they do and the build is first in line. The wait SHALL be bounded by 30 minutes by default; `--wait-timeout <minutes>` SHALL set the bound. On timeout it SHALL fail with exit code 1, say how long it waited and name the builds holding the slots, without running the command.

#### Scenario: Slot freed while waiting
- **WHEN** the only slot is held by `TASK-1`'s build and `TASK-2` runs `taxilane build run -- ./gradlew test`, and `TASK-1`'s build ends
- **THEN** `TASK-2`'s build runs and its exit code is the command's

#### Scenario: Timeout
- **WHEN** the only slot stays held and `TASK-2` runs `taxilane build run --wait-timeout 5 -- ./gradlew test`
- **THEN** after 5 minutes the command fails with exit code 1, saying it waited 5 minutes and naming the holder, `./gradlew` doesn't run and `TASK-2` has left the queue

#### Scenario: Half a slot isn't enough
- **WHEN** the machine has 2 build slots with one full and one small build running, and `TASK-3` runs `taxilane build run -- ./gradlew test`
- **THEN** `TASK-3` waits, and its build runs as soon as either of them ends

### Requirement: Build waiters are served in order
The builds waiting for a slot SHALL be served first in, first out, across every process, repository and worktree on the machine, whatever their size: a build that isn't first in line SHALL NOT start, even when the free room is enough for it and not for the first. A waiter SHALL leave the queue when it gets a slot, times out, fails or is interrupted, and a waiter whose process no longer runs SHALL be dropped the next time the queue is read.

#### Scenario: Two waiters
- **WHEN** `TASK-2` starts waiting before `TASK-3` and a slot is freed
- **THEN** `TASK-2`'s build runs and `TASK-3` keeps waiting, now first in line

#### Scenario: No jumping the queue
- **WHEN** `TASK-2` waits, a slot is freed and `TASK-4` runs `taxilane build run` before `TASK-2` notices
- **THEN** `TASK-4` waits behind `TASK-2` and `TASK-2`'s build runs first

#### Scenario: Interrupted waiter
- **WHEN** `TASK-2` is first in line and its command is interrupted with Ctrl+C
- **THEN** `TASK-2` leaves the queue and the next waiter becomes first

#### Scenario: Small build behind a full one
- **WHEN** the only slot has a small build running, `TASK-2`'s full build is first in line and `TASK-3` runs `taxilane build run -- ./gradlew :core:compileKotlin`
- **THEN** `TASK-3` waits behind `TASK-2`, although half a slot is free, and `TASK-2`'s build runs first

#### Scenario: Small build of the waiting worktree
- **WHEN** `TASK-2`'s full build is first in line and `TASK-2` also runs `taxilane build run -- ./gradlew :core:compileKotlin`
- **THEN** the small build waits behind the full one

### Requirement: Show progress while waiting for a build slot
While waiting, `taxilane build run` SHALL print on standard error a line with its place in line, the number of slots, how much of them is in use when that isn't all, and the worktrees whose builds hold them, and SHALL print a new line only when any of that changes. Nothing SHALL be printed to standard output before the command runs.

#### Scenario: Start of a wait
- **WHEN** `TASK-2` starts waiting while the only slot is held by `api` · `TASK-1`
- **THEN** standard error shows that `TASK-2` is first in line for 1 build slot held by `api` · `TASK-1`

#### Scenario: Waiting with half a slot free
- **WHEN** a full build of `TASK-3` waits while the 2 slots hold a full build of `TASK-1` and a small one of `TASK-2`
- **THEN** standard error shows that `TASK-3` is first in line for 2 build slots, with 1.5 in use by `TASK-1` and `TASK-2`

### Requirement: A slot frees itself with its build
A slot SHALL be held only while the process running the build lives. A slot whose process no longer runs, because the build crashed, was killed or the machine restarted, SHALL count as free the next time the slots are read. Slots SHALL NOT expire while their build runs, however long it takes.

#### Scenario: Build killed
- **WHEN** `TASK-1`'s `taxilane build run` is killed without a chance to clean up
- **THEN** the next reading of the slots doesn't count it and the first waiter's build runs

#### Scenario: Long build
- **WHEN** `TASK-1`'s build has been running for 45 minutes
- **THEN** it still holds its slot

### Requirement: Build slots from the capacity profile
The number of build slots SHALL follow the machine's capacity profile: Light 1, Balanced 2, One per worktree no limit, Automatic one per 16 GB of physical memory and at most one per 4 cores, between 1 and 4, or 1 when memory can't be read. Custom SHALL use its own stored number of builds at once, a positive number or no limit, and 1 when none is stored. It SHALL never be read from `.taxilane.json`. A change SHALL apply to the next build without stopping any.

#### Scenario: 16 GB laptop
- **WHEN** the profile is Automatic and the machine has 16 GB and 8 cores
- **THEN** the machine has 1 build slot

#### Scenario: 64 GB workstation
- **WHEN** the profile is Automatic and the machine has 64 GB and 16 cores
- **THEN** the machine has 4 build slots

#### Scenario: One per worktree
- **WHEN** the profile is One per worktree and five worktrees run `taxilane build run`
- **THEN** all five builds run at once

#### Scenario: Lowering the limit
- **WHEN** two builds run and the profile changes from Balanced to Light
- **THEN** both keep running and the next build waits until both have ended

#### Scenario: Custom builds at once
- **WHEN** the profile is Custom with 2 builds at once on a machine with 24 GB and 12 cores
- **THEN** the machine has 2 build slots, although Automatic would give 1

#### Scenario: Custom without a build limit
- **WHEN** the profile is Custom with no limit for builds at once and three worktrees run `taxilane build run`
- **THEN** all three builds run at once

#### Scenario: Custom stored before builds at once existed
- **WHEN** the app settings store a Custom profile with emulators, simulators and Gradle daemons but no number of builds at once
- **THEN** the machine has 1 build slot and the other Custom limits are unchanged

### Requirement: Show the build turn from the command line
`taxilane build status` SHALL print the slots in use and their number, or that there is no limit, then each running build with its command and the waiters in order, both with project, worktree, size when small and since when, and exit with code 0. With `--json` it SHALL print one object: `limit` (a number or `null`), `inUse` (slots, in halves), `running` (`[{ repository, worktree, command, size, since }]`) and `waiting` (`[{ repository, worktree, size, since }]`), with `size` `small` or `full`.

#### Scenario: Busy
- **WHEN** the machine has 1 slot, `api` · `TASK-1` runs `./gradlew test` since 14:00 and `main-repo` · `TASK-2` waits since 14:03
- **THEN** the output names `api` · `TASK-1` with `./gradlew test` and 14:00, and `main-repo` · `TASK-2` as waiting since 14:03

#### Scenario: Idle in JSON
- **WHEN** nothing runs, nobody waits and the machine has 2 slots
- **THEN** `taxilane build status --json` prints `limit: 2`, `inUse: 0`, `running: []` and `waiting: []`

#### Scenario: Small build running
- **WHEN** the machine has 2 slots and runs one full and one small build
- **THEN** the output says 1.5 of 2 slots are in use and marks the small build, and with `--json` `inUse` is `1.5` and the builds' `size` are `full` and `small`

#### Scenario: Times in JSON
- **WHEN** a build runs and another waits
- **THEN** each `since` is an ISO-8601 time

#### Scenario: Waiter of an earlier version
- **WHEN** a build started by a version without sizes waits
- **THEN** it is shown as full

### Requirement: Builds in the worktree status
`taxilane status` SHALL show, for each worktree, how many builds it runs through the build turn and its place in the build queue when it waits, in text and as a `build` field in JSON (`null`, or `{ running, waiting }` where `waiting` is its place in line or `null`).

#### Scenario: Running build
- **WHEN** `TASK-1` runs one build through the build turn and the user runs `taxilane status`
- **THEN** `TASK-1`'s line shows that it runs one build

#### Scenario: Waiting build in JSON
- **WHEN** `TASK-2` is second in the build queue and the user runs `taxilane status --json`
- **THEN** `TASK-2`'s `build` is `{ "running": 0, "waiting": 2 }`

### Requirement: Heavy builds go through the build turn
Before Claude Code runs a shell command, `taxilane hook build-turn` SHALL deny it when it starts a heavy build outside `taxilane build run`, and tell the agent to run it again with the build prefixed by `taxilane build run --`, in the background or with a long enough shell timeout since it can wait up to 30 minutes. Heavy builds are Gradle (`gradlew`, `gradle`), Maven (`mvn`, `mvnw`), `xcodebuild` and `swift build` or `swift test`.

#### Scenario: Gradle build
- **WHEN** Claude in `TASK-1` is about to run `./gradlew test koverVerify`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test koverVerify` instead

#### Scenario: Build in a compound command
- **WHEN** the agent is about to run `cd app && mvn -q verify`
- **THEN** the command doesn't run and the agent is told to prefix `mvn -q verify` with `taxilane build run --`

#### Scenario: Already in its turn
- **WHEN** the agent is about to run `taxilane build run -- xcodebuild -scheme App test`
- **THEN** the command runs and the hook prints nothing

### Requirement: The build-turn hook leaves other commands alone
`taxilane hook build-turn` SHALL print nothing and let the command run for commands that start no heavy build, for light invocations, for sessions outside a Git repository, when the capacity profile sets no build limit, and when it can't read its input or the settings.

#### Scenario: Light invocation
- **WHEN** the agent runs `./gradlew --stop`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Unrelated command
- **WHEN** the agent runs `grep -r gradle docs`
- **THEN** the command runs and the hook prints nothing

#### Scenario: No limit
- **WHEN** the profile is One per worktree and the agent runs `./gradlew test`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Outside a repository
- **WHEN** a session outside any Git repository runs `./gradlew test`
- **THEN** the command runs and the hook prints nothing

### Requirement: Build slots in the desktop app
The desktop app SHALL show the build turn as a "Builds" Machine resource on every platform, also when no saved project declares a provider. Its figure SHALL be the slots in use, in halves, out of the number of slots, or the number of running builds when there is no limit, and its summary SHALL add how many builds wait. While a build runs or waits, the status bar SHALL show its "Builds" item and the sidebar's Machine section its entry. Its labels SHALL be available in English and Spanish.

#### Scenario: Builds running and waiting
- **WHEN** the machine has 2 build slots, two builds run and one waits
- **THEN** the status bar shows "Builds" with 2 of 2 and 1 waiting

#### Scenario: No build running
- **WHEN** no build runs and none waits
- **THEN** the status bar shows no "Builds" item

#### Scenario: No limit
- **WHEN** the profile is One per worktree and three builds run
- **THEN** the "Builds" figure is `3`

#### Scenario: More builds than a lowered limit
- **WHEN** two builds run and the profile changes from Balanced to Light
- **THEN** the "Builds" item shows 2 of 1 in the warning color

#### Scenario: Build turn can't be read
- **WHEN** the build turn can't be read
- **THEN** the "Builds" item shows the error color with the reason, and its view shows the error instead of a number of slots

#### Scenario: Small builds running
- **WHEN** the machine has 1 build slot and two small builds run
- **THEN** the "Builds" item shows 1 of 1, without the warning color

#### Scenario: Half a slot in use
- **WHEN** the machine has 2 build slots and one full and one small build run
- **THEN** the "Builds" item shows 1.5 of 2, with the decimal mark of the app's language

### Requirement: Builds view
The Builds view SHALL explain what build slots are and say how many the capacity profile gives or that there is no limit, list each running build with project, worktree, command and since when, then the waiters in order with since when each waits, marking the small ones and saying that a small build takes half a slot. It SHALL show changes made from the command line without the user refreshing it.

#### Scenario: Running builds and waiters
- **WHEN** `api` · `TASK-1` and `main-repo` · `TASK-2` run builds and `api` · `TASK-3` waits
- **THEN** the view lists the two running builds with their commands and `TASK-3` first in line

#### Scenario: Go to a running build's worktree
- **WHEN** the user activates `api` · `TASK-1` in the Builds view
- **THEN** "All worktrees" opens with `TASK-1` of `api` selected

#### Scenario: Shown while open
- **WHEN** the Builds view is shown and a build started from the command line ends
- **THEN** the view drops it without the user refreshing it

#### Scenario: Small build in the view
- **WHEN** `TASK-1` runs `./gradlew :core:compileKotlin` through the build turn
- **THEN** its row says it is a small build

### Requirement: The build-turn hook reads the command as a shell does
`taxilane hook build-turn` SHALL split the command into simple commands the way a shell does: `;`, `&`, `|`, newlines and parentheses separate commands only outside quotes; command substitutions (backticks and `$(`) are commands, also inside double quotes; single-quoted text, comments, arithmetic and heredoc bodies are text. A tool name inside text or an argument SHALL NOT count as a build.

#### Scenario: Tool names inside a quoted pattern
- **WHEN** the agent runs `grep -nE "mvnw|gradle" README.md`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build mentioned in a pull request body
- **WHEN** the agent runs `gh pr create --title Fix --body 'Run ./mvnw test to check.'` with the build inside backticks in the single-quoted body
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build in a command substitution inside double quotes
- **WHEN** the agent runs `echo "size $(./gradlew -q printSize)"`
- **THEN** the command doesn't run and the agent is told to prefix `./gradlew -q printSize` with `taxilane build run --`

#### Scenario: Build after a comment
- **WHEN** the agent runs a comment line `# don't run in parallel` followed by a line `./gradlew test`
- **THEN** the command doesn't run and the agent is told to prefix `./gradlew test` with `taxilane build run --`

#### Scenario: Build mentioned in a heredoc
- **WHEN** the agent runs `git commit -F - <<'EOF'` with a line `./gradlew test passes` in the heredoc body
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build after a quoted argument
- **WHEN** the agent runs `echo "a;b" && ./mvnw verify`
- **THEN** the command doesn't run and the agent is told to prefix `./mvnw verify` with `taxilane build run --`

### Requirement: The build-turn hook reads redirections as part of the command
`taxilane hook build-turn` SHALL read a redirection (`>`, `>>`, `<`, `>|`, `<>`, `&>`, `&>>`, `>&N`, optionally preceded by a file descriptor such as `2>` or `2>&1`) as part of the simple command it follows, not as a separator. Neither the operator nor its target SHALL count as an argument of the build, and the denial SHALL quote the build with its redirections.

#### Scenario: Build with its output redirected
- **WHEN** the agent runs `./mvnw -q test 2>&1 | tail -30`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./mvnw -q test 2>&1` instead

#### Scenario: Build writing to a log
- **WHEN** the agent runs `./gradlew test --console=plain > test.log 2>&1; echo done`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test --console=plain > test.log 2>&1` instead

#### Scenario: Light invocation with a redirection
- **WHEN** the agent runs `./gradlew tasks --all -q 2>&1 | grep sonar` or `./gradlew tasks > tasks.txt`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build after a redirected command
- **WHEN** the agent runs `docker image rm alpine >/dev/null 2>&1; ./gradlew test`
- **THEN** the command doesn't run and the agent is told to prefix `./gradlew test` with `taxilane build run --`

#### Scenario: Background job
- **WHEN** the agent runs `sleep 1 & ./gradlew test`
- **THEN** the command doesn't run and the agent is told to prefix `./gradlew test` with `taxilane build run --`

### Requirement: The build-turn denial quotes a command that runs as written
`taxilane hook build-turn` SHALL quote each flagged build in a form that `taxilane build run`, which runs its arguments without a shell, runs as written: shell keywords and grouping before the build are left out, environment assignments before it go before `taxilane`, and a substitution used as a redirection target or a process substitution stays whole. Commands inside substitutions SHALL still be checked for builds.

#### Scenario: Build in a group
- **WHEN** the agent runs `{ ./gradlew test; } > log`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test` instead

#### Scenario: Build as a condition
- **WHEN** the agent runs `if ./gradlew test; then echo ok; fi`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test` instead

#### Scenario: Build with an environment assignment
- **WHEN** the agent runs `JAVA_HOME=/opt/jdk ./gradlew test`
- **THEN** the command doesn't run and the agent is told to run `JAVA_HOME=/opt/jdk taxilane build run -- ./gradlew test` instead

#### Scenario: Error output to a process substitution
- **WHEN** the agent runs `./gradlew test 2> >(tee err.log)`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test 2> >(tee err.log)` instead

#### Scenario: Output to a command substitution
- **WHEN** the agent runs `./gradlew test > $(mktemp)`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test > $(mktemp)` instead

#### Scenario: Build inside a process substitution
- **WHEN** the agent runs `diff <(./gradlew -q printSize) size.txt`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew -q printSize` instead

### Requirement: Long-running Gradle tasks stay out of the build turn
`taxilane hook build-turn` SHALL let a Gradle invocation run without the build turn when it starts something that keeps running after it compiles: every task it names is `run`, `hotRun`, `bootRun` or ends in `Run` (by the last segment of its path, such as `:webApp:wasmJsBrowserDevelopmentRun`), or it passes `--continuous` or `-t`. A Gradle invocation that also names another task SHALL still go through the build turn.

#### Scenario: Web dev server
- **WHEN** the agent runs `./gradlew :webApp:wasmJsBrowserDevelopmentRun --continuous=false > dev.log 2>&1`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Desktop app with hot reload
- **WHEN** the agent runs `./gradlew :desktopApp:hotRun --auto`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Continuous build
- **WHEN** the agent runs `./gradlew -t :core:test`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Run task next to a build task
- **WHEN** the agent runs `./gradlew test :desktopApp:run`
- **THEN** the command doesn't run and the agent is told to prefix `./gradlew test :desktopApp:run` with `taxilane build run --`

### Requirement: Builds weigh by their size
A build SHALL be small or full. A full build SHALL take one build slot and a small one half a slot. `taxilane build run` SHALL read the size from the command alone, and a command it doesn't recognise as small SHALL be full. With no build limit, sizes SHALL NOT make any build wait.

#### Scenario: Two small builds share a slot
- **WHEN** the machine has 1 build slot, `TASK-1` runs `./gradlew :core:compileKotlin` through the build turn and `TASK-2` runs `taxilane build run -- ./gradlew :cli:compileKotlin`
- **THEN** both builds run at once

#### Scenario: Small build next to a full one
- **WHEN** the machine has 1 build slot, `TASK-1` runs `./gradlew test` and `TASK-2` runs `taxilane build run -- ./gradlew :core:compileKotlin`
- **THEN** `TASK-2` waits until `TASK-1`'s build ends

#### Scenario: Full build after a small one
- **WHEN** the machine has 1 build slot, `TASK-1` runs a small build and `TASK-2` runs `taxilane build run -- ./gradlew test`
- **THEN** `TASK-2` waits until `TASK-1`'s build ends

#### Scenario: One full and two small builds in two slots
- **WHEN** the machine has 2 build slots, one full build and one small build run and another small build starts
- **THEN** the three builds run at once, and a fourth build of any size waits

#### Scenario: Unknown command
- **WHEN** the user runs `taxilane build run -- ./scripts/check.sh`
- **THEN** the build is full

### Requirement: Small builds
A build SHALL be small when it is a Gradle invocation whose tasks all name the same module by its path (such as `:core:`) and each one compiles sources (`compile…` naming Kotlin, Java, Groovy or Scala, or a name ending in `classes`) without linking an executable or library, or is a JVM test task (`test`, `jvmTest`, `desktopTest` or `test…UnitTest`) with its own `--tests` after it.

#### Scenario: Compile one module
- **WHEN** the user runs `taxilane build run -- ./gradlew :core:compileKotlin :core:compileTestKotlin -q`
- **THEN** the build is small

#### Scenario: Filtered tests of one module
- **WHEN** the user runs `taxilane build run -- ./gradlew :core:test --tests 'com.example.ParserTest'`
- **THEN** the build is small

#### Scenario: All the tests of one module
- **WHEN** the user runs `taxilane build run -- ./gradlew :core:test`
- **THEN** the build is full

#### Scenario: Two modules
- **WHEN** the user runs `taxilane build run -- ./gradlew :core:compileKotlin :cli:compileKotlin`
- **THEN** the build is full

#### Scenario: Task without a module
- **WHEN** the user runs `taxilane build run -- ./gradlew compileKotlin`, which compiles every module
- **THEN** the build is full

#### Scenario: Small task next to another
- **WHEN** the user runs `taxilane build run -- ./gradlew :core:compileKotlin :core:koverXmlReport`
- **THEN** the build is full

#### Scenario: Test binary linked for another platform
- **WHEN** the user runs `taxilane build run -- ./gradlew :shared:iosSimulatorArm64Test --tests 'com.example.ParserTest'`
- **THEN** the build is full

#### Scenario: Release profile that needs the optimised app
- **WHEN** the user runs `taxilane build run -- ./gradlew :app:compileReleaseArtProfile`
- **THEN** the build is full

### Requirement: Builds that are never small
`--rerun-tasks` and `--refresh-dependencies` (`-U`) SHALL make a Gradle build full. Maven, `xcodebuild` and Swift builds SHALL be full. A light invocation run through `taxilane build run` SHALL be small.

#### Scenario: Everything run again
- **WHEN** the user runs `taxilane build run -- ./gradlew :core:compileKotlin --rerun-tasks`
- **THEN** the build is full

#### Scenario: Maven module
- **WHEN** the user runs `taxilane build run -- ./mvnw -pl core compile`
- **THEN** the build is full

### Requirement: Build sizes across Taxilane versions
A running build recorded without a size, or with a size the reader doesn't know, SHALL count as full. Recording the size SHALL NOT stop an earlier version of Taxilane from reading the running builds, and builds started by different versions SHALL NOT take together more slots than the machine has.

#### Scenario: Build started by an earlier version
- **WHEN** the machine has 1 build slot, a version without sizes runs `./gradlew :core:compileKotlin` and the new version starts a small build
- **THEN** the new build waits until the earlier one ends

#### Scenario: Earlier version next to small builds
- **WHEN** the machine has 1 build slot, the new version runs a small build and a version without sizes starts a build
- **THEN** that build waits until the small one ends

#### Scenario: Unknown size
- **WHEN** a running build is recorded with a size this version doesn't know
- **THEN** it counts as full and the other running builds are still counted

### Requirement: Light build invocations
Invocations that only read a build SHALL be light: Gradle with `--stop`, `--status`, `--version`, `-v`, `--help`, `-h`, `--dry-run` or `-m`, or whose tasks, with or without a module path, are all `help`, `tasks`, `projects`, `properties`, `dependencies`, `dependencyInsight`, `buildEnvironment`, `javaToolchains`, `outgoingVariants` or `resolvableConfigurations`; Maven with `--version`, `-v`, `--help` or `-h`, or only `help:` goals or `dependency:tree`.

#### Scenario: Read a module's dependencies
- **WHEN** the agent runs `./gradlew :core:dependencies --configuration runtimeClasspath`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Dry run
- **WHEN** the agent runs `./gradlew test koverVerify --dry-run`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Report next to a build task
- **WHEN** the agent runs `./gradlew dependencies build`
- **THEN** the command doesn't run and the agent is told to run it through `taxilane build run --`

#### Scenario: Maven version of the project
- **WHEN** the agent runs `./mvnw -q help:evaluate -Dexpression=project.version -DforceStdout`
- **THEN** the command runs and the hook prints nothing

### Requirement: Light Xcode and Swift invocations
`xcodebuild` with `-version`, `-list`, `-showsdks`, `-showdestinations`, `-showBuildSettings`, `-showTestPlans`, `-help` or `-usage`, and `swift build` with `--show-bin-path`, SHALL be light.

#### Scenario: Path of the Swift products
- **WHEN** the agent runs `swift build --show-bin-path`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Test plans
- **WHEN** the agent runs `xcodebuild -showTestPlans -scheme App`
- **THEN** the command runs and the hook prints nothing
