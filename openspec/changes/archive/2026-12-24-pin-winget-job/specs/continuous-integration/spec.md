# Spec Delta

## ADDED Requirements

### Requirement: Pull requests can't add an action from another publisher
The system SHALL fail the `Tests verdict` of a pull request when a workflow references an action that isn't published by `actions` or `gradle`, even when it is pinned to a commit. Workflows and actions of this repository, referenced by a relative path, SHALL be exempt. The failure SHALL name the file, the line and the reference.

#### Scenario: Pinned action from another publisher
- **WHEN** a pull request adds `uses: vedantmgoyal9/winget-releaser@` followed by a full commit SHA
- **THEN** `Tests verdict` fails and the log names the file, the line and that reference

#### Scenario: Action from an accepted publisher
- **WHEN** a workflow uses `actions/checkout` or `gradle/actions/setup-gradle`
- **THEN** the check passes

#### Scenario: Workflow of this repository
- **WHEN** a workflow calls `./.github/workflows/test-suite.yml`
- **THEN** the check passes

### Requirement: Release candidates install the winget tool
The `Release candidate` workflow SHALL download, verify and start the same version of the winget tool the release uses, without any secret, and SHALL fail when it can't.

#### Scenario: Version changed without its checksum
- **WHEN** a release branch has a new version of the tool with the previous checksum
- **THEN** the release candidate fails before anything is published

#### Scenario: Tool ready
- **WHEN** the version and the checksum match the official release
- **THEN** the tool prints its version and the job passes
