# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: The analysis checks the coverage rules on its own reports
After publishing, the analysis SHALL check every module's coverage rules on the reports it produced, and SHALL fail the quality workflow when a module is below them, without blocking any change.

#### Scenario: A module falls below its rules on the analysis system only
- **WHEN** a change adds a path for one system that doesn't take the system as a parameter, and a module's coverage on the analysis system falls below its rules
- **THEN** the analysis still publishes its figures, the quality workflow then fails, and no pull request, merge or release waits for it

#### Scenario: Every module meets its rules
- **WHEN** an analysis of `develop` runs and every module meets its coverage rules
- **THEN** the quality workflow succeeds
