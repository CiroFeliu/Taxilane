# quality-dashboard Specification

## Purpose
Publishes Taxilane's code quality figures (coverage, duplication, complexity, issues) to an external dashboard after every change to the integration branch, so their evolution over time can be followed without adding a barrier to any change.

## Requirements

### Requirement: The integration branch is analysed after every push
The system SHALL run a quality analysis of `develop` and publish it to the quality dashboard for every push to `develop`, including pull request merges, and SHALL let the maintainer start one by hand on `develop`.

#### Scenario: Pull request merged into develop
- **WHEN** a pull request is merged into `develop`
- **THEN** a quality analysis of the merge commit runs and its figures appear in the dashboard's history of `develop`

#### Scenario: Analysis started by hand
- **WHEN** the maintainer starts the quality workflow by hand on `develop`
- **THEN** a quality analysis of the tip of `develop` runs and is published

#### Scenario: Two quick pushes to develop
- **WHEN** a second commit is pushed to `develop` while the analysis of the first one is still running
- **THEN** the first analysis is cancelled and only the latest commit is published

### Requirement: Pull requests and other branches are not analysed
The system SHALL NOT run the quality analysis for pull requests, whatever their source, or for pushes to branches other than `develop`, so no secret of the analysis is ever available to code from a pull request.

#### Scenario: Pull request from a fork
- **WHEN** a pull request from a fork is opened against `develop`
- **THEN** no quality analysis runs for it and its checks are the same as before this change

#### Scenario: Push to a feature branch
- **WHEN** a commit is pushed to a `feature/**` branch
- **THEN** no quality analysis runs

### Requirement: The analysis never blocks a change
The quality analysis SHALL be informative only: a failed quality gate SHALL NOT fail the workflow, and neither the analysis nor its quality gate SHALL be a check that pull requests, merges or releases wait for.

#### Scenario: Quality gate fails
- **WHEN** an analysis of `develop` ends with its quality gate failed
- **THEN** the quality workflow succeeds and the dashboard shows the failed gate

#### Scenario: Analysis cannot run
- **WHEN** the analysis fails for any reason (the dashboard is down, the token expired)
- **THEN** the tests workflow, pull requests and the release workflow are not affected

### Requirement: The analysis includes coverage per module
Each analysis SHALL include the line and branch coverage that the test suite's coverage reports measure for every module, with test sources and test fixtures classified as tests and not as production code.

#### Scenario: Coverage of a module
- **WHEN** an analysis of `develop` completes
- **THEN** the dashboard shows the coverage of `core`, `cli` and `desktopApp` taken from the coverage reports produced by the same run

#### Scenario: Test fixtures
- **WHEN** an analysis of `develop` completes
- **THEN** files under `src/test`, `src/testFixtures` and `src/e2eTest` are counted as test code, not as uncovered production code

### Requirement: The analysis is skipped outside the main repository
The quality workflow SHALL skip the analysis, stating why in its log and without failing, when it runs in a repository other than `CiroFeliu/Taxilane` or when the analysis token is not configured.

#### Scenario: Push to develop in a fork
- **WHEN** a fork pushes to its own `develop`
- **THEN** the quality workflow skips the analysis and succeeds

#### Scenario: Token missing
- **WHEN** the quality workflow runs in `CiroFeliu/Taxilane` and the analysis token secret is not set
- **THEN** the analysis step is skipped, its log says the token is missing, and the workflow succeeds

### Requirement: Pull requests that change the build check the analysis configuration
A pull request that changes a build script, the version catalog or the quality workflow SHALL run a check that builds the configuration the analysis would send and fails when any source or test path in it doesn't exist. The check SHALL run without the analysis token and without contacting the quality dashboard.

#### Scenario: Missing test folder
- **WHEN** a pull request changes a build script so that a module's test paths include a folder that doesn't exist
- **THEN** the check fails and its log names the module's property and the missing path

#### Scenario: Valid configuration
- **WHEN** a pull request changes a build script and every source and test path exists
- **THEN** the check succeeds

#### Scenario: No secret available
- **WHEN** the check runs for any pull request, from a fork or from the repository itself
- **THEN** the analysis token is not made available to it, and it still succeeds or fails on the configuration alone

#### Scenario: Pull request that doesn't touch the build
- **WHEN** a pull request changes only sources, tests or documentation
- **THEN** the check does not run

### Requirement: Pure-data files are left out of the duplication measure
The analysis SHALL leave the desktop app's translation tables and the CLI's help text out of the duplication measure, while still analysing them for size, issues and coverage.

#### Scenario: Translation tables
- **WHEN** an analysis of `develop` completes
- **THEN** no file under the desktop app's translation folder counts towards duplicated lines, and those files still count towards lines of code

#### Scenario: CLI help
- **WHEN** an analysis of `develop` completes
- **THEN** the CLI's help text file does not count towards duplicated lines
