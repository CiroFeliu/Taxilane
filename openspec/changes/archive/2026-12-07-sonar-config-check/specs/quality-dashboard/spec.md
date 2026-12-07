# Spec Delta

## ADDED Requirements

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
