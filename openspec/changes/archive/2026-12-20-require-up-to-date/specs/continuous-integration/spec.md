# continuous-integration Specification Delta

## MODIFIED Requirements

### Requirement: Tests run on every pull request to develop
The system SHALL run the full test suite in CI for every pull request targeting `develop` that changes at least one file other than documentation, and report the result on the pull request. Documentation is the files under `docs/`, `openspec/`, `scripts/mkdocs/` and `.github/release-notes/`, `mkdocs.yml`, `requirements-docs.txt` and Markdown files anywhere; no test reads them. Pull requests to `epic/**` and `release/**` branches follow the same rule.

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

#### Scenario: Pull request that turns a source into documentation
- **WHEN** a pull request targeting `develop` only moves a Kotlin source to a page under `docs/`
- **THEN** the full test suite runs for that pull request

## ADDED Requirements

### Requirement: Every pull request gets a tests verdict
The system SHALL report a check named `Tests verdict` on every pull request targeting `develop`, an `epic/**` branch or a `release/**` branch. It SHALL pass only when every job of the test suite passed, or when the suite was skipped because the pull request only changes documentation. In any other case, including a cancelled job or a failure to tell what the pull request changes, it SHALL fail.

#### Scenario: The suite passes
- **WHEN** a pull request changes a Kotlin source and every job of the test suite passes
- **THEN** `Tests verdict` passes

#### Scenario: One job of the suite fails
- **WHEN** the Windows job fails and the others pass
- **THEN** `Tests verdict` fails

#### Scenario: Documentation-only pull request
- **WHEN** a pull request changes only pages under `docs/`
- **THEN** `Tests verdict` passes without running the test suite

#### Scenario: The run is cancelled
- **WHEN** the run of a pull request's latest commit is cancelled before the suite ends
- **THEN** `Tests verdict` doesn't pass

#### Scenario: The changed files can't be read
- **WHEN** the job that reads the pull request's changed files fails
- **THEN** the test suite is skipped and `Tests verdict` fails

### Requirement: Pull requests to develop are merged up to date
The repository SHALL only let a pull request into `develop` when its branch contains the latest commit of `develop` and its `Tests verdict` passed. The rule SHALL apply to every pull request, whoever opens it, and SHALL NOT restrict the merge method. Pull requests to `epic/**`, `release/**` and `main` SHALL NOT be held by it.

#### Scenario: Another pull request was merged first
- **WHEN** two pull requests to `develop` have passed and one of them is merged
- **THEN** the other can't be merged until it is updated with `develop` and its `Tests verdict` passes again

#### Scenario: Documentation-only pull request
- **WHEN** a pull request that only changes documentation is up to date with `develop`
- **THEN** it can be merged

#### Scenario: Back-merge of a release
- **WHEN** the pull request that brings a release branch back is up to date with `develop` and its `Tests verdict` passed
- **THEN** it can be merged with a merge commit

#### Scenario: Step of an epic
- **WHEN** a pull request to an `epic/**` branch is behind that branch
- **THEN** the rule of `develop` doesn't stop its merge
