# quality-dashboard Specification Delta

## ADDED Requirements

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

## MODIFIED Requirements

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
