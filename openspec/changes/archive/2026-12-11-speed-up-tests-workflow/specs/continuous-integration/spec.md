# Spec Delta

## MODIFIED Requirements

### Requirement: Tests run on every pull request to develop
The system SHALL run the full test suite in CI for every pull request targeting `develop` that changes at least one file other than documentation, and report the result on the pull request. Documentation is the files under `docs/`, `openspec/`, `scripts/mkdocs/` and `.github/release-notes/`, `mkdocs.yml`, `requirements-docs.txt` and Markdown files anywhere; no test reads them. Pull requests to `epic/**` branches follow the same rule.

#### Scenario: Pull request with passing tests
- **WHEN** a pull request targeting `develop` is opened or updated and every test passes
- **THEN** the CI check for that pull request succeeds

#### Scenario: Pull request with a failing test
- **WHEN** a pull request targeting `develop` is opened or updated and at least one test fails
- **THEN** the CI check for that pull request fails visibly

#### Scenario: Pull request that only changes documentation
- **WHEN** a pull request targeting `develop` changes only pages under `docs/` and an OpenSpec change
- **THEN** the test suite does not run for that pull request

#### Scenario: Pull request that changes documentation and code
- **WHEN** a pull request targeting `develop` changes a page under `docs/` and a Kotlin source
- **THEN** the full test suite runs for that pull request

### Requirement: Tests enforce coverage thresholds
The test workflow SHALL verify every module's coverage threshold together with the tests on its macOS job, the system the thresholds are measured on, and a module below its threshold SHALL fail the check. When the coverage verification fails, the run SHALL keep every module's coverage reports as an artifact; a failing test SHALL NOT produce that artifact.

#### Scenario: Pull request that lowers coverage
- **WHEN** a pull request to `develop` adds production code to `cli` that no test runs
- **THEN** the macOS job of the check fails, naming the coverage rule of `cli` that was violated, and the run keeps the coverage reports

#### Scenario: Pull request that keeps coverage
- **WHEN** a pull request to `develop` passes every test and every module meets its threshold
- **THEN** the check succeeds

#### Scenario: Pull request with a failing test on macOS
- **WHEN** a pull request to `develop` breaks a test that runs on macOS
- **THEN** the macOS job fails naming the test, and the run keeps no coverage reports

### Requirement: Pull requests run the ratchet check against their base
On a pull request that runs the test suite, the `Static analysis` job SHALL compare the change with the pull request's base branch and fail when it raises or adds a file length cap or adds an entry to a static analysis baseline. On pushes, where there is no base to compare with, the check SHALL be skipped and say so in the log. A documentation-only pull request runs neither the test suite nor this check.

#### Scenario: Pull request that loosens a cap
- **WHEN** a pull request to an `epic/**` branch raises a file length cap
- **THEN** the `Static analysis` job fails naming the file and both caps, compared with that epic branch

#### Scenario: Push to develop
- **WHEN** a commit is pushed to `develop`
- **THEN** the ratchet step is skipped and its log says there is no base branch to compare with

#### Scenario: Documentation-only pull request
- **WHEN** a pull request to `develop` changes only pages under `docs/`
- **THEN** neither the `Static analysis` job nor the ratchet runs
