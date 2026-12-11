# Spec Delta

## REMOVED Requirements

### Requirement: Static analysis runs on the macOS job
**Reason**: Running it after the tests on macOS pushed the job past its timeout.
**Migration**: Replaced by "Static analysis runs in its own job", which runs the same analysis on Linux in parallel with the tests.

## ADDED Requirements

### Requirement: Static analysis runs in its own job
The test workflow SHALL run the static analysis of every module in a `Static analysis` job on Linux, in parallel with the test jobs, and a new finding or a stale baseline entry SHALL fail the check.

#### Scenario: Pull request with a new finding
- **WHEN** a pull request to `develop` adds a function with more parameters than the static analysis allows
- **THEN** the `Static analysis` job of the check fails, naming the file, the line and the rule

#### Scenario: Pull request without findings
- **WHEN** a pull request to `develop` adds no finding and leaves no stale baseline entry
- **THEN** the static analysis step succeeds

#### Scenario: Release
- **WHEN** a release runs the test suite on its release commit
- **THEN** the `Static analysis` job analyses that commit and packaging waits for it

## MODIFIED Requirements

### Requirement: Pull requests run the ratchet check against their base
On a pull request, the `Static analysis` job SHALL compare the change with the pull request's base branch and fail when it raises or adds a file length cap or adds an entry to a static analysis baseline. On pushes, where there is no base to compare with, the check SHALL be skipped and say so in the log.

#### Scenario: Pull request that loosens a cap
- **WHEN** a pull request to an `epic/**` branch raises a file length cap
- **THEN** the `Static analysis` job fails naming the file and both caps, compared with that epic branch

#### Scenario: Push to develop
- **WHEN** a commit is pushed to `develop`
- **THEN** the ratchet step is skipped and its log says there is no base branch to compare with
