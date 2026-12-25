# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

### Requirement: Build slots shared by the machine
The machine SHALL have a number of build slots shared by every repository and worktree on any platform. Running builds SHALL hold them, each recorded with its worktree, its command, its size, when it started and the process that runs it, outside every working tree, so it never appears in `git status`.

#### Scenario: Held across repositories
- **WHEN** the machine has one build slot, `api` · `TASK-1` runs a build and `main-repo` · `TASK-2` asks for a slot
- **THEN** `TASK-2` doesn't get one while `TASK-1`'s build runs

#### Scenario: Working tree stays clean
- **WHEN** a worktree runs a build through the build turn
- **THEN** `git status` in that worktree shows no new file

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
