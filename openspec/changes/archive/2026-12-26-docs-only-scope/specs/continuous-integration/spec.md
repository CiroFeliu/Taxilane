# continuous-integration Delta

## ADDED Requirements

### Requirement: A page a test reads doesn't count as documentation
The system SHALL run the full test suite for a pull request that changes a documentation file a test of the suite reads, which today are `docs/guide/cli.md` and `docs/guide/cli.es.md`. The test suite SHALL fail, naming the file, when a test reads a documentation file that would skip the suite or whose edits wouldn't run that test again, or when a file is kept as an exception and no test reads it.

#### Scenario: Pull request that only changes a page a test reads
- **WHEN** a pull request targeting `develop` changes only `docs/guide/cli.es.md`
- **THEN** the full test suite runs for that pull request

#### Scenario: A test starts reading another page
- **WHEN** a change adds a test that reads a page under `docs/` which isn't one of the exceptions
- **THEN** the test suite fails and names that page

#### Scenario: No test reads an exception any more
- **WHEN** a change removes the last test that reads one of those pages and leaves it as an exception
- **THEN** the test suite fails and names that page

## MODIFIED Requirements

### Requirement: Tests run on every pull request to develop
The system SHALL run the full test suite in CI for every pull request targeting `develop` that changes at least one file other than documentation, and report the result on the pull request. Documentation is the files under `docs/`, `openspec/`, `scripts/mkdocs/` and `.github/release-notes/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt` and Markdown files anywhere, unless a test reads them. Pull requests to `epic/**` and `release/**` branches follow the same rule.

#### Scenario: Pull request with passing tests
- **WHEN** a pull request targeting `develop` is opened or updated and every test passes
- **THEN** the CI check for that pull request succeeds

#### Scenario: Pull request with a failing test
- **WHEN** a pull request targeting `develop` is opened or updated and at least one test fails
- **THEN** the CI check for that pull request fails visibly

#### Scenario: Pull request that only changes documentation
- **WHEN** a pull request targeting `develop` changes only pages under `docs/` that no test reads and an OpenSpec change
- **THEN** the test suite does not run for that pull request

#### Scenario: Pull request that changes documentation and code
- **WHEN** a pull request targeting `develop` changes a page under `docs/` and a Kotlin source
- **THEN** the full test suite runs for that pull request

#### Scenario: Pull request that turns a source into documentation
- **WHEN** a pull request targeting `develop` only moves a Kotlin source to a page under `docs/`
- **THEN** the full test suite runs for that pull request

#### Scenario: Pull request with a very long list of changed files
- **WHEN** a pull request targeting `develop` changes 3,000 Kotlin sources
- **THEN** the full test suite runs for that pull request

### Requirement: Every pull request gets a tests verdict
The system SHALL report a check named `Tests verdict` on every pull request targeting `develop`, an `epic/**` branch or a `release/**` branch. It SHALL pass only when every job of the test suite passed, or when the suite was skipped because the pull request only changes documentation. In any other case, including a cancelled job or a failure to tell what the pull request changes, it SHALL fail.

#### Scenario: The suite passes
- **WHEN** a pull request changes a Kotlin source and every job of the test suite passes
- **THEN** `Tests verdict` passes

#### Scenario: One job of the suite fails
- **WHEN** the Windows job fails and the others pass
- **THEN** `Tests verdict` fails

#### Scenario: Documentation-only pull request
- **WHEN** a pull request changes only pages under `docs/` that no test reads
- **THEN** `Tests verdict` passes without running the test suite

#### Scenario: The run is cancelled
- **WHEN** the run of a pull request's latest commit is cancelled before the suite ends
- **THEN** `Tests verdict` doesn't pass

#### Scenario: The changed files can't be read
- **WHEN** the job that reads the pull request's changed files fails
- **THEN** the test suite is skipped and `Tests verdict` fails
