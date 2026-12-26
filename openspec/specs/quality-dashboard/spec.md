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
Each analysis SHALL include the line and branch coverage that the test suite's coverage reports measure for every module, with test sources and test fixtures classified as tests and not as production code. The published coverage SHALL be the same as the coverage the coverage rules measure on the system they are checked on, whatever system the analysis runs on, except for code that only forwards to an operating system API the analysis system lacks and for timing-dependent coverage.

#### Scenario: Coverage of a module
- **WHEN** an analysis of `develop` completes
- **THEN** the dashboard shows the coverage of `core`, `cli` and `desktopApp` taken from the coverage reports produced by the same run

#### Scenario: Test fixtures
- **WHEN** an analysis of `develop` completes
- **THEN** files under `src/test`, `src/testFixtures` and `src/e2eTest` are counted as test code, not as uncovered production code

#### Scenario: Analysis on a different system than the coverage rules
- **WHEN** the analysis runs on Linux while the coverage rules are checked on macOS
- **THEN** every module's covered and missed lines and branches in the published reports are the same as the ones measured on macOS for the same commit, except for code that only forwards to a macOS-only API and for timing-dependent branches

### Requirement: The analysis checks the coverage rules on its own reports
After publishing, the analysis SHALL check every module's coverage rules on the reports it produced, and SHALL fail the quality workflow when a module is below them, without blocking any change.

#### Scenario: A module falls below its rules on the analysis system only
- **WHEN** a change adds a path for one system that doesn't take the system as a parameter, and a module's coverage on the analysis system falls below its rules
- **THEN** the analysis still publishes its figures, the quality workflow then fails, and no pull request, merge or release waits for it

#### Scenario: Every module meets its rules
- **WHEN** an analysis of `develop` runs and every module meets its coverage rules
- **THEN** the quality workflow succeeds

### Requirement: The analysis is skipped outside the main repository
The quality workflow SHALL skip the analysis, stating why in its log and without failing, when it runs in a repository other than `CiroFeliu/Taxilane` or when the analysis token is not configured.

#### Scenario: Push to develop in a fork
- **WHEN** a fork pushes to its own `develop`
- **THEN** the quality workflow skips the analysis and succeeds

#### Scenario: Token missing
- **WHEN** the quality workflow runs in `CiroFeliu/Taxilane` and the analysis token secret is not set
- **THEN** the analysis step is skipped, its log says the token is missing, and the workflow succeeds

### Requirement: Pull requests that change the build check the analysis configuration
A pull request that changes a build script, the version catalog, the file that declares the app's version or the quality workflow SHALL run a check that builds the configuration the analysis would send and fails when any source or test path in it doesn't exist, when it has no `X.Y.Z` version or when a module passes no detekt report. The check SHALL run without the analysis token and without contacting the quality dashboard.

#### Scenario: Missing test folder
- **WHEN** a pull request changes a build script so that a module's test paths include a folder that doesn't exist
- **THEN** the check fails and its log names the module's property and the missing path

#### Scenario: Missing version
- **WHEN** a pull request leaves the analysis without a version, or with one that isn't `X.Y.Z`
- **THEN** the check fails and its log names the version property and the value found

#### Scenario: Module without detekt reports
- **WHEN** a pull request changes a build script so that a module passes no detekt report to the analysis
- **THEN** the check fails and its log names the module

#### Scenario: Valid configuration
- **WHEN** a pull request changes a build script, every source and test path exists, the version is `X.Y.Z` and every module passes its detekt reports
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

### Requirement: The new code period follows releases
Each analysis SHALL carry the app's version as declared on `develop`, so the dashboard's new code period starts again when that version changes for a release.

#### Scenario: First analysis with a new version
- **WHEN** the app's version on `develop` changes for a release and `develop` is analysed
- **THEN** the analysis is published with the new version and the new code period starts at it

#### Scenario: Analyses between releases
- **WHEN** `develop` is analysed several times without a change of version
- **THEN** every analysis carries the same version and the new code period keeps its start

### Requirement: Repository automation is left out of the coverage measure
The analysis SHALL leave the files under `.github/` out of the coverage measure, while still analysing them for issues.

#### Scenario: Smoke test scripts
- **WHEN** an analysis of `develop` completes
- **THEN** no file under `.github/` counts as lines to cover, and issues found in those files still appear on the dashboard

### Requirement: The analysis includes detekt's findings
Each analysis SHALL include every finding detekt reports for the production and test sources of every module, including the findings accepted in a baseline, each on its file and line. Producing them SHALL NOT change what detekt accepts or rejects in the checks of a pull request.

#### Scenario: Finding accepted in a baseline
- **WHEN** an analysis of `develop` completes and a module's baseline holds a finding that is still in the code
- **THEN** the dashboard shows that finding as an issue on its file and line

#### Scenario: Finding fixed
- **WHEN** a change that fixes a finding is merged and `develop` is analysed
- **THEN** the dashboard no longer shows it as open

#### Scenario: Pull request with a new finding
- **WHEN** a pull request adds a finding that isn't in a baseline
- **THEN** the detekt check of the pull request fails, as it did before

### Requirement: A detekt failure doesn't stop the analysis
The analysis SHALL be published with the rest of its figures whatever detekt finds, and also when detekt itself fails.

#### Scenario: Findings outside the baseline
- **WHEN** the code of `develop` has findings that no baseline holds
- **THEN** the analysis is published with them and they don't fail the quality workflow

#### Scenario: detekt crashes in a module
- **WHEN** detekt ends with an error in a module during an analysis
- **THEN** the analysis is still published without that report, and the quality workflow then fails
