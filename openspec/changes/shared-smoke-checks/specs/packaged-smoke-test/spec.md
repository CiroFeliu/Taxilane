## ADDED Requirements

### Requirement: The operating systems share the checks of the installed app
What the smoke test judges about the installed app's window, installation check, hooks and uninstall SHALL be written once and run by the macOS, Linux and Windows jobs. Only starting the app, running the installed command and what exists on a single system SHALL be written per system. Before uninstalling, every job SHALL fail unless the hooks, the agents' guides and the Gradle init script are installed.

#### Scenario: A check is added
- **WHEN** a check of the installed app is added to one of the shared scripts
- **THEN** the macOS, Linux and Windows jobs all run it

#### Scenario: An item isn't installed before uninstalling
- **WHEN** a job reaches the uninstall without the hooks in Claude Code's settings
- **THEN** that job fails, naming the missing item

### Requirement: The shared checks are tested on every pull request
The test suite SHALL run the shared checks on Linux, macOS and Windows with a stand-in `taxilane` and a home folder of their own, and fail when a check accepts a result it must refuse, refuses one it must accept, or isn't run by the smoke test of one of the three systems.

#### Scenario: A system stops running a shared check
- **WHEN** a pull request removes the hooks check from the Windows smoke test
- **THEN** the test suite fails, naming the check and the script

#### Scenario: A check stops looking at the diagnostics log
- **WHEN** a pull request makes the hooks check pass with a background failure in the diagnostics log
- **THEN** the test suite fails, naming that case

## MODIFIED Requirements

### Requirement: Background commands of the installed app are smoke tested
On every operating system, the smoke test SHALL run the installed `SessionStart` hook as inside a Herdr pane, with a stand-in `herdr` on the `PATH`, and fail unless it exits with code 0, prints the workflow rules on standard output and its background command reports to Herdr. It SHALL also fail when, after the hooks have run, the diagnostics log has a background command that couldn't start.

#### Scenario: Background command reaches Herdr
- **WHEN** the hook runs with a stand-in `herdr` that records its calls
- **THEN** the hook succeeds and, within 30 seconds, the stand-in has recorded the clear of that pane

#### Scenario: Runtime without what the background command needs
- **WHEN** the packaged app can't start its background command
- **THEN** that operating system's job fails, showing the hook's output and the diagnostics log

#### Scenario: Background failure in the log
- **WHEN** every hook succeeds and the diagnostics log has a `BACKGROUND_TASK` entry
- **THEN** that operating system's job fails, whether it is macOS, Linux or Windows

#### Scenario: Windows
- **WHEN** the hook runs on Windows, in Git Bash, with the `PATH` a new session reads from the registry
- **THEN** it exits with code 0, prints the workflow rules and the stand-in `herdr.exe` has recorded the clear of that pane

#### Scenario: Workflow rules on standard error
- **WHEN** the hook prints the workflow rules on standard error only
- **THEN** that operating system's job fails, because Claude Code wouldn't read them
