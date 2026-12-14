## ADDED Requirements

### Requirement: Static analysis runs on the macOS job
The test workflow SHALL run the static analysis of every module on its macOS job, after the tests, and a new finding or a stale baseline entry SHALL fail the check.

#### Scenario: Pull request with a new finding
- **WHEN** a pull request to `develop` adds a function with more parameters than the static analysis allows
- **THEN** the macOS job of the check fails, naming the file, the line and the rule

#### Scenario: Pull request without findings
- **WHEN** a pull request to `develop` adds no finding and leaves no stale baseline entry
- **THEN** the static analysis step succeeds

### Requirement: Pull requests run the ratchet check against their base
On a pull request, the macOS job SHALL compare the change with the pull request's base branch and fail when it raises or adds a file length cap or adds an entry to a static analysis baseline. On pushes, where there is no base to compare with, the check SHALL be skipped and say so in the log.

#### Scenario: Pull request that loosens a cap
- **WHEN** a pull request to an `epic/**` branch raises a file length cap
- **THEN** the macOS job fails naming the file and both caps, compared with that epic branch

#### Scenario: Push to develop
- **WHEN** a commit is pushed to `develop`
- **THEN** the ratchet step is skipped and its log says there is no base branch to compare with
