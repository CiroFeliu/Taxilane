# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

### Requirement: Pull requests that change the build check the analysis configuration
A pull request that changes a build script, the version catalog, the file that declares the app's version or the quality workflow SHALL run a check that builds the configuration the analysis would send and fails when any source or test path in it doesn't exist or when it has no `X.Y.Z` version. The check SHALL run without the analysis token and without contacting the quality dashboard.

#### Scenario: Missing test folder
- **WHEN** a pull request changes a build script so that a module's test paths include a folder that doesn't exist
- **THEN** the check fails and its log names the module's property and the missing path

#### Scenario: Missing version
- **WHEN** a pull request leaves the analysis without a version, or with one that isn't `X.Y.Z`
- **THEN** the check fails and its log names the version property and the value found

#### Scenario: Valid configuration
- **WHEN** a pull request changes a build script, every source and test path exists and the version is `X.Y.Z`
- **THEN** the check succeeds

#### Scenario: No secret available
- **WHEN** the check runs for any pull request, from a fork or from the repository itself
- **THEN** the analysis token is not made available to it, and it still succeeds or fails on the configuration alone

#### Scenario: Pull request that doesn't touch the build
- **WHEN** a pull request changes only sources, tests or documentation
- **THEN** the check does not run
