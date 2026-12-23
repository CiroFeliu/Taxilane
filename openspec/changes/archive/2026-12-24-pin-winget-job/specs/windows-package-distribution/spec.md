# Spec Delta

## MODIFIED Requirements

### Requirement: Update the winget package on every release
The release workflow SHALL open a pull request to `microsoft/winget-pkgs` with the new version's manifest every time a release is published, after the release is public, without blocking the other package managers.

#### Scenario: Release published
- **WHEN** the release workflow publishes a release with its `.msi`
- **THEN** a job opens a pull request to `microsoft/winget-pkgs` updating `CiroFeliu.Taxilane` to that version and that `.msi`

#### Scenario: winget update fails
- **WHEN** the winget job fails, e.g. because its token is invalid
- **THEN** the job fails visibly in GitHub Actions, the release stays published and the Homebrew and Scoop updates still run

#### Scenario: Package not in winget yet
- **WHEN** a release is published while `CiroFeliu.Taxilane` isn't in winget's repository
- **THEN** the job logs a warning, opens no pull request and finishes without error

## ADDED Requirements

### Requirement: The winget job only runs verified code
The job that updates the winget package SHALL run no code from a branch, a movable tag or an unspecified version. It SHALL check any tool it downloads against a checksum kept in this repository before running it, and SHALL give the winget token only to the step that opens the pull request, after that check.

#### Scenario: Expected download
- **WHEN** the downloaded tool matches the checksum in the repository
- **THEN** the job runs it and opens the pull request

#### Scenario: Altered download
- **WHEN** the downloaded tool doesn't match the checksum
- **THEN** the job fails without running the tool, and no step has received the winget token

#### Scenario: New version of the tool published
- **WHEN** the tool's authors publish a newer version
- **THEN** releases keep using the version in the repository until a pull request changes it with its checksum
