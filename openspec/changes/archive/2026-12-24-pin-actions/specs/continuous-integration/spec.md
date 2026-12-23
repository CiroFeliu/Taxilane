# Spec Delta

## ADDED Requirements

### Requirement: Pull requests can't add an unpinned action
The system SHALL fail the `Tests verdict` of a pull request when a workflow references an external action, whoever publishes it, by anything other than a full commit SHA with its version in a comment on the same line. Workflows and actions of this repository under `.github/` SHALL be exempt. The failure SHALL name the file, the line and the reference.

#### Scenario: Action referenced by tag
- **WHEN** a pull request to `develop` adds `uses: gradle/actions/setup-gradle@v6` to a workflow
- **THEN** `Tests verdict` fails and the log names the file, the line and that reference

#### Scenario: GitHub's own action referenced by tag
- **WHEN** a pull request adds `uses: actions/checkout@v7` to a workflow
- **THEN** `Tests verdict` fails

#### Scenario: Pinned action without its version
- **WHEN** a pull request adds an action by its full commit SHA with no version comment
- **THEN** `Tests verdict` fails

#### Scenario: Pinned action
- **WHEN** a pull request adds an action by its full commit SHA followed by a comment such as `# v7.0.1`
- **THEN** the check passes

#### Scenario: Workflow of this repository
- **WHEN** a workflow calls `./.github/workflows/test-suite.yml`
- **THEN** the check passes

#### Scenario: Local action outside the checked folder
- **WHEN** a pull request adds `uses: ./tools/setup` to a workflow
- **THEN** `Tests verdict` fails, since the actions it uses inside wouldn't be checked

### Requirement: Pull requests can't add a download that accepts plain HTTP
The system SHALL fail the `Tests verdict` of a pull request when a workflow, or a shell or PowerShell script under `.github/` other than the CI checks themselves, runs `curl` without `--proto '=https'` or with another protocol allowed, whether or not it follows redirects and also when the command spans several lines. The failure SHALL name the file and the line.

#### Scenario: Download that follows redirects to HTTP
- **WHEN** a pull request adds `curl -sL -f -o SHA256SUMS "$URL"` to a workflow
- **THEN** `Tests verdict` fails and the log names the file and the line

#### Scenario: Command in several lines
- **WHEN** a `curl` command continues on the next line with a backslash and has `--proto '=https'` on that second line
- **THEN** the check passes

#### Scenario: Restriction overridden
- **WHEN** a `curl` command has `--proto '=https'` and later `--proto '=http,https'`
- **THEN** `Tests verdict` fails

#### Scenario: Two commands on one line
- **WHEN** one line runs two `curl` commands and only one has `--proto '=https'`
- **THEN** `Tests verdict` fails
